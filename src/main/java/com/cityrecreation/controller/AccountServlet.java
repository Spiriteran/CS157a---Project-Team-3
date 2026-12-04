package com.cityrecreation.controller;

import com.cityrecreation.sql.*;

import com.cityrecreation.model.User;
import com.cityrecreation.service.ServiceRegistry;
import com.cityrecreation.util.DatabaseUtil;
import com.google.gson.Gson;
import com.google.gson.JsonObject;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.function.Function;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Reservation-account onboarding for signed-in general users.
 *
 * - POST /api/account/upgrade/start   {phone}           issue a simulated 2FA code
 * - POST /api/account/upgrade/verify  {code}            become RESERVATION_USER with 2FA on
 * - POST /api/account/billing         {billing_address, payment_method_stub}
 *
 * No new SQL: the role change reuses AdminServlet.UPDATE_USER_ROLE_SQL and the 2FA, billing
 * and payment fields reuse ReservationServlet.UPDATE_ELIGIBILITY_SQL, both unchanged.
 */
@WebServlet("/api/account/*")
public class AccountServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    /** ROLE rows are seeded in this order by schema.sql; the result is re-read and checked after the update. */
    static final int RESERVATION_ROLE_ID = 2;

    private static final long CODE_TTL_MS = 5 * 60 * 1000L;
    private static final int MAX_ATTEMPTS = 5;
    private static final Pattern US_PHONE = Pattern.compile("^(\\+?1[ .-]?)?\\(?[2-9]\\d{2}\\)?[ .-]?\\d{3}[ .-]?\\d{4}$");
    private static final Pattern PAYMENT_STUB = Pattern.compile("^(VISA|MASTERCARD|AMEX|DISCOVER)-\\d{4}$");

    private final Gson gson = new Gson();

    static boolean isUsPhone(String phone) {
        return phone != null && US_PHONE.matcher(phone.trim()).matches();
    }

    static String digits(String phone) {
        String d = phone == null ? "" : phone.replaceAll("\\D", "");
        return d.length() == 11 && d.startsWith("1") ? d.substring(1) : d;
    }

    /** Null when valid, otherwise the message to show. */
    static String billingProblem(String billing, String payment) {
        if (billing == null || billing.trim().length() < 5 || billing.trim().length() > 255) {
            return "Enter a billing address (5 to 255 characters).";
        }
        if (payment == null) return "Enter a payment placeholder such as VISA-4242.";
        String p = payment.trim().toUpperCase();
        if (p.replaceAll("\\D", "").length() > 4) {
            return "Do not enter a card number. Use the brand and last four digits, such as VISA-4242.";
        }
        if (!PAYMENT_STUB.matcher(p).matches()) {
            return "Use a payment placeholder such as VISA-4242 (VISA, MASTERCARD, AMEX or DISCOVER).";
        }
        return null;
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json; charset=UTF-8");
        User user = Authz.currentUser(req);
        if (user == null) { send(resp, 401, err("Sign in first.")); return; }
        String path = req.getPathInfo() == null ? "" : req.getPathInfo();
        JsonObject body;
        try {
            body = UserServlet.readJsonBody(req);
        } catch (RuntimeException e) {
            send(resp, 400, err("Request body must be JSON."));
            return;
        }
        Reply r = act(req, user, path, k -> UserServlet.getStr(body, k));
        send(resp, r.status, r.payload);
    }

    /**
     * One account action for a signed-in user: /upgrade/start, /upgrade/verify, /billing, /phone/start,
     * /phone/verify. Shared by this JSON route and the server-rendered profile page (ProfilePageServlet);
     * {@code in} reads a field from the JSON body or from the form. Nothing is thrown.
     */
    static Reply act(HttpServletRequest req, User user, String path, Function<String, String> in) {
        try {
            switch (path) {
                case "/upgrade/start": return start(req, user, in);
                case "/upgrade/verify": return verify(req, user, in);
                case "/billing": return billing(user, in);
                case "/phone/start": return phoneStart(req, user, in);
                case "/phone/verify": return phoneVerify(req, user, in);
                default: return new Reply(404, err("Unknown endpoint: " + path));
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return new Reply(500, err("The account change could not be saved."));
        }
    }

    static final class Reply {
        final int status;
        final Map<String, Object> payload;
        Reply(int status, Map<String, Object> payload) { this.status = status; this.payload = payload; }
        boolean ok() { return status < 400; }
        String message() { Object m = payload.get(ok() ? "message" : "error"); return m == null ? "" : String.valueOf(m); }
    }

    private static Reply start(HttpServletRequest req, User user, Function<String, String> in) {
        if (!Authz.GENERAL.equals(user.getRoleName())) {
            return new Reply(409, err("Only general accounts can be upgraded. Your account is " + user.getRoleName() + "."));
        }
        if (!user.isEmailVerified()) return new Reply(403, err("Verify your email first."));
        String phone = in.apply("phone");
        if (!isUsPhone(phone)) return new Reply(400, err("Enter a U.S. phone number such as 408-555-0123."));
        if (user.getPhoneNum() == null || user.getPhoneNum().trim().isEmpty()) {
            // Saving a new phone number needs an UPDATE that does not exist yet (human SQL handoff H-4).
            return new Reply(409, err("No phone number is on file for this account. Add a phone number when you register; "
                    + "changing it later is not available yet."));
        }
        if (!digits(phone).equals(digits(user.getPhoneNum()))) {
            return new Reply(400, err("That phone number does not match the one on file."));
        }
        HttpSession session = req.getSession(true);
        String code = AuthServlet.newCode();
        session.setAttribute("upgradeUserId", user.getUserId());
        session.setAttribute("upgradeCode", code);
        session.setAttribute("upgradeIssuedAt", System.currentTimeMillis());
        session.setAttribute("upgradeAttempts", 0);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("ok", true);
        out.put("code", code);
        out.put("message", "A demo 2FA code was sent to your phone ending in "
                + digits(user.getPhoneNum()).substring(Math.max(0, digits(user.getPhoneNum()).length() - 4)) + ".");
        return new Reply(200, out);
    }

    private static Reply verify(HttpServletRequest req, User user, Function<String, String> in) throws SQLException {
        HttpSession session = req.getSession(false);
        Object pendingUser = session == null ? null : session.getAttribute("upgradeUserId");
        if (pendingUser == null || (Integer) pendingUser != user.getUserId()) {
            return new Reply(400, err("Start the upgrade first."));
        }
        int attempts = (Integer) session.getAttribute("upgradeAttempts") + 1;
        session.setAttribute("upgradeAttempts", attempts);
        long issued = (Long) session.getAttribute("upgradeIssuedAt");
        if (attempts > MAX_ATTEMPTS || System.currentTimeMillis() - issued > CODE_TTL_MS) {
            clearUpgrade(session);
            return new Reply(400, err("That code expired. Start again."));
        }
        if (!String.valueOf(session.getAttribute("upgradeCode")).equals(in.apply("code"))) {
            return new Reply(400, err("That 2FA code is not valid."));
        }
        if (!Authz.GENERAL.equals(user.getRoleName())) {
            clearUpgrade(session);
            return new Reply(409, err("This account is not a general account."));
        }

        try (Connection conn = DatabaseUtil.getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = conn.prepareStatement(AdminServlet.UPDATE_USER_ROLE_SQL)) {
                    ps.setInt(1, RESERVATION_ROLE_ID);
                    ps.setInt(2, user.getUserId());
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement(ReservationServlet.UPDATE_ELIGIBILITY_SQL)) {
                    ps.setBoolean(1, true);
                    ps.setString(2, user.getBillingAddress());
                    ps.setString(3, user.getPaymentMethodStub());
                    ps.setInt(4, user.getUserId());
                    ps.executeUpdate();
                }
                AdminServlet.logAction(conn, user.getUserId(), "ROLE_UPGRADE", "user_id=" + user.getUserId() + ", to=RESERVATION_USER");
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        }

        User updated = ServiceRegistry.getGeneralUserService().findById(user.getUserId());
        if (updated == null || !Authz.RESERVATION.equals(updated.getRoleName()) || !updated.isTwofaEnabled()) {
            // ROLE ids differ from the seed order: put the original role back and stop.
            try (Connection conn = DatabaseUtil.getConnection();
                 PreparedStatement ps = conn.prepareStatement(AdminServlet.UPDATE_USER_ROLE_SQL)) {
                ps.setInt(1, user.getRoleId());
                ps.setInt(2, user.getUserId());
                ps.executeUpdate();
            }
            return new Reply(500, err("The reservation role could not be assigned. Ask an administrator."));
        }
        clearUpgrade(session);
        AuthServlet.establishSession(req, updated);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("ok", true);
        out.put("message", "You are now a reservation user. Two-factor sign-in is on.");
        out.put("user", AuthServlet.sanitizeUser(updated));
        return new Reply(200, out);
    }

    /** FR-11: change the phone number. A simulated code is "sent" to the NEW number; it must be entered to save. */
    private static Reply phoneStart(HttpServletRequest req, User user, Function<String, String> in) {
        String phone = in.apply("phone");
        if (!isUsPhone(phone)) return new Reply(400, err("Enter a U.S. phone number such as 408-555-0123."));
        if (user.getPhoneNum() != null && digits(phone).equals(digits(user.getPhoneNum()))) {
            return new Reply(409, err("That is already the phone number on file."));
        }
        HttpSession session = req.getSession(true);
        String code = AuthServlet.newCode();
        session.setAttribute("phoneUserId", user.getUserId());
        session.setAttribute("phoneNew", phone.trim());
        session.setAttribute("phoneCode", code);
        session.setAttribute("phoneIssuedAt", System.currentTimeMillis());
        session.setAttribute("phoneAttempts", 0);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("ok", true);
        out.put("code", code);
        out.put("message", "A demo code was sent to the new number ending in "
                + digits(phone).substring(Math.max(0, digits(phone).length() - 4)) + ".");
        return new Reply(200, out);
    }

    private static Reply phoneVerify(HttpServletRequest req, User user, Function<String, String> in) throws SQLException {
        HttpSession session = req.getSession(false);
        Object pending = session == null ? null : session.getAttribute("phoneUserId");
        if (pending == null || (Integer) pending != user.getUserId()) {
            return new Reply(400, err("Ask for a code for the new number first."));
        }
        int attempts = (Integer) session.getAttribute("phoneAttempts") + 1;
        session.setAttribute("phoneAttempts", attempts);
        long issued = (Long) session.getAttribute("phoneIssuedAt");
        if (attempts > MAX_ATTEMPTS || System.currentTimeMillis() - issued > CODE_TTL_MS) {
            clearPhone(session);
            return new Reply(400, err("That code expired. Start again."));
        }
        if (!String.valueOf(session.getAttribute("phoneCode")).equals(in.apply("code"))) {
            return new Reply(400, err("That code is not valid."));
        }
        String phone = String.valueOf(session.getAttribute("phoneNew"));
        try (Connection conn = DatabaseUtil.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int n;
                try (PreparedStatement ps = conn.prepareStatement(AccountSql.SAVE_PHONE)) {   // N-02
                    ps.setString(1, phone);
                    ps.setInt(2, user.getUserId());
                    n = ps.executeUpdate();
                }
                if (n == 0) {
                    conn.rollback();
                    return new Reply(404, err("Account not found."));
                }
                AdminServlet.logAction(conn, user.getUserId(), "PHONE_CHANGE", "user_id=" + user.getUserId());
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        }
        clearPhone(session);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("ok", true);
        out.put("message", "Phone number updated.");
        out.put("phone", phone);
        return new Reply(200, out);
    }

    private static void clearPhone(HttpSession session) {
        for (String k : new String[]{"phoneUserId", "phoneNew", "phoneCode", "phoneIssuedAt", "phoneAttempts"}) session.removeAttribute(k);
    }

    private static Reply billing(User user, Function<String, String> in) throws SQLException {
        String billingAddress = in.apply("billing_address");
        String payment = in.apply("payment_method_stub");
        String problem = billingProblem(billingAddress, payment);
        if (problem != null) return new Reply(400, err(problem));
        try (Connection conn = DatabaseUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(ReservationServlet.UPDATE_ELIGIBILITY_SQL)) {
            ps.setBoolean(1, user.isTwofaEnabled());   // never changed here
            ps.setString(2, billingAddress.trim());
            ps.setString(3, payment.trim().toUpperCase());
            ps.setInt(4, user.getUserId());
            ps.executeUpdate();
        }
        User updated = ServiceRegistry.getGeneralUserService().findById(user.getUserId());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("ok", true);
        out.put("message", "Billing and payment placeholder saved.");
        out.put("user", AuthServlet.sanitizeUser(updated));
        return new Reply(200, out);
    }

    private static void clearUpgrade(HttpSession s) {
        s.removeAttribute("upgradeUserId");
        s.removeAttribute("upgradeCode");
        s.removeAttribute("upgradeIssuedAt");
        s.removeAttribute("upgradeAttempts");
    }

    private static Map<String, Object> err(String m) {
        Map<String, Object> o = new LinkedHashMap<>();
        o.put("ok", false);
        o.put("error", m);
        return o;
    }

    private void send(HttpServletResponse resp, int status, Object payload) throws IOException {
        resp.setStatus(status);
        resp.getWriter().write(gson.toJson(payload));
    }
}
