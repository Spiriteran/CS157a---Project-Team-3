package com.cityrecreation.controller;

import com.cityrecreation.model.User;
import com.cityrecreation.util.DatabaseUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.util.List;
import java.util.Map;

/**
 * Favorites page rendered on the server (Servlet/JSP migration, phase M2, FR-13).
 *
 * Mapped to the old address /favorites.html so links, bookmarks and the sign-in "next" keep working.
 * GET lists the user's favorites (U-03, through UserServlet.listFavorites). POST removes one
 * (CSRF-checked form, Post/Redirect/Get) through UserServlet.removeFavorite. Guests are sent to
 * sign in. Adding a favorite stays on the explore page (JSON route) until explore moves to JSP.
 * Contains no SQL.
 */
@WebServlet("/favorites.html")
public class FavoritesPageServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final String PAGE = "favorites.html";

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User viewer = Authz.currentUser(req);
        if (viewer == null) {
            PageSupport.redirect(req, resp, "login.html?next=" + PAGE, null);
            return;
        }
        try (Connection conn = DatabaseUtil.getConnection()) {
            List<Map<String, Object>> rows = UserServlet.listFavorites(conn, viewer.getUserId());
            for (Map<String, Object> r : rows) {
                Object price = r.get("price");
                r.put("price_label", price instanceof BigDecimal p && p.signum() > 0 ? "$" + p.toPlainString() : "Free");
            }
            req.setAttribute("favorites", rows);
        } catch (Exception e) {
            e.printStackTrace();
            resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            req.setAttribute("error", "Favorites could not be loaded right now.");
        }
        req.setAttribute("active", "favorites");
        PageSupport.render(req, resp, "favorites");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        User viewer = Authz.currentUser(req);
        if (viewer == null) {
            PageSupport.redirect(req, resp, "login.html?next=" + PAGE, null);
            return;
        }
        if (!PageSupport.csrfValid(req)) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "The form expired. Reload the page and try again.");
            return;
        }
        Integer spaceId = EventServlet.intParam(req.getParameter("space_id"));
        if (!"remove".equals(req.getParameter("action")) || spaceId == null) {
            PageSupport.redirect(req, resp, PAGE, "Choose a favorite to remove.");
            return;
        }
        try (Connection conn = DatabaseUtil.getConnection()) {
            int rows = UserServlet.removeFavorite(conn, viewer.getUserId(), spaceId);
            PageSupport.redirect(req, resp, PAGE, rows == 1 ? "Removed from favorites." : "That space was not in your favorites.");
        } catch (Exception e) {
            e.printStackTrace();
            PageSupport.redirect(req, resp, PAGE, "The favorite could not be removed right now.");
        }
    }
}
