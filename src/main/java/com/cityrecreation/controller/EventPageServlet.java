package com.cityrecreation.controller;

import com.cityrecreation.model.User;
import com.cityrecreation.util.DatabaseUtil;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Events page rendered on the server (Servlet/JSP migration, phase M1).
 *
 * GET /events: public events (FR-4), plus the private events the viewer was invited to, each with
 * RSVP counts, the viewer's own RSVP and the discussion. Access is decided per event by
 * {@link EventAccess}, exactly as the JSON routes do.
 *
 * POST /events (form, CSRF token required, then Post/Redirect/Get):
 *   action=rsvp            event_id, status (GOING|MAYBE|DECLINED|NONE)
 *   action=comment         event_id, body
 *   action=delete-comment  event_id, comment_id   (own comment only)
 *
 * All reads and writes go through EventServlet's existing methods; their statements are unchanged
 * (E-01, E-02, E-03/E-04, E-05, E-06 in the human SQL packet). Contains no SQL.
 */
@WebServlet("/events")
public class EventPageServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    @SuppressWarnings("unchecked")
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User viewer = Authz.currentUser(req);
        try {
            List<Map<String, Object>> events = new ArrayList<>();
            for (Map<String, Object> row : (List<Map<String, Object>>) FunctionalRequirementServlet
                    .runQuery(FunctionalRequirementServlet.SQL_FR4, new Object[0]).get("rows")) {
                events.add(card(viewer, row));
            }
            List<Map<String, Object>> invites = new ArrayList<>();
            if (viewer != null) {
                for (Map<String, Object> row : EventServlet.mine(viewer)) invites.add(card(viewer, row));
            }
            req.setAttribute("events", events);
            req.setAttribute("invites", invites);
            req.setAttribute("openEvent", req.getParameter("open"));
        } catch (Exception e) {
            e.printStackTrace();
            resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            req.setAttribute("error", "Events could not be loaded right now.");
        }
        PageSupport.render(req, resp, "events");
    }

    /** One event card: the event's fields plus RSVP counts, the viewer's RSVP and the comments. */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> card(User viewer, Map<String, Object> row) throws SQLException {
        Map<String, Object> e = new LinkedHashMap<>(row);
        int eventId = Integer.parseInt(String.valueOf(row.get("event_id")));
        EventAccess.Level level = viewer == null ? EventAccess.Level.PUBLIC : EventAccess.of(viewer, eventId);
        if (level == EventAccess.Level.NONE) level = EventAccess.Level.PUBLIC;   // listed by FR-4 itself

        Map<String, Object> people = EventServlet.participants(viewer, level, eventId);
        int going = 0, maybe = 0;
        for (Map<String, Object> p : (List<Map<String, Object>>) people.get("rows")) {
            if ("GOING".equals(p.get("status"))) going++;
            if ("MAYBE".equals(p.get("status"))) maybe++;
        }
        e.put("going", going);
        e.put("maybe", maybe);
        e.put("my_status", people.get("my_status"));

        List<Map<String, Object>> comments = EventServlet.comments(level, eventId);
        for (Map<String, Object> c : comments) {
            c.put("when", PageSupport.when(String.valueOf(c.get("created_time"))));
            c.put("mine", viewer != null && Integer.valueOf(viewer.getUserId()).equals(c.get("user_id")));
        }
        e.put("comments", comments);

        // FR-27: images of the event and of each comment (ImageServlet, team image SQL). Upload and remove
        // go to /api/images; the card only decides which controls to show (the servlet re-checks everything).
        Map<String, Object> images = ImageServlet.imagesFor(eventId);
        e.put("images", images.get("event"));
        Map<Integer, Object> byComment = (Map<Integer, Object>) images.get("comments");
        for (Map<String, Object> c : comments) c.put("images", byComment.get((Integer) c.get("comment_id")));
        e.put("is_host", level == EventAccess.Level.HOST);
        e.put("is_admin", level == EventAccess.Level.ADMIN);
        e.put("can_upload", viewer != null && Authz.hasReservationRole(viewer));
        e.put("max_event_images", ImageStore.MAX_PER_EVENT);
        e.put("max_comment_images", ImageStore.MAX_PER_COMMENT);

        Object start = row.get("start_time");
        if (start != null) {
            String iso = String.valueOf(start).replace(' ', 'T');
            e.put("mon", monthAbbr(iso));
            e.put("day", iso.length() >= 10 ? String.valueOf(Integer.parseInt(iso.substring(8, 10))) : "");
            e.put("from", PageSupport.when(String.valueOf(start)));
            e.put("to", PageSupport.when(String.valueOf(row.get("end_time"))));
        }
        return e;
    }

    private static String monthAbbr(String iso) {
        try {
            int m = Integer.parseInt(iso.substring(5, 7));
            return new String[]{"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"}[m - 1];
        } catch (RuntimeException ex) {
            return "";
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        User viewer = Authz.currentUser(req);
        if (viewer == null) {
            PageSupport.redirect(req, resp, "login.html?next=events", null);
            return;
        }
        if (!PageSupport.csrfValid(req)) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "The form expired. Reload the page and try again.");
            return;
        }
        String action = req.getParameter("action");
        Integer eventId = EventServlet.intParam(req.getParameter("event_id"));
        if (eventId == null) {
            PageSupport.redirect(req, resp, "events", "Choose an event first.");
            return;
        }
        String back = "events?open=" + eventId + "#event-card-" + eventId;
        try {
            EventAccess.Level level = EventAccess.of(viewer, eventId);
            if (level == EventAccess.Level.NONE) {
                PageSupport.redirect(req, resp, "events", "Event not found.");
                return;
            }
            EventServlet.Outcome result;
            if ("rsvp".equals(action)) {
                try (Connection conn = DatabaseUtil.getConnection()) {
                    result = EventServlet.rsvp(conn, viewer, level, eventId, req.getParameter("status"));
                }
                back = "events#event-card-" + eventId;
            } else if ("comment".equals(action)) {
                try (Connection conn = DatabaseUtil.getConnection()) {
                    result = EventServlet.postComment(conn, viewer, eventId, req.getParameter("body"));
                }
            } else if ("delete-comment".equals(action)) {
                Integer commentId = EventServlet.intParam(req.getParameter("comment_id"));
                result = commentId == null ? EventServlet.Outcome.fail(400, "comment_id is required.")
                                           : EventServlet.deleteComment(viewer.getUserId(), commentId);
            } else {
                result = EventServlet.Outcome.fail(400, "Unknown action.");
            }
            PageSupport.redirect(req, resp, back, result.ok() ? null : result.error());
        } catch (SQLException e) {
            e.printStackTrace();
            PageSupport.redirect(req, resp, back, "The change could not be saved.");
        }
    }
}
