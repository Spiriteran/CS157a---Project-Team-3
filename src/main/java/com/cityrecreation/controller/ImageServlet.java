package com.cityrecreation.controller;

import com.cityrecreation.model.User;
import com.cityrecreation.sql.EventSql;
import com.cityrecreation.sql.ImageSql;
import com.cityrecreation.util.DatabaseUtil;
import com.google.gson.Gson;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Part;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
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
 * FR-27 / FR-07: images of events and comments, on the team-supplied image SQL (com.cityrecreation.sql.ImageSql).
 *
 * GET    /api/images?event_id=E    event images (N-04a) and, per comment, comment images (E-06 + N-04b)
 * GET    /api/images/{id}           the file itself (N-13 gives the owning event for the visibility check)
 * POST   /api/images?event_id=E [&comment_id=C]   multipart "file"; with comment_id the image belongs to
 *        that comment, which must be on event E (checked with E-06; no statement maps a comment id alone)
 * DELETE /api/images/{id}           uploader, event host, or admin (N-13, N-06)
 *
 * Visibility: every read goes through EventAccess, so a private event's images (and its comments' images)
 * answer 404 to anyone who cannot see the event, exactly like the event itself (FR07-f).
 *
 * Upload transaction (FR27-d): the file is validated and stored first (ImageStore), then one READ COMMITTED
 * transaction locks the parent row and counts its images (N-05a/N-05b), refuses at the cap, and inserts the
 * row (N-03). READ COMMITTED matters: under REPEATABLE READ the count could come from an older snapshot. A
 * refused or failed insert deletes the stored file; nothing is left on disk without a row.
 */
@WebServlet({"/api/images", "/api/images/*"})
@MultipartConfig(maxFileSize = ImageStore.MAX_BYTES, maxRequestSize = ImageStore.MAX_BYTES + 64 * 1024)
public class ImageServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private final Gson gson = new Gson();

    // ------------------------------------------------------------------ reads

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        User viewer = Authz.currentUser(req);
        Integer imageId = pathId(req);
        try {
            if (imageId != null) {
                serveFile(viewer, imageId, resp);
                return;
            }
            Integer eventId = intParam(req.getParameter("event_id"));
            if (eventId == null) { send(resp, 400, Map.of("error", "event_id is required.")); return; }
            if (EventAccess.of(viewer, eventId) == EventAccess.Level.NONE) {
                send(resp, 404, Map.of("error", "Event not found."));
                return;
            }
            try (Connection conn = DatabaseUtil.getConnection()) {
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("event_id", eventId);
                out.put("rows", list(conn, ImageSql.EVENT_IMAGES, eventId));                    // N-04a
                Map<String, Object> byComment = new LinkedHashMap<>();
                for (int commentId : commentIds(conn, eventId)) {                                  // E-06
                    List<Map<String, Object>> rows = list(conn, ImageSql.COMMENT_IMAGES, commentId); // N-04b
                    if (!rows.isEmpty()) byComment.put(String.valueOf(commentId), rows);
                }
                out.put("comments", byComment);
                out.put("max_per_event", ImageStore.MAX_PER_EVENT);
                out.put("max_per_comment", ImageStore.MAX_PER_COMMENT);
                send(resp, 200, out);
            }
        } catch (SQLException e) {
            send(resp, 500, Map.of("error", "Images could not be loaded."));
        }
    }

    private void serveFile(User viewer, int imageId, HttpServletResponse resp) throws SQLException, IOException {
        Map<String, Object> img;
        try (Connection conn = DatabaseUtil.getConnection()) {
            img = readImage(conn, imageId);                                                      // N-13
        }
        if (img == null || EventAccess.of(viewer, (Integer) img.get("owning_event_id")) == EventAccess.Level.NONE) {
            send(resp, 404, Map.of("error", "Image not found."));
            return;
        }
        Path file;
        try {
            file = ImageStore.resolve((String) img.get("file_path"));
        } catch (IOException e) {
            file = null;   // seed rows name files that were never uploaded
        }
        if (file == null || !Files.isRegularFile(file)) {
            send(resp, 404, Map.of("error", "The image file is missing."));
            return;
        }
        resp.setStatus(200);
        resp.setContentType(ImageStore.contentType(file.getFileName().toString()));
        resp.setHeader("X-Content-Type-Options", "nosniff");
        resp.setContentLengthLong(Files.size(file));
        Files.copy(file, resp.getOutputStream());
    }

    // ------------------------------------------------------------------ upload

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException, ServletException {
        // Form posts from the server-rendered events page carry the session's CSRF token and get a redirect back
        // (Post/Redirect/Get) instead of JSON: an upload form, or POST /api/images/{id} with action=delete.
        boolean form;
        try {
            form = req.getParameter(PageSupport.CSRF) != null;
        } catch (IllegalStateException tooBig) {                    // multipart larger than the configured limit
            if (String.valueOf(req.getHeader("Accept")).contains("text/html")) {
                PageSupport.redirect(req, resp, "events", "Images must be 5 MB or smaller.");
            } else {
                send(resp, 413, Map.of("error", "Images must be 5 MB or smaller."));
            }
            return;
        }
        if (form) {
            if (!PageSupport.csrfValid(req)) {
                resp.sendError(HttpServletResponse.SC_FORBIDDEN, "The form expired. Reload the page and try again.");
                return;
            }
            Integer eventId = intParam(req.getParameter("event_id"));
            req.setAttribute(FORM_BACK, eventId == null ? "events" : "events?open=" + eventId + "#event-card-" + eventId);
            if (pathId(req) != null) {
                if ("delete".equals(req.getParameter("action"))) doDelete(req, resp);
                else send(req, resp, 400, Map.of("error", "Unknown image action."));
                return;
            }
        } else if (pathId(req) != null) {
            send(resp, 405, Map.of("error", "Images are removed with an HTTP delete request."));
            return;
        }
        upload(req, resp);
    }

    private void upload(HttpServletRequest req, HttpServletResponse resp) throws IOException, ServletException {
        User me = Authz.currentUser(req);
        if (me == null) { send(req, resp, 401, Map.of("error", "Sign in to upload images.")); return; }
        if (!Authz.hasReservationRole(me)) {
            send(req, resp, 403, Map.of("error", "Uploading images needs a reservation account."));
            return;
        }
        Integer eventId = intParam(req.getParameter("event_id"));
        Integer commentId = intParam(req.getParameter("comment_id"));
        if (eventId == null) {
            send(req, resp, 400, Map.of("error", "event_id is required (with comment_id for a comment image)."));
            return;
        }
        try {
            // Who may attach: the event's host for event images; the comment's author for comment images.
            EventAccess.Level level = EventAccess.of(me, eventId);
            if (level == EventAccess.Level.NONE) { send(req, resp, 404, Map.of("error", "Event not found.")); return; }
            if (commentId == null) {
                if (level != EventAccess.Level.HOST) {
                    send(req, resp, 403, Map.of("error", "Only the event's host can add images to it."));
                    return;
                }
            } else {
                Integer author = commentAuthor(eventId, commentId);
                if (author == null) { send(req, resp, 404, Map.of("error", "Comment not found on this event.")); return; }
                if (author != me.getUserId()) {
                    send(req, resp, 403, Map.of("error", "You can add images only to your own comments."));
                    return;
                }
            }
            boolean forEvent = commentId == null;

            Part part;
            try {
                part = req.getPart("file");
            } catch (IllegalStateException tooBig) {
                send(req, resp, 413, Map.of("error", "Images must be 5 MB or smaller."));
                return;
            }
            if (part == null) { send(req, resp, 400, Map.of("error", "Choose an image file.")); return; }

            String name;
            try (InputStream in = part.getInputStream()) {
                name = ImageStore.save(in);                                 // validated, stored under a random name
            } catch (ReservationServlet.Refusal r) {
                send(req, resp, r.status, Map.of("error", r.getMessage()));
                return;
            }
            long size = Files.size(ImageStore.resolve(name));
            String type = ImageStore.contentType(name);

            try (Connection conn = DatabaseUtil.getConnection()) {
                conn.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
                conn.setAutoCommit(false);
                boolean stored = false;
                try {
                    int cap = forEvent ? ImageStore.MAX_PER_EVENT : ImageStore.MAX_PER_COMMENT;
                    Integer count = lockAndCount(conn, forEvent ? ImageSql.LOCK_COUNT_EVENT_IMAGES
                            : ImageSql.LOCK_COUNT_COMMENT_IMAGES, forEvent ? eventId : commentId);   // N-05a / N-05b
                    if (count == null) { conn.rollback(); send(req, resp, 404, Map.of("error", "The event or comment no longer exists.")); return; }
                    if (count >= cap) {
                        conn.rollback();
                        send(req, resp, 409, Map.of("error", (forEvent ? "An event" : "A comment")
                                + " can have at most " + cap + " images."));
                        return;
                    }
                    int imageId;
                    try (PreparedStatement ps = conn.prepareStatement(ImageSql.ADD_IMAGE,
                            java.sql.Statement.RETURN_GENERATED_KEYS)) {                             // N-03
                        ps.setInt(1, me.getUserId());
                        if (forEvent) ps.setInt(2, eventId); else ps.setNull(2, Types.INTEGER);   // XOR, as the CHECK requires
                        if (forEvent) ps.setNull(3, Types.INTEGER); else ps.setInt(3, commentId);
                        ps.setString(4, name);
                        ps.setString(5, type);
                        ps.setLong(6, size);
                        ps.executeUpdate();
                        try (ResultSet k = ps.getGeneratedKeys()) { k.next(); imageId = k.getInt(1); }
                    }
                    AdminServlet.logAction(conn, me.getUserId(), "UPLOAD_IMAGE", "image_id=" + imageId
                            + ", event_id=" + eventId + (forEvent ? "" : ", comment_id=" + commentId));
                    conn.commit();
                    stored = true;
                    send(req, resp, 201, Map.of("ok", true, "image_id", imageId, "event_id", eventId,
                            "url", "api/images/" + imageId));
                } catch (SQLException | RuntimeException e) {
                    conn.rollback();
                    throw e;
                } finally {
                    if (!stored) ImageStore.delete(name);
                }
            }
        } catch (SQLException e) {
            send(req, resp, 500, Map.of("error", "The image could not be saved."));
        }
    }

    // ------------------------------------------------------------------ delete

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        User me = Authz.currentUser(req);
        if (me == null) { send(req, resp, 401, Map.of("error", "Sign in first.")); return; }
        Integer imageId = pathId(req);
        if (imageId == null) { send(req, resp, 400, Map.of("error", "Image id is required.")); return; }
        try {
            String file;
            try (Connection conn = DatabaseUtil.getConnection()) {
                conn.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
                conn.setAutoCommit(false);
                try {
                    Map<String, Object> img = readImage(conn, imageId);                           // N-13
                    EventAccess.Level level = img == null ? EventAccess.Level.NONE
                            : EventAccess.of(me, (Integer) img.get("owning_event_id"));
                    if (level == EventAccess.Level.NONE) {
                        conn.rollback();
                        send(req, resp, 404, Map.of("error", "Image not found."));
                        return;
                    }
                    boolean mayDelete = (Integer) img.get("user_id") == me.getUserId()
                            || level == EventAccess.Level.HOST || level == EventAccess.Level.ADMIN;
                    if (!mayDelete) {
                        conn.rollback();
                        send(req, resp, 403, Map.of("error", "Only the uploader, the event's host or an admin can remove this image."));
                        return;
                    }
                    if (ReservationServlet.update(conn, ImageSql.DELETE_IMAGE, imageId) != 1) {      // N-06
                        conn.rollback();
                        send(req, resp, 404, Map.of("error", "Image not found."));
                        return;
                    }
                    AdminServlet.logAction(conn, me.getUserId(), "DELETE_IMAGE", "image_id=" + imageId);
                    conn.commit();
                    file = (String) img.get("file_path");
                } catch (SQLException | RuntimeException e) {
                    conn.rollback();
                    throw e;
                }
            }
            ImageStore.delete(file);                                         // only after the row is gone
            send(req, resp, 200, Map.of("ok", true));
        } catch (SQLException e) {
            send(req, resp, 500, Map.of("error", "The image could not be removed."));
        }
    }

    // ------------------------------------------------------------------ helpers (team SQL only)

    /** For the server-rendered event cards: {event: [...], comments: {commentId: [...]}} (N-04a, E-06, N-04b). */
    static Map<String, Object> imagesFor(int eventId) throws SQLException {
        try (Connection conn = DatabaseUtil.getConnection()) {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("event", list(conn, ImageSql.EVENT_IMAGES, eventId));
            Map<Integer, Object> byComment = new LinkedHashMap<>();
            for (int commentId : commentIds(conn, eventId)) byComment.put(commentId, list(conn, ImageSql.COMMENT_IMAGES, commentId));
            out.put("comments", byComment);
            return out;
        }
    }

    private static List<Map<String, Object>> list(Connection conn, String sql, int id) throws SQLException {
        List<Map<String, Object>> rows = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> r = new LinkedHashMap<>();
                    r.put("image_id", rs.getInt("image_id"));
                    r.put("user_id", rs.getInt("user_id"));
                    r.put("image_type", rs.getString("image_type"));
                    r.put("img_size", rs.getObject("img_size"));
                    r.put("url", "api/images/" + rs.getInt("image_id"));
                    rows.add(r);
                }
            }
        }
        return rows;
    }

    private static List<Integer> commentIds(Connection conn, int eventId) throws SQLException {
        List<Integer> ids = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(EventSql.LIST_COMMENTS)) {             // E-06
            ps.setInt(1, eventId);
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) ids.add(rs.getInt("comment_id")); }
        }
        return ids;
    }

    /** The author of comment C if it is on event E (E-06), else null. */
    private static Integer commentAuthor(int eventId, int commentId) throws SQLException {
        try (Connection conn = DatabaseUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(EventSql.LIST_COMMENTS)) {                 // E-06
            ps.setInt(1, eventId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) if (rs.getInt("comment_id") == commentId) return rs.getInt("user_id");
            }
        }
        return null;
    }

    private static Integer lockAndCount(Connection conn, String sql, int id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? rs.getInt("image_count") : null; }
        }
    }

    private static Map<String, Object> readImage(Connection conn, int imageId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(ImageSql.READ_IMAGE)) {                 // N-13
            ps.setInt(1, imageId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                Map<String, Object> r = new LinkedHashMap<>();
                r.put("image_id", rs.getInt("image_id"));
                r.put("user_id", rs.getInt("user_id"));
                r.put("file_path", rs.getString("file_path"));
                r.put("owning_event_id", rs.getInt("owning_event_id"));
                return r;
            }
        }
    }

    private static Integer pathId(HttpServletRequest req) {
        String p = req.getPathInfo();
        return p == null || p.length() < 2 ? null : intParam(p.substring(1));
    }

    private static Integer intParam(String v) {
        try {
            return v == null ? null : Integer.valueOf(v.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static final String FORM_BACK = "imageFormBack";

    /** JSON for API callers; for a form post (FORM_BACK set) a redirect back to the event card with the message. */
    private void send(HttpServletRequest req, HttpServletResponse resp, int status, Object payload) throws IOException {
        Object back = req.getAttribute(FORM_BACK);
        if (back == null) { send(resp, status, payload); return; }
        Object error = payload instanceof Map<?, ?> m ? m.get("error") : null;
        String message = error != null ? String.valueOf(error)
                : "delete".equalsIgnoreCase(req.getMethod()) || "delete".equals(req.getParameter("action")) ? "Image removed." : "Image added.";
        PageSupport.redirect(req, resp, String.valueOf(back), message);
    }

    private void send(HttpServletResponse resp, int status, Object payload) throws IOException {
        resp.setStatus(status);
        resp.setContentType("application/json; charset=UTF-8");
        resp.getWriter().write(gson.toJson(payload));
    }
}
