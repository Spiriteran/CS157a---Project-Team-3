package com.cityrecreation.controller;

import com.cityrecreation.sql.*;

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
    /** E-01 (team SQL): binds user_id, event_id, status. For RSVPs only; invitations use E-01i. */
    static final String UPSERT_RSVP_SQL = EventSql.SET_RSVP;
    /** E-02 (team SQL): created_time takes its column default (CURRENT_TIMESTAMP), as NOW() did before. */
    static final String INSERT_COMMENT_SQL = EventSql.ADD_COMMENT;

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

        try {
            send(resp, deleteComment(userId, commentId));
        } catch (SQLException e) {
            e.printStackTrace();
            sendError(resp, 500, "The comment could not be deleted.");
        }
    }

    /** Deletes the caller's own comment and its image rows in one transaction; another user's → 403. */
    static Outcome deleteComment(int userId, int commentId) throws SQLException {
        try (Connection conn = DatabaseUtil.getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement psImg = conn.prepareStatement(EventSql.DELETE_OWN_COMMENT_IMAGES)) { // E-03
                    psImg.setInt(1, commentId);
                    psImg.setInt(2, userId);
                    psImg.executeUpdate();
                }
                int deleted;
                try (PreparedStatement psDel = conn.prepareStatement(EventSql.DELETE_OWN_COMMENT)) {      // E-04
                    psDel.setInt(1, commentId);
                    psDel.setInt(2, userId);
                    deleted = psDel.executeUpdate();
                }
                conn.commit();
                return deleted == 0
                        ? Outcome.fail(403, "You can delete only your own comments.")
                        : Outcome.ok(200, Map.of("ok", true, "deleted", deleted));
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        }
    }

    private void handleGetParticipants(User viewer, EventAccess.Level level, int eventId, HttpServletResponse resp)
            throws SQLException, IOException {
        writeJson(resp, 200, participants(viewer, level, eventId));
    }

    /** Participants as the viewer may see them: {rows, my_status, access}. Emails only for host/admin. */
    static Map<String, Object> participants(User viewer, EventAccess.Level level, int eventId) throws SQLException {
        String sql = EventSql.LIST_PARTICIPANTS;                                                         // E-05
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
        return out;
    }

    private void handleGetComments(EventAccess.Level level, int eventId, HttpServletResponse resp)
            throws SQLException, IOException {
        writeJson(resp, 200, Map.of("rows", comments(level, eventId), "access", level.name()));
    }

    /** Comments of an event, oldest first; authors as display names (emails for admins only). */
    static List<Map<String, Object>> comments(EventAccess.Level level, int eventId) throws SQLException {
        String sql = EventSql.LIST_COMMENTS;                                                             // E-06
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
        return rows;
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
        writeJson(resp, 200, Map.of("rows", mine(viewer)));
    }

    /** Private events the viewer was invited to or joined, with my_status. */
    static List<Map<String, Object>> mine(User viewer) throws SQLException {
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
        return rows;
    }

    /** Result of a write: HTTP status, an error message (null on success) and the JSON payload. */
    record Outcome(int status, String error, Map<String, Object> payload) {
        static Outcome ok(int status, Map<String, Object> payload) { return new Outcome(status, null, payload); }
        static Outcome fail(int status, String error) { return new Outcome(status, error, null); }
        boolean ok() { return error == null; }
    }

    private void send(HttpServletResponse resp, Outcome o) throws IOException {
        if (o.ok()) writeJson(resp, o.status(), o.payload()); else sendError(resp, o.status(), o.error());
    }

    private void handleRsvp(Connection conn, User viewer, EventAccess.Level level, int eventId, JsonObject body,
                            HttpServletResponse resp) throws SQLException, IOException {
        send(resp, rsvp(conn, viewer, level, eventId, UserServlet.getStr(body, "status")));
    }

    /** RSVP GOING / MAYBE / DECLINED, or NONE to leave (a private event keeps it as DECLINED). */
    static Outcome rsvp(Connection conn, User viewer, EventAccess.Level level, int eventId, String status)
            throws SQLException {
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
                return Outcome.ok(200, Map.of("ok", true, "status", "NONE"));
            }
        }
        if (!RSVP_STATUSES.contains(status)) {
            return Outcome.fail(400, "Status must be GOING, MAYBE, DECLINED or NONE.");
        }
        try (PreparedStatement ps = conn.prepareStatement(UPSERT_RSVP_SQL)) {
            ps.setInt(1, viewer.getUserId());
            ps.setInt(2, eventId);
            ps.setString(3, status);
            ps.executeUpdate();
        }
        return Outcome.ok(200, Map.of("ok", true, "status", status));
    }

    private void handlePostComment(Connection conn, User viewer, int eventId, JsonObject body,
                                   HttpServletResponse resp) throws SQLException, IOException {
        send(resp, postComment(conn, viewer, eventId, UserServlet.getStr(body, "body")));
    }

    /** Adds a comment (1-2000 characters after trimming). The caller has checked event access. */
    static Outcome postComment(Connection conn, User viewer, int eventId, String text) throws SQLException {
        if (text == null || text.trim().isEmpty()) {
            return Outcome.fail(400, "Comment body is required.");
        }
        if (text.trim().length() > MAX_COMMENT) {
            return Outcome.fail(400, "Comments are limited to " + MAX_COMMENT + " characters.");
        }
        try (PreparedStatement ps = conn.prepareStatement(INSERT_COMMENT_SQL, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, eventId);
            ps.setInt(2, viewer.getUserId());
            ps.setString(3, text.trim());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                int commentId = keys.next() ? keys.getInt(1) : 0;
                return Outcome.ok(201, Map.of("ok", true, "comment_id", commentId));
            }
        }
    }

    private void handleInvite(Connection conn, User viewer, EventAccess.Level level, int eventId, JsonObject body,
                              HttpServletResponse resp) throws SQLException, IOException {
        send(resp, invite(conn, viewer, level, eventId, UserServlet.getStr(body, "email")));
    }

    /** Host or admin invites a registered account by e-mail (E-01i). Shared by this JSON route and the
     *  server-rendered My Events page. */
    static Outcome invite(Connection conn, User viewer, EventAccess.Level level, int eventId, String email)
            throws SQLException {
        if (level != EventAccess.Level.HOST && level != EventAccess.Level.ADMIN) {
            return Outcome.fail(403, "Only the event host can invite people.");
        }
        User invitee = email == null ? null : ServiceRegistry.getGeneralUserService().findByEmail(email.trim());
        if (invitee == null) {
            return Outcome.fail(404, "No registered account uses that email.");
        }
        if (invitee.getUserId() == viewer.getUserId()) {
            return Outcome.fail(400, "You cannot invite yourself.");
        }
        if (ServiceRegistry.getGeneralUserService().getUserRsvp(invitee.getUserId(), eventId) != null) {
            return Outcome.fail(409, "That person is already invited or attending.");
        }
        // E-01i (team SQL): adds INVITED only if the pair does not exist, so an RSVP given in the meantime is
        // never overwritten. The invitee and the event were confirmed to exist above. INSERT IGNORE still turns
        // any error into "0 rows", so a 0 is classified by the warning MySQL records for it (B-NEW-2): 1062 =
        // the pair exists (409); 1452 = the event or account disappeared in between (404); anything else = 500.
        int added;
        java.util.Set<Integer> ignored = new java.util.HashSet<>();
        try (PreparedStatement ps = conn.prepareStatement(EventSql.INVITE)) {
            ps.setInt(1, invitee.getUserId());
            ps.setInt(2, eventId);
            added = ps.executeUpdate();
            for (java.sql.SQLWarning w = ps.getWarnings(); w != null; w = w.getNextWarning()) ignored.add(w.getErrorCode());
        }
        if (added == 0) {
            if (ignored.contains(1452)) {
                return Outcome.fail(404, "The event or the invited account no longer exists.");
            } else if (ignored.isEmpty() || ignored.contains(1062)) {
                return Outcome.fail(409, "That person is already invited or attending.");
            }
            return Outcome.fail(500, "The invitation could not be saved (MySQL warning " + ignored + ").");
        }
        AdminServlet.logAction(conn, viewer.getUserId(), "EVENT_INVITE", "event_id=" + eventId + ", invitee_id=" + invitee.getUserId());
        return Outcome.ok(201, Map.of("ok", true, "status", "INVITED",
                "display_name", EventAccess.displayName(invitee.getEmail())));
    }

    static Integer intParam(String v) {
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
