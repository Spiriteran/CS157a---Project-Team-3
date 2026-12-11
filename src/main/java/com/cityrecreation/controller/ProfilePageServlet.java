package com.cityrecreation.controller;

import com.cityrecreation.model.User;
import com.cityrecreation.util.DatabaseUtil;
import com.google.gson.JsonObject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;

/**
 * Profile page rendered on the server (Servlet/JSP migration; FR-10, FR-11, FR-12, FR-19).
 *
 * Mapped to the old address /profile.html. GET shows the account (U-01 via UserServlet.readProfile), the
 * reservation onboarding (simulated 2FA upgrade, billing placeholder) and the preferences. POST handles six
 * CSRF-checked forms and redirects back (Post/Redirect/Get): phone change start/verify, upgrade start/verify
 * and billing through AccountServlet.act (the same code as POST /api/account/*), and preferences through
 * UserServlet.savePreferences (the same code as POST /api/user/preferences). The simulated codes are shown
 * from the pending-code state AccountServlet already keeps in the session. Guests see a sign-in prompt, as
 * before. Contains no SQL.
 */
@WebServlet("/profile.html")
public class ProfilePageServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final String PAGE = "profile.html";
    private static final String NOTE = "profileNote";

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User viewer = Authz.currentUser(req);
        if (viewer != null) {
            try (Connection conn = DatabaseUtil.getConnection()) {
                Map<String, Object> profile = UserServlet.readProfile(conn, viewer.getUserId());
                req.setAttribute("profile", profile);
                boolean ready = profile != null && notBlank(profile.get("billing_address")) && notBlank(profile.get("payment_method_stub"));
                req.setAttribute("readyToBook", ready);
            } catch (SQLException e) {
                e.printStackTrace();
                resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                req.setAttribute("error", "Your profile could not be loaded.");
            }
            HttpSession s = req.getSession(false);
            if (s != null) {
                if (Integer.valueOf(viewer.getUserId()).equals(s.getAttribute("phoneUserId"))) {
                    req.setAttribute("phoneCode", s.getAttribute("phoneCode"));
                }
                if (Integer.valueOf(viewer.getUserId()).equals(s.getAttribute("upgradeUserId"))) {
                    req.setAttribute("upgradeCode", s.getAttribute("upgradeCode"));
                }
                Object note = s.getAttribute(NOTE);
                if (note instanceof String[] n) {
                    req.setAttribute("noteSection", n[0]);
                    req.setAttribute("noteText", n[1]);
                    req.setAttribute("noteOk", Boolean.valueOf(n[2]));
                    s.removeAttribute(NOTE);
                }
            }
        }
        PageSupport.render(req, resp, "profile");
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
        String action = req.getParameter("action");
        String section;
        String text;
        boolean ok;
        String anchor = "";
        if ("preferences".equals(action)) {
            section = "pref";
            JsonObject in = new JsonObject();
            for (String k : new String[]{"default_city_id", "default_sport", "map_radius", "notify_pref", "calendar_view"}) {
                String v = req.getParameter(k);
                if (v != null) in.addProperty(k, v);
            }
            String problem;
            try (Connection conn = DatabaseUtil.getConnection()) {
                problem = UserServlet.savePreferences(conn, viewer.getUserId(), in);
            } catch (SQLException e) {
                e.printStackTrace();
                problem = "Error updating preferences.";
            }
            ok = problem == null;
            text = ok ? "Preferences successfully saved!" : problem;
        } else {
            String path;
            switch (action == null ? "" : action) {
                case "phone-start": path = "/phone/start"; section = "phone"; break;
                case "phone-verify": path = "/phone/verify"; section = "phone"; break;
                case "upgrade-start": path = "/upgrade/start"; section = "upgrade"; anchor = "#upgrade"; break;
                case "upgrade-verify": path = "/upgrade/verify"; section = "upgrade"; anchor = "#upgrade"; break;
                case "billing": path = "/billing"; section = "upgrade"; anchor = "#upgrade"; break;
                default: path = ""; section = "pref";
            }
            AccountServlet.Reply r = AccountServlet.act(req, viewer, path, req::getParameter);
            ok = r.ok();
            text = r.message();
        }
        // AccountServlet may renew the session (upgrade); store the note in the current one.
        req.getSession(true).setAttribute(NOTE, new String[]{section, text, String.valueOf(ok)});
        PageSupport.redirect(req, resp, PAGE + anchor, null);
    }

    private static boolean notBlank(Object v) {
        return v != null && !String.valueOf(v).trim().isEmpty();
    }
}
