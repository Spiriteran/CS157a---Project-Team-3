package com.cityrecreation.controller;

import com.cityrecreation.model.User;
import com.cityrecreation.service.ServiceRegistry;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * Authorization helpers. The database is the source of truth for a user's role:
 * every check reloads the account through the existing user lookup, so a role
 * changed by an administrator (or by the reservation upgrade) takes effect on the
 * next request instead of when the session expires.
 */
final class Authz {

    static final String GENERAL = "GENERAL_USER";
    static final String RESERVATION = "RESERVATION_USER";
    static final String ADMIN = "ADMIN";

    private Authz() { }

    /** The signed-in account as stored now, or null for guests and deleted accounts. */
    static User currentUser(HttpServletRequest req) {
        Integer userId = UserServlet.getSessionUserId(req);
        if (userId == null) return null;
        User user = ServiceRegistry.getGeneralUserService().findById(userId);
        if (user == null) return null;
        if (!user.isActive()) {   // D-19: an open session of a deactivated account ends on its next request
            HttpSession stale = req.getSession(false);
            if (stale != null) stale.invalidate();
            return null;
        }
        HttpSession session = req.getSession(false);
        Object signedInAs = session == null ? null : session.getAttribute("email");
        if (signedInAs != null && !user.getEmail().equalsIgnoreCase(String.valueOf(signedInAs))) {
            session.invalidate();   // the sign-in email changed: sign in again and verify the new one
            return null;
        }
        if (session != null && !user.getRoleName().equals(session.getAttribute("role"))) {
            // keep the session aliases in step with the database for older readers
            UserServlet.setSessionUser(session, user.getUserId(), user.getEmail(), user.getRoleName());
        }
        return user;
    }

    static boolean isAdmin(User user) {
        return user != null && ADMIN.equals(user.getRoleName());
    }

    /** Role gate for booking routes. Eligibility (2FA, billing, payment) is checked separately. */
    static boolean hasReservationRole(User user) {
        return user != null && (RESERVATION.equals(user.getRoleName()) || ADMIN.equals(user.getRoleName()));
    }
}
