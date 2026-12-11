package com.cityrecreation.controller;

import com.cityrecreation.util.DatabaseUtil;
import com.google.gson.Gson;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * GET /api/health/db — which database this deployment is really connected to.
 *
 * Only active when the server was started with EXPOSE_DB_IDENTITY=1 (the e2e test Tomcat);
 * otherwise 404. Reads JDBC connection metadata only (catalog and user) and runs no SQL.
 * Only requests from this machine are answered. The e2e harness compares the answer with
 * E2E_DB_NAME / E2E_DB_USER and stops if they differ.
 */
@WebServlet("/api/health/db")
public class DbIdentityServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json; charset=UTF-8");
        String remote = req.getRemoteAddr();
        boolean local = "127.0.0.1".equals(remote) || "0:0:0:0:0:0:0:1".equals(remote) || "::1".equals(remote);
        if (!"1".equals(System.getenv("EXPOSE_DB_IDENTITY")) || !local) {
            resp.setStatus(404);
            resp.getWriter().write("{\"error\":\"Not found.\"}");
            return;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("require_explicit", "1".equals(System.getenv("DB_REQUIRE_EXPLICIT")));
        try (Connection conn = DatabaseUtil.getConnection()) {
            DatabaseMetaData md = conn.getMetaData();
            out.put("catalog", conn.getCatalog());
            out.put("user", md.getUserName());
            String url = md.getURL();
            out.put("url", url == null ? null : url.replaceAll("(?i)(password=)[^&]*", "$1***"));
            resp.setStatus(200);
        } catch (SQLException e) {
            out.put("error", e.getMessage());
            resp.setStatus(503);
        }
        resp.getWriter().write(new Gson().toJson(out));
    }
}
