package com.cityrecreation.controller;

import com.cityrecreation.sql.AdminSql;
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
import java.util.Locale;
import java.sql.Statement;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Small administrator surface for the records already modeled by schema.sql. */
@WebServlet("/api/admin-console")
public class AdminConsoleServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private final Gson gson = new Gson();

    // Existing statements, moved verbatim into constants so other servlets can reuse them.
    static final String DELETE_COMMENT_IMAGES_SQL = "DELETE FROM IMAGE WHERE comment_id = ?";
    static final String DELETE_COMMENT_SQL = "DELETE FROM `COMMENT` WHERE comment_id = ?";
    static final String FACILITIES_SQL = "SELECT f.facility_id, f.name AS facility_name, c.name AS city_name, f.address, f.is_active FROM FACILITY f JOIN CITY c ON c.city_id = f.city_id ORDER BY f.name";
    static final String SPACES_SQL = com.cityrecreation.sql.SpaceSql.LIST_ALL_SPACES;   // PAY-02j
    static final String ALL_EVENTS_SQL = "SELECT e.event_id, e.title, e.description, e.visibility FROM EVENT e ORDER BY e.title";

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        setup(resp); if (!isAdmin(req)) { send(resp, 403, error("Administrator access is required.")); return; }
        try { Map<String, Object> result = new LinkedHashMap<>(); result.put("facilities", query(FACILITIES_SQL)); result.put("spaces", spaceRows()); result.put("reservations", query("SELECT r.reservation_id, r.status, u.email, sp.name AS space_name, ts.start_time, ts.end_time FROM RESERVATION r JOIN `USER` u ON u.user_id = r.user_id JOIN TIME_SLOT ts ON ts.slot_id = r.slot_id JOIN SPACE sp ON sp.space_id = ts.space_id ORDER BY ts.start_time DESC")); result.put("events", query(ALL_EVENTS_SQL)); result.put("slots", query("SELECT ts.slot_id, sp.name AS space_name, ts.start_time, ts.end_time, ts.status FROM TIME_SLOT ts JOIN SPACE sp ON sp.space_id = ts.space_id ORDER BY ts.start_time")); result.put("comments", query("SELECT c.comment_id, c.body, u.email, e.title FROM `COMMENT` c JOIN `USER` u ON u.user_id = c.user_id JOIN EVENT e ON e.event_id = c.event_id ORDER BY c.created_time DESC")); send(resp, 200, result); } catch (SQLException e) { e.printStackTrace(); send(resp, 500, error("Admin data could not be loaded.")); }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        setup(resp); if (!isAdmin(req)) { send(resp, 403, error("Administrator access is required.")); return; }
        int adminId = (Integer) req.getSession(false).getAttribute("userId");
        Map<String, String> in = body(req);
        if ("move_reservation".equals(in.get("action"))) {   // runs its own transactions in the booking lock order
            try {
                BookingServlet.Reply reply = BookingServlet.adminMove(adminId, Integer.parseInt(in.get("reservationId")),
                        Integer.parseInt(in.get("spaceId")), Integer.parseInt(in.get("slotId")));
                send(resp, reply.status, reply.payload);
            } catch (NumberFormatException e) {
                send(resp, 400, error("A required value is missing or not a number."));
            } catch (SQLException e) {
                e.printStackTrace();
                send(resp, 409, error("The slot is no longer available."));
            }
            return;
        }
        try (Connection c = DatabaseUtil.getConnection()) {
            ReservationServlet.beginBooking(c);
            try {
                apply(c, adminId, in);
                c.commit();
                ReservationServlet.filesAfterCommit();
                send(resp, 200, ok("Administrator change saved."));
            } catch (ReservationServlet.Refusal e) {
                c.rollback();
                send(resp, e.status, error(e.getMessage()));
            } catch (NumberFormatException | NullPointerException e) {
                c.rollback();
                send(resp, 400, error("A required value is missing or not a number."));
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) { e.printStackTrace(); send(resp, 409, error("Administrator change could not be saved.")); }
    }

    /** Performs one mutation and its audit entry on the caller's transaction. */
    private void apply(Connection c, int adminId, Map<String, String> in) throws SQLException, ReservationServlet.Refusal {
        String action = String.valueOf(in.get("action"));
        String details;
        switch (action) {
            // create_facility was retired in R6: no page or test used it, and it duplicated POST /api/admin/facilities
            // (team A-02, which admin.html uses). Answered 410, like U-05/U-06.
            case "create_facility":
                throw new ReservationServlet.Refusal(410, "This action was removed. Use POST /api/admin/facilities.");
            case "create_space": {   // kept: the admin page "Create space" form uses it
                Object[] v = spaceFields(in);
                Object[] all = new Object[v.length + 1];
                all[0] = Integer.parseInt(in.get("facilityId"));
                System.arraycopy(v, 0, all, 1, v.length);
                int id;
                try (PreparedStatement ps = c.prepareStatement(com.cityrecreation.sql.SpaceSql.ADD_SPACE, Statement.RETURN_GENERATED_KEYS)) {   // PAY-02h
                    for (int i = 0; i < all.length; i++) ps.setObject(i + 1, all[i]);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) { keys.next(); id = keys.getInt(1); }
                }
                details = "space_id=" + id + ", facility_id=" + in.get("facilityId") + ", name=" + v[0];
                break;
            }
            case "update_space": {
                Object[] v = spaceFields(in);
                Object[] all = java.util.Arrays.copyOf(v, v.length + 1);
                all[v.length] = Integer.parseInt(in.get("spaceId"));
                try (PreparedStatement ps = c.prepareStatement(com.cityrecreation.sql.SpaceSql.UPDATE_SPACE)) {   // PAY-02i
                    for (int i = 0; i < all.length; i++) ps.setObject(i + 1, all[i]);
                    changed(ps.executeUpdate());
                }
                details = "space_id=" + in.get("spaceId") + ", name=" + v[0] + ", access_fee=" + v[2] + ", reservable=" + v[3] + ", reservation_fee=" + v[4];
                break;
            }
            case "update_comment": {
                String text = in.get("body");
                if (text == null || text.isBlank() || text.length() > 2000) {
                    throw new ReservationServlet.Refusal(400, "Enter a comment of 1 to 2000 characters.");
                }
                changed(ReservationServlet.update(c, AdminSql.UPDATE_COMMENT_BODY, text.trim(), Integer.parseInt(in.get("commentId"))));   // ADM-01
                details = "comment_id=" + in.get("commentId");
                break;
            }
            case "deactivate_space":
                changed(ReservationServlet.update(c, AdminSql.SET_SPACE_ACTIVE, false, Integer.parseInt(in.get("spaceId"))));   // N-09
                details = "space_id=" + in.get("spaceId");
                break;
            case "cancel_reservation": {
                int reservationId = Integer.parseInt(in.get("reservationId"));
                int[] cancelled = ReservationServlet.cancelAndFree(c, reservationId, null);
                if (cancelled == null) throw new ReservationServlet.Refusal(404, "No confirmed reservation with that id.");
                details = "reservation_id=" + reservationId + ", slot_id=" + cancelled[0] + ", owner_id=" + cancelled[1]
                        + (cancelled[2] > 0 ? ", removed_event_id=" + cancelled[2] : "");
                break;
            }
            case "delete_event": {
                int eventId = Integer.parseInt(in.get("eventId"));
                if (!ReservationServlet.adminDeleteEvent(c, eventId))
                    throw new ReservationServlet.Refusal(404, "No event with that id.");
                details = "event_id=" + eventId;
                break;
            }
            case "delete_comment": {
                int commentId = Integer.parseInt(in.get("commentId"));
                // attached images reference the comment, so they go first
                ReservationServlet.update(c, DELETE_COMMENT_IMAGES_SQL, commentId);
                changed(ReservationServlet.update(c, DELETE_COMMENT_SQL, commentId));
                details = "comment_id=" + commentId;
                break;
            }
            case "update_event":
                changed(ReservationServlet.update(c, "UPDATE EVENT SET title = ?, description = ?, visibility = ? WHERE event_id = ?",
                        in.get("title"), in.get("description"), in.get("visibility"), Integer.parseInt(in.get("eventId"))));
                details = "event_id=" + in.get("eventId") + ", visibility=" + in.get("visibility") + ", title=" + in.get("title") + ", description=" + in.get("description");
                break;
            case "update_slot":
                if (!AdminServlet.isSettableSlotStatus(in.get("status"))) throw new ReservationServlet.Refusal(400, AdminServlet.SLOT_STATUS_MESSAGE);
                changed(ReservationServlet.update(c, "UPDATE TIME_SLOT SET status = ? WHERE slot_id = ?", in.get("status"), Integer.parseInt(in.get("slotId"))));
                details = "slot_id=" + in.get("slotId") + ", status=" + in.get("status");
                break;
            default:
                throw new ReservationServlet.Refusal(400, "Unknown admin action.");
        }
        AdminServlet.logAction(c, adminId, "ADMIN_" + action.toUpperCase(Locale.ROOT), details);
    }

    private Object[] spaceFields(Map<String, String> in) throws ReservationServlet.Refusal {
        try {
            return AdminServlet.spaceValues(in.get("name"), in.get("spaceType"), in.get("accessFee"), in.get("reservable"),
                    in.get("reservationFee"), in.get("description"));
        } catch (IllegalArgumentException e) {
            throw new ReservationServlet.Refusal(400, e.getMessage());
        }
    }

    private void changed(int rows) throws ReservationServlet.Refusal {
        if (rows == 0) throw new ReservationServlet.Refusal(404, "Nothing matched that id.");
    }

    private int insert(Connection c, String sql, String... values) throws SQLException {
        try (PreparedStatement p = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 0; i < values.length; i++) p.setString(i + 1, values[i]);
            p.executeUpdate();
            try (ResultSet keys = p.getGeneratedKeys()) { keys.next(); return keys.getInt(1); }
        }
    }

    /** Every space, active or not, with the derived access labels. */
    static List<Map<String, Object>> spaceRows() throws SQLException { List<Map<String, Object>> rows = new ArrayList<>(); for (Map<String, String> r : query(SPACES_SQL)) rows.add(SpaceAccess.describe(r)); return rows; }
    static List<Map<String, String>> query(String sql) throws SQLException { List<Map<String, String>> rows = new ArrayList<>(); try (Connection c = DatabaseUtil.getConnection(); PreparedStatement p = c.prepareStatement(sql); ResultSet r = p.executeQuery()) { int n = r.getMetaData().getColumnCount(); while (r.next()) { Map<String, String> row = new LinkedHashMap<>(); for (int i = 1; i <= n; i++) row.put(r.getMetaData().getColumnLabel(i), r.getObject(i) == null ? "" : String.valueOf(r.getObject(i))); rows.add(row); } } return rows; }
    private Map<String, String> body(HttpServletRequest req) throws IOException { return ReservationServlet.readFields(req); }
    /** Role read from the database, not the session. */
    private boolean isAdmin(HttpServletRequest req) { return Authz.isAdmin(Authz.currentUser(req)); }
    private void setup(HttpServletResponse r) { r.setContentType("application/json"); r.setCharacterEncoding("UTF-8"); }
    private Map<String, Object> ok(String m) { Map<String, Object> o = new LinkedHashMap<>(); o.put("ok", true); o.put("message", m); return o; }
    private Map<String, Object> error(String m) { Map<String, Object> o = new LinkedHashMap<>(); o.put("ok", false); o.put("error", m); return o; }
    private void send(HttpServletResponse r, int status, Map<String, ?> o) throws IOException { r.setStatus(status); r.getWriter().write(gson.toJson(o)); }
}
