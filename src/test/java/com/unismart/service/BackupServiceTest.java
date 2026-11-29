package com.unismart.service;

import com.unismart.db.Database;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** بيتأكد إن نسخة قاعدة SQLite الاحتياطية بتتكتب في ملف مستقل. */
class BackupServiceTest {
    @TempDir
    Path tempDirectory;

    /** بيعمل قاعدة مؤقتة وبيختبر أمر VACUUM INTO المستخدم للنسخ الاحتياطي. */
    @Test
    void createsReadableDatabaseBackup() throws Exception {
        Database database = new Database(tempDirectory.resolve("source.db"));
        database.initialize();
        Path backup = tempDirectory.resolve("backup.db");
        new BackupService(database).createBackup(backup);
        assertTrue(Files.size(backup) > 0);
        Database copy = new Database(backup);
        try (Connection connection = copy.getConnection()) {
            assertTrue(connection.isValid(2));
        }
    }
}
