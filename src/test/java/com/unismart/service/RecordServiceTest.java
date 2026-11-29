package com.unismart.service;

import com.unismart.db.Database;
import com.unismart.model.AuthenticatedUser;
import com.unismart.model.LoginResult;
import com.unismart.model.ModuleDefinition;
import com.unismart.model.TableRecord;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** اختبارات حفظ درجات الكنترول وتطبيق صلاحيات الأدوار. */
class RecordServiceTest {
    @TempDir
    Path tempDirectory;

    private Database database;
    private RecordService recordService;
    private AuthenticatedUser admin;

    /** بيجهز قاعدة بيانات مؤقتة وخدمات النظام قبل كل اختبار. */
    @BeforeEach
    void setUp() throws Exception {
        database = new Database(tempDirectory.resolve("records.db"));
        database.initialize();
        PermissionService permissions = new PermissionService(database);
        recordService = new RecordService(database, permissions);
        LoginResult result = new AuthenticationService(database)
                .authenticate("admin", "admin123", "ADMIN");
        admin = result.user();
    }

    /** بيتأكد إن حفظ مكونات الدرجة بيحسب المجموع والتقدير والمعدل تلقائي. */
    @Test
    void savesCalculatedGrade() throws Exception {
        ModuleDefinition grades = ModuleCatalog.find("grades");
        Map<String, String> values = new LinkedHashMap<>();
        values.put("student_id", "1");
        values.put("course_id", "1");
        values.put("term", "فصل تجريبي");
        values.put("coursework", "28");
        values.put("practical", "18");
        values.put("final_exam", "49");
        recordService.save(grades, 0, values, admin);
        List<TableRecord> rows = recordService.findRecords(grades, "فصل تجريبي", admin);
        assertEquals(1, rows.size());
        assertEquals("95.0", rows.get(0).value("total"));
        assertEquals("A+", rows.get(0).value("letter_grade"));
        assertEquals("4.0", rows.get(0).value("gpa"));
    }

    /** بيرفض الكنترول أي درجة أعلى من الحد المقرر قبل كتابة SQL. */
    @Test
    void rejectsGradeOutsideRange() {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("student_id", "1");
        values.put("course_id", "1");
        values.put("term", "فصل تجريبي");
        values.put("coursework", "31");
        values.put("practical", "18");
        values.put("final_exam", "49");
        assertThrows(IllegalArgumentException.class,
                () -> recordService.save(ModuleCatalog.find("grades"), 0, values, admin));
    }

    /** بيمنع الطالب من قراءة جدول الطلاب العام خارج بوابته الشخصية. */
    @Test
    void blocksStudentFromGeneralStudentRecords() {
        AuthenticatedUser student = new AuthenticationService(database)
                .authenticate("student01", "1234", "STUDENT").user();
        assertThrows(IllegalArgumentException.class,
                () -> recordService.findRecords(ModuleCatalog.find("students"), "", student));
        assertTrue(student.linkedId() > 0);
    }

    /** بيسمح لشئون الطلاب بإدارة الرسوم مع احتساب حالة السداد ومنع تعارض المواعيد. */
    @Test
    void managesStudentFeesAndRejectsScheduleConflicts() throws Exception {
        AuthenticatedUser studentAffairs = new AuthenticationService(database)
                .authenticate("student_affairs", "1234", "STUDENT_AFFAIRS").user();
        ModuleDefinition fees = ModuleCatalog.find("student_fees");
        Map<String, String> fee = new LinkedHashMap<>();
        fee.put("student_id", "1");
        fee.put("fee_name", "رسوم الفصل");
        fee.put("amount", "1000");
        fee.put("paid_amount", "250");
        fee.put("due_date", "2026-12-01");
        fee.put("notes", "");

        recordService.save(fees, 0, fee, studentAffairs);
        List<TableRecord> feeRows = recordService.findRecords(fees, "رسوم الفصل", studentAffairs);
        assertEquals("مدفوع جزئيًا", feeRows.get(0).value("status"));

        fee.put("paid_amount", "1000");
        recordService.save(fees, feeRows.get(0).id(), fee, studentAffairs);
        assertEquals("مدفوع", recordService.findRecords(fees, "رسوم الفصل", studentAffairs)
                .get(0).value("status"));

        ModuleDefinition schedule = ModuleCatalog.find("student_schedule");
        Map<String, String> lesson = scheduleValues("09:00", "10:00", "قاعة 1");
        recordService.save(schedule, 0, lesson, studentAffairs);
        Map<String, String> overlap = scheduleValues("09:30", "10:30", "قاعة 2");
        assertThrows(IllegalArgumentException.class,
                () -> recordService.save(schedule, 0, overlap, studentAffairs));
    }

    /** بيضيف صلاحيات الوحدات الجديدة عند التشغيل مع الحفاظ على سجلات قاعدة قديمة. */
    @Test
    void initializesNewStudentAffairsPermissionsWithoutReplacingExistingData() throws Exception {
        try (Connection connection = database.getConnection();
             PreparedStatement delete = connection.prepareStatement(
                     "DELETE FROM role_permissions WHERE role_code='STUDENT_AFFAIRS' "
                             + "AND module_code='student_fees'")) {
            delete.executeUpdate();
        }
        database.initialize();

        assertTrue(new PermissionService(database)
                .permission("STUDENT_AFFAIRS", "student_fees").canAdd());
        assertEquals(8, recordService.findRecords(ModuleCatalog.find("students"), "", admin).size());
    }

    /** بيبني موعد محاضرة كامل لاختبار التحقق من تعارض المواعيد. */
    private Map<String, String> scheduleValues(String start, String end, String room) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("event_type", "محاضرة");
        values.put("course_id", "1");
        values.put("department_id", "1");
        values.put("level", "1");
        values.put("term", "فصل تجريبي");
        values.put("study_day", "الأحد");
        values.put("event_date", "");
        values.put("start_time", start);
        values.put("end_time", end);
        values.put("room", room);
        values.put("instructor", "محاضر تجريبي");
        return values;
    }
}
