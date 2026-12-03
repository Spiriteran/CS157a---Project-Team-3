package com.cityrecreation.controller;

import com.cityrecreation.model.User;
import com.google.gson.Gson;

import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Map;

/**
 * /api/images — upload and list images for events and comments.
 *
 * BLOCKED_SQL (handoff H-14): the repository has no human-written statements to insert, list,
 * count or delete IMAGE rows, and this project's rule is that SQL is written by people. Until
 * those exist, every request is authorised as far as possible (sign-in, reservation role,
 * event visibility) and then answered with 501, so the page can show the feature as pending.
 * ImageStore already implements the file side (type sniffing, 5 MB limit, random names,
 * storage outside the WAR, path checks, cleanup) for when the statements arrive.
 */
@WebServlet("/api/images")
@MultipartConfig(maxFileSize = ImageStore.MAX_BYTES, maxRequestSize = ImageStore.MAX_BYTES + 64 * 1024)
public class ImageServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final String PENDING =
            "Image uploads are waiting on database statements from the team (handoff H-14).";
    private final Gson gson = new Gson();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Integer eventId = intParam(req.getParameter("event_id"));
        if (eventId == null) { send(resp, 400, Map.of("error", "event_id is required.")); return; }
        try {
            if (EventAccess.of(Authz.currentUser(req), eventId) == EventAccess.Level.NONE) {
                send(resp, 404, Map.of("error", "Event not found."));
                return;
            }
        } catch (SQLException e) {
            send(resp, 500, Map.of("error", "Images could not be loaded."));
            return;
        }
        send(resp, 501, Map.of("error", PENDING, "status", "BLOCKED_SQL", "rows", new Object[0]));
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        User me = Authz.currentUser(req);
        if (me == null) { send(resp, 401, Map.of("error", "Sign in to upload images.")); return; }
        if (!Authz.hasReservationRole(me)) {
            send(resp, 403, Map.of("error", "Uploading images needs a reservation account."));
            return;
        }
        Integer eventId = intParam(req.getParameter("event_id"));
        Integer commentId = intParam(req.getParameter("comment_id"));
        if ((eventId == null) == (commentId == null)) {
            send(resp, 400, Map.of("error", "Give exactly one of event_id or comment_id."));
            return;
        }
        send(resp, 501, Map.of("error", PENDING, "status", "BLOCKED_SQL"));
    }

    private static Integer intParam(String v) {
        try {
            return v == null ? null : Integer.valueOf(v.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void send(HttpServletResponse resp, int status, Object payload) throws IOException {
        resp.setStatus(status);
        resp.setContentType("application/json; charset=UTF-8");
        resp.getWriter().write(gson.toJson(payload));
    }
}
