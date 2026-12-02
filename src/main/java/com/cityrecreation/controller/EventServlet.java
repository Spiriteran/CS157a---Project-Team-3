package com.cityrecreation.controller;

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
 * Handles General User event interactions:
 * - GET    /api/events/participants?event_id=...
 * - POST   /api/events/rsvp
 * - GET    /api/events/comments?event_id=...
 * - POST   /api/events/comments
 * - DELETE /api/events/comments?comment_id=...
 */
@WebServlet("/api/events/*")
public class EventServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private final Gson gson = new Gson();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json; charset=UTF-8");
        String path = req.getPathInfo() == null ? "" : req.getPathInfo();
        String eventIdStr = req.getParameter("event_id");
        if (eventIdStr == null || eventIdStr.isEmpty()) {
            sendError(resp, 400, "event_id is required.");
            return;
        }

        try (Connection conn = DatabaseUtil.getConnection()) {
            int eventId = Integer.parseInt(eventIdStr);
            if ("/participants".equals(path)) {
                handleGetParticipants(conn, eventId, resp);
            } else if ("/comments".equals(path)) {
                handleGetComments(conn, eventId, resp);
            } else {
                sendError(resp, 404, "Unknown endpoint: " + path);
            }
        } catch (SQLException | NumberFormatException e) {
            sendError(resp, 500, "Error: " + e.getMessage());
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

        try (Connection conn = DatabaseUtil.getConnection()) {
            if ("/rsvp".equals(path)) {
                handleRsvp(conn, userId, body, resp);
            } else if ("/comments".equals(path)) {
                handlePostComment(conn, userId, body, resp);
            } else {
                sendError(resp, 404, "Unknown endpoint: " + path);
            }
        } catch (SQLException e) {
            sendError(resp, 500, "Database error: " + e.getMessage());
        }
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json; charset=UTF-8");
        Integer userId = UserServlet.getSessionUserId(req);
        if (userId == null) {
            sendError(resp, 401, "Not logged in.");
            return;
        }

        String path = req.getPathInfo() == null ? "" : req.getPathInfo();
        if (!"/comments".equals(path)) {
            sendError(resp, 404, "Unknown endpoint: " + path);
            return;
        }

        String commentIdStr = req.getParameter("comment_id");
        if (commentIdStr == null || commentIdStr.isEmpty()) {
            sendError(resp, 400, "comment_id is required.");
            return;
        }

        try (Connection conn = DatabaseUtil.getConnection()) {
            int commentId = Integer.parseInt(commentIdStr);
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement psImg = conn.prepareStatement(
                        "DELETE i FROM IMAGE i JOIN COMMENT c ON c.comment_id = i.comment_id "
                      + "WHERE c.comment_id = ? AND c.user_id = ?")) {
                    psImg.setInt(1, commentId);
                    psImg.setInt(2, userId);
                    psImg.executeUpdate();
                }
                int deleted;
                try (PreparedStatement psDel = conn.prepareStatement(
                        "DELETE FROM COMMENT WHERE comment_id = ? AND user_id = ?")) {
                    psDel.setInt(1, commentId);
                    psDel.setInt(2, userId);
                    deleted = psDel.executeUpdate();
                }
                conn.commit();
                writeJson(resp, 200, Map.of("ok", true, "deleted", deleted));
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException | NumberFormatException e) {
            sendError(resp, 500, "Error deleting comment: " + e.getMessage());
        }
    }

    private void handleGetParticipants(Connection conn, int eventId, HttpServletResponse resp)
            throws SQLException, IOException {
        String sql = "SELECT ep.user_id, u.email AS user_email, ep.status, ep.joined_time "
                   + "FROM EVENT_PARTICIPANT ep JOIN USER u ON u.user_id = ep.user_id "
                   + "WHERE ep.event_id = ? ORDER BY ep.joined_time";
        List<Map<String, Object>> rows = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, eventId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("user_id", rs.getInt("user_id"));
                    row.put("user_email", rs.getString("user_email"));
                    row.put("status", rs.getString("status"));
                    row.put("joined_time", rs.getString("joined_time"));
                    rows.add(row);
                }
            }
        }
        writeJson(resp, 200, Map.of("rows", rows));
    }

    private void handleRsvp(Connection conn, int userId, JsonObject body, HttpServletResponse resp)
            throws SQLException, IOException {
        if (!body.has("event_id")) {
            sendError(resp, 400, "event_id is required.");
            return;
        }
        int eventId = body.get("event_id").getAsInt();
        String status = UserServlet.getStr(body, "status");
        if (status == null || status.isEmpty()) status = "GOING";
        status = status.toUpperCase();

        // "NONE" = Leave: remove the RSVP row (EVENT_PARTICIPANT.status only allows GOING/MAYBE/DECLINED/INVITED).
        if ("NONE".equals(status)) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "DELETE FROM EVENT_PARTICIPANT WHERE user_id = ? AND event_id = ?")) {
                ps.setInt(1, userId);
                ps.setInt(2, eventId);
                ps.executeUpdate();
                writeJson(resp, 200, Map.of("ok", true, "status", "NONE"));
            }
            return;
        }

        String sql = "INSERT INTO EVENT_PARTICIPANT (user_id, event_id, status, joined_time) "
                   + "VALUES (?, ?, ?, NOW()) "
                   + "ON DUPLICATE KEY UPDATE status = VALUES(status), joined_time = NOW()";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setInt(2, eventId);
            ps.setString(3, status);
            ps.executeUpdate();
            writeJson(resp, 200, Map.of("ok", true, "status", status));
        }
    }

    private void handleGetComments(Connection conn, int eventId, HttpServletResponse resp)
            throws SQLException, IOException {
        String sql = "SELECT c.comment_id, c.event_id, c.user_id, u.email AS user_email, "
                   + "       c.body, c.created_time "
                   + "FROM COMMENT c JOIN USER u ON u.user_id = c.user_id "
                   + "WHERE c.event_id = ? ORDER BY c.created_time";
        List<Map<String, Object>> rows = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, eventId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("comment_id", rs.getInt("comment_id"));
                    row.put("event_id", rs.getInt("event_id"));
                    row.put("user_id", rs.getInt("user_id"));
                    row.put("user_email", rs.getString("user_email"));
                    row.put("body", rs.getString("body"));
                    row.put("created_time", rs.getString("created_time"));
                    rows.add(row);
                }
            }
        }
        writeJson(resp, 200, Map.of("rows", rows));
    }

    private void handlePostComment(Connection conn, int userId, JsonObject body, HttpServletResponse resp)
            throws SQLException, IOException {
        if (!body.has("event_id")) {
            sendError(resp, 400, "event_id is required.");
            return;
        }
        int eventId = body.get("event_id").getAsInt();
        String text = UserServlet.getStr(body, "body");
        if (text == null || text.trim().isEmpty()) {
            sendError(resp, 400, "Comment body is required.");
            return;
        }

        String sql = "INSERT INTO COMMENT (event_id, user_id, body, created_time) VALUES (?, ?, ?, NOW())";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, eventId);
            ps.setInt(2, userId);
            ps.setString(3, text.trim());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                int commentId = keys.next() ? keys.getInt(1) : 0;
                writeJson(resp, 201, Map.of("ok", true, "comment_id", commentId));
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
