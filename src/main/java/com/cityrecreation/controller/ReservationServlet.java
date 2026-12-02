package com.cityrecreation.controller;

import com.cityrecreation.util.DatabaseUtil;
import com.google.gson.Gson;
import com.google.gson.JsonObject;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Handles Reservation User FRs:
 * - GET  /api/reservations
 * - POST /api/reservations/eligibility
 * - POST /api/reservations/lock
 * - POST /api/reservations
 * - POST /api/reservations/cancel
 * - POST /api/reservations/event
 */
@WebServlet("/api/reservations/*")
public class ReservationServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private final Gson gson = new Gson();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json; charset=UTF-8");
        Integer userId = UserServlet.getSessionUserId(req);
        if (userId == null) {
            sendError(resp, 401, "Not logged in.");
            return;
        }

        String sql = "SELECT r.reservation_id, r.status AS reservation_status, r.created_at, "
                   + "       ts.slot_id, ts.start_time, ts.end_time, "
                   + "       s.space_id, s.name AS space_name, s.access_mode, s.price, "
                   + "       f.name AS facility_name, c.name AS city_name "
                   + "FROM RESERVATION r "
                   + "JOIN TIME_SLOT ts ON ts.slot_id = r.slot_id "
                   + "JOIN SPACE s ON s.space_id = ts.space_id "
                   + "JOIN FACILITY f ON f.facility_id = s.facility_id "
                   + "JOIN CITY c ON c.city_id = f.city_id "
                   + "WHERE r.user_id = ? ORDER BY ts.start_time DESC";
        List<Map<String, Object>> rows = new ArrayList<>();
        try (Connection conn = DatabaseUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("reservation_id", rs.getInt("reservation_id"));
                    row.put("reservation_status", rs.getString("reservation_status"));
                    row.put("created_at", rs.getString("created_at"));
                    row.put("slot_id", rs.getInt("slot_id"));
                    row.put("start_time", rs.getString("start_time"));
                    row.put("end_time", rs.getString("end_time"));
                    row.put("space_id", rs.getInt("space_id"));
                    row.put("space_name", rs.getString("space_name"));
                    row.put("access_mode", rs.getString("access_mode"));
                    row.put("price", rs.getBigDecimal("price"));
                    row.put("facility_name", rs.getString("facility_name"));
                    row.put("city_name", rs.getString("city_name"));
                    rows.add(row);
                }
            }
            writeJson(resp, 200, Map.of("rows", rows));
        } catch (SQLException e) {
            sendError(resp, 500, "Database error: " + e.getMessage());
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json; charset=UTF-8");
        Integer userId = UserServlet.getSessionUserId(req);
        if (userId == null) {
            sendError(resp, 401, "Not logged in.");
            return;
        }

        String path = req.getPathInfo() == null ? "" : req.getPathInfo();
        JsonObject body = UserServlet.readJsonBody(req);

        try (Connection conn = DatabaseUtil.getConnection()) {
            if ("/eligibility".equals(path)) {
                handleEligibility(conn, userId, body, resp);
            } else if ("/lock".equals(path)) {
                handleAcquireLock(conn, userId, body, resp);
            } else if ("".equals(path) || "/".equals(path)) {
                handleCreateReservation(conn, userId, body, resp);
            } else if ("/cancel".equals(path)) {
                handleCancel(conn, userId, body, resp);
            } else if ("/event".equals(path)) {
                handleCreateEvent(conn, userId, body, resp);
            } else {
                sendError(resp, 404, "Unknown endpoint: " + path);
            }
        } catch (SQLException e) {
            sendError(resp, 500, "Database error: " + e.getMessage());
        }
    }

    private void handleEligibility(Connection conn, int userId, JsonObject body, HttpServletResponse resp)
            throws SQLException, IOException {
        boolean twofa = body.has("twofa_enabled") && body.get("twofa_enabled").getAsBoolean();
        String billing = UserServlet.getStr(body, "billing_address");
        String payment = UserServlet.getStr(body, "payment_method_stub");
        if (billing == null || billing.isEmpty() || payment == null || payment.isEmpty()) {
            sendError(resp, 400, "billing_address and payment_method_stub are required.");
            return;
        }
        String sql = "UPDATE USER SET twofa_enabled = ?, billing_address = ?, payment_method_stub = ? "
                   + "WHERE user_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBoolean(1, twofa);
            ps.setString(2, billing);
            ps.setString(3, payment);
            ps.setInt(4, userId);
            ps.executeUpdate();
            writeJson(resp, 200, Map.of("ok", true));
        }
    }

    private void handleAcquireLock(Connection conn, int userId, JsonObject body, HttpServletResponse resp)
            throws SQLException, IOException {
        if (!body.has("slot_id")) {
            sendError(resp, 400, "slot_id is required.");
            return;
        }
        int slotId = body.get("slot_id").getAsInt();
        conn.setAutoCommit(false);
        try {
            try (PreparedStatement psDel = conn.prepareStatement(
                    "DELETE FROM SLOT_LOCK WHERE slot_id = ? AND expires_at <= NOW()")) {
                psDel.setInt(1, slotId);
                psDel.executeUpdate();
            }
            try (PreparedStatement psIns = conn.prepareStatement(
                    "INSERT INTO SLOT_LOCK (slot_id, user_id, created_at, expires_at) "
                  + "VALUES (?, ?, NOW(), DATE_ADD(NOW(), INTERVAL 10 MINUTE))")) {
                psIns.setInt(1, slotId);
                psIns.setInt(2, userId);
                psIns.executeUpdate();
            }
            conn.commit();
            writeJson(resp, 201, Map.of("ok", true, "slot_id", slotId));
        } catch (SQLException e) {
            conn.rollback();
            sendError(resp, 409, "Could not acquire lock (slot may already be locked): " + e.getMessage());
        }
    }

    private void handleCreateReservation(Connection conn, int userId, JsonObject body, HttpServletResponse resp)
            throws SQLException, IOException {
        if (!body.has("slot_id")) {
            sendError(resp, 400, "slot_id is required.");
            return;
        }
        int slotId = body.get("slot_id").getAsInt();

        // Check eligibility
        String eligSql = "SELECT r.role_name, u.email_verified, u.twofa_enabled, u.billing_address, u.payment_method_stub "
                       + "FROM USER u JOIN ROLE r ON r.role_id = u.role_id WHERE u.user_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(eligSql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    sendError(resp, 404, "User not found.");
                    return;
                }
                String role = rs.getString("role_name");
                boolean eligible = ("RESERVATION_USER".equals(role) || "ADMIN".equals(role))
                        && rs.getBoolean("email_verified")
                        && rs.getBoolean("twofa_enabled")
                        && rs.getString("billing_address") != null
                        && rs.getString("payment_method_stub") != null;
                if (!eligible) {
                    sendError(resp, 403, "User is not eligible to reserve (requires RESERVATION_USER/ADMIN, verified email, 2FA, billing, and payment).");
                    return;
                }
            }
        }

        conn.setAutoCommit(false);
        try {
            // Check availability
            String availSql = "SELECT ts.status, r.reservation_id FROM TIME_SLOT ts "
                            + "LEFT JOIN RESERVATION r ON r.slot_id = ts.slot_id AND r.status = 'CONFIRMED' "
                            + "WHERE ts.slot_id = ?";
            try (PreparedStatement ps = conn.prepareStatement(availSql)) {
                ps.setInt(1, slotId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        conn.rollback();
                        sendError(resp, 404, "Time slot not found.");
                        return;
                    }
                    if ("CLOSED".equals(rs.getString("status")) || rs.getObject("reservation_id") != null) {
                        conn.rollback();
                        sendError(resp, 409, "Time slot is not available.");
                        return;
                    }
                }
            }

            int reservationId;
            try (PreparedStatement psIns = conn.prepareStatement(
                    "INSERT INTO RESERVATION (user_id, slot_id, status, created_at) VALUES (?, ?, 'CONFIRMED', NOW())",
                    Statement.RETURN_GENERATED_KEYS)) {
                psIns.setInt(1, userId);
                psIns.setInt(2, slotId);
                psIns.executeUpdate();
                try (ResultSet keys = psIns.getGeneratedKeys()) {
                    reservationId = keys.next() ? keys.getInt(1) : 0;
                }
            }

            try (PreparedStatement psDelLock = conn.prepareStatement(
                    "DELETE FROM SLOT_LOCK WHERE slot_id = ? AND user_id = ?")) {
                psDelLock.setInt(1, slotId);
                psDelLock.setInt(2, userId);
                psDelLock.executeUpdate();
            }

            conn.commit();
            writeJson(resp, 201, Map.of("ok", true, "reservation_id", reservationId));
        } catch (SQLException e) {
            conn.rollback();
            sendError(resp, 409, "Reservation failed: " + e.getMessage());
        }
    }

    private void handleCancel(Connection conn, int userId, JsonObject body, HttpServletResponse resp)
            throws SQLException, IOException {
        if (!body.has("reservation_id")) {
            sendError(resp, 400, "reservation_id is required.");
            return;
        }
        int resId = body.get("reservation_id").getAsInt();
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE RESERVATION SET status = 'CANCELLED' WHERE reservation_id = ? AND user_id = ? AND status = 'CONFIRMED'")) {
            ps.setInt(1, resId);
            ps.setInt(2, userId);
            int updated = ps.executeUpdate();
            writeJson(resp, 200, Map.of("ok", true, "updated", updated));
        }
    }

    private void handleCreateEvent(Connection conn, int userId, JsonObject body, HttpServletResponse resp)
            throws SQLException, IOException {
        if (!body.has("reservation_id")) {
            sendError(resp, 400, "reservation_id is required.");
            return;
        }
        int resId = body.get("reservation_id").getAsInt();
        String title = UserServlet.getStr(body, "title");
        String desc = UserServlet.getStr(body, "description");
        String visibility = UserServlet.getStr(body, "visibility");
        if (visibility == null || visibility.isEmpty()) visibility = "PUBLIC";
        if (title == null || title.isEmpty()) {
            sendError(resp, 400, "title is required.");
            return;
        }

        // Verify ownership of confirmed reservation
        try (PreparedStatement psChk = conn.prepareStatement(
                "SELECT reservation_id FROM RESERVATION WHERE reservation_id = ? AND user_id = ? AND status = 'CONFIRMED'")) {
            psChk.setInt(1, resId);
            psChk.setInt(2, userId);
            try (ResultSet rs = psChk.executeQuery()) {
                if (!rs.next()) {
                    sendError(resp, 403, "Confirmed reservation not found for user.");
                    return;
                }
            }
        }

        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO EVENT (reservation_id, title, description, visibility) VALUES (?, ?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, resId);
            ps.setString(2, title);
            ps.setString(3, desc != null ? desc : "");
            ps.setString(4, visibility);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                int eventId = keys.next() ? keys.getInt(1) : 0;
                writeJson(resp, 201, Map.of("ok", true, "event_id", eventId));
            }
        }
    }

    private void writeJson(HttpServletResponse resp, int status, Object payload) throws IOException {
        resp.setStatus(status);
        resp.getWriter().write(gson.toJson(payload));
    }

    private void sendError(HttpServletResponse resp, int status, String msg) throws IOException {
        writeJson(resp, status, Map.of("error", msg));
    }
}
