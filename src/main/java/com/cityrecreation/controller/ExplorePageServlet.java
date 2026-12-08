package com.cityrecreation.controller;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * Explore page (Servlet/JSP). The server renders the header and the city and type filter lists from the
 * database (FR-5 and FR-2 queries); search results and the map stay on their existing JSON routes.
 * Contains no SQL.
 */
@WebServlet("/explore.html")
public class ExplorePageServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    @SuppressWarnings("unchecked")
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        TreeSet<String> cities = new TreeSet<>();
        TreeSet<String> types = new TreeSet<>();
        try {
            for (Map<String, Object> s : (List<Map<String, Object>>) FunctionalRequirementServlet
                    .runQuery(FunctionalRequirementServlet.SQL_FR5, new Object[0]).get("rows")) {
                cities.add(String.valueOf(s.get("city_name")));
                List<Map<String, Object>> detail = (List<Map<String, Object>>) FunctionalRequirementServlet
                        .runQuery(FunctionalRequirementServlet.SQL_FR2,
                                new Object[]{Integer.parseInt(String.valueOf(s.get("space_id")))}).get("rows");
                if (!detail.isEmpty()) types.add(String.valueOf(detail.get(0).get("space_type")));
            }
        } catch (SQLException e) {
            e.printStackTrace();   // the page still loads; its search panel reports the outage
        }
        req.setAttribute("cities", cities);
        req.setAttribute("types", types);
        req.setAttribute("active", "explore");
        PageSupport.render(req, resp, "explore");
    }
}
