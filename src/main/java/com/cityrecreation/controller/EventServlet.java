package com.cityrecreation.controller;

import com.cityrecreation.model.User;
import com.cityrecreation.service.ServiceRegistry;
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
import java.util.Set;

/**
 * Event interactions, all gated by {@link EventAccess}:
 * - GET    /api/events/participants?event_id=...   counts for everyone allowed; emails for host/admin only
 * - GET    /api/events/comments?event_id=...
 * - GET    /api/events/detail?event_id=...         event fields when the viewer may see the event
 * - GET    /api/events/mine                         private events the viewer was invited to or joined
 * - POST   /api/events/rsvp       {event_id, status: GOING|MAYBE|DECLINED|NONE}
 * - POST   /api/events/comments   {event_id, body}
 * - POST   /api/events/invite     {event_id, email}   host (or admin) invites a registered user
 * - DELETE /api/events/comments?comment_id=...      own comment only
 *
 * A private event the viewer may not see answers 404, the same as a missing one.
 * SQL statements below are the pre-existing ones, unchanged.
 */
@WebServlet("/api/events/*")
public class EventServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Set<String> RSVP_STATUSES = Set.of("GOING", "MAYBE", "DECLINED");
    private static final int MAX_COMMENT = 2000;

    static final String DELETE_RSVP_SQL = "DELETE FROM EVENT_PARTICIPANT WHERE user_id = ? AND event_id = ?";
    static final String UPSERT_RSVP_SQL = "INSERT INTO EVENT_PARTICIPANT (user_id, event_id, status, joined_time) "
                   + "VALUES (?, ?, ?, NOW()) "
                   + "ON DUPLICATE KEY UPDATE status = VALUES(status), joined_time = NOW()";
    static final String INSERT_COMMENT_SQL = "INSERT INTO COMMENT (event_id, user_id, body, created_time) VALUES (?, ?, ?, NOW())";

    private final Gson gson = new Gson();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json; charset=UTF-8");
        String path = req.getPathInfo() == null ? "" : req.getPathInfo();
        User viewer = Authz.currentUser(req);
        try {
            if ("/mine".equals(path)) {
                if (viewer == null) { sendError(resp, 401, "Not logged in."); return; }
                handleMine(viewer, resp);
                return;
            }
            Integer eventId = intParam(req.getParameter("event_id"));
            if (eventId == null) { sendError(resp, 400, "event_id is required."); return; }
            EventAccess.Level level = EventAccess.of(viewer, eventId);
            if (level == EventAccess.Level.NONE) { sendError(resp, 404, "Event not found."); return; }
            switch (path) {
                case "/participants": handleGetParticipants(viewer, level, eventId, resp); break;
                case "/comments": handleGetComments(level, eventId, resp); break;
                case "/detail": handleDetail(level, eventId, resp); break;
                default: sendError(resp, 404, "Unknown endpoint: " + path);
            }
        } catch (SQLException e) {
            e.printStackTrace();
            sendError(resp, 500, "Event data could not be loaded.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json; charset=UTF-8");
        User viewer = Authz.currentUser(req);
        if (viewer == null) { sendError(resp, 401, "Not logged in."); return; }

        String path = req.getPathInfo() == null ? "" : req.getPathInfo();
        JsonObject body;
        try {
            body = UserServlet.readJsonBody(req);
        } catch (RuntimeException e) {
            sendError(resp, 400, "Request body must be JSON.");
            return;
        }
        Integer eventId = body.has("event_id") ? intParam(UserServlet.getStr(body, "event_id")) : null;
        if (eventId == null) { sendError(resp, 400, "event_id is required."); return; }

        try {
            EventAccess.Level level = EventAccess.of(viewer, eventId);
            if (level == EventAccess.Level.NONE) { sendError(resp, 404, "Event not found."); return; }
            try (Connection conn = DatabaseUtil.getConnection()) {
                switch (path) {
                    case "/rsvp": handleRsvp(conn, viewer, level, eventId, body, resp); break;
                    case "/comments": handlePostComment(conn, viewer, eventId, body, resp); break;
                    case "/invite": handleInvite(conn, viewer, level, eventId, body, resp); break;
                    default: sendError(resp, 404, "Unknown endpoint: " + path);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
            sendError(resp, 500, "The change could not be saved.");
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

        Integer commentId = intParam(req.getParameter("comment_id"));
        if (commentId == null) {
            sendError(resp, 400, "comment_id is required.");
            return;
        }

        try (Connection conn = DatabaseUtil.getConnection()) {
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
                if (deleted == 0) {
                    sendError(resp, 403, "You can delete only your own comments.");
                } else {
                    writeJson(resp, 200, Map.of("ok", true, "deleted", deleted));
                }
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            e.printStackTrace();
            sendError(resp, 500, "The comment could not be deleted.");
        }
    }

    private void handleGetParticipants(User viewer, EventAccess.Level level, int eventId, HttpServletResponse resp)
            throws SQLException, IOException {
        String sql = "SELECT ep.user_id, u.email AS user_email, ep.status, ep.joined_time "
                   + "FROM EVENT_PARTICIPANT ep JOIN USER u ON u.user_id = ep.user_id "
                   + "WHERE ep.event_id = ? ORDER BY ep.joined_time";
        boolean full = level == EventAccess.Level.HOST || level == EventAccess.Level.ADMIN;
        List<Map<String, Object>> rows = new ArrayList<>();
        String myStatus = null;
        try (Connection conn = DatabaseUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, eventId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    boolean me = viewer != null && rs.getInt("user_id") == viewer.getUserId();
                    if (me) myStatus = rs.getString("status");
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("status", rs.getString("status"));
                    row.put("display_name", EventAccess.displayName(rs.getString("user_email")));
                    row.put("is_me", me);
                    if (full) {
                        row.put("user_id", rs.getInt("user_id"));
                        row.put("user_email", rs.getString("user_email"));
                        row.put("joined_time", rs.getString("joined_time"));
                    }
                    rows.add(row);
                }
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("rows", rows);
        out.put("my_status", myStatus);
        out.put("access", level.name());
        writeJson(resp, 200, out);
    }

    private void handleGetComments(EventAccess.Level level, int eventId, HttpServletResponse resp)
            throws SQLException, IOException {
        String sql = "SELECT c.comment_id, c.event_id, c.user_id, u.email AS user_email, "
                   + "       c.body, c.created_time "
                   + "FROM COMMENT c JOIN USER u ON u.user_id = c.user_id "
                   + "WHERE c.event_id = ? ORDER BY c.created_time";
        boolean full = level == EventAccess.Level.ADMIN;
        List<Map<String, Object>> rows = new ArrayList<>();
        try (Connection conn = DatabaseUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, eventId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("comment_id", rs.getInt("comment_id"));
                    row.put("event_id", rs.getInt("event_id"));
                    row.put("user_id", rs.getInt("user_id"));
                    row.put("author", EventAccess.displayName(rs.getString("user_email")));
                    if (full) row.put("user_email", rs.getString("user_email"));
                    row.put("body", rs.getString("body"));
                    row.put("created_time", rs.getString("created_time"));
                    rows.add(row);
                }
            }
        }
        writeJson(resp, 200, Map.of("rows", rows, "access", level.name()));
    }

    private void handleDetail(EventAccess.Level level, int eventId, HttpServletResponse resp)
            throws SQLException, IOException {
        Map<String, String> e = EventAccess.find(eventId);
        if (e == null) { sendError(resp, 404, "Event not found."); return; }
        Map<String, Object> out = new LinkedHashMap<>(e);
        out.put("access", level.name());
        writeJson(resp, 200, out);
    }

    private void handleMine(User viewer, HttpServletResponse resp) throws SQLException, IOException {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, String> e : AdminConsoleServlet.query(AdminConsoleServlet.ALL_EVENTS_SQL)) {
            if (!"PRIVATE".equals(e.get("visibility"))) continue;
            int id = Integer.parseInt(e.get("event_id"));
            String status = ServiceRegistry.getGeneralUserService().getUserRsvp(viewer.getUserId(), id);
            if (status == null) continue;
            Map<String, Object> row = new LinkedHashMap<>(e);
            row.put("my_status", status);
            rows.add(row);
        }
        writeJson(resp, 200, Map.of("rows", rows));
    }

    private void handleRsvp(Connection conn, User viewer, EventAccess.Level level, int eventId, JsonObject body,
                            HttpServletResponse resp) throws SQLException, IOException {
        String status = UserServlet.getStr(body, "status");
        status = (status == null || status.isEmpty()) ? "GOING" : status.trim().toUpperCase();
        boolean privateEvent = level == EventAccess.Level.PARTICIPANT;

        if ("NONE".equals(status) || "LEAVE".equals(status)) {
            if (privateEvent) {
                // Leaving a private event keeps the invitation on record as declined.
                status = "DECLINED";
            } else {
                try (PreparedStatement ps = conn.prepareStatement(DELETE_RSVP_SQL)) {
                    ps.setInt(1, viewer.getUserId());
                    ps.setInt(2, eventId);
                    ps.executeUpdate();
                }
                writeJson(resp, 200, Map.of("ok", true, "status", "NONE"));
                return;
            }
        }
        if (!RSVP_STATUSES.contains(status)) {
            sendError(resp, 400, "Status must be GOING, MAYBE, DECLINED or NONE.");
            return;
        }
        try (PreparedStatement ps = conn.prepareStatement(UPSERT_RSVP_SQL)) {
            ps.setInt(1, viewer.getUserId());
            ps.setInt(2, eventId);
            ps.setString(3, status);
            ps.executeUpdate();
        }
        writeJson(resp, 200, Map.of("ok", true, "status", status));
    }

    private void handlePostComment(Connection conn, User viewer, int eventId, JsonObject body,
                                   HttpServletResponse resp) throws SQLException, IOException {
        String text = UserServlet.getStr(body, "body");
        if (text == null || text.trim().isEmpty()) {
            sendError(resp, 400, "Comment body is required.");
            return;
        }
        if (text.trim().length() > MAX_COMMENT) {
            sendError(resp, 400, "Comments are limited to " + MAX_COMMENT + " characters.");
            return;
        }
        try (PreparedStatement ps = conn.prepareStatement(INSERT_COMMENT_SQL, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, eventId);
            ps.setInt(2, viewer.getUserId());
            ps.setString(3, text.trim());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                int commentId = keys.next() ? keys.getInt(1) : 0;
                writeJson(resp, 201, Map.of("ok", true, "comment_id", commentId));
            }
        }
    }

    private void handleInvite(Connection conn, User viewer, EventAccess.Level level, int eventId, JsonObject body,
                              HttpServletResponse resp) throws SQLException, IOException {
        if (level != EventAccess.Level.HOST && level != EventAccess.Level.ADMIN) {
            sendError(resp, 403, "Only the event host can invite people.");
            return;
        }
        String email = UserServlet.getStr(body, "email");
        User invitee = email == null ? null : ServiceRegistry.getGeneralUserService().findByEmail(email.trim());
        if (invitee == null) {
            sendError(resp, 404, "No registered account uses that email.");
            return;
        }
        if (invitee.getUserId() == viewer.getUserId()) {
            sendError(resp, 400, "You cannot invite yourself.");
            return;
        }
        if (ServiceRegistry.getGeneralUserService().getUserRsvp(invitee.getUserId(), eventId) != null) {
            sendError(resp, 409, "That person is already invited or attending.");
            return;
        }
        try (PreparedStatement ps = conn.prepareStatement(UPSERT_RSVP_SQL)) {
            ps.setInt(1, invitee.getUserId());
            ps.setInt(2, eventId);
            ps.setString(3, "INVITED");
            ps.executeUpdate();
        }
        AdminServlet.logAction(conn, viewer.getUserId(), "EVENT_INVITE", "event_id=" + eventId + ", invitee_id=" + invitee.getUserId());
        writeJson(resp, 201, Map.of("ok", true, "status", "INVITED",
                "display_name", EventAccess.displayName(invitee.getEmail())));
    }

    private static Integer intParam(String v) {
        try {
            return v == null ? null : Integer.valueOf(v.trim());
        } catch (NumberFormatException e) {
            return null;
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
