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
 * whose statements stay in DiscussionServlet. Authors are display names only, never e-mail addresses.
 *
 * Posting and deleting comments are done on the event page.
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
