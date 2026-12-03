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

/** Lets reservation users create one public/private event per reservation and edit it. */
@WebServlet("/api/my-events")
public class MyEventsServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private final Gson gson = new Gson();

    /** Existing statement, moved verbatim into a constant so cancellation can reuse it. */
    static final String DELETE_OWN_EVENT_SQL = "DELETE e FROM EVENT e JOIN RESERVATION r ON r.reservation_id = e.reservation_id WHERE e.event_id = ? AND r.user_id = ?";

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        setup(resp); Integer userId = userId(req);
        if (userId == null) { send(resp, 401, error("Sign in to manage your events.")); return; }
        try { Map<String, Object> result = new LinkedHashMap<>(); result.put("rows", queryReservations(userId)); send(resp, 200, result); }
        catch (SQLException e) { e.printStackTrace(); send(resp, 500, error("Your events could not be loaded.")); }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        setup(resp); Integer userId = userId(req);
        if (userId == null) { send(resp, 401, error("Sign in to manage your events.")); return; }
        Map<String, String> in = body(req);
        try {
            if ("create".equals(in.get("action"))) create(userId, in);
            else if ("update".equals(in.get("action"))) update(userId, in);
            else if ("delete".equals(in.get("action"))) delete(userId, in);
            else { send(resp, 400, error("Unknown event action.")); return; }
            send(resp, 200, ok("Event saved."));
        } catch (NumberFormatException e) { send(resp, 400, error("The selected reservation is invalid.")); }
        catch (SQLException e) { e.printStackTrace(); send(resp, 409, error("That reservation cannot be used for this event.")); }
    }

    private void create(int userId, Map<String, String> in) throws SQLException {
        String title = in.get("title"); if (title == null || title.trim().isEmpty()) throw new SQLException("title required");
        String sql = "INSERT INTO EVENT (reservation_id, title, description, visibility) SELECT r.reservation_id, ?, ?, ? FROM RESERVATION r WHERE r.reservation_id = ? AND r.user_id = ? AND r.status = 'CONFIRMED'";
        try (Connection c = DatabaseUtil.getConnection(); PreparedStatement p = c.prepareStatement(sql)) { p.setString(1, title.trim()); p.setString(2, in.getOrDefault("description", "").trim()); p.setString(3, "PRIVATE".equals(in.get("visibility")) ? "PRIVATE" : "PUBLIC"); p.setInt(4, Integer.parseInt(in.get("reservationId"))); p.setInt(5, userId); if (p.executeUpdate() != 1) throw new SQLException("event not created"); }
    }

    private void update(int userId, Map<String, String> in) throws SQLException {
        String sql = "UPDATE EVENT e JOIN RESERVATION r ON r.reservation_id = e.reservation_id SET e.title = ?, e.description = ?, e.visibility = ? WHERE e.event_id = ? AND r.user_id = ?";
        try (Connection c = DatabaseUtil.getConnection(); PreparedStatement p = c.prepareStatement(sql)) { p.setString(1, in.get("title")); p.setString(2, in.getOrDefault("description", "")); p.setString(3, "PRIVATE".equals(in.get("visibility")) ? "PRIVATE" : "PUBLIC"); p.setInt(4, Integer.parseInt(in.get("eventId"))); p.setInt(5, userId); if (p.executeUpdate() != 1) throw new SQLException("event not updated"); }
    }

    private void delete(int userId, Map<String, String> in) throws SQLException {
        String sql = DELETE_OWN_EVENT_SQL;
        try (Connection c = DatabaseUtil.getConnection(); PreparedStatement p = c.prepareStatement(sql)) { p.setInt(1, Integer.parseInt(in.get("eventId"))); p.setInt(2, userId); if (p.executeUpdate() != 1) throw new SQLException("event not deleted"); }
    }

    static List<Map<String, String>> queryReservations(int userId) throws SQLException { String sql = "SELECT r.reservation_id, ts.start_time, ts.end_time, sp.name AS space_name, f.name AS facility_name, e.event_id, e.title, e.description, e.visibility FROM RESERVATION r JOIN TIME_SLOT ts ON ts.slot_id = r.slot_id JOIN SPACE sp ON sp.space_id = ts.space_id JOIN FACILITY f ON f.facility_id = sp.facility_id LEFT JOIN EVENT e ON e.reservation_id = r.reservation_id WHERE r.user_id = ? AND r.status = 'CONFIRMED' ORDER BY ts.start_time DESC"; List<Map<String, String>> rows = new ArrayList<>(); try (Connection c = DatabaseUtil.getConnection(); PreparedStatement p = c.prepareStatement(sql)) { p.setInt(1, userId); try (ResultSet rs = p.executeQuery()) { int n = rs.getMetaData().getColumnCount(); while (rs.next()) { Map<String, String> row = new LinkedHashMap<>(); for (int i = 1; i <= n; i++) row.put(rs.getMetaData().getColumnLabel(i), rs.getObject(i) == null ? "" : String.valueOf(rs.getObject(i))); rows.add(row); } } } return rows; }
    private Map<String, String> body(HttpServletRequest req) throws IOException { Map<String, String> out = new LinkedHashMap<>(); Map<?, ?> json = gson.fromJson(req.getReader().lines().reduce("", (a, b) -> a + b), Map.class); if (json != null) for (Map.Entry<?, ?> e : json.entrySet()) out.put(String.valueOf(e.getKey()), e.getValue() == null ? "" : String.valueOf(e.getValue())); return out; }
    private Integer userId(HttpServletRequest req) { HttpSession s = req.getSession(false); return s == null ? null : (Integer) s.getAttribute("userId"); }
    private void setup(HttpServletResponse r) { r.setContentType("application/json"); r.setCharacterEncoding("UTF-8"); }
    private Map<String, Object> ok(String m) { Map<String, Object> o = new LinkedHashMap<>(); o.put("ok", true); o.put("message", m); return o; }
    private Map<String, Object> error(String m) { Map<String, Object> o = new LinkedHashMap<>(); o.put("ok", false); o.put("error", m); return o; }
    private void send(HttpServletResponse r, int status, Map<String, ?> o) throws IOException { r.setStatus(status); r.getWriter().write(gson.toJson(o)); }
}
