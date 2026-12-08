package com.cityrecreation.controller;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * Admin console page (Servlet/JSP). The role is checked on the server before any console markup or script is
 * sent: guests go to sign in, other roles get 403. Lists and changes stay on the existing admin routes, which
 * check the role again. Contains no SQL.
 */
@WebServlet("/admin.html")
public class AdminPageServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        com.cityrecreation.model.User viewer = Authz.currentUser(req);
        if (viewer == null) {
            PageSupport.redirect(req, resp, "login.html?next=admin.html", null);
            return;
        }
        boolean allowed = Authz.isAdmin(viewer);
        if (!allowed) resp.setStatus(HttpServletResponse.SC_FORBIDDEN);
        req.setAttribute("allowed", allowed);
        req.setAttribute("active", "admin");
        PageSupport.render(req, resp, "admin");
    }
}
