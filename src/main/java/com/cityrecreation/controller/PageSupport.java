package com.cityrecreation.controller;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Base64;
import java.util.Locale;

/**
 * Shared helpers for server-rendered (Servlet + JSP) pages: Post/Redirect/Get with a flash message,
 * a per-session CSRF token for forms, and the date format the old pages used in JavaScript.
 * Views live under /WEB-INF/jsp so they can only be reached through their servlet.
 * Contains no SQL.
 */
final class PageSupport {

    static final String CSRF = "csrfToken";
    private static final String FLASH = "flash";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.US);

    private PageSupport() {}

    /** Renders /WEB-INF/jsp/{view}.jsp after exposing the signed-in user, CSRF token and flash message. */
    static void render(HttpServletRequest req, HttpServletResponse resp, String view)
            throws ServletException, IOException {
        req.setAttribute("viewer", Authz.currentUser(req));
        req.setAttribute(CSRF, csrfToken(req.getSession(true)));
        HttpSession session = req.getSession(false);
        if (session != null && session.getAttribute(FLASH) != null) {
            req.setAttribute(FLASH, session.getAttribute(FLASH));
            session.removeAttribute(FLASH);
        }
        resp.setContentType("text/html; charset=UTF-8");
        req.getRequestDispatcher("/WEB-INF/jsp/" + view + ".jsp").forward(req, resp);
    }

    /** Post/Redirect/Get: remember a message for the next page view, then redirect to a page of this app. */
    static void redirect(HttpServletRequest req, HttpServletResponse resp, String page, String message)
            throws IOException {
        if (message != null) req.getSession(true).setAttribute(FLASH, message);
        resp.sendRedirect(req.getContextPath() + "/" + page);
    }

    static String csrfToken(HttpSession session) {
        Object token = session.getAttribute(CSRF);
        if (token == null) {
            byte[] bytes = new byte[32];
            RANDOM.nextBytes(bytes);
            token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            session.setAttribute(CSRF, token);
        }
        return (String) token;
    }

    /** True only if the form carried this session's token (constant-time comparison). */
    static boolean csrfValid(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        String sent = req.getParameter(CSRF);
        Object expected = session == null ? null : session.getAttribute(CSRF);
        return sent != null && expected != null
                && MessageDigest.isEqual(sent.getBytes(), String.valueOf(expected).getBytes());
    }

    /** "2026-12-09 10:00:00" -> "Dec 9, 10:00 AM"; anything unparseable is returned unchanged. */
    static String when(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        try {
            String iso = raw.trim().replace(' ', 'T');
            if (iso.length() > 19) iso = iso.substring(0, 19);
            return LocalDateTime.parse(iso).format(WHEN);
        } catch (DateTimeParseException e) {
            return raw;
        }
    }
}
