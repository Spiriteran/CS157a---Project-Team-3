package com.cityrecreation.controller;

import com.cityrecreation.sql.*;

import com.cityrecreation.util.DatabaseUtil;
import com.google.gson.Gson;
import com.google.gson.JsonObject;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Handles Admin FRs:
 * - GET  /api/admin/users
 * - POST /api/admin/users/role
 * - POST /api/admin/facilities
 * - POST /api/admin/spaces
 * - POST /api/admin/slots  (with partial-overlap prevention)
 * - POST /api/admin/slots/status
 */
@WebServlet("/api/admin/*")
public class AdminServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private final Gson gson = new Gson();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json; charset=UTF-8");
        Integer adminId = requireAdmin(req, resp);
        if (adminId == null) return;

        String path = req.getPathInfo() == null ? "" : req.getPathInfo();
        if (!"/users".equals(path)) {
            sendError(resp, 404, "Unknown endpoint: " + path);
            return;
        }

        List<Map<String, Object>> rows = new ArrayList<>();
        try (Connection conn = DatabaseUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(AdminSql.LIST_USERS);                  // ACC-06
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("user_id", rs.getInt("user_id"));
                row.put("email", rs.getString("email"));
                row.put("role_name", rs.getString("role_name"));
                row.put("email_verified", rs.getBoolean("email_verified"));
                row.put("twofa_enabled", rs.getBoolean("twofa_enabled"));
                row.put("phone_num", rs.getString("phone_num"));
                row.put("is_active", rs.getBoolean("is_active"));
                rows.add(row);
            }
            writeJson(resp, 200, Map.of("rows", rows));
        } catch (SQLException e) {
            sendError(resp, 500, "Database error: " + e.getMessage());
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json; charset=UTF-8");
        Integer adminId = requireAdmin(req, resp);
        if (adminId == null) return;

        String path = req.getPathInfo() == null ? "" : req.getPathInfo();
        JsonObject body = UserServlet.readJsonBody(req);

        try (Connection conn = DatabaseUtil.getConnection()) {
            if ("/users/role".equals(path)) {
                handleUpdateUserRole(conn, adminId, body, resp);
            } else if ("/users/active".equals(path) || "/users/email".equals(path) || "/users/phone".equals(path)) {
                handleUpdateAccount(conn, adminId, path, body, resp);
            } else if ("/facilities".equals(path)) {
                handleCreateFacility(conn, adminId, body, resp);
            } else if ("/spaces".equals(path)) {
                handleCreateSpace(conn, adminId, body, resp);
            } else if ("/slots".equals(path)) {
                handleCreateSlot(conn, adminId, body, resp);
            } else if ("/slots/status".equals(path)) {
                handleUpdateSlotStatus(conn, adminId, body, resp);
            } else {
                sendError(resp, 404, "Unknown endpoint: " + path);
            }
        } catch (SQLException e) {
            sendError(resp, 500, "Database error: " + e.getMessage());
        }
    }

    private void handleUpdateUserRole(Connection conn, int adminId, JsonObject body, HttpServletResponse resp)
            throws SQLException, IOException {
        if (!body.has("user_id") || !body.has("role_id")) {
            sendError(resp, 400, "user_id and role_id are required.");
            return;
        }
        int targetUserId = body.get("user_id").getAsInt();
        int roleId = body.get("role_id").getAsInt();
        if (roleId < 1 || roleId > 3) {
            sendError(resp, 400, "role_id must be 1 (general), 2 (reservation) or 3 (admin).");
            return;
        }
        if (targetUserId == adminId && roleId != 3) {
            sendError(resp, 409, "You cannot remove your own administrator role.");
            return;
        }
        // D-17 rev: the role change touches nothing but the role. Reservations stay CONFIRMED and holds
        // expire on their own. One transaction locks both USER rows with R-02 rev 2, lower user_id first,
        // so two admins demoting each other serialize (M-ADM-2): the second re-reads its own role under
        // the lock and is refused once the first has committed. A booking confirm locks the same target
        // row first (ReservationServlet.requireEligible), so confirm and demotion serialize too (FR31-h).
        conn.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
        conn.setAutoCommit(false);
        try {
            if (!lockAdminAndTarget(conn, adminId, targetUserId, resp)) return;
            try (PreparedStatement ps = conn.prepareStatement(AdminSql.CHANGE_ROLE)) {                   // A-06
                ps.setInt(1, roleId);
                ps.setInt(2, targetUserId);
                ps.executeUpdate();
            }
            logAction(conn, adminId, "UPDATE_USER_ROLE", "user_id=" + targetUserId + ", role_id=" + roleId);
            conn.commit();
        } catch (SQLException | RuntimeException e) {
            conn.rollback();
            throw e;
        } finally {
            conn.setAutoCommit(true);
        }
        writeJson(resp, 200, Map.of("ok", true));
    }

    /**
     * Locks both USER rows with ACC-05, lower user_id first, and requires the caller to still be an active
     * administrator under that lock. On refusal it rolls back, answers, and returns false.
     */
    private boolean lockAdminAndTarget(Connection conn, int adminId, int targetUserId, HttpServletResponse resp)
            throws SQLException, IOException {
        boolean actingAdmin = false;
        boolean targetFound = false;
        for (int id : new int[] {Math.min(adminId, targetUserId), Math.max(adminId, targetUserId)}) {
            try (PreparedStatement ps = conn.prepareStatement(ReservationSql.READ_LOCK_ELIGIBILITY)) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        if (id == adminId) actingAdmin = rs.getBoolean("is_active") && "ADMIN".equals(rs.getString("role_name"));
                        if (id == targetUserId) targetFound = true;
                    }
                }
            }
        }
        if (!actingAdmin) {
            conn.rollback();
            sendError(resp, 403, "Admin role required.");
            return false;
        }
        if (!targetFound) {
            conn.rollback();
            sendError(resp, 404, "User not found.");
            return false;
        }
        return true;
    }

    /**
     * D-19 activation, plus the email (ADM-02) and phone (N-02) of an account. An administrator cannot
     * deactivate their own account, so at least one active administrator always remains. Nothing is deleted:
     * reservations, holds and favorites stay, and the role is unchanged.
     */
    private void handleUpdateAccount(Connection conn, int adminId, String path, JsonObject body, HttpServletResponse resp)
            throws SQLException, IOException {
        if (!body.has("user_id")) {
            sendError(resp, 400, "user_id is required.");
            return;
        }
        int targetUserId = body.get("user_id").getAsInt();
        String email = null, phone = null;
        Boolean active = null;
        if ("/users/active".equals(path)) {
            if (!body.has("active")) { sendError(resp, 400, "active is required."); return; }
            active = body.get("active").getAsBoolean();
            if (!active && targetUserId == adminId) { sendError(resp, 409, "You cannot deactivate your own account."); return; }
        } else if ("/users/email".equals(path)) {
            email = com.cityrecreation.util.PasswordUtil.normalizeEmail(UserServlet.getStr(body, "email"));
            if (email == null) { sendError(resp, 400, "Enter a valid email address."); return; }
        } else {
            phone = UserServlet.getStr(body, "phone");
            if (!AccountServlet.isUsPhone(phone)) { sendError(resp, 400, "Enter a U.S. phone number such as 408-555-0123."); return; }
        }
        conn.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
        conn.setAutoCommit(false);
        try {
            if (!lockAdminAndTarget(conn, adminId, targetUserId, resp)) return;
            String action;
            if (active != null) {
                ReservationServlet.update(conn, AdminSql.SET_USER_ACTIVE, active, targetUserId);         // ACC-02
                action = active ? "REACTIVATE_USER" : "DEACTIVATE_USER";
            } else if (email != null) {
                ReservationServlet.update(conn, AdminSql.CHANGE_EMAIL, email, targetUserId);             // ADM-02
                action = "ADMIN_CHANGE_EMAIL";
            } else {
                ReservationServlet.update(conn, com.cityrecreation.sql.AccountSql.SAVE_PHONE, phone.trim(), targetUserId);   // N-02
                action = "ADMIN_CHANGE_PHONE";
            }
            logAction(conn, adminId, action, "user_id=" + targetUserId);
            conn.commit();
        } catch (java.sql.SQLIntegrityConstraintViolationException e) {
            conn.rollback();
            sendError(resp, 409, "Another account already uses that email.");
            return;
        } catch (SQLException | RuntimeException e) {
            conn.rollback();
            throw e;
        } finally {
            conn.setAutoCommit(true);
        }
        writeJson(resp, 200, Map.of("ok", true));
    }

    private void handleCreateFacility(Connection conn, int adminId, JsonObject body, HttpServletResponse resp)
            throws SQLException, IOException {
        int cityId = body.get("city_id").getAsInt();
        String name = UserServlet.getStr(body, "name");
        String address = UserServlet.getStr(body, "address");
        // A-02 leaves is_active to its column default (TRUE), as the older statement set explicitly.
        try (PreparedStatement ps = conn.prepareStatement(AdminSql.ADD_FACILITY, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, cityId);
            ps.setString(2, name);
            ps.setString(3, address);
            if (body.has("latitude") && !body.get("latitude").isJsonNull())
                ps.setBigDecimal(4, body.get("latitude").getAsBigDecimal());
            else ps.setNull(4, Types.DECIMAL);
            if (body.has("longitude") && !body.get("longitude").isJsonNull())
                ps.setBigDecimal(5, body.get("longitude").getAsBigDecimal());
            else ps.setNull(5, Types.DECIMAL);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                int id = keys.next() ? keys.getInt(1) : 0;
                logAction(conn, adminId, "CREATE_FACILITY", "facility_id=" + id + ", name=" + name);
                writeJson(resp, 201, Map.of("ok", true, "facility_id", id));
            }
        }
    }

    private void handleCreateSpace(Connection conn, int adminId, JsonObject body, HttpServletResponse resp)
            throws SQLException, IOException {
        Object[] v;
        int facilityId;
        try {
            facilityId = body.get("facility_id").getAsInt();
            v = spaceValues(UserServlet.getStr(body, "name"), UserServlet.getStr(body, "space_type"),
                    UserServlet.getStr(body, "access_fee"), UserServlet.getStr(body, "is_reservable"),
                    UserServlet.getStr(body, "reservation_fee"), UserServlet.getStr(body, "description"));
        } catch (IllegalArgumentException | NullPointerException e) {
            sendError(resp, 400, e.getMessage() == null ? "facility_id is required." : e.getMessage());
            return;
        }
        try (PreparedStatement ps = conn.prepareStatement(SpaceSql.ADD_SPACE, Statement.RETURN_GENERATED_KEYS)) {  // PAY-02h
            ps.setInt(1, facilityId);
            for (int i = 0; i < v.length; i++) ps.setObject(i + 2, v[i]);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                int id = keys.next() ? keys.getInt(1) : 0;
                logAction(conn, adminId, "CREATE_SPACE", "space_id=" + id + ", name=" + v[0]);
                writeJson(resp, 201, Map.of("ok", true, "space_id", id));
            }
        }
    }

    /**
     * {name, type, access fee, reservable, reservation fee, description} in the parameter order shared by
     * PAY-02h and PAY-02i. Throws IllegalArgumentException with the message to show.
     */
    static Object[] spaceValues(String name, String type, String accessFee, String reservable,
                                String reservationFee, String description) {
        if (name == null || name.isBlank() || type == null || type.isBlank()) {
            throw new IllegalArgumentException("Space name and type are required.");
        }
        BigDecimal access, reserve;
        try {
            access = SpaceAccess.money(accessFee == null ? null : accessFee.trim());
            reserve = SpaceAccess.money(reservationFee == null ? null : reservationFee.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Fees must be numbers.");
        }
        BigDecimal max = new BigDecimal("10000");
        if (access.signum() < 0 || reserve.signum() < 0 || access.compareTo(max) > 0 || reserve.compareTo(max) > 0) {
            throw new IllegalArgumentException("Fees must be between 0 and 10000.");
        }
        boolean canReserve = SpaceAccess.truthy(reservable);
        if (!canReserve && reserve.signum() > 0) {
            throw new IllegalArgumentException("A space that cannot be reserved cannot have a reservation fee.");
        }
        String text = description == null || description.isBlank() ? null : description.trim();
        if (text != null && text.length() > 500) throw new IllegalArgumentException("Keep the description under 500 characters.");
        return new Object[]{name.trim(), type.trim(), access, canReserve, reserve, text};
    }

    /** "2026-12-10T18:00" or "2026-12-10 18:00[:ss]" as "2026-12-10 18:00:00"; null if it does not parse. */
    static String normalizeTimestamp(String raw) {
        if (raw == null) return null;
        String v = raw.trim().replace('T', ' ');
        if (v.length() == 16) v += ":00";
        try {
            java.time.LocalDateTime.parse(v, TIMESTAMP);
            return v;
        } catch (java.time.format.DateTimeParseException e) {
            return null;
        }
    }

    private static final java.time.format.DateTimeFormatter TIMESTAMP =
            java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** CLK-01: the same clock that hold, confirm and slot listing compare against. */
    static java.time.LocalDateTime databaseNow(Connection conn) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(AdminSql.DB_NOW); ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getObject("db_now", java.time.LocalDateTime.class);
        }
    }

    /** Both times parse, end is after start, and the slot begins in the future. */
    static String slotTimeProblem(String start, String end, java.time.LocalDateTime now) {
        if (start == null || end == null) return "Times must look like 2026-12-10 18:00.";
        java.time.LocalDateTime s = java.time.LocalDateTime.parse(start, TIMESTAMP);
        java.time.LocalDateTime e = java.time.LocalDateTime.parse(end, TIMESTAMP);
        if (!e.isAfter(s)) return "End time must be after start time.";
        if (!s.isAfter(now)) return "New time slots must start in the future.";
        return null;
    }

    private void handleCreateSlot(Connection conn, int adminId, JsonObject body, HttpServletResponse resp)
            throws SQLException, IOException {
        int spaceId = body.get("space_id").getAsInt();
        String startTime = normalizeTimestamp(UserServlet.getStr(body, "start_time"));
        String endTime = normalizeTimestamp(UserServlet.getStr(body, "end_time"));
        String status = UserServlet.getStr(body, "status");
        if (status == null || status.isEmpty()) status = "AVAILABLE";
        if (!isSettableSlotStatus(status)) {
            sendError(resp, 400, SLOT_STATUS_MESSAGE);
            return;
        }
        String timeProblem = slotTimeProblem(startTime, endTime, databaseNow(conn));
        if (timeProblem != null) {
            sendError(resp, 400, timeProblem);
            return;
        }

        // A-08 (team SQL) locks the space row first, so two admins adding slots to the same space run one
        // after the other: the second overlap check sees the first one's committed slot. One transaction:
        // A-08, A-04, A-05, A-07, commit. Any refusal or error rolls back.
        conn.setAutoCommit(false);
        try {
            try (PreparedStatement lock = conn.prepareStatement(AdminSql.LOCK_SPACE)) {
                lock.setInt(1, spaceId);
                try (ResultSet rs = lock.executeQuery()) {
                    if (!rs.next()) {
                        conn.rollback();
                        sendError(resp, 404, "Space not found.");
                        return;
                    }
                }
            }
            createSlotLocked(conn, adminId, spaceId, startTime, endTime, status, resp);
        } catch (SQLException | RuntimeException e) {
            conn.rollback();
            throw e;
        } finally {
            conn.setAutoCommit(true);
        }
    }

    /** Runs after A-08 on the same transaction; commits on success, rolls back on overlap. */
    private void createSlotLocked(Connection conn, int adminId, int spaceId, String startTime, String endTime,
                                  String status, HttpServletResponse resp) throws SQLException, IOException {
        // Partial-overlap prevention
        try (PreparedStatement psChk = conn.prepareStatement(AdminSql.FIND_OVERLAPPING_SLOT)) {         // A-04
            psChk.setInt(1, spaceId);
            psChk.setString(2, endTime);
            psChk.setString(3, startTime);
            try (ResultSet rs = psChk.executeQuery()) {
                if (rs.next()) {
                    conn.rollback();
                    sendError(resp, 409, "Time slot overlaps with existing slot_id=" + rs.getInt("slot_id"));
                    return;
                }
            }
        }

        try (PreparedStatement ps = conn.prepareStatement(AdminSql.ADD_SLOT, Statement.RETURN_GENERATED_KEYS)) { // A-05
            ps.setInt(1, spaceId);
            ps.setString(2, startTime);
            ps.setString(3, endTime);
            ps.setString(4, status);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                int id = keys.next() ? keys.getInt(1) : 0;
                logAction(conn, adminId, "CREATE_SLOT", "slot_id=" + id + ", space_id=" + spaceId);
                conn.commit();
                writeJson(resp, 201, Map.of("ok", true, "slot_id", id));
            }
        }
    }

    private void handleUpdateSlotStatus(Connection conn, int adminId, JsonObject body, HttpServletResponse resp)
            throws SQLException, IOException {
        int slotId = body.get("slot_id").getAsInt();
        String status = UserServlet.getStr(body, "status");
        if (!isSettableSlotStatus(status)) {
            sendError(resp, 400, SLOT_STATUS_MESSAGE);
            return;
        }
        try (PreparedStatement ps = conn.prepareStatement("UPDATE TIME_SLOT SET status = ? WHERE slot_id = ?")) {
            ps.setString(1, status);
            ps.setInt(2, slotId);
            ps.executeUpdate();
        }
        logAction(conn, adminId, "UPDATE_SLOT_STATUS", "slot_id=" + slotId + ", status=" + status);
        writeJson(resp, 200, Map.of("ok", true));
    }

    /** A-06 (team SQL); the reservation upgrade in AccountServlet reuses it. */
    static final String UPDATE_USER_ROLE_SQL = AdminSql.CHANGE_ROLE;

    static final String SLOT_STATUS_MESSAGE =
            "Status must be AVAILABLE, OPEN_PLAY or CLOSED. Reserved is derived from reservations.";
    private static final int LOG_ACTION_LIMIT = 255; // SYSTEM_LOG.action VARCHAR(255)

    static boolean isSettableSlotStatus(String status) {
        return "AVAILABLE".equals(status) || "OPEN_PLAY".equals(status) || "CLOSED".equals(status);
    }

    /** Writes one SYSTEM_LOG row, cut to the column length without splitting a character. */
    static void logAction(Connection conn, int userId, String action, String details) throws SQLException {
        String entry = action + ": " + details;
        if (entry.codePointCount(0, entry.length()) > LOG_ACTION_LIMIT) {
            entry = entry.substring(0, entry.offsetByCodePoints(0, LOG_ACTION_LIMIT));
        }
        // A-07: logged_at takes its column default (CURRENT_TIMESTAMP), the same value NOW() wrote before.
        try (PreparedStatement ps = conn.prepareStatement(AdminSql.WRITE_LOG)) {
            ps.setInt(1, userId);
            ps.setString(2, entry);
            ps.executeUpdate();
        }
    }

    private Integer requireAdmin(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        Integer userId = UserServlet.getSessionUserId(req);
        if (userId == null) {
            sendError(resp, 401, "Not logged in.");
            return null;
        }
        if (!Authz.isAdmin(Authz.currentUser(req))) {   // role from the database, not the session
            sendError(resp, 403, "Admin role required.");
            return null;
        }
        return userId;
    }

    private void writeJson(HttpServletResponse resp, int status, Object payload) throws IOException {
        resp.setStatus(status);
        resp.getWriter().write(gson.toJson(payload));
    }

    private void sendError(HttpServletResponse resp, int status, String msg) throws IOException {
        writeJson(resp, status, Map.of("error", msg));
    }
}
