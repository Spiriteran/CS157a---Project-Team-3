package com.cityrecreation.controller;

import com.google.gson.Gson;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

/**
 * "Search by Space": GET /api/spaces/search?q=&city=&type=&available=1&date=YYYY-MM-DD
 *
 * Filtering happens in Java over the results of existing queries (no new SQL):
 * FR-5 lists every active space with its city and access mode, FR-2 adds the space type,
 * and the booking page's slot list (BookingServlet.querySlots, B-04) gives the open slots.
 * Name matching is a case-insensitive "contains". The availability filter keeps spaces with
 * at least one future slot that is AVAILABLE (not held, booked, closed or open play), on the
 * chosen date when one is given.
 */
@WebServlet("/api/spaces/search")
public class SpaceSearchServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final Gson gson = new Gson();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json; charset=UTF-8");
        String q = trim(req.getParameter("q"));
        String city = trim(req.getParameter("city"));
        String type = trim(req.getParameter("type"));
        String access = trim(req.getParameter("access"));     // "", free or paid
        String booking = trim(req.getParameter("booking"));   // "", none, free or paid
        boolean availableOnly = "1".equals(req.getParameter("available")) || "true".equals(req.getParameter("available"));
        LocalDate date = null;
        if (!trim(req.getParameter("date")).isEmpty()) {
            try {
                date = LocalDate.parse(trim(req.getParameter("date")));
            } catch (DateTimeParseException e) {
                send(resp, 400, Map.of("error", "date must look like 2026-12-10."));
                return;
            }
        }
        try {
            List<Map<String, Object>> results = new ArrayList<>();
            TreeSet<String> cities = new TreeSet<>();
            TreeSet<String> types = new TreeSet<>();
            for (Map<String, Object> s : rows(FunctionalRequirementServlet.SQL_FR5, new Object[0])) {
                int spaceId = Integer.parseInt(String.valueOf(s.get("space_id")));
                String spaceType = String.valueOf(s.get("space_type"));
                String cityName = String.valueOf(s.get("city_name"));
                cities.add(cityName);
                types.add(spaceType);

                if (!q.isEmpty() && !String.valueOf(s.get("space_name")).toLowerCase(Locale.ROOT)
                        .contains(q.toLowerCase(Locale.ROOT))) continue;
                if (!city.isEmpty() && !cityName.equalsIgnoreCase(city)) continue;
                if (!type.isEmpty() && !spaceType.equalsIgnoreCase(type)) continue;

                // Open = what the booking page would offer: BookingServlet.querySlots (B-04) lists only
                // future AVAILABLE slots with no confirmed reservation and no live hold, in an active
                // space and facility. Walk-in spaces have no bookable slots by policy.
                boolean reservable = SpaceAccess.truthy(s.get("is_reservable"));
                boolean paidAccess = SpaceAccess.paid(s.get("access_fee"));
                if (("free".equals(access) && paidAccess) || ("paid".equals(access) && !paidAccess)) continue;
                String bookingKind = !reservable ? "none" : SpaceAccess.paid(s.get("reservation_fee")) ? "paid" : "free";
                if (!booking.isEmpty() && !booking.equals(bookingKind)) continue;
                int open = 0;
                String nextOpen = null;
                if (reservable) {
                    for (Map<String, String> slot : BookingServlet.querySlots(spaceId)) {
                        LocalDateTime start = parse(slot.get("start_time"));
                        // B-21: "future" is decided by the database clock only (B-04's start_time > NOW()),
                        // the same clock the hold and confirm statements use; no second JVM clock check.
                        if (start == null) continue;
                        if (date != null && !start.toLocalDate().equals(date)) continue;
                        open++;
                        if (nextOpen == null) nextOpen = String.valueOf(slot.get("start_time"));
                    }
                }
                if (availableOnly && (open == 0 || !reservable)) continue;

                Map<String, Object> row = new LinkedHashMap<>(s);
                row.put("space_type", spaceType);
                row.put("open_slots", open);
                row.put("next_open", nextOpen);
                row.put("reservable", reservable);
                results.add(row);
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("rows", results);
            out.put("cities", cities);
            out.put("types", types);
            send(resp, 200, out);
        } catch (SQLException e) {
            e.printStackTrace();
            send(resp, 500, Map.of("error", "Search is unavailable right now."));
        }
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> rows(String sql, Object[] params) throws SQLException {
        return (List<Map<String, Object>>) FunctionalRequirementServlet.runQuery(sql, params).get("rows");
    }

    private static LocalDateTime parse(Object v) {
        if (v == null) return null;
        String s = String.valueOf(v);
        if (s.length() >= 19) s = s.substring(0, 19);
        s = s.replace('T', ' ');
        try {
            return LocalDateTime.parse(s, TS);
        } catch (DateTimeParseException e) {
            try {
                return LocalDateTime.parse(s.length() == 16 ? s + ":00" : s, TS);
            } catch (DateTimeParseException e2) {
                return null;
            }
        }
    }

    private static String trim(String v) {
        return v == null ? "" : v.trim();
    }

    private void send(HttpServletResponse resp, int status, Object payload) throws IOException {
        resp.setStatus(status);
        resp.getWriter().write(gson.toJson(payload));
    }
}
