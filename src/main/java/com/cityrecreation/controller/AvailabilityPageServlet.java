package com.cityrecreation.controller;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Availability page (Servlet/JSP). The server renders the header and the space list (FR-5), preselecting
 * ?space_id=; time slots and the hold/confirm steps stay on their existing routes. Contains no SQL.
 */
@WebServlet("/availability.html")
public class AvailabilityPageServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    @SuppressWarnings("unchecked")
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        List<Map<String, Object>> spaces = new ArrayList<>();
        try {
            spaces.addAll((List<Map<String, Object>>) FunctionalRequirementServlet
                    .runQuery(FunctionalRequirementServlet.SQL_FR5, new Object[0]).get("rows"));
            spaces.sort(Comparator.comparingInt(s -> Integer.parseInt(String.valueOf(s.get("space_id")))));
        } catch (SQLException e) {
            e.printStackTrace();
            req.setAttribute("error", "Spaces could not be loaded right now.");
        }
        req.setAttribute("spaces", spaces);
        req.setAttribute("selectedSpace", req.getParameter("space_id"));
        req.setAttribute("active", "explore");
        PageSupport.render(req, resp, "availability");
    }
}
