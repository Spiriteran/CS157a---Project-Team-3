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
 * My Events rendered on the server (Servlet/JSP migration, FR-26).
 *
 * Mapped to the old address /my-events.html. GET lists the user's confirmed reservations with their event
 * (MyEventsServlet.queryReservations) and, for each event, the host's guest list (EventServlet.participants,
 * E-05). POST handles three CSRF-checked forms, each followed by a redirect back (Post/Redirect/Get):
 * create and update an event (MyEventsServlet.create/update) and invite by e-mail (EventServlet.invite,
 * E-01i). The JSON route /api/my-events stays for other callers. Contains no SQL.
 */
@WebServlet("/my-events.html")
public class MyEventsPageServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final String PAGE = "my-events.html";

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User viewer = Authz.currentUser(req);
        if (viewer == null) {
            PageSupport.redirect(req, resp, "login.html?next=" + PAGE, null);
            return;
        }
        try {
            List<Map<String, Object>> rows = new ArrayList<>();
            for (Map<String, String> r : MyEventsServlet.queryReservations(viewer.getUserId())) {
                Map<String, Object> row = new LinkedHashMap<>(r);
                row.put("from", PageSupport.when(r.get("start_time")));
                row.put("to", PageSupport.when(r.get("end_time")));
                Integer eventId = EventServlet.intParam(r.get("event_id"));
                if (eventId != null) {
                    EventAccess.Level level = EventAccess.of(viewer, eventId);
                    row.put("guests", EventServlet.participants(viewer, level, eventId).get("rows"));
                }
                rows.add(row);
            }
            req.setAttribute("rows", rows);
        } catch (SQLException e) {
            e.printStackTrace();
            resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            req.setAttribute("error", "Your events could not be loaded.");
        }
        PageSupport.render(req, resp, "my-events");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        User viewer = Authz.currentUser(req);
        if (viewer == null) {
            PageSupport.redirect(req, resp, "login.html?next=" + PAGE, null);
            return;
        }
        if (!PageSupport.csrfValid(req)) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "The form expired. Reload the page and try again.");
            return;
        }
        String action = req.getParameter("action");
        String back = PAGE;
        String message;
        try {
            if ("create".equals(action) || "update".equals(action)) {
                Map<String, String> in = new LinkedHashMap<>();
                for (String k : new String[]{"reservationId", "eventId", "title", "description", "visibility"}) {
                    String v = req.getParameter(k);
                    if (v != null) in.put(k, v);
                }
                if ("create".equals(action)) MyEventsServlet.create(viewer.getUserId(), in);
                else MyEventsServlet.update(viewer.getUserId(), in);
                message = "Event saved.";
            } else if ("invite".equals(action)) {
                Integer eventId = EventServlet.intParam(req.getParameter("event_id"));
                if (eventId == null) {
                    message = "Choose an event first.";
                } else {
                    back = PAGE + "#my-event-" + eventId;
                    EventAccess.Level level = EventAccess.of(viewer, eventId);
                    if (level == EventAccess.Level.NONE) {
                        message = "Event not found.";
                    } else {
                        EventServlet.Outcome o;
                        try (Connection conn = DatabaseUtil.getConnection()) {
                            o = EventServlet.invite(conn, viewer, level, eventId, req.getParameter("email"));
                        }
                        message = o.ok() ? "Invited " + o.payload().get("display_name") + "." : o.error();
                    }
                }
            } else {
                message = "Unknown action.";
            }
        } catch (NumberFormatException e) {
            message = "The selected reservation is invalid.";
        } catch (SQLException e) {
            e.printStackTrace();
            message = "That reservation cannot be used for this event.";
        }
        PageSupport.redirect(req, resp, back, message);
    }
}
