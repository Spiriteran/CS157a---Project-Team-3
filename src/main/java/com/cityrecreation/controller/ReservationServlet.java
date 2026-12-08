package com.cityrecreation.controller;

import com.cityrecreation.sql.*;

import com.google.gson.JsonParser;
import com.google.gson.JsonElement;
import com.cityrecreation.util.DatabaseUtil;
import com.google.gson.Gson;
import com.google.gson.JsonObject;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Handles Reservation User FRs:
 * - GET  /api/reservations
 * - POST /api/reservations/eligibility
 * - POST /api/reservations/lock
 * - POST /api/reservations
 * - POST /api/reservations/cancel
 * - POST /api/reservations/event
 */
@WebServlet("/api/reservations/*")
public class ReservationServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private final Gson gson = new Gson();

    /** R-01 (team SQL); AccountServlet reuses it. */
    static final String UPDATE_ELIGIBILITY_SQL = AccountSql.SAVE_ELIGIBILITY;

    // ----- booking rules shared with BookingServlet and AdminConsoleServlet -----

    /** A rule violation, carrying the HTTP status to answer with. */
    static final class Refusal extends Exception {
        private static final long serialVersionUID = 1L;
        final int status;
        Refusal(int status, String message) { super(message); this.status = status; }
    }

    /** READ COMMITTED so checks made after the row lock see other bookings that just committed. */
    static void beginBooking(Connection conn) throws SQLException {
        PENDING_FILES.get().clear();
        conn.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
        conn.setAutoCommit(false);
    }

    /**
     * Refuses unless the account, as stored now, may reserve. R-02 rev 2 locks the USER row, so this is
     * the first lock of every booking transaction (lock order USER, RESERVATION, TIME_SLOT). A role change
     * (A-06) writes the same row, so a confirm and a demotion serialize (D-17 rev): whichever commits
     * first wins, and a confirm that waited behind a demotion reads the new role and is refused.
     */
    static boolean requireEligible(Connection conn, int userId) throws SQLException, Refusal {
        try (PreparedStatement ps = conn.prepareStatement(ReservationSql.READ_LOCK_ELIGIBILITY)) {   // ACC-05
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new Refusal(404, "User not found.");
                if (!rs.getBoolean("is_active")) throw new Refusal(403, "This account is deactivated.");
                List<String> missing = new ArrayList<>();
                String role = rs.getString("role_name");
                if (!"RESERVATION_USER".equals(role) && !"ADMIN".equals(role)) missing.add("a reservation account");
                if (!rs.getBoolean("email_verified")) missing.add("a verified email");
                if (!rs.getBoolean("twofa_enabled")) missing.add("two-factor sign-in");
                if (!missing.isEmpty()) {
                    throw new Refusal(403, "You are not eligible to reserve. Missing: " + String.join(", ", missing) + ".");
                }
                return !isBlank(rs.getString("billing_address")) && !isBlank(rs.getString("payment_method_stub"));
            }
        }
    }

    /** D-18: only a reservation with a fee needs the simulated billing details. Nothing is charged. */
    static void requirePayment(boolean paidReservation, boolean paymentOnFile) throws Refusal {
        if (paidReservation && !paymentOnFile) {
            throw new Refusal(403, "You are not eligible to reserve. This reservation has a fee. Missing: a billing address and a payment method.");
        }
    }

    /** Locks the slot row, then refuses unless this user may take the slot right now. */
    static boolean requireBookableSlot(Connection conn, int slotId, int userId) throws SQLException, Refusal {
        boolean paidReservation;
        try (PreparedStatement ps = conn.prepareStatement(ReservationSql.READ_LOCK_SLOT)) {          // R-03
            ps.setInt(1, slotId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new Refusal(404, "Time slot not found.");
                if (!rs.getBoolean("is_future")) throw new Refusal(409, "That time slot has already started.");
                if (!"AVAILABLE".equals(rs.getString("status")) || !rs.getBoolean("space_active")
                        || !rs.getBoolean("facility_active") || !rs.getBoolean("city_active")
                        || !rs.getBoolean("is_reservable")) {
                    throw new Refusal(409, "That time slot is not open for booking.");
                }
                paidReservation = SpaceAccess.paid(rs.getBigDecimal("reservation_fee"));
            }
        }
        if (exists(conn, ReservationSql.SLOT_IS_RESERVED, slotId)                                       // R-04
                || exists(conn, ReservationSql.OTHER_LIVE_HOLD, slotId, userId)) {                        // R-05
            throw new Refusal(409, "The slot is no longer available.");
        }
        return paidReservation;
    }

    /** Replaces any expired or own lock with a fresh one and returns its id. */
    /** One hold length for both booking routes (was 10 on /api/reservations/lock and 5 on /api/booking). */
    static final int HOLD_MINUTES = 5;

    static int holdSlot(Connection conn, int slotId, int userId, int minutes) throws SQLException {
        update(conn, ReservationSql.CLEAR_OWN_OR_EXPIRED_HOLD, slotId, userId);                          // R-06
        try (PreparedStatement ps = conn.prepareStatement(ReservationSql.CREATE_HOLD,                     // R-07
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, slotId); ps.setInt(2, userId); ps.setInt(3, minutes);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) { keys.next(); return keys.getInt(1); }
        }
    }

    /**
     * Turns the user's live hold into a confirmed reservation. Returns the reservation id.
     * With a lock id (the /api/booking route) R-08a checks that this very hold is still live after the
     * locks were taken, so a hold that expired while waiting, or was replaced by a newer hold of the same
     * user, is refused (M-HOLD-1/2). Without one (/api/reservations) R-08 checks any live own hold.
     */
    static int confirmHeldSlot(Connection conn, int slotId, int userId, Integer lockId) throws SQLException, Refusal {
        boolean paymentOnFile = requireEligible(conn, userId);
        requirePayment(requireBookableSlot(conn, slotId, userId), paymentOnFile);
        boolean live = lockId == null
                ? exists(conn, ReservationSql.OWN_LIVE_HOLD, slotId, userId)                              // R-08
                : exists(conn, ReservationSql.THIS_HOLD_IS_LIVE, lockId, userId, slotId);                 // R-08a
        if (!live) {
            throw new Refusal(409, "Your hold on this slot has expired or was never placed.");
        }
        int reservationId;
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO RESERVATION (user_id, slot_id, status) VALUES (?, ?, 'CONFIRMED')",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, userId); ps.setInt(2, slotId); ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) { keys.next(); reservationId = keys.getInt(1); }
        }
        update(conn, ReservationSql.REMOVE_OWN_HOLD, slotId, userId);                                      // R-09
        AdminServlet.logAction(conn, userId, "BOOKING_CONFIRM", "reservation_id=" + reservationId + ", slot_id=" + slotId);
        return reservationId;
    }

    /** Makes a slot bookable again once nobody holds it. Older seed data stored RESERVED on the slot. */
    static void freeSlot(Connection conn, int slotId, int userId) throws SQLException {
        update(conn, ReservationSql.SLOT_BACK_TO_AVAILABLE, slotId);                                       // R-10
        update(conn, ReservationSql.REMOVE_OWN_HOLD, slotId, userId);                                      // R-09
    }

    /**
     * Cancels a confirmed reservation and frees its slot. A null ownerId means any owner (admin).
     * Returns {slotId, ownerId}, or null when there was nothing to cancel.
     */
    static int[] cancelAndFree(Connection conn, int reservationId, Integer ownerId) throws SQLException, Refusal {
        int slotId;
        int owner;
        try (PreparedStatement ps = conn.prepareStatement(ReservationSql.READ_LOCK_RESERVATION_FOR_CANCEL)) { // R-11
            ps.setInt(1, reservationId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                slotId = rs.getInt("slot_id");
                owner = rs.getInt("user_id");
            }
        }
        if (ownerId != null && ownerId != owner) return null;
        int removedEventId = deleteEventOf(conn, reservationId, owner);
        update(conn, "UPDATE RESERVATION SET status = 'CANCELLED' WHERE reservation_id = ?", reservationId);
        freeSlot(conn, slotId, owner);
        return new int[] {slotId, owner, removedEventId};
    }

    /**
     * Removes the event hosted on a reservation together with its comments (and their images)
     * and participants, on the caller's transaction. Returns the event id, or 0 when there was none.
     *
     * Uses only existing statements: the owner's events come from MyEventsServlet.queryReservations,
     * comments and participants from JdbcGeneralUserService, and the deletes are the existing
     * comment, comment-image, participant and own-event deletes, plus the team-supplied N-04a/N-04b
     * (collect image file names) and N-01 (delete the event's own images; human SQL handoff H-1).
     */
    static int deleteEventOf(Connection conn, int reservationId, int owner) throws SQLException, Refusal {
        int eventId = 0;
        for (Map<String, String> r : MyEventsServlet.queryReservations(owner)) {
            if (String.valueOf(reservationId).equals(r.get("reservation_id")) && !r.get("event_id").isEmpty()) {
                eventId = Integer.parseInt(r.get("event_id"));
            }
        }
        if (eventId == 0) return 0;
        // Comments (E-06) and participants (E-05) are read on this transaction's connection, so the deletes
        // below see the same rows (earlier: a separate connection through JdbcGeneralUserService).
        for (int commentId : ints(conn, EventSql.LIST_COMMENTS, eventId, "comment_id")) {              // E-06
            imageFiles(conn, ImageSql.COMMENT_IMAGES, commentId);                  // N-04b
            update(conn, AdminConsoleServlet.DELETE_COMMENT_IMAGES_SQL, commentId);
            update(conn, AdminConsoleServlet.DELETE_COMMENT_SQL, commentId);
        }
        for (int userId : ints(conn, EventSql.LIST_PARTICIPANTS, eventId, "user_id")) {                // E-05
            update(conn, EventServlet.DELETE_RSVP_SQL, userId, eventId);
        }
        imageFiles(conn, ImageSql.EVENT_IMAGES, eventId);                           // N-04a
        update(conn, ImageSql.DELETE_EVENT_IMAGES, eventId);                         // N-01
        try {
            if (update(conn, MyEventsServlet.DELETE_OWN_EVENT_SQL, eventId, owner) != 1) {
                throw new Refusal(409, "The event on this reservation could not be removed.");
            }
        } catch (java.sql.SQLIntegrityConstraintViolationException e) {
            throw new Refusal(409, "This reservation's event has images attached, and removing event images "
                    + "is not available yet. The reservation was not cancelled.");
        }
        return eventId;
    }

    /** One integer column of a read that takes the event id as its only parameter. */
    private static List<Integer> ints(Connection conn, String sql, int eventId, String column) throws SQLException {
        List<Integer> out = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, eventId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(rs.getInt(column));
            }
        }
        return out;
    }

    /**
     * FR-32 (H-18): an administrator deletes an event, whoever hosts it, on the caller's transaction.
     * Same order as deleteEventOf (comment images, comments, RSVPs, event images) and then the
     * team-supplied N-10. The reservation is not touched and stays CONFIRMED. False if no such event.
     */
    static boolean adminDeleteEvent(Connection conn, int eventId) throws SQLException {
        // Comments (E-06) and participants (E-05) are read on this transaction's connection, so the deletes
        // below see the same rows (earlier: a separate connection through JdbcGeneralUserService).
        for (int commentId : ints(conn, EventSql.LIST_COMMENTS, eventId, "comment_id")) {              // E-06
            imageFiles(conn, ImageSql.COMMENT_IMAGES, commentId);                  // N-04b
            update(conn, AdminConsoleServlet.DELETE_COMMENT_IMAGES_SQL, commentId);
            update(conn, AdminConsoleServlet.DELETE_COMMENT_SQL, commentId);
        }
        for (int userId : ints(conn, EventSql.LIST_PARTICIPANTS, eventId, "user_id")) {                // E-05
            update(conn, EventServlet.DELETE_RSVP_SQL, userId, eventId);
        }
        imageFiles(conn, ImageSql.EVENT_IMAGES, eventId);                           // N-04a
        update(conn, ImageSql.DELETE_EVENT_IMAGES, eventId);                         // N-01
        return update(conn, AdminSql.DELETE_EVENT, eventId) == 1;              // N-10
    }

    /**
     * Image files whose IMAGE rows were deleted in the current transaction. They are removed from disk
     * only after commit (filesAfterCommit); beginBooking discards any left over from a rolled-back
     * transaction on this thread, so a rollback never deletes a file that is still referenced.
     */
    private static final ThreadLocal<List<String>> PENDING_FILES = ThreadLocal.withInitial(ArrayList::new);

    private static void imageFiles(Connection conn, String sql, int id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) PENDING_FILES.get().add(rs.getString("file_path"));
            }
        }
    }

    static void filesAfterCommit() {
        for (String name : PENDING_FILES.get()) ImageStore.delete(name);
        PENDING_FILES.get().clear();
    }

    /** Reads a flat JSON object as strings, keeping numbers as written (a Map parse turns 5 into "5.0"). */
    static Map<String, String> readFields(HttpServletRequest req) throws IOException {
        Map<String, String> out = new LinkedHashMap<>();
        JsonElement json = JsonParser.parseReader(req.getReader());
        if (json.isJsonObject()) {
            for (Map.Entry<String, JsonElement> e : json.getAsJsonObject().entrySet()) {
                out.put(e.getKey(), e.getValue().isJsonPrimitive() ? e.getValue().getAsString() : "");
            }
        }
        return out;
    }

    static int update(Connection conn, String sql, Object... values) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) ps.setObject(i + 1, values[i]);
            return ps.executeUpdate();
        }
    }

    private static boolean exists(Connection conn, String sql, Object... values) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) ps.setObject(i + 1, values[i]);
            try (ResultSet rs = ps.executeQuery()) { return rs.next(); }
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json; charset=UTF-8");
        Integer userId = UserServlet.getSessionUserId(req);
        if (userId == null) {
            sendError(resp, 401, "Not logged in.");
            return;
        }

        String path = req.getPathInfo() == null ? "" : req.getPathInfo();
        JsonObject body = UserServlet.readJsonBody(req);

        // FR-17: the role check comes before any slot/space validation, so a general user is
        // always told 403 rather than learning whether a slot id exists (BUG: was 409).
        if (!"/eligibility".equals(path) && !Authz.hasReservationRole(Authz.currentUser(req))) {
            sendError(resp, 403, "A reservation-user account is required.");
            return;
        }

        try (Connection conn = DatabaseUtil.getConnection()) {
            if ("/eligibility".equals(path)) {
                handleEligibility(conn, userId, body, resp);
            } else if ("/lock".equals(path)) {
                handleAcquireLock(conn, userId, body, resp);
            } else if ("".equals(path) || "/".equals(path)) {
                handleCreateReservation(conn, userId, body, resp);
            } else if ("/cancel".equals(path)) {
                handleCancel(conn, userId, body, resp);
            } else {
                sendError(resp, 404, "Unknown endpoint: " + path);
            }
        } catch (SQLException e) {
            sendError(resp, 500, "Database error: " + e.getMessage());
        }
    }

    private void handleEligibility(Connection conn, int userId, JsonObject body, HttpServletResponse resp)
            throws SQLException, IOException {
        // 2FA is granted only by the simulated challenge in AccountServlet; keep the stored value.
        com.cityrecreation.model.User current =
                com.cityrecreation.service.ServiceRegistry.getGeneralUserService().findById(userId);
        boolean twofa = current != null && current.isTwofaEnabled();
        String billing = UserServlet.getStr(body, "billing_address");
        String payment = UserServlet.getStr(body, "payment_method_stub");
        String problem = AccountServlet.billingProblem(billing, payment);
        if (problem != null) {
            sendError(resp, 400, problem);
            return;
        }
        billing = billing.trim();
        payment = payment.trim().toUpperCase();
        try (PreparedStatement ps = conn.prepareStatement(UPDATE_ELIGIBILITY_SQL)) {
            ps.setBoolean(1, twofa);
            ps.setString(2, billing);
            ps.setString(3, payment);
            ps.setInt(4, userId);
            ps.executeUpdate();
            writeJson(resp, 200, Map.of("ok", true));
        }
    }

    private void handleAcquireLock(Connection conn, int userId, JsonObject body, HttpServletResponse resp)
            throws SQLException, IOException {
        if (!body.has("slot_id")) {
            sendError(resp, 400, "slot_id is required.");
            return;
        }
        int slotId = body.get("slot_id").getAsInt();
        try {
            if (!body.has("space_id")) throw new Refusal(400, "space_id is required.");
            BookingServlet.requireReservableSpace(body.get("space_id").getAsInt(), slotId);
        } catch (Refusal e) {
            sendError(resp, e.status, e.getMessage());
            return;
        }
        beginBooking(conn);
        try {
            requireEligible(conn, userId);
            requireBookableSlot(conn, slotId, userId);
            holdSlot(conn, slotId, userId, HOLD_MINUTES);
            conn.commit();
            writeJson(resp, 201, Map.of("ok", true, "slot_id", slotId));
        } catch (Refusal e) {
            conn.rollback();
            sendError(resp, e.status, e.getMessage());
        } catch (SQLException e) {
            conn.rollback();
            sendError(resp, 409, "The slot is no longer available.");
        }
    }

    private void handleCreateReservation(Connection conn, int userId, JsonObject body, HttpServletResponse resp)
            throws SQLException, IOException {
        if (!body.has("slot_id")) {
            sendError(resp, 400, "slot_id is required.");
            return;
        }
        int slotId = body.get("slot_id").getAsInt();
        beginBooking(conn);
        try {
            int reservationId = confirmHeldSlot(conn, slotId, userId, null);
            conn.commit();
            writeJson(resp, 201, Map.of("ok", true, "reservation_id", reservationId));
        } catch (Refusal e) {
            conn.rollback();
            sendError(resp, e.status, e.getMessage());
        } catch (SQLException e) {
            conn.rollback();
            sendError(resp, 409, "The slot is no longer available.");
        }
    }

    private void handleCancel(Connection conn, int userId, JsonObject body, HttpServletResponse resp)
            throws SQLException, IOException {
        if (!body.has("reservation_id")) {
            sendError(resp, 400, "reservation_id is required.");
            return;
        }
        int resId = body.get("reservation_id").getAsInt();
        beginBooking(conn);
        try {
            int[] cancelled = cancelAndFree(conn, resId, userId);
            // Same answer as /api/booking cancel: someone else's (or an unknown) reservation is 404,
            // not 200 {"updated":0}. BUG found 2026-12-02 by test_intruder_cannot_cancel.
            if (cancelled == null) throw new Refusal(404, "Reservation not found.");
            AdminServlet.logAction(conn, userId, "BOOKING_CANCEL", "reservation_id=" + resId + ", slot_id=" + cancelled[0]
                    + (cancelled[2] > 0 ? ", removed_event_id=" + cancelled[2] : ""));
            conn.commit();
            filesAfterCommit();
            writeJson(resp, 200, Map.of("ok", true, "updated", 1));
        } catch (Refusal e) {
            conn.rollback();
            sendError(resp, e.status, e.getMessage());
        } catch (SQLException e) {
            conn.rollback();
            throw e;
        }
    }

    private void writeJson(HttpServletResponse resp, int status, Object payload) throws IOException {
        resp.setStatus(status);
        resp.getWriter().write(gson.toJson(payload));
    }

    private void sendError(HttpServletResponse resp, int status, String msg) throws IOException {
        writeJson(resp, status, Map.of("error", msg));
    }
}
