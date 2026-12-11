package com.cityrecreation.controller;

import com.cityrecreation.model.User;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Signed-in home page rendered on the server (Servlet/JSP migration, phase M1).
 * Reuses HomeServlet.events() (UJ-25), whose statement is unchanged. Guests are sent to sign in,
 * as the old page did. Contains no SQL.
 */
@WebServlet("/home")
public class HomePageServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User viewer = Authz.currentUser(req);
        if (viewer == null) {
            resp.sendRedirect(req.getContextPath() + "/login.html?next=home");
            return;
        }
        try {
            String email = viewer.getEmail() == null ? "" : viewer.getEmail();
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("city", "your area");
            List<Map<String, String>> events = HomeServlet.events(String.valueOf(viewer.getUserId()), payload);
            for (Map<String, String> e : events) {
                e.put("from", PageSupport.when(e.get("start_time")));
                e.put("to", PageSupport.when(e.get("end_time")));
            }
            req.setAttribute("username", email.contains("@") ? email.substring(0, email.indexOf('@')) : email);
            req.setAttribute("city", payload.get("city"));
            req.setAttribute("suggestions", events);
        } catch (Exception e) {
            e.printStackTrace();
            resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            req.setAttribute("error", "Your suggested events could not be loaded right now.");
        }
        PageSupport.render(req, resp, "home");
    }
}
