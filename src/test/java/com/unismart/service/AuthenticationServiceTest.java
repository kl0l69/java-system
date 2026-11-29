package com.unismart.service;

import com.unismart.db.Database;
import com.unismart.model.LoginResult;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** اختبارات المصادقة الجديدة المبنية على SQLite وPBKDF2. */
class AuthenticationServiceTest {
    @TempDir
    Path tempDirectory;

    private Database database;
    private AuthenticationService authenticationService;

    /** بيجهز قاعدة بيانات مؤقتة بحسابات العرض قبل كل اختبار. */
    @BeforeEach
    void setUp() throws Exception {
        database = new Database(tempDirectory.resolve("test.db"));
        database.initialize();
        authenticationService = new AuthenticationService(database);
    }

    /** بيتأكد إن حساب الأدمن التجريبي بيدخل بالدور وكلمة المرور الصح. */
    @Test
    void authenticatesAdminAccount() {
        LoginResult result = authenticationService.authenticate("admin", "admin123", "ADMIN");
        assertTrue(result.success());
        assertEquals("admin", result.user().username());
    }

    /** بيتأكد إن اختيار دور غير دور الحساب بيرفض الدخول. */
    @Test
    void rejectsWrongRole() {
        LoginResult result = authenticationService.authenticate("admin", "admin123", "STUDENT");
        assertFalse(result.success());
    }

    /** بيتأكد إن المحاولة الخامسة بتقفل الحساب حتى لو كلمة المرور بعدها صح. */
    @Test
    void locksAccountAfterFiveFailedAttempts() {
        for (int attempt = 0; attempt < 5; attempt++) {
            LoginResult result = authenticationService.authenticate("admin", "wrong", "ADMIN");
            assertFalse(result.success());
        }
        assertEquals("الحساب مقفول مؤقتًا، جرّب بعد 15 دقيقة",
                authenticationService.authenticate("admin", "admin123", "ADMIN").message());
    }

    /** بيتأكد إن قاعدة البيانات فيها ثمانية حسابات طلاب على الأقل. */
    @Test
    void seedsStudentDemoAccounts() throws Exception {
        try (var connection = database.getConnection();
             var query = connection.prepareStatement(
                     "SELECT COUNT(*) FROM users WHERE role_code='STUDENT'");
             var result = query.executeQuery()) {
            assertTrue(result.next());
            assertEquals(8, result.getInt(1));
        }
    }
}
