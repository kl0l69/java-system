package com.unismart.service;

import com.unismart.db.Database;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/** بيعمل نسخة احتياطية سليمة لقاعدة SQLite من غير نسخ ملفات WAL يدوي. */
public class BackupService {
    private final Database database;

    /** بيربط خدمة النسخ الاحتياطي بقاعدة البيانات الأصلية. */
    public BackupService(Database database) {
        this.database = database;
    }

    /** بينشئ نسخة كاملة من قاعدة البيانات في المسار اللي اختاره الأدمن. */
    public void createBackup(Path destination) throws IOException, SQLException {
        Files.createDirectories(destination.toAbsolutePath().getParent());
        if (Files.exists(destination)) throw new IllegalArgumentException("الملف موجود بالفعل");
        String sql = "VACUUM INTO ?";
        try (Connection connection = database.getConnection();
             PreparedStatement backup = connection.prepareStatement(sql)) {
            backup.setString(1, destination.toAbsolutePath().toString());
            backup.execute();
        }
    }
}
