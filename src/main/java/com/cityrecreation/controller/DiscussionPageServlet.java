package com.cityrecreation.controller;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Discussions board rendered on the server (Servlet/JSP migration, phase M1).
 *
 * Read path only. It reuses DiscussionServlet.summaries() and DiscussionServlet.comments(),
 * whose statements are unchanged and stay in DiscussionServlet (UJ-16, UJ-17 in the authorship
 * review). Authors are display names only, never e-mail addresses.
 *
 * Posting and deleting comments stay on the event page for now: those use E-02..E-04, which are
 * waiting for their human rewrite (HUMAN_SQL_ASSIGNMENT.md batch 2) and are not moved before then.
 * Contains no SQL.
 */
@WebServlet("/discussions")
public class DiscussionPageServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    @SuppressWarnings("unchecked")
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        try {
            List<Map<String, Object>> discussions = new ArrayList<>();
            for (Map<String, String> row : (List<Map<String, String>>) DiscussionServlet.summaries().get("rows")) {
                Map<String, Object> d = new LinkedHashMap<>(row);
                d.put("when", PageSupport.when(row.get("start_time")));
                List<Map<String, String>> comments =
                        (List<Map<String, String>>) DiscussionServlet.comments(row.get("event_id")).get("rows");
                for (Map<String, String> c : comments) c.put("when", PageSupport.when(c.get("created_time")));
                d.put("comments", comments);
                discussions.add(d);
            }
            req.setAttribute("discussions", discussions);
        } catch (Exception e) {
            e.printStackTrace();
            resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            req.setAttribute("error", "Discussions could not be loaded right now.");
        }
        PageSupport.render(req, resp, "discussions");
    }
}
