package com.cityrecreation.controller;

import com.cityrecreation.sql.*;

import com.cityrecreation.model.User;
import com.cityrecreation.util.DatabaseUtil;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Administrator pages built on the team-supplied SQL of round 4 (com.cityrecreation.sql.AdminSql):
 * <ul>
 *   <li>GET/POST /admin/locations: cities (N-07a..d), facility edit and active flag (N-08a/b), space active
 *       flag (N-09). FR-28.</li>
 *   <li>GET /admin/log: system log viewer with optional action-prefix and user filters (N-11). FR-32.</li>
 * </ul>
 * Guests are sent to sign in; signed-in non-administrators get 403. The role is read from the database on
 * every request (Authz). Every change runs in one transaction with its SYSTEM_LOG row (existing A-07 code);
 * 0 matched rows means "not found" and rolls back (Connector/J reports matched rows, SQL_INTAKE_R3 §3.9).
 */
@WebServlet(urlPatterns = {"/admin/locations", "/admin/log"})
public class AdminLocationsServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    static final int LOG_DEFAULT_LIMIT = 100;
    static final int LOG_MAX_LIMIT = 500;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!admin(req, resp)) return;
        if ("/admin/log".equals(req.getServletPath())) {
            showLog(req, resp);
            return;
        }
        try {
            req.setAttribute("cities", rows(AdminSql.LIST_CITIES));
            req.setAttribute("facilities", AdminConsoleServlet.query(AdminConsoleServlet.FACILITIES_SQL));
            req.setAttribute("spaces", AdminConsoleServlet.query(AdminConsoleServlet.SPACES_SQL));
        } catch (SQLException e) {
            req.setAttribute("error", "Locations could not be loaded right now.");
        }
        PageSupport.render(req, resp, "admin-locations");
    }

    private void showLog(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String prefix = trimToNull(req.getParameter("prefix"));
        Integer userId = EventServlet.intParam(req.getParameter("user_id"));
        Integer asked = EventServlet.intParam(req.getParameter("limit"));
        int limit = asked == null ? LOG_DEFAULT_LIMIT : Math.max(1, Math.min(LOG_MAX_LIMIT, asked));
        req.setAttribute("prefix", prefix == null ? "" : prefix);
        req.setAttribute("filterUser", userId == null ? "" : String.valueOf(userId));
        req.setAttribute("limit", limit);
        List<Map<String, Object>> entries = new ArrayList<>();
        try (Connection conn = DatabaseUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(AdminSql.READ_SYSTEM_LOG)) {
            // N-11 positions: 1 = prefix, 2 = prefix, 3 = user_id, 4 = user_id, 5 = limit.
            for (int i : new int[]{1, 2}) {
                if (prefix == null) ps.setNull(i, Types.VARCHAR); else ps.setString(i, prefix);
            }
            for (int i : new int[]{3, 4}) {
                if (userId == null) ps.setNull(i, Types.INTEGER); else ps.setInt(i, userId);
            }
            ps.setInt(5, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("log_id", rs.getInt("log_id"));
                    Object uid = rs.getObject("user_id");
                    row.put("user_id", uid == null ? "" : String.valueOf(uid));
                    row.put("user_email", rs.getString("user_email"));
                    row.put("action", rs.getString("action"));
                    row.put("logged_at", PageSupport.when(String.valueOf(rs.getObject("logged_at"))));
                    entries.add(row);
                }
            }
        } catch (SQLException e) {
            req.setAttribute("error", "The system log could not be loaded right now.");
        }
        req.setAttribute("entries", entries);
        PageSupport.render(req, resp, "admin-log");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!admin(req, resp)) return;
        if (!"/admin/locations".equals(req.getServletPath())) {
            resp.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
            return;
        }
        if (!PageSupport.csrfValid(req)) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "The form expired. Reload the page and try again.");
            return;
        }
        int adminId = Authz.currentUser(req).getUserId();
        String action = String.valueOf(req.getParameter("action"));
        String message;
        try (Connection conn = DatabaseUtil.getConnection()) {
            conn.setAutoCommit(false);
            try {
                message = apply(conn, adminId, action, req);
                if (message.startsWith("OK ")) {
                    conn.commit();
                    message = message.substring(3);
                } else {
                    conn.rollback();
                }
            } catch (SQLException | RuntimeException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            message = "The change could not be saved: " + e.getMessage();
        }
        PageSupport.redirect(req, resp, "admin/locations", message);
    }

    /** Runs one change and its log row. Returns "OK message" to commit, or a refusal message to roll back. */
    private static String apply(Connection conn, int adminId, String action, HttpServletRequest req) throws SQLException {
        switch (action) {
            case "city-create": {
                String name = trimToNull(req.getParameter("name"));
                String state = upper(req.getParameter("state"));
                String bad = cityProblem(name, state);
                if (bad != null) return bad;
                int id;
                try (PreparedStatement ps = conn.prepareStatement(AdminSql.CREATE_CITY, java.sql.Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, name);
                    ps.setString(2, state);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) { id = keys.next() ? keys.getInt(1) : 0; }
                }
                AdminServlet.logAction(conn, adminId, "CREATE_CITY", "city_id=" + id + ", name=" + name);
                return "OK City \"" + name + ", " + state + "\" created.";
            }
            case "city-update": {
                Integer cityId = EventServlet.intParam(req.getParameter("city_id"));
                String name = trimToNull(req.getParameter("name"));
                String state = upper(req.getParameter("state"));
                if (cityId == null) return "Choose a city.";
                String bad = cityProblem(name, state);
                if (bad != null) return bad;
                if (update(conn, AdminSql.UPDATE_CITY, name, state, cityId) == 0) return "City not found.";
                AdminServlet.logAction(conn, adminId, "UPDATE_CITY", "city_id=" + cityId + ", name=" + name);
                return "OK City " + cityId + " saved.";
            }
            case "city-active": return setActive(conn, adminId, req, "city_id", AdminSql.SET_CITY_ACTIVE, "CITY", "City");
            case "facility-active": return setActive(conn, adminId, req, "facility_id", AdminSql.SET_FACILITY_ACTIVE, "FACILITY", "Facility");
            case "space-active": return setActive(conn, adminId, req, "space_id", AdminSql.SET_SPACE_ACTIVE, "SPACE", "Space");
            case "facility-update": {
                Integer facilityId = EventServlet.intParam(req.getParameter("facility_id"));
                Integer cityId = EventServlet.intParam(req.getParameter("city_id"));
                String name = trimToNull(req.getParameter("name"));
                String address = trimToNull(req.getParameter("address"));
                BigDecimal lat = decimal(req.getParameter("latitude"));
                BigDecimal lng = decimal(req.getParameter("longitude"));
                if (facilityId == null || cityId == null) return "Choose a facility and a city.";
                if (name == null || name.length() > 150) return "Facility name is required (at most 150 characters).";
                if (address != null && address.length() > 255) return "Address is at most 255 characters.";
                if (lat == null || lng == null || lat.abs().compareTo(BigDecimal.valueOf(90)) > 0
                        || lng.abs().compareTo(BigDecimal.valueOf(180)) > 0)
                    return "Latitude (-90..90) and longitude (-180..180) are required numbers.";
                int n;
                try (PreparedStatement ps = conn.prepareStatement(AdminSql.UPDATE_FACILITY)) {
                    ps.setInt(1, cityId);
                    ps.setString(2, name);
                    if (address == null) ps.setNull(3, Types.VARCHAR); else ps.setString(3, address);
                    ps.setBigDecimal(4, lat);
                    ps.setBigDecimal(5, lng);
                    ps.setInt(6, facilityId);
                    n = ps.executeUpdate();
                } catch (java.sql.SQLIntegrityConstraintViolationException e) {
                    return "That city does not exist.";
                }
                if (n == 0) return "Facility not found.";
                AdminServlet.logAction(conn, adminId, "UPDATE_FACILITY", "facility_id=" + facilityId + ", city_id=" + cityId);
                return "OK Facility " + facilityId + " saved.";
            }
            default:
                return "Unknown action.";
        }
    }

    private static String setActive(Connection conn, int adminId, HttpServletRequest req, String idParam,
                                    String sql, String logName, String label) throws SQLException {
        Integer id = EventServlet.intParam(req.getParameter(idParam));
        String raw = req.getParameter("active");
        if (id == null || !("true".equals(raw) || "false".equals(raw))) return "Choose a " + label.toLowerCase() + " and a state.";
        boolean active = Boolean.parseBoolean(raw);
        int n;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBoolean(1, active);
            ps.setInt(2, id);
            n = ps.executeUpdate();
        }
        if (n == 0) return label + " not found.";
        AdminServlet.logAction(conn, adminId, "SET_" + logName + "_ACTIVE", idParam + "=" + id + ", active=" + active);
        return "OK " + label + " " + id + (active ? " reactivated." : " deactivated.");
    }

    private static int update(Connection conn, String sql, String name, String state, int id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setString(2, state);
            ps.setInt(3, id);
            return ps.executeUpdate();
        }
    }

    private static String cityProblem(String name, String state) {
        if (name == null || name.length() > 100) return "City name is required (at most 100 characters).";
        if (state == null || !state.matches("[A-Z]{2}")) return "State must be a two-letter code such as CA.";
        return null;
    }

    private static List<Map<String, Object>> rows(String sql) throws SQLException {
        List<Map<String, Object>> out = new ArrayList<>();
        try (Connection conn = DatabaseUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            int n = rs.getMetaData().getColumnCount();
            while (rs.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                for (int i = 1; i <= n; i++) row.put(rs.getMetaData().getColumnLabel(i), rs.getObject(i));
                out.add(row);
            }
        }
        return out;
    }

    /** Signed-in administrator, or a redirect to sign in (guest) / 403 (other roles). */
    private static boolean admin(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        User viewer = Authz.currentUser(req);
        if (viewer == null) {
            PageSupport.redirect(req, resp, "login.html?next=admin", null);
            return false;
        }
        if (!Authz.isAdmin(viewer)) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Administrator access is required.");
            return false;
        }
        return true;
    }

    private static String trimToNull(String s) {
        if (s == null) return null;
        s = s.trim();
        return s.isEmpty() ? null : s;
    }

    private static String upper(String s) {
        String t = trimToNull(s);
        return t == null ? null : t.toUpperCase(java.util.Locale.ROOT);
    }

    private static BigDecimal decimal(String s) {
        try {
            String t = trimToNull(s);
            return t == null ? null : new BigDecimal(t);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
