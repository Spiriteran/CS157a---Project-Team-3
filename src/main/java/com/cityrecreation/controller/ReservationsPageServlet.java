package com.cityrecreation.controller;

import com.cityrecreation.model.User;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reservations page rendered on the server (Servlet/JSP migration, FR-20..FR-25).
 *
 * Mapped to the old address /reservations.html. GET shows the reservable spaces (FR-5 read, OPEN_PLAY left out
 * as before), the chosen space's bookable slots (B-04), a confirm panel for a hold just placed, and the user's
 * reservation history with move and cancel forms. All changes are CSRF-checked form posts that call
 * BookingServlet.act, the same code and transactions as POST /api/booking, then redirect back
 * (Post/Redirect/Get). Contains no SQL.
 */
@WebServlet("/reservations.html")
public class ReservationsPageServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final String PAGE = "reservations.html";

    @Override
    @SuppressWarnings("unchecked")
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User viewer = Authz.currentUser(req);
        if (viewer == null) {
            PageSupport.redirect(req, resp, "login.html?next=" + PAGE, null);
            return;
        }
        try {
            List<Map<String, Object>> spaces = new ArrayList<>();
            for (Map<String, Object> r : (List<Map<String, Object>>) FunctionalRequirementServlet
                    .runQuery(FunctionalRequirementServlet.SQL_FR5, new Object[]{}).get("rows")) {
                // Walk-in spaces cannot be reserved, so they are not offered here.
                if (SpaceAccess.truthy(r.get("is_reservable"))) spaces.add(r);
            }
            req.setAttribute("spaces", spaces);
            // FR17-c: no booking controls for general users (as on availability.html); the server still refuses.
            req.setAttribute("canBook", Authz.hasReservationRole(viewer));

            String spaceId = param(req, "space_id");
            if (spaceId == null && !spaces.isEmpty()) spaceId = String.valueOf(spaces.get(0).get("space_id"));
            req.setAttribute("spaceId", spaceId);
            if (spaceId != null) req.setAttribute("slots", slots(spaceId, null));

            String held = param(req, "held");
            if (held != null && EventServlet.intParam(held) != null) {
                req.setAttribute("heldLock", held);
                req.setAttribute("heldSlot", findSlot(spaceId, param(req, "slot")));
            }
            if (param(req, "needs_setup") != null) req.setAttribute("needsSetup", true);

            Integer editId = EventServlet.intParam(param(req, "edit"));
            LocalDateTime now = LocalDateTime.now();
            List<Map<String, Object>> reservations = new ArrayList<>();
            for (Map<String, String> r : BookingServlet.queryReservations(viewer.getUserId())) {
                Map<String, Object> row = new LinkedHashMap<>(r);
                row.put("from", PageSupport.when(r.get("start_time")));
                row.put("to", PageSupport.when(r.get("end_time")));
                // Display only: decides whether to offer Edit. The move itself is checked by B-02 (database clock).
                row.put("upcoming", isAfter(r.get("start_time"), now));
                if (editId != null && editId.toString().equals(r.get("reservation_id"))) {
                    String editSpace = param(req, "edit_space");
                    if (editSpace == null) editSpace = spaceOf(spaces, r.get("space_name"), r.get("facility_name"));
                    String editDate = param(req, "edit_date");
                    row.put("editing", true);
                    row.put("edit_space", editSpace);
                    row.put("edit_date", editDate == null ? "" : editDate);
                    row.put("edit_slots", editSpace == null ? List.of() : slots(editSpace, editDate));
                }
                reservations.add(row);
            }
            req.setAttribute("reservations", reservations);
        } catch (Exception e) {
            e.printStackTrace();
            resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            req.setAttribute("error", "Reservations could not be loaded.");
        }
        PageSupport.render(req, resp, "reservations");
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
        Map<String, String> in = new LinkedHashMap<>();
        for (String k : new String[]{"action", "slotId", "spaceId", "lockId", "reservationId"}) {
            String v = req.getParameter(k);
            if (v != null) in.put(k, v);
        }
        BookingServlet.Reply reply = BookingServlet.act(in, viewer.getUserId(), Authz.hasReservationRole(viewer));
        String space = in.get("spaceId") == null ? "" : "space_id=" + enc(in.get("spaceId"));
        String back = PAGE + (space.isEmpty() ? "" : "?" + space);
        if ("lock".equals(in.get("action"))) {
            if (reply.ok()) {
                back = PAGE + "?" + space + "&held=" + reply.payload.get("lockId") + "&slot=" + enc(in.get("slotId")) + "#held";
            } else if (reply.status == 403) {
                back = PAGE + "?" + space + "&needs_setup=1";
            }
        } else if ("confirm".equals(in.get("action")) && reply.status == 403) {
            // The hold is still live (for example a fee without billing details), so keep its Confirm button.
            back = PAGE + "?" + space + "&held=" + enc(in.get("lockId")) + "#held";
        }
        PageSupport.redirect(req, resp, back, reply.message());
    }

    private static List<Map<String, Object>> slots(String spaceId, String day) throws java.sql.SQLException {
        Integer id = EventServlet.intParam(spaceId);
        List<Map<String, Object>> out = new ArrayList<>();
        if (id == null) return out;
        for (Map<String, String> s : BookingServlet.querySlots(id)) {                                        // B-04
            if (day != null && !day.isEmpty() && !String.valueOf(s.get("start_time")).startsWith(day)) continue;
            Map<String, Object> row = new LinkedHashMap<>(s);
            row.put("from", PageSupport.when(s.get("start_time")));
            row.put("to", PageSupport.when(s.get("end_time")));
            out.add(row);
        }
        return out;
    }

    private static Map<String, Object> findSlot(String spaceId, String slotId) throws java.sql.SQLException {
        if (spaceId == null || slotId == null) return null;
        for (Map<String, Object> s : slots(spaceId, null)) if (slotId.equals(String.valueOf(s.get("slot_id")))) return s;
        return null;   // held slots are hidden by B-04; the panel then shows no time
    }

    /** The reservation list carries names, not the space id: match them against the reservable spaces. */
    private static String spaceOf(List<Map<String, Object>> spaces, String spaceName, String facilityName) {
        for (Map<String, Object> s : spaces) {
            if (String.valueOf(s.get("space_name")).equals(spaceName) && String.valueOf(s.get("facility_name")).equals(facilityName)) {
                return String.valueOf(s.get("space_id"));
            }
        }
        return spaces.isEmpty() ? null : String.valueOf(spaces.get(0).get("space_id"));
    }

    private static boolean isAfter(String raw, LocalDateTime now) {
        try {
            String iso = raw.trim().replace(' ', 'T');
            return LocalDateTime.parse(iso.length() > 19 ? iso.substring(0, 19) : iso).isAfter(now);
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static String param(HttpServletRequest req, String name) {
        String v = req.getParameter(name);
        return v == null || v.trim().isEmpty() ? null : v.trim();
    }

    private static String enc(String v) { return URLEncoder.encode(v == null ? "" : v, StandardCharsets.UTF_8); }
}
