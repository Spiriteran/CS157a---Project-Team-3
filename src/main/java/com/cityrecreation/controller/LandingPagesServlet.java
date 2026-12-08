package com.cityrecreation.controller;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * Landing, sign-in and registration pages (Servlet/JSP). Mapped to the old addresses so links and the sign-in
 * "next" parameter keep working. The server renders the header and the signed-in state; the multi-step
 * sign-in, e-mail verification and 2FA exchanges stay on the existing AuthServlet routes. Contains no SQL.
 */
@WebServlet({"/index.html", "/login.html", "/register.html"})
public class LandingPagesServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String path = req.getServletPath();
        PageSupport.render(req, resp, path.substring(1, path.length() - ".html".length()));
    }
}
