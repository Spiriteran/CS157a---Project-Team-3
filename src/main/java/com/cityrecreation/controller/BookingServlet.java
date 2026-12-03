package com.cityrecreation.controller;

import com.cityrecreation.util.DatabaseUtil;
import com.google.gson.Gson;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Reservation slots, temporary locks, confirmation, editing, and cancellation. */
@WebServlet("/api/booking")
public class BookingServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private final Gson gson = new Gson();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json"); resp.setCharacterEncoding("UTF-8");
        Integer userId = userId(req);
        if (userId == null) { send(resp, 401, error("Sign in to manage reservations.")); return; }
        try {
            Map<String, Object> result = new LinkedHashMap<>();
            com.cityrecreation.model.User me = Authz.currentUser(req);
            result.put("role", me == null ? "" : me.getRoleName());
            result.put("reservations", queryReservations(userId));
            String spaceId = req.getParameter("space_id");
            if (spaceId != null && !spaceId.trim().isEmpty()) result.put("slots", querySlots(Integer.parseInt(spaceId)));
            send(resp, 200, result);
        } catch (Exception e) { e.printStackTrace(); send(resp, 500, error("Reservations could not be loaded.")); }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json"); resp.setCharacterEncoding("UTF-8");
        Integer userId = userId(req);
        if (userId == null) { send(resp, 401, error("Sign in to manage reservations.")); return; }
        Map<String, String> input = body(req);
        try {
            String action = input.get("action");
            if (!canReserve(req)) { send(resp, 403, error("A reservation-user account is required.")); return; }
            if ("lock".equals(action)) {
                int slotId = Integer.parseInt(input.get("slotId"));
                requireReservableSpace(parseSpace(input.get("spaceId")), slotId);
                lock(resp, userId, slotId);
            }
            else if ("confirm".equals(action)) confirm(resp, userId, Integer.parseInt(input.get("lockId")));
            else if ("update".equals(action)) {
                int slotId = Integer.parseInt(input.get("slotId"));
                requireReservableSpace(parseSpace(input.get("spaceId")), slotId);
                update(resp, userId, Integer.parseInt(input.get("reservationId")), slotId);
            }
            else if ("cancel".equals(action)) cancel(resp, userId, Integer.parseInt(input.get("reservationId")));
            else send(resp, 400, error("Unknown reservation action."));
        } catch (NumberFormatException e) { send(resp, 400, error("Reservation ids must be numbers.")); }
        catch (ReservationServlet.Refusal e) { send(resp, e.status, error(e.getMessage())); }
        catch (SQLException e) { e.printStackTrace(); send(resp, 409, error("The slot is no longer available.")); }
    }

    private void lock(HttpServletResponse resp, int userId, int slotId) throws SQLException, IOException {
        inTransaction(resp, conn -> {
            ReservationServlet.requireEligible(conn, userId);
            ReservationServlet.requireBookableSlot(conn, slotId, userId);
            Map<String, Object> result = ok("Slot held for five minutes.");
            result.put("lockId", ReservationServlet.holdSlot(conn, slotId, userId, ReservationServlet.HOLD_MINUTES));
            return new Reply(200, result);
        });
    }

    private void confirm(HttpServletResponse resp, int userId, int lockId) throws SQLException, IOException {
        inTransaction(resp, conn -> {
            int slotId;
            try (PreparedStatement ps = conn.prepareStatement("SELECT slot_id FROM SLOT_LOCK WHERE lock_id = ? AND user_id = ? AND expires_at > NOW()")) {
                ps.setInt(1, lockId); ps.setInt(2, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) throw new ReservationServlet.Refusal(409, "Your hold on this slot has expired or was never placed.");
                    slotId = rs.getInt("slot_id");
                }
            }
            Map<String, Object> result = ok("Reservation confirmed.");
            result.put("reservationId", ReservationServlet.confirmHeldSlot(conn, slotId, userId));
            return new Reply(201, result);
        });
    }

    private void update(HttpServletResponse resp, int userId, int reservationId, int slotId) throws SQLException, IOException {
        inTransaction(resp, conn -> {
            ReservationServlet.requireEligible(conn, userId);
            int oldSlotId;
            try (PreparedStatement ps = conn.prepareStatement("SELECT r.slot_id, ts.start_time > NOW() AS is_future FROM RESERVATION r JOIN TIME_SLOT ts ON ts.slot_id = r.slot_id WHERE r.reservation_id = ? AND r.user_id = ? AND r.status = 'CONFIRMED' FOR UPDATE")) {
                ps.setInt(1, reservationId); ps.setInt(2, userId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) throw new ReservationServlet.Refusal(404, "Reservation not found.");
                    if (!rs.getBoolean("is_future")) throw new ReservationServlet.Refusal(409, "A reservation that has already started cannot be moved.");
                    oldSlotId = rs.getInt("slot_id");
                }
            }
            ReservationServlet.requireBookableSlot(conn, slotId, userId);
            ReservationServlet.update(conn, "UPDATE RESERVATION SET slot_id = ? WHERE reservation_id = ?", slotId, reservationId);
            ReservationServlet.freeSlot(conn, oldSlotId, userId);
            ReservationServlet.update(conn, "DELETE FROM SLOT_LOCK WHERE slot_id = ? AND user_id = ?", slotId, userId);
            AdminServlet.logAction(conn, userId, "BOOKING_MOVE", "reservation_id=" + reservationId + ", from_slot=" + oldSlotId + ", to_slot=" + slotId);
            return new Reply(200, ok("Reservation updated."));
        });
    }

    private void cancel(HttpServletResponse resp, int userId, int reservationId) throws SQLException, IOException {
        inTransaction(resp, conn -> {
            int[] cancelled = ReservationServlet.cancelAndFree(conn, reservationId, userId);
            if (cancelled == null) throw new ReservationServlet.Refusal(404, "Reservation not found.");
            AdminServlet.logAction(conn, userId, "BOOKING_CANCEL", "reservation_id=" + reservationId + ", slot_id=" + cancelled[0]
                    + (cancelled[2] > 0 ? ", removed_event_id=" + cancelled[2] : ""));
            return new Reply(200, ok("Reservation cancelled."));
        });
    }

    private static final class Reply {
        final int status;
        final Map<String, Object> payload;
        Reply(int status, Map<String, Object> payload) { this.status = status; this.payload = payload; }
    }

    private interface Work {
        Reply run(Connection conn) throws SQLException, ReservationServlet.Refusal;
    }

    private void inTransaction(HttpServletResponse resp, Work work) throws SQLException, IOException {
        try (Connection conn = DatabaseUtil.getConnection()) {
            ReservationServlet.beginBooking(conn);
            try {
                Reply reply = work.run(conn);
                conn.commit();
                ReservationServlet.filesAfterCommit();
                send(resp, reply.status, reply.payload);
            } catch (ReservationServlet.Refusal e) {
                conn.rollback();
                send(resp, e.status, error(e.getMessage()));
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        }
    }

    private static int parseSpace(String v) throws ReservationServlet.Refusal {
        try {
            return Integer.parseInt(v);
        } catch (RuntimeException e) {
            throw new ReservationServlet.Refusal(400, "Choose a space first.");
        }
    }

    /**
     * Refuses booking on spaces whose access mode does not allow reservations, and on slots that are
     * not currently open in the chosen space. Uses the existing FR-2 query and the open-slot query below.
     * OPEN_PLAY is walk-in only (decision D9). PAY_TO_PLAY keeps its current behavior until the team
     * decides its policy (open question Q-2).
     */
    static void requireReservableSpace(int spaceId, int slotId) throws SQLException, ReservationServlet.Refusal {
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> space = (List<Map<String, Object>>) FunctionalRequirementServlet
                .runQuery(FunctionalRequirementServlet.SQL_FR2, new Object[]{spaceId}).get("rows");
        if (space.isEmpty()) throw new ReservationServlet.Refusal(404, "Space not found.");
        if ("OPEN_PLAY".equals(space.get(0).get("access_mode"))) {
            throw new ReservationServlet.Refusal(409, "Open-play spaces are first come, first served on site and cannot be reserved.");
        }
        for (Map<String, String> slot : querySlots(spaceId)) {
            if (String.valueOf(slotId).equals(slot.get("slot_id"))) return;
        }
        throw new ReservationServlet.Refusal(409, "That time slot is not open for booking in this space.");
    }

    static List<Map<String, String>> querySlots(int spaceId) throws SQLException {
        String sql = "SELECT ts.slot_id, ts.start_time, ts.end_time, ts.status FROM TIME_SLOT ts LEFT JOIN RESERVATION r ON r.slot_id = ts.slot_id AND r.status = 'CONFIRMED' JOIN SPACE sp ON sp.space_id = ts.space_id JOIN FACILITY f ON f.facility_id = sp.facility_id LEFT JOIN SLOT_LOCK l ON l.slot_id = ts.slot_id AND l.expires_at > NOW() WHERE ts.space_id = ? AND ts.status = 'AVAILABLE' AND ts.start_time > NOW() AND sp.is_active = TRUE AND f.is_active = TRUE AND r.reservation_id IS NULL AND l.lock_id IS NULL ORDER BY ts.start_time";
        return query(sql, new String[]{String.valueOf(spaceId)});
    }

    private List<Map<String, String>> queryReservations(int userId) throws SQLException {
        String sql = "SELECT r.reservation_id, r.slot_id, r.status, ts.start_time, ts.end_time, sp.name AS space_name, f.name AS facility_name FROM RESERVATION r JOIN TIME_SLOT ts ON ts.slot_id = r.slot_id JOIN SPACE sp ON sp.space_id = ts.space_id JOIN FACILITY f ON f.facility_id = sp.facility_id WHERE r.user_id = ? ORDER BY ts.start_time DESC";
        return query(sql, new String[]{String.valueOf(userId)});
    }

    private static List<Map<String, String>> query(String sql, String[] params) throws SQLException {
        List<Map<String, String>> rows = new ArrayList<>();
        try (Connection conn = DatabaseUtil.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) ps.setString(i + 1, params[i]);
            try (ResultSet rs = ps.executeQuery()) { int n = rs.getMetaData().getColumnCount(); while (rs.next()) { Map<String, String> row = new LinkedHashMap<>(); for (int i = 1; i <= n; i++) row.put(rs.getMetaData().getColumnLabel(i), rs.getObject(i) == null ? "" : String.valueOf(rs.getObject(i))); rows.add(row); } }
        }
        return rows;
    }

    private Map<String, String> body(HttpServletRequest req) throws IOException { return ReservationServlet.readFields(req); }
    private Integer userId(HttpServletRequest req) { HttpSession s = req.getSession(false); return s == null ? null : (Integer) s.getAttribute("userId"); }
    private String role(HttpServletRequest req) { HttpSession s = req.getSession(false); return s == null ? "" : String.valueOf(s.getAttribute("role")); }
    /** Role read from the database, not the session, so a revoked role stops working at once. */
    private boolean canReserve(HttpServletRequest req) { return Authz.hasReservationRole(Authz.currentUser(req)); }
    private Map<String, Object> ok(String message) { Map<String, Object> out = new LinkedHashMap<>(); out.put("ok", true); out.put("message", message); return out; }
    private Map<String, Object> error(String message) { Map<String, Object> out = new LinkedHashMap<>(); out.put("ok", false); out.put("error", message); return out; }
    private void send(HttpServletResponse resp, int status, Map<String, ?> payload) throws IOException { resp.setStatus(status); resp.getWriter().write(gson.toJson(payload)); }
}
