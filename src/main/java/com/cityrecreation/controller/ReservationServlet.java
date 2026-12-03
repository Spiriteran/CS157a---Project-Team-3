package com.cityrecreation.controller;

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

    /** Existing statement, moved verbatim into a constant so AccountServlet can reuse it. */
    static final String UPDATE_ELIGIBILITY_SQL =
            "UPDATE USER SET twofa_enabled = ?, billing_address = ?, payment_method_stub = ? "
          + "WHERE user_id = ?";

    // ----- booking rules shared with BookingServlet and AdminConsoleServlet -----

    /** A rule violation, carrying the HTTP status to answer with. */
    static final class Refusal extends Exception {
        private static final long serialVersionUID = 1L;
        final int status;
        Refusal(int status, String message) { super(message); this.status = status; }
    }

    /** READ COMMITTED so checks made after the row lock see other bookings that just committed. */
    static void beginBooking(Connection conn) throws SQLException {
        conn.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
        conn.setAutoCommit(false);
    }

    /** Refuses unless the account, as stored now, may reserve. */
    static void requireEligible(Connection conn, int userId) throws SQLException, Refusal {
        String sql = "SELECT r.role_name, u.email_verified, u.twofa_enabled, u.billing_address, u.payment_method_stub "
                   + "FROM `USER` u JOIN ROLE r ON r.role_id = u.role_id WHERE u.user_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new Refusal(404, "User not found.");
                List<String> missing = new ArrayList<>();
                String role = rs.getString("role_name");
                if (!"RESERVATION_USER".equals(role) && !"ADMIN".equals(role)) missing.add("a reservation account");
                if (!rs.getBoolean("email_verified")) missing.add("a verified email");
                if (!rs.getBoolean("twofa_enabled")) missing.add("two-factor sign-in");
                if (isBlank(rs.getString("billing_address"))) missing.add("a billing address");
                if (isBlank(rs.getString("payment_method_stub"))) missing.add("a payment method");
                if (!missing.isEmpty()) {
                    throw new Refusal(403, "You are not eligible to reserve. Missing: " + String.join(", ", missing) + ".");
                }
            }
        }
    }

    /** Locks the slot row, then refuses unless this user may take the slot right now. */
    static void requireBookableSlot(Connection conn, int slotId, int userId) throws SQLException, Refusal {
        String sql = "SELECT ts.status, ts.start_time > NOW() AS is_future, s.is_active AS space_active, "
                   + "f.is_active AS facility_active FROM TIME_SLOT ts JOIN SPACE s ON s.space_id = ts.space_id "
                   + "JOIN FACILITY f ON f.facility_id = s.facility_id WHERE ts.slot_id = ? FOR UPDATE";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, slotId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new Refusal(404, "Time slot not found.");
                if (!rs.getBoolean("is_future")) throw new Refusal(409, "That time slot has already started.");
                if (!"AVAILABLE".equals(rs.getString("status")) || !rs.getBoolean("space_active")
                        || !rs.getBoolean("facility_active")) {
                    throw new Refusal(409, "That time slot is not open for booking.");
                }
            }
        }
        if (exists(conn, "SELECT 1 FROM RESERVATION WHERE slot_id = ? AND status = 'CONFIRMED'", slotId)
                || exists(conn, "SELECT 1 FROM SLOT_LOCK WHERE slot_id = ? AND user_id <> ? AND expires_at > NOW()", slotId, userId)) {
            throw new Refusal(409, "The slot is no longer available.");
        }
    }

    /** Replaces any expired or own lock with a fresh one and returns its id. */
    static int holdSlot(Connection conn, int slotId, int userId, int minutes) throws SQLException {
        update(conn, "DELETE FROM SLOT_LOCK WHERE slot_id = ? AND (user_id = ? OR expires_at <= NOW())", slotId, userId);
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO SLOT_LOCK (slot_id, user_id, expires_at) VALUES (?, ?, DATE_ADD(NOW(), INTERVAL ? MINUTE))",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, slotId); ps.setInt(2, userId); ps.setInt(3, minutes);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) { keys.next(); return keys.getInt(1); }
        }
    }

    /** Turns the user's live hold into a confirmed reservation. Returns the reservation id. */
    static int confirmHeldSlot(Connection conn, int slotId, int userId) throws SQLException, Refusal {
        requireEligible(conn, userId);
        requireBookableSlot(conn, slotId, userId);
        if (!exists(conn, "SELECT 1 FROM SLOT_LOCK WHERE slot_id = ? AND user_id = ? AND expires_at > NOW()", slotId, userId)) {
            throw new Refusal(409, "Your hold on this slot has expired or was never placed.");
        }
        int reservationId;
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO RESERVATION (user_id, slot_id, status) VALUES (?, ?, 'CONFIRMED')",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, userId); ps.setInt(2, slotId); ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) { keys.next(); reservationId = keys.getInt(1); }
        }
        update(conn, "DELETE FROM SLOT_LOCK WHERE slot_id = ? AND user_id = ?", slotId, userId);
        AdminServlet.logAction(conn, userId, "BOOKING_CONFIRM", "reservation_id=" + reservationId + ", slot_id=" + slotId);
        return reservationId;
    }

    /** Makes a slot bookable again once nobody holds it. Older seed data stored RESERVED on the slot. */
    static void freeSlot(Connection conn, int slotId, int userId) throws SQLException {
        update(conn, "UPDATE TIME_SLOT SET status = 'AVAILABLE' WHERE slot_id = ? AND status = 'RESERVED'", slotId);
        update(conn, "DELETE FROM SLOT_LOCK WHERE slot_id = ? AND user_id = ?", slotId, userId);
    }

    /**
     * Cancels a confirmed reservation and frees its slot. A null ownerId means any owner (admin).
     * Returns {slotId, ownerId}, or null when there was nothing to cancel.
     */
    static int[] cancelAndFree(Connection conn, int reservationId, Integer ownerId) throws SQLException, Refusal {
        int slotId;
        int owner;
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT slot_id, user_id FROM RESERVATION WHERE reservation_id = ? AND status = 'CONFIRMED' FOR UPDATE")) {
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
     * comment, comment-image, participant and own-event deletes. No existing statement deletes
     * images attached directly to an event (IMAGE.event_id); if the event has any, the event
     * delete hits the foreign key and the whole cancellation rolls back (human SQL handoff H-1).
     */
    static int deleteEventOf(Connection conn, int reservationId, int owner) throws SQLException, Refusal {
        int eventId = 0;
        for (Map<String, String> r : MyEventsServlet.queryReservations(owner)) {
            if (String.valueOf(reservationId).equals(r.get("reservation_id")) && !r.get("event_id").isEmpty()) {
                eventId = Integer.parseInt(r.get("event_id"));
            }
        }
        if (eventId == 0) return 0;
        com.cityrecreation.service.GeneralUserService users =
                com.cityrecreation.service.ServiceRegistry.getGeneralUserService();
        for (com.cityrecreation.model.Comment c : users.getEventComments(eventId)) {
            update(conn, AdminConsoleServlet.DELETE_COMMENT_IMAGES_SQL, c.getCommentId());
            update(conn, AdminConsoleServlet.DELETE_COMMENT_SQL, c.getCommentId());
        }
        for (com.cityrecreation.model.EventParticipant p : users.getEventParticipants(eventId)) {
            update(conn, EventServlet.DELETE_RSVP_SQL, p.getUserId(), eventId);
        }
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
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json; charset=UTF-8");
        Integer userId = UserServlet.getSessionUserId(req);
        if (userId == null) {
            sendError(resp, 401, "Not logged in.");
            return;
        }

        String sql = "SELECT r.reservation_id, r.status AS reservation_status, r.created_at, "
                   + "       ts.slot_id, ts.start_time, ts.end_time, "
                   + "       s.space_id, s.name AS space_name, s.access_mode, s.price, "
                   + "       f.name AS facility_name, c.name AS city_name "
                   + "FROM RESERVATION r "
                   + "JOIN TIME_SLOT ts ON ts.slot_id = r.slot_id "
                   + "JOIN SPACE s ON s.space_id = ts.space_id "
                   + "JOIN FACILITY f ON f.facility_id = s.facility_id "
                   + "JOIN CITY c ON c.city_id = f.city_id "
                   + "WHERE r.user_id = ? ORDER BY ts.start_time DESC";
        List<Map<String, Object>> rows = new ArrayList<>();
        try (Connection conn = DatabaseUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("reservation_id", rs.getInt("reservation_id"));
                    row.put("reservation_status", rs.getString("reservation_status"));
                    row.put("created_at", rs.getString("created_at"));
                    row.put("slot_id", rs.getInt("slot_id"));
                    row.put("start_time", rs.getString("start_time"));
                    row.put("end_time", rs.getString("end_time"));
                    row.put("space_id", rs.getInt("space_id"));
                    row.put("space_name", rs.getString("space_name"));
                    row.put("access_mode", rs.getString("access_mode"));
                    row.put("price", rs.getBigDecimal("price"));
                    row.put("facility_name", rs.getString("facility_name"));
                    row.put("city_name", rs.getString("city_name"));
                    rows.add(row);
                }
            }
            writeJson(resp, 200, Map.of("rows", rows));
        } catch (SQLException e) {
            sendError(resp, 500, "Database error: " + e.getMessage());
        }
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
            } else if ("/event".equals(path)) {
                handleCreateEvent(conn, userId, body, resp);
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
            holdSlot(conn, slotId, userId, 10);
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
            int reservationId = confirmHeldSlot(conn, slotId, userId);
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
            writeJson(resp, 200, Map.of("ok", true, "updated", 1));
        } catch (Refusal e) {
            conn.rollback();
            sendError(resp, e.status, e.getMessage());
        } catch (SQLException e) {
            conn.rollback();
            throw e;
        }
    }

    private void handleCreateEvent(Connection conn, int userId, JsonObject body, HttpServletResponse resp)
            throws SQLException, IOException {
        if (!body.has("reservation_id")) {
            sendError(resp, 400, "reservation_id is required.");
            return;
        }
        int resId = body.get("reservation_id").getAsInt();
        String title = UserServlet.getStr(body, "title");
        String desc = UserServlet.getStr(body, "description");
        String visibility = UserServlet.getStr(body, "visibility");
        if (visibility == null || visibility.isEmpty()) visibility = "PUBLIC";
        if (title == null || title.isEmpty()) {
            sendError(resp, 400, "title is required.");
            return;
        }

        // Verify ownership of confirmed reservation
        try (PreparedStatement psChk = conn.prepareStatement(
                "SELECT reservation_id FROM RESERVATION WHERE reservation_id = ? AND user_id = ? AND status = 'CONFIRMED'")) {
            psChk.setInt(1, resId);
            psChk.setInt(2, userId);
            try (ResultSet rs = psChk.executeQuery()) {
                if (!rs.next()) {
                    sendError(resp, 403, "Confirmed reservation not found for user.");
                    return;
                }
            }
        }

        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO EVENT (reservation_id, title, description, visibility) VALUES (?, ?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, resId);
            ps.setString(2, title);
            ps.setString(3, desc != null ? desc : "");
            ps.setString(4, visibility);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                int eventId = keys.next() ? keys.getInt(1) : 0;
                writeJson(resp, 201, Map.of("ok", true, "event_id", eventId));
            }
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
