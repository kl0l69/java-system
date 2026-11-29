package com.unismart.service;

import com.unismart.db.Database;
import com.unismart.model.AuthenticatedUser;
import com.unismart.util.PasswordUtil;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** بيسمح للمستخدم يغير كلمة مروره وللأدمن يعيد تعيين كلمات المرور. */
public class PasswordService {
    private final Database database;

    /** بيربط خدمة كلمات المرور بقاعدة البيانات. */
    public PasswordService(Database database) {
        this.database = database;
    }

    /** بيغير كلمة مرور المستخدم الحالي بعد التأكد من القديمة والجديدة. */
    public void changeOwnPassword(AuthenticatedUser user, String currentPassword, String newPassword)
            throws SQLException {
        validateNewPassword(newPassword);
        String oldHash = findPasswordHash(user.id());
        if (oldHash == null || !PasswordUtil.matches(currentPassword, oldHash)) {
            throw new IllegalArgumentException("كلمة المرور الحالية مش صح");
        }
        updatePassword(user.id(), newPassword);
        writeAudit(user.id(), "تغيير كلمة المرور");
    }

    /** بيغير كلمة مرور حساب اختاره مدير النظام وبيصفر محاولات القفل. */
    public void resetPassword(AuthenticatedUser admin, String username, String newPassword)
            throws SQLException {
        requireAdmin(admin);
        validateNewPassword(newPassword);
        long userId = findUserId(username);
        if (userId == 0) throw new IllegalArgumentException("اسم المستخدم مش موجود");
        updatePassword(userId, newPassword);
        writeAudit(admin.id(), "إعادة تعيين كلمة مرور " + username);
    }

    /** بيجيب الهاش المخزن للحساب الحالي للمقارنة الآمنة. */
    private String findPasswordHash(long userId) throws SQLException {
        try (Connection connection = database.getConnection();
             PreparedStatement query = connection.prepareStatement(
                     "SELECT password_hash FROM users WHERE id=?")) {
            query.setLong(1, userId);
            try (ResultSet result = query.executeQuery()) {
                return result.next() ? result.getString(1) : null;
            }
        }
    }

    /** بيدور على رقم حساب بالاسم المحدد باستخدام PreparedStatement. */
    private long findUserId(String username) throws SQLException {
        try (Connection connection = database.getConnection();
             PreparedStatement query = connection.prepareStatement(
                     "SELECT id FROM users WHERE username=? AND active=1")) {
            query.setString(1, username.trim());
            try (ResultSet result = query.executeQuery()) {
                return result.next() ? result.getLong(1) : 0;
            }
        }
    }

    /** بيحفظ الهاش الجديد وبيفك قفل الحساب لو كان مقفول. */
    private void updatePassword(long userId, String password) throws SQLException {
        String sql = "UPDATE users SET password_hash=?, failed_attempts=0, locked_until=NULL WHERE id=?";
        try (Connection connection = database.getConnection();
             PreparedStatement update = connection.prepareStatement(sql)) {
            update.setString(1, PasswordUtil.hashPassword(password));
            update.setLong(2, userId);
            update.executeUpdate();
        }
    }

    /** بيسجل عملية تغيير كلمة المرور من غير تسجيل قيمتها. */
    private void writeAudit(long userId, String action) throws SQLException {
        try (Connection connection = database.getConnection();
             PreparedStatement insert = connection.prepareStatement(
                     "INSERT INTO audit_log(user_id, action, entity) VALUES(?, ?, 'users')")) {
            insert.setLong(1, userId);
            insert.setString(2, action);
            insert.executeUpdate();
        }
    }

    /** بيفرض طول مناسب لكلمة المرور الجديدة قبل ما تتخزن. */
    private void validateNewPassword(String password) {
        if (password == null || password.length() < 8) {
            throw new IllegalArgumentException("كلمة المرور الجديدة لازم تكون 8 حروف على الأقل");
        }
    }

    /** بيمنع إعادة تعيين كلمات مرور غير مدير النظام. */
    private void requireAdmin(AuthenticatedUser user) {
        if (!"ADMIN".equals(user.roleCode())) {
            throw new IllegalArgumentException("إعادة التعيين متاحة لمدير النظام بس");
        }
    }
}
