package com.cityrecreation.service;

import com.cityrecreation.model.User;
import com.cityrecreation.util.DatabaseUtil;
import com.cityrecreation.util.PasswordUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;

/**
 * JDBC-backed implementation of GeneralUserService operating against the
 * authoritative MySQL `city_recreation` schema.
 */
public class JdbcGeneralUserService implements GeneralUserService {

    private static final String SELECT_USER_BASE =
            "SELECT u.user_id, u.role_id, r.role_name, u.email, u.password_hash, "
          + "       u.phone_num, u.email_verified, u.twofa_enabled, "
          + "       u.billing_address, u.payment_method_stub "
          + "FROM `USER` u "
          + "JOIN ROLE r ON r.role_id = u.role_id ";

    @Override
    public User authenticate(String email, String password) {
        String normalized = PasswordUtil.normalizeEmail(email);
        if (normalized == null || password == null || password.isEmpty()) {
            return null;
        }
        User user = findByEmail(normalized);
        if (user == null || !PasswordUtil.passwordMatches(password, user.getPasswordHash())) {
            return null;
        }
        return user;
    }

    @Override
    public User register(String email, String password, String phoneNum, String roleName) {
        String normalized = PasswordUtil.normalizeEmail(email);
        if (normalized == null || password == null || password.length() < 8) {
            return null;
        }
        String role = (roleName != null && "RESERVATION_USER".equalsIgnoreCase(roleName.trim()))
                ? "RESERVATION_USER"
                : "GENERAL_USER";

        String sql = "INSERT INTO `USER` "
                + "(role_id, email, password_hash, phone_num, email_verified, twofa_enabled) "
                + "SELECT role_id, ?, ?, ?, FALSE, (role_name = 'RESERVATION_USER') "
                + "FROM ROLE WHERE role_name = ?";

        String cleanPhone = (phoneNum == null || phoneNum.trim().isEmpty()) ? null : phoneNum.trim();
        String hashed = PasswordUtil.hashPassword(password);

        try (Connection conn = DatabaseUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, normalized);
            ps.setString(2, hashed);
            if (cleanPhone == null) {
                ps.setNull(3, Types.VARCHAR);
            } else {
                ps.setString(3, cleanPhone);
            }
            ps.setString(4, role);

            if (ps.executeUpdate() != 1) {
                return null;
            }
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return findById(keys.getInt(1));
                }
            }
        } catch (SQLException e) {
            // Duplicate email (MySQL ER_DUP_ENTRY = 1062)
            if (e.getErrorCode() == 1062) {
                return null;
            }
            throw new IllegalStateException("Failed to register user", e);
        }
        return null;
    }

    @Override
    public boolean markEmailVerified(String email) {
        String normalized = PasswordUtil.normalizeEmail(email);
        if (normalized == null) {
            return false;
        }
        String sql = "UPDATE `USER` SET email_verified = TRUE WHERE email = ?";
        try (Connection conn = DatabaseUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, normalized);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    @Override
    public User findByEmail(String email) {
        String normalized = PasswordUtil.normalizeEmail(email);
        if (normalized == null) {
            return null;
        }
        return findOneUser(SELECT_USER_BASE + "WHERE u.email = ?", normalized);
    }

    @Override
    public User findById(int userId) {
        return findOneUser(SELECT_USER_BASE + "WHERE u.user_id = ?", userId);
    }

    private User findOneUser(String sql, Object param) {
        try (Connection conn = DatabaseUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setObject(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapUser(rs);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    private static User mapUser(ResultSet rs) throws SQLException {
        User u = new User(
                rs.getInt("user_id"),
                rs.getInt("role_id"),
                rs.getString("role_name"),
                rs.getString("email"),
                rs.getString("password_hash"),
                rs.getString("phone_num"),
                rs.getBoolean("email_verified"),
                rs.getBoolean("twofa_enabled")
        );
        u.setBillingAddress(rs.getString("billing_address"));
        u.setPaymentMethodStub(rs.getString("payment_method_stub"));
        return u;
    }

    @Override
    public String getUserRsvp(int userId, int eventId) {
        String sql = "SELECT status FROM EVENT_PARTICIPANT WHERE user_id = ? AND event_id = ?";
        try (Connection conn = DatabaseUtil.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setInt(2, eventId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("status");
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

}
