package com.cityrecreation.controller;

import com.cityrecreation.sql.SpaceSql;
import com.cityrecreation.util.DatabaseUtil;
import com.google.gson.Gson;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Serves the six GUEST-level functional requirements of the City Recreational
 * Spaces Navigator as JSON. Each requirement maps to one hand-written SELECT
 * (the same SQL kept in functional_requirements.sql), executed as a
 * PreparedStatement against the authoritative `city_recreation` schema.
 *
 * Endpoint:  GET /api/fr?fr=1..6  (plus optional per-FR filter params)
 *
 * Response shape:
 *   { "fr": 1, "title": "...",
 *     "columns": [...], "rows": [ {col:val, ...}, ... ] }
 */
@WebServlet("/api/fr")
public class FunctionalRequirementServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private final Gson gson = new Gson();

    // ----- FR-1: search by city and space type (team SQL) -----------------
    private static final String SQL_FR1 = SpaceSql.SEARCH_BY_CITY_AND_TYPE;

    // ----- FR-2: details of one active space (team SQL) --------------------
    static final String SQL_FR2 = SpaceSql.FIND_SPACE;

    // ----- FR-3: Availability by time slot for a space -------------------
    static final String SQL_FR3 =
            "SELECT ts.slot_id, ts.start_time, ts.end_time, "
          + "       CASE WHEN r.reservation_id IS NOT NULL OR l.lock_id IS NOT NULL THEN 'OCCUPIED' "
          + "            ELSE ts.status END AS availability "
          + "FROM TIME_SLOT ts "
          + "LEFT JOIN RESERVATION r ON r.slot_id = ts.slot_id AND r.status = 'CONFIRMED' "
          + "LEFT JOIN SLOT_LOCK l ON l.slot_id = ts.slot_id AND l.expires_at > NOW() "
          + "WHERE ts.space_id = ? "
          + "ORDER BY ts.start_time";

    // ----- FR-4: Public events (never PRIVATE, never cancelled) ----------
    static final String SQL_FR4 =
            "SELECT e.event_id, e.title, e.description, f.name AS facility_name, "
          + "       sp.name AS space_name, ts.start_time, ts.end_time "
          + "FROM EVENT e "
          + "JOIN RESERVATION r ON r.reservation_id = e.reservation_id "
          + "JOIN TIME_SLOT ts ON ts.slot_id = r.slot_id "
          + "JOIN SPACE sp ON sp.space_id = ts.space_id "
          + "JOIN FACILITY f ON f.facility_id = sp.facility_id "
          + "WHERE e.visibility = 'PUBLIC' AND r.status = 'CONFIRMED' "
          + "ORDER BY ts.start_time";

    // ----- FR-5: active space catalog (team SQL); labels come from SpaceAccess ----
    static final String SQL_FR5 = SpaceSql.LIST_ACTIVE_SPACES;

    // ----- FR-6: map spaces (team SQL); the city filter and order are appended below ----
    private static final String SQL_FR6_BASE = SpaceSql.MAP_SPACES_BASE;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {

        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");

        String frParam = req.getParameter("fr");
        int fr;
        try {
            fr = Integer.parseInt(frParam == null ? "" : frParam.trim());
        } catch (NumberFormatException e) {
            writeError(resp, HttpServletResponse.SC_BAD_REQUEST,
                    "Missing or invalid 'fr' parameter (expected 1-6).");
            return;
        }

        String sql;
        String title;
        Object[] params;

        try {
            switch (fr) {
                case 1:
                    sql = SQL_FR1;
                    title = "FR-1: Search & filter facilities";
                    params = new Object[]{
                            defaultStr(req.getParameter("city"), "San Jose"),
                            defaultStr(req.getParameter("space_type"), "Basketball Court")
                    };
                    break;
                case 2:
                    sql = SQL_FR2;
                    title = "FR-2: View space details";
                    params = new Object[]{ parseIntDefault(req.getParameter("space_id"), 3) };
                    break;
                case 3:
                    sql = SQL_FR3;
                    title = "FR-3: View availability by time slot";
                    params = new Object[]{ parseIntDefault(req.getParameter("space_id"), 1) };
                    break;
                case 4:
                    sql = SQL_FR4;
                    title = "FR-4: View public events";
                    params = new Object[]{};
                    break;
                case 5:
                    sql = SQL_FR5;
                    title = "FR-5: Access-mode labels";
                    params = new Object[]{};
                    break;
                case 6: {
                    String mapCity = req.getParameter("city");
                    boolean allCities = mapCity == null || mapCity.trim().isEmpty()
                            || "all".equalsIgnoreCase(mapCity.trim())
                            || "all cities".equalsIgnoreCase(mapCity.trim());
                    sql = SQL_FR6_BASE
                            + (allCities ? "" : " AND c.name = ?")
                            + " ORDER BY c.name, f.name, s.name";
                    title = "FR-6: Explore map facilities";
                    params = allCities ? new Object[]{}
                            : new Object[]{mapCity.trim()};
                    break;
                }
                default:
                    writeError(resp, HttpServletResponse.SC_BAD_REQUEST,
                            "'fr' must be between 1 and 6.");
                    return;
            }

            Map<String, Object> payload = runQuery(sql, params);
            payload.put("fr", fr);
            payload.put("title", title);
            resp.getWriter().write(gson.toJson(payload));

        } catch (SQLException e) {
            e.printStackTrace();
            writeError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Database error: " + e.getMessage());
        }
    }

    /** Executes a parameterized query and returns {columns, rows}. */
    static Map<String, Object> runQuery(String sql, Object[] params) throws SQLException {
        Map<String, Object> result = new LinkedHashMap<>();
        List<String> columns = new ArrayList<>();
        List<Map<String, Object>> rows = new ArrayList<>();

        try (Connection conn = DatabaseUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }

            try (ResultSet rs = ps.executeQuery()) {
                ResultSetMetaData md = rs.getMetaData();
                int colCount = md.getColumnCount();
                for (int i = 1; i <= colCount; i++) {
                    columns.add(md.getColumnLabel(i));
                }
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (int i = 1; i <= colCount; i++) {
                        Object val = rs.getObject(i);
                        row.put(md.getColumnLabel(i), val == null ? null : String.valueOf(val));
                    }
                    rows.add(row.containsKey("is_reservable") ? SpaceAccess.describe(row) : row);
                }
            }
        }

        result.put("columns", columns);
        result.put("rows", rows);
        result.put("rowCount", rows.size());
        return result;
    }

    private void writeError(HttpServletResponse resp, int status, String message)
            throws IOException {
        resp.setStatus(status);
        Map<String, Object> err = new LinkedHashMap<>();
        err.put("error", message);
        resp.getWriter().write(gson.toJson(err));
    }

    private static String defaultStr(String v, String fallback) {
        return (v == null || v.trim().isEmpty()) ? fallback : v.trim();
    }

    private static int parseIntDefault(String v, int fallback) {
        try {
            return Integer.parseInt(v.trim());
        } catch (Exception e) {
            return fallback;
        }
    }
}
