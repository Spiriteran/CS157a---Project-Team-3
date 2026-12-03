package com.cityrecreation.controller;

import com.cityrecreation.util.DatabaseUtil;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.BufferedReader;
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Handles General User FRs:
 * - POST /api/user/register
 * - POST /api/user/login
 * - POST /api/user/logout
 * - GET  /api/user/me
 * - POST /api/user/preferences
 * - GET  /api/user/favorites
 * - POST /api/user/favorites
 * - DELETE /api/user/favorites?space_id=...
 */
@WebServlet("/api/user/*")
public class UserServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private final Gson gson = new Gson();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException, jakarta.servlet.ServletException {
        resp.setContentType("application/json; charset=UTF-8");
        String path = req.getPathInfo() == null ? "" : req.getPathInfo();

        if ("/rsvp".equals(path)) {
            req.getRequestDispatcher("/api/events/participants").forward(req, resp);
            return;
        }
        if ("/comments".equals(path)) {
            req.getRequestDispatcher("/api/events/comments").forward(req, resp);
            return;
        }

        Integer userId = getSessionUserId(req);
        if (userId == null) {
            sendError(resp, 401, "Not logged in.");
            return;
        }

        try (Connection conn = DatabaseUtil.getConnection()) {
            if ("/me".equals(path) || "/preferences".equals(path)) {
                handleGetMe(conn, userId, resp);
            } else if ("/favorites".equals(path)) {
                handleGetFavorites(conn, userId, resp);
            } else {
                sendError(resp, 404, "Unknown endpoint: " + path);
            }
        } catch (SQLException e) {
            sendError(resp, 500, "Database error: " + e.getMessage());
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException, jakarta.servlet.ServletException {
        resp.setContentType("application/json; charset=UTF-8");
        String path = req.getPathInfo() == null ? "" : req.getPathInfo();

        if ("/rsvp".equals(path)) {
            req.getRequestDispatcher("/api/events/rsvp").forward(req, resp);
            return;
        }
        if ("/comments".equals(path)) {
            req.getRequestDispatcher("/api/events/comments").forward(req, resp);
            return;
        }

        if ("/logout".equals(path)) {
            HttpSession session = req.getSession(false);
            if (session != null) session.invalidate();
            writeJson(resp, 200, Map.of("ok", true));
            return;
        }

        JsonObject body = readJsonBody(req);
        try (Connection conn = DatabaseUtil.getConnection()) {
            if ("/register".equals(path) || "/login".equals(path)) {
                // Disabled: these routes accepted a client-chosen role_id (admin escalation),
                // stored plain-text passwords and compared them as plain text. The handlers and
                // their SQL are left unchanged but unreachable; use /api/auth/register and /api/auth/login.
                sendError(resp, 410, "This endpoint was removed. Use /api/auth/register or /api/auth/login.");
            } else if ("/preferences".equals(path)) {
                Integer userId = getSessionUserId(req);
                if (userId == null) { sendError(resp, 401, "Not logged in."); return; }
                handleUpdatePreferences(conn, userId, resp, body);
            } else if ("/favorites".equals(path)) {
                Integer userId = getSessionUserId(req);
                if (userId == null) { sendError(resp, 401, "Not logged in."); return; }
                handleAddFavorite(conn, userId, resp, body);
            } else {
                sendError(resp, 404, "Unknown endpoint: " + path);
            }
        } catch (SQLException e) {
            sendError(resp, 500, "Database error: " + e.getMessage());
        }
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException, jakarta.servlet.ServletException {
        resp.setContentType("application/json; charset=UTF-8");
        String path = req.getPathInfo() == null ? "" : req.getPathInfo();
        if ("/comments".equals(path)) {
            req.getRequestDispatcher("/api/events/comments").forward(req, resp);
            return;
        }
        Integer userId = getSessionUserId(req);
        if (userId == null) {
            sendError(resp, 401, "Not logged in.");
            return;
        }
        if ("/favorites".equals(path)) {
            String spaceIdStr = req.getParameter("space_id");
            if (spaceIdStr == null || spaceIdStr.isEmpty()) {
                sendError(resp, 400, "space_id is required.");
                return;
            }
            try (Connection conn = DatabaseUtil.getConnection();
                 PreparedStatement ps = conn.prepareStatement(
                         "DELETE FROM USER_FAVORITE WHERE user_id = ? AND space_id = ?")) {
                ps.setInt(1, userId);
                ps.setInt(2, Integer.parseInt(spaceIdStr));
                int rows = ps.executeUpdate();
                writeJson(resp, 200, Map.of("ok", true, "deleted", rows));
            } catch (SQLException | NumberFormatException e) {
                sendError(resp, 500, "Error removing favorite: " + e.getMessage());
            }
        } else {
            sendError(resp, 404, "Unknown endpoint: " + path);
        }
    }

    private void handleRegister(Connection conn, HttpServletRequest req, HttpServletResponse resp, JsonObject body)
            throws SQLException, IOException {
        String email = getStr(body, "email");
        String password = getStr(body, "password");
        String phone = getStr(body, "phone_num");
        int roleId = body.has("role_id") && !body.get("role_id").isJsonNull()
                ? body.get("role_id").getAsInt() : 1;

        if (email == null || email.isEmpty() || password == null || password.isEmpty()) {
            sendError(resp, 400, "Email and password are required.");
            return;
        }

        String sql = "INSERT INTO USER (role_id, email, password_hash, phone_num, email_verified, twofa_enabled) "
                   + "VALUES (?, ?, ?, ?, TRUE, FALSE)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, roleId);
            ps.setString(2, email);
            ps.setString(3, password);
            if (phone != null && !phone.isEmpty()) ps.setString(4, phone);
            else ps.setNull(4, Types.VARCHAR);
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    int userId = keys.getInt(1);
                    HttpSession session = req.getSession(true);
                    setSessionUser(session, userId, email, "GENERAL_USER");
                    writeJson(resp, 201, Map.of("ok", true, "user_id", userId, "email", email));
                }
            }
        }
    }

    private void handleLogin(Connection conn, HttpServletRequest req, HttpServletResponse resp, JsonObject body)
            throws SQLException, IOException {
        String email = getStr(body, "email");
        String password = getStr(body, "password");
        if (email == null || password == null) {
            sendError(resp, 400, "Email and password are required.");
            return;
        }

        String sql = "SELECT u.user_id, u.role_id, r.role_name, u.email, u.password_hash, "
                   + "       u.email_verified, u.twofa_enabled, u.billing_address, u.payment_method_stub "
                   + "FROM USER u JOIN ROLE r ON r.role_id = u.role_id WHERE u.email = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    sendError(resp, 401, "Invalid email or password.");
                    return;
                }
                String storedHash = rs.getString("password_hash");
                if (!password.equals(storedHash)) {
                    sendError(resp, 401, "Invalid email or password.");
                    return;
                }
                int userId = rs.getInt("user_id");
                HttpSession session = req.getSession(true);
                setSessionUser(session, userId, rs.getString("email"), rs.getString("role_name"));

                Map<String, Object> out = new LinkedHashMap<>();
                out.put("ok", true);
                out.put("user_id", userId);
                out.put("email", rs.getString("email"));
                out.put("role_name", rs.getString("role_name"));
                out.put("email_verified", rs.getBoolean("email_verified"));
                out.put("twofa_enabled", rs.getBoolean("twofa_enabled"));
                writeJson(resp, 200, out);
            }
        }
    }

    private void handleGetMe(Connection conn, int userId, HttpServletResponse resp)
            throws SQLException, IOException {
        String sql = "SELECT u.user_id, u.email, r.role_name, u.phone_num, u.email_verified, "
                   + "       u.twofa_enabled, u.billing_address, u.payment_method_stub, "
                   + "       p.default_city_id, c.name AS default_city_name, p.default_sport, "
                   + "       p.map_radius, p.notify_pref, p.calendar_view "
                   + "FROM USER u "
                   + "JOIN ROLE r ON r.role_id = u.role_id "
                   + "LEFT JOIN PREFERENCE p ON p.user_id = u.user_id "
                   + "LEFT JOIN CITY c ON c.city_id = p.default_city_id "
                   + "WHERE u.user_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    sendError(resp, 404, "User not found.");
                    return;
                }
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("user_id", rs.getInt("user_id"));
                out.put("email", rs.getString("email"));
                out.put("role_name", rs.getString("role_name"));
                out.put("phone_num", rs.getString("phone_num"));
                out.put("email_verified", rs.getBoolean("email_verified"));
                out.put("twofa_enabled", rs.getBoolean("twofa_enabled"));
                out.put("billing_address", rs.getString("billing_address"));
                out.put("payment_method_stub", rs.getString("payment_method_stub"));
                out.put("default_city_id", rs.getObject("default_city_id"));
                out.put("default_city_name", rs.getString("default_city_name"));
                out.put("default_sport", rs.getString("default_sport"));
                out.put("map_radius", rs.getObject("map_radius"));
                out.put("notify_pref", rs.getString("notify_pref"));
                out.put("calendar_view", rs.getString("calendar_view"));
                writeJson(resp, 200, out);
            }
        }
    }

    static final java.util.Set<String> NOTIFY_PREFS = java.util.Set.of("NONE", "EMAIL", "SMS");
    static final java.util.Set<String> CALENDAR_VIEWS = java.util.Set.of("DAY", "WEEK", "MONTH");
    static final java.util.Set<String> SPORTS = java.util.Set.of("Soccer", "Basketball", "Tennis", "Pickleball",
            "Baseball", "Volleyball", "Swimming", "Badminton", "Track", "General");

    /** Accepts snake_case (API) and camelCase (older profile page) names; returns snake_case. */
    static JsonObject normalizePreferences(JsonObject in) {
        JsonObject out = new JsonObject();
        String[][] names = {{"default_city_id", "defaultCityId"}, {"default_sport", "defaultSport"},
                {"map_radius", "mapRadius"}, {"notify_pref", "notifyPref"}, {"calendar_view", "calendarView"}};
        for (String[] n : names) {
            if (in.has(n[0])) out.add(n[0], in.get(n[0]));
            else if (in.has(n[1])) out.add(n[0], in.get(n[1]));
        }
        return out;
    }

    /** Null when the preferences are valid, otherwise the message to show. */
    static String preferenceProblem(JsonObject p) {
        try {
            if (p.has("default_city_id") && !p.get("default_city_id").isJsonNull()
                    && p.get("default_city_id").getAsInt() < 1) return "Choose a listed city.";
            if (!p.has("map_radius") || p.get("map_radius").isJsonNull()) return "Map radius is required.";
            double r = p.get("map_radius").getAsDouble();
            if (r != Math.floor(r) || r < 1 || r > 50) return "Map radius must be a whole number from 1 to 50 miles.";
        } catch (RuntimeException e) {
            return "City and map radius must be numbers.";
        }
        String sport = getStr(p, "default_sport");
        if (sport != null && !SPORTS.contains(sport)) return "Choose a listed sport.";
        String notify = getStr(p, "notify_pref");
        if (notify == null || !NOTIFY_PREFS.contains(notify)) return "Notification preference must be NONE, EMAIL or SMS.";
        String view = getStr(p, "calendar_view");
        if (view == null || !CALENDAR_VIEWS.contains(view)) return "Calendar view must be DAY, WEEK or MONTH.";
        return null;
    }

    private void handleUpdatePreferences(Connection conn, int userId, HttpServletResponse resp, JsonObject rawBody)
            throws SQLException, IOException {
        JsonObject body = normalizePreferences(rawBody);
        String problem = preferenceProblem(body);
        if (problem != null) {
            sendError(resp, 400, problem);
            return;
        }
        String sql = "INSERT INTO PREFERENCE (user_id, default_city_id, default_sport, map_radius, notify_pref, calendar_view) "
                   + "VALUES (?, ?, ?, ?, ?, ?) "
                   + "ON DUPLICATE KEY UPDATE "
                   + "default_city_id = VALUES(default_city_id), "
                   + "default_sport = VALUES(default_sport), "
                   + "map_radius = VALUES(map_radius), "
                   + "notify_pref = VALUES(notify_pref), "
                   + "calendar_view = VALUES(calendar_view)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            if (body.has("default_city_id") && !body.get("default_city_id").isJsonNull())
                ps.setInt(2, body.get("default_city_id").getAsInt());
            else ps.setNull(2, Types.INTEGER);
            ps.setString(3, getStr(body, "default_sport"));
            ps.setInt(4, body.has("map_radius") && !body.get("map_radius").isJsonNull()
                    ? body.get("map_radius").getAsInt() : 10);
            ps.setString(5, getStr(body, "notify_pref") != null ? getStr(body, "notify_pref") : "EMAIL");
            ps.setString(6, getStr(body, "calendar_view") != null ? getStr(body, "calendar_view") : "MONTH");
            ps.executeUpdate();
            writeJson(resp, 200, Map.of("ok", true));
        } catch (java.sql.SQLIntegrityConstraintViolationException e) {
            sendError(resp, 400, "Choose a listed city.");   // foreign key on default_city_id
        }
    }

    private void handleGetFavorites(Connection conn, int userId, HttpServletResponse resp)
            throws SQLException, IOException {
        String sql = "SELECT s.space_id, s.name AS space_name, s.space_type, s.access_mode, s.price, "
                   + "       f.name AS facility_name, c.name AS city_name, uf.created_at AS favorited_at "
                   + "FROM USER_FAVORITE uf "
                   + "JOIN SPACE s ON s.space_id = uf.space_id "
                   + "JOIN FACILITY f ON f.facility_id = s.facility_id "
                   + "JOIN CITY c ON c.city_id = f.city_id "
                   + "WHERE uf.user_id = ? ORDER BY uf.created_at DESC";
        List<Map<String, Object>> rows = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("space_id", rs.getInt("space_id"));
                    row.put("space_name", rs.getString("space_name"));
                    row.put("space_type", rs.getString("space_type"));
                    row.put("access_mode", rs.getString("access_mode"));
                    row.put("price", rs.getBigDecimal("price"));
                    row.put("facility_name", rs.getString("facility_name"));
                    row.put("city_name", rs.getString("city_name"));
                    row.put("favorited_at", rs.getString("favorited_at"));
                    rows.add(row);
                }
            }
        }
        writeJson(resp, 200, Map.of("rows", rows));
    }

    private void handleAddFavorite(Connection conn, int userId, HttpServletResponse resp, JsonObject body)
            throws SQLException, IOException {
        if (!body.has("space_id")) {
            sendError(resp, 400, "space_id is required.");
            return;
        }
        int spaceId;
        try {
            spaceId = body.get("space_id").getAsInt();
        } catch (RuntimeException e) {
            sendError(resp, 400, "space_id must be a number.");
            return;
        }
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT IGNORE INTO USER_FAVORITE (user_id, space_id, created_at) VALUES (?, ?, NOW())")) {
            ps.setInt(1, userId);
            ps.setInt(2, spaceId);
            int added = ps.executeUpdate();
            // INSERT IGNORE turns a duplicate or an unknown space into 0 rows; tell them apart for the UI.
            writeJson(resp, 200, Map.of("ok", true, "added", added));
        }
    }

    /**
     * Single source of truth for the signed-in user id. AuthServlet.establishSession
     * writes every alias below, but readers must accept any of them so a session
     * created by a different entry point (e.g. /api/user/login) is not treated as signed out.
     */
    /** Writes the same attribute aliases AuthServlet.establishSession uses. */
    static void setSessionUser(HttpSession session, int userId, String email, String roleName) {
        Integer id = userId;
        session.setAttribute("SESSION_USER_ID", id);
        session.setAttribute("userId", id);
        session.setAttribute("user_id", id);
        session.setAttribute("email", email);
        session.setAttribute("role", roleName);
        session.setAttribute("role_name", roleName);
    }

    static Integer getSessionUserId(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null) return null;
        for (String key : new String[] {"user_id", "userId", "SESSION_USER_ID"}) {
            Object val = session.getAttribute(key);
            if (val instanceof Integer) return (Integer) val;
        }
        return null;
    }

    static JsonObject readJsonBody(HttpServletRequest req) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = req.getReader()) {
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
        }
        if (sb.length() == 0) return new JsonObject();
        return JsonParser.parseString(sb.toString()).getAsJsonObject();
    }

    static String getStr(JsonObject obj, String key) {
        if (obj == null || !obj.has(key) || obj.get(key).isJsonNull()) return null;
        return obj.get(key).getAsString();
    }

    private void writeJson(HttpServletResponse resp, int status, Object payload) throws IOException {
        resp.setStatus(status);
        resp.getWriter().write(gson.toJson(payload));
    }

    private void sendError(HttpServletResponse resp, int status, String msg) throws IOException {
        writeJson(resp, status, Map.of("error", msg));
    }
}
