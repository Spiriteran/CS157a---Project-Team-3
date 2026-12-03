package com.cityrecreation.controller;

import com.cityrecreation.model.User;
import com.cityrecreation.service.ServiceRegistry;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;

/**
 * Decides what a viewer may see of one event. Built only from existing queries:
 * FR-4 (public events with a confirmed reservation), MyEventsServlet.queryReservations
 * (the viewer's own confirmed reservations and their events), AdminConsoleServlet.ALL_EVENTS_SQL
 * and JdbcGeneralUserService.getUserRsvp (an EVENT_PARTICIPANT row, including INVITED).
 */
final class EventAccess {

    enum Level { NONE, PUBLIC, PARTICIPANT, ADMIN, HOST }

    private EventAccess() { }

    static Level of(User viewer, int eventId) throws SQLException {
        Level level = Level.NONE;
        if (containsEvent(rows(FunctionalRequirementServlet.SQL_FR4), eventId)) level = Level.PUBLIC;
        if (viewer == null) return level;

        for (Map<String, String> r : MyEventsServlet.queryReservations(viewer.getUserId())) {
            if (String.valueOf(eventId).equals(r.get("event_id"))) return Level.HOST;
        }
        Map<String, String> event = find(eventId);
        if (event == null) return Level.NONE;
        if (Authz.isAdmin(viewer)) return Level.ADMIN;
        if (ServiceRegistry.getGeneralUserService().getUserRsvp(viewer.getUserId(), eventId) != null
                && level == Level.NONE) {
            return Level.PARTICIPANT;
        }
        return level;
    }

    /** The event row (event_id, title, description, visibility) or null. */
    static Map<String, String> find(int eventId) throws SQLException {
        for (Map<String, String> r : AdminConsoleServlet.query(AdminConsoleServlet.ALL_EVENTS_SQL)) {
            if (String.valueOf(eventId).equals(r.get("event_id"))) return r;
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> rows(String sql) throws SQLException {
        return (List<Map<String, Object>>) FunctionalRequirementServlet.runQuery(sql, new Object[0]).get("rows");
    }

    private static boolean containsEvent(List<Map<String, Object>> rows, int eventId) {
        for (Map<String, Object> r : rows) {
            if (String.valueOf(eventId).equals(String.valueOf(r.get("event_id")))) return true;
        }
        return false;
    }

    /** "jane" for "jane@example.com": enough to tell people apart without publishing addresses. */
    static String displayName(String email) {
        if (email == null) return "";
        int at = email.indexOf('@');
        return at > 0 ? email.substring(0, at) : email;
    }
}
