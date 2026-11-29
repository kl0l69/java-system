package com.unismart.service;

import com.unismart.db.Database;
import com.unismart.model.AuthenticatedUser;
import com.unismart.model.LoginResult;
import com.unismart.util.PasswordUtil;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

/** بيتأكد من بيانات الدخول وبيطبق قفل الحساب بعد المحاولات الغلط. */
public class AuthenticationService {
    private static final int MAX_ATTEMPTS = 5;
    private static final long LOCK_MILLIS = 15 * 60 * 1000L;
    private static final Logger LOGGER = Logger.getLogger(AuthenticationService.class.getName());
    private final Database database;

    /** بيربط خدمة الدخول بقاعدة البيانات المستخدمة في التطبيق. */
    public AuthenticationService(Database database) {
        this.database = database;
    }

    /** بيفحص اسم المستخدم والدور وكلمة المرور وبيسجل نتيجة المحاولة. */
    public LoginResult authenticate(String username, String password, String selectedRole) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            return new LoginResult(false, null, "اكتب اسم المستخدم وكلمة المرور");
        }
        try (Connection connection = database.getConnection()) {
            connection.setAutoCommit(false);
            UserRow row = findUser(connection, username.trim());
            LoginResult result = processAttempt(connection, row, password, selectedRole);
            connection.commit();
            return result;
        } catch (SQLException exception) {
            LOGGER.log(Level.SEVERE, "تعذر تنفيذ تسجيل الدخول على قاعدة البيانات", exception);
            return new LoginResult(false, null, "حصلت مشكلة في قاعدة البيانات، جرّب تاني");
        }
    }

    /** بيجيب بيانات الحساب اللازمة للدخول من غير ما يرجع الهاش للواجهة. */
    private UserRow findUser(Connection connection, String username) throws SQLException {
        String sql = "SELECT id, username, password_hash, role_code, display_name, linked_type, linked_id, "
                + "active, failed_attempts, locked_until FROM users WHERE username = ?";
        try (PreparedStatement query = connection.prepareStatement(sql)) {
            query.setString(1, username);
            try (ResultSet result = query.executeQuery()) {
                if (!result.next()) return null;
                Long linkedId = result.getObject("linked_id") == null
                        ? null : result.getLong("linked_id");
                return new UserRow(result.getLong("id"), result.getString("username"),
                        result.getString("password_hash"),
                        result.getString("role_code"), result.getString("display_name"),
                        result.getString("linked_type"), linkedId, result.getInt("active") == 1,
                        result.getInt("failed_attempts"), result.getObject("locked_until") == null
                                ? null : result.getLong("locked_until"));
            }
        }
    }

    /** بيقرر إن كانت المحاولة دخول ناجح أو رفض أو قفل مؤقت. */
    private LoginResult processAttempt(Connection connection, UserRow row, String password,
            String selectedRole) throws SQLException {
        if (row == null) return failed("اسم المستخدم أو كلمة المرور مش صح");
        if (!row.active()) return failed("الحساب متوقف، كلم مدير النظام");
        if (isLocked(row)) return failed("الحساب مقفول مؤقتًا، جرّب بعد 15 دقيقة");
        if (!isValidCredentials(row, password, selectedRole)) {
            return recordFailure(connection, row);
        }
        return completeLogin(connection, row);
    }

    /** بيتأكد إن وقت القفل لسه ساري، وبيسمح بالمحاولة لو انتهى. */
    private boolean isLocked(UserRow row) {
        return row.lockedUntil() != null && row.lockedUntil() > System.currentTimeMillis();
    }

    /** بيتأكد من كلمة المرور والدور اللي اختاره المستخدم. */
    private boolean isValidCredentials(UserRow row, String password, String selectedRole) {
        return row.roleCode().equals(selectedRole) && PasswordUtil.matches(password, row.passwordHash());
    }

    /** بيزود المحاولات الغلط وبيقفل الحساب عند المحاولة الخامسة. */
    private LoginResult recordFailure(Connection connection, UserRow row) throws SQLException {
        int attempts = Math.min(row.failedAttempts() + 1, MAX_ATTEMPTS);
        Long lockedUntil = attempts >= MAX_ATTEMPTS ? System.currentTimeMillis() + LOCK_MILLIS : null;
        String sql = "UPDATE users SET failed_attempts = ?, locked_until = ? WHERE id = ?";
        try (PreparedStatement update = connection.prepareStatement(sql)) {
            update.setInt(1, attempts);
            if (lockedUntil == null) update.setNull(2, java.sql.Types.INTEGER);
            else update.setLong(2, lockedUntil);
            update.setLong(3, row.id());
            update.executeUpdate();
        }
        if (lockedUntil != null) return failed("الحساب اتقفل 15 دقيقة بعد 5 محاولات غلط");
        return failed("اسم المستخدم أو كلمة المرور مش صح");
    }

    /** بيصفر المحاولات ويسجل وقت الدخول ويرجع بيانات المستخدم. */
    private LoginResult completeLogin(Connection connection, UserRow row) throws SQLException {
        String sql = "UPDATE users SET failed_attempts = 0, locked_until = NULL, "
                + "last_login_at = CURRENT_TIMESTAMP WHERE id = ?";
        try (PreparedStatement update = connection.prepareStatement(sql)) {
            update.setLong(1, row.id());
            update.executeUpdate();
        }
        writeAudit(connection, row.id(), "تسجيل دخول", "users");
        AuthenticatedUser user = new AuthenticatedUser(row.id(), row.username(), row.displayName(),
                row.roleCode(), row.linkedType(), row.linkedId());
        return new LoginResult(true, user, "تم تسجيل الدخول بنجاح");
    }

    /** بيسجل عملية الدخول في سجل العمليات. */
    private void writeAudit(Connection connection, long userId, String action, String entity)
            throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO audit_log(user_id, action, entity) VALUES(?, ?, ?)")) {
            insert.setLong(1, userId);
            insert.setString(2, action);
            insert.setString(3, entity);
            insert.executeUpdate();
        }
    }

    /** بيجهز نتيجة رفض موحدة برسالة واضحة للمستخدم. */
    private LoginResult failed(String message) {
        return new LoginResult(false, null, message);
    }

    /** شايلين بيانات الحساب الداخلية بعيد عن الشاشة. */
    private record UserRow(long id, String username, String passwordHash, String roleCode, String displayName,
            String linkedType, Long linkedId, boolean active, int failedAttempts, Long lockedUntil) {
    }
}
