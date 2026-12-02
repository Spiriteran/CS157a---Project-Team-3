package com.cityrecreation.controller;

import com.cityrecreation.util.DatabaseUtil;
import com.google.gson.Gson;

import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Reads and updates the user's account details and stored preferences. */
public class ProfileServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private final Gson gson = new Gson();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        setup(resp); Integer userId = userId(req);
        if (userId == null) { send(resp, 401, error("Sign in to view your profile.")); return; }
        try {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("profile", queryOne("SELECT u.email, u.phone_num, u.billing_address, r.role_name FROM `USER` u JOIN ROLE r ON r.role_id = u.role_id WHERE u.user_id = ?", userId));
            result.put("preference", queryOne("SELECT p.default_city_id, p.default_sport, p.map_radius, p.notify_pref, p.calendar_view FROM PREFERENCE p WHERE p.user_id = ?", userId));
            result.put("cities", query("SELECT city_id, name, state FROM CITY WHERE is_active = TRUE ORDER BY name"));
            send(resp, 200, result);
        } catch (Exception e) { e.printStackTrace(); send(resp, 500, error("Profile could not be loaded.")); }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        setup(resp); Integer userId = userId(req);
        if (userId == null) { send(resp, 401, error("Sign in to update your profile.")); return; }
        Map<String, String> in = body(req);
        try (Connection c = DatabaseUtil.getConnection()) {
            c.setAutoCommit(false);
            try (PreparedStatement user = c.prepareStatement("UPDATE `USER` SET phone_num = ?, billing_address = ? WHERE user_id = ?")) {
                user.setString(1, clean(in.get("phone"))); user.setString(2, clean(in.get("billingAddress"))); user.setInt(3, userId); user.executeUpdate();
            }
            try (PreparedStatement pref = c.prepareStatement("INSERT INTO PREFERENCE (user_id, default_city_id, default_sport, map_radius, notify_pref, calendar_view) VALUES (?, ?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE default_city_id = VALUES(default_city_id), default_sport = VALUES(default_sport), map_radius = VALUES(map_radius), notify_pref = VALUES(notify_pref), calendar_view = VALUES(calendar_view)")) {
                pref.setInt(1, userId); String cityId = in.get("defaultCityId"); if (cityId == null || cityId.trim().isEmpty()) pref.setObject(2, null); else pref.setInt(2, Integer.parseInt(cityId)); pref.setString(3, clean(in.get("defaultSport"))); pref.setInt(4, Math.max(1, Math.min(100, Integer.parseInt(in.getOrDefault("mapRadius", "10"))))); pref.setString(5, clean(in.get("notifyPref"))); pref.setString(6, clean(in.get("calendarView"))); pref.executeUpdate();
            }
            c.commit(); send(resp, 200, ok("Profile saved."));
        } catch (Exception e) { e.printStackTrace(); send(resp, 400, error("Profile values could not be saved.")); }
    }

    private Map<String, String> queryOne(String sql, int userId) throws Exception { List<Map<String, String>> rows = query(sql, userId); return rows.isEmpty() ? new LinkedHashMap<>() : rows.get(0); }
    private List<Map<String, String>> query(String sql, int param) throws Exception { List<Map<String, String>> rows = new ArrayList<>(); try (Connection c = DatabaseUtil.getConnection(); PreparedStatement p = c.prepareStatement(sql)) { p.setInt(1, param); try (ResultSet r = p.executeQuery()) { int n = r.getMetaData().getColumnCount(); while (r.next()) { Map<String, String> row = new LinkedHashMap<>(); for (int i = 1; i <= n; i++) row.put(r.getMetaData().getColumnLabel(i), r.getObject(i) == null ? "" : String.valueOf(r.getObject(i))); rows.add(row); } } } return rows; }
    private List<Map<String, String>> query(String sql) throws Exception { List<Map<String, String>> rows = new ArrayList<>(); try (Connection c = DatabaseUtil.getConnection(); PreparedStatement p = c.prepareStatement(sql); ResultSet r = p.executeQuery()) { int n = r.getMetaData().getColumnCount(); while (r.next()) { Map<String, String> row = new LinkedHashMap<>(); for (int i = 1; i <= n; i++) row.put(r.getMetaData().getColumnLabel(i), r.getObject(i) == null ? "" : String.valueOf(r.getObject(i))); rows.add(row); } } return rows; }
    private Map<String, String> body(HttpServletRequest req) throws IOException { Map<String, String> out = new LinkedHashMap<>(); Map<?, ?> json = gson.fromJson(req.getReader().lines().reduce("", (a, b) -> a + b), Map.class); if (json != null) for (Map.Entry<?, ?> e : json.entrySet()) out.put(String.valueOf(e.getKey()), e.getValue() == null ? "" : String.valueOf(e.getValue())); return out; }
    private String clean(String value) { return value == null ? "" : value.trim(); }
    private Integer userId(HttpServletRequest req) { HttpSession s = req.getSession(false); return s == null ? null : (Integer) s.getAttribute("userId"); }
    private void setup(HttpServletResponse r) { r.setContentType("application/json"); r.setCharacterEncoding("UTF-8"); }
    private Map<String, Object> ok(String m) { Map<String, Object> o = new LinkedHashMap<>(); o.put("ok", true); o.put("message", m); return o; }
    private Map<String, Object> error(String m) { Map<String, Object> o = new LinkedHashMap<>(); o.put("ok", false); o.put("error", m); return o; }
    private void send(HttpServletResponse r, int status, Map<String, ?> o) throws IOException { r.setStatus(status); r.getWriter().write(gson.toJson(o)); }
}
