package com.unismart.service;

import com.unismart.db.Database;
import com.unismart.model.AuthenticatedUser;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** بيتأكد إن بوابة الطالب تعرض بيانات صاحبه والتنبيهات المستهدفة له فقط. */
class StudentPortalServiceTest {
    @TempDir
    Path tempDirectory;

    private Database database;
    private PortalService portalService;
    private AuthenticatedUser student;
    private long departmentId;
    private int level;

    /** بيجهز قاعدة بيانات مؤقتة وحساب طالب مرتبط ببيانات تجريبية. */
    @BeforeEach
    void setUp() throws Exception {
        database = new Database(tempDirectory.resolve("student-portal.db"));
        database.initialize();
        portalService = new PortalService(database);
        student = new AuthenticationService(database)
                .authenticate("student01", "1234", "STUDENT").user();
        try (Connection connection = database.getConnection();
             PreparedStatement query = connection.prepareStatement(
                     "SELECT department_id, level FROM students WHERE id=?")) {
            query.setLong(1, student.linkedId());
            try (ResultSet result = query.executeQuery()) {
                result.next();
                departmentId = result.getLong(1);
                level = result.getInt(2);
            }
        }
        clearStudentLifeTables();
    }

    /** بيفرغ جداول حياة الطالب عشان كل اختبار يبدأ من حالة معروفة. */
    private void clearStudentLifeTables() throws Exception {
        String[] tables = {"student_enrollments", "student_fees", "student_attendance",
            "student_documents", "student_notifications", "student_schedule"};
        try (Connection connection = database.getConnection()) {
            for (String table : tables) {
                try (java.sql.Statement statement = connection.createStatement()) {
                    statement.executeUpdate("DELETE FROM " + table);
                }
            }
        }
    }

    /** بيقصر الرسوم والحضور والمواد والمستندات على الطالب المرتبط بالحساب. */
    @Test
    void returnsOnlyTheCurrentStudentsRecords() throws Exception {
        addEnrollment(1, "ENROLLMENT_OWN");
        addEnrollment(2, "ENROLLMENT_OTHER");
        addFee(1, "FEE_OWN");
        addFee(2, "FEE_OTHER");
        addAttendance(1, "ATTENDANCE_OWN");
        addAttendance(2, "ATTENDANCE_OTHER");
        addDocument(1, "DOCUMENT_OWN");
        addDocument(2, "DOCUMENT_OTHER");

        assertEquals(1, portalService.studentEnrollments(student).size());
        assertEquals("ENROLLMENT_OWN", portalService.studentEnrollments(student).get(0)[1]);
        assertEquals(1, portalService.studentFees(student).size());
        assertEquals("FEE_OWN", portalService.studentFees(student).get(0)[0]);
        assertEquals(1, portalService.studentAttendance(student).size());
        assertEquals("ATTENDANCE_OWN", portalService.studentAttendance(student).get(0)[3]);
        assertEquals(1, portalService.studentDocuments(student).size());
        assertEquals("DOCUMENT_OWN", portalService.studentDocuments(student).get(0)[4]);
    }

    /** بيعرض التنبيه العام والتنبيهات المطابقة للطالب وقسمه وفرقته دون غيره. */
    @Test
    void returnsOnlyNotificationsTargetedToTheCurrentStudent() throws Exception {
        addNotification("ALL", null, "NOTICE_ALL");
        addNotification("STUDENT", student.linkedId(), "NOTICE_OWN");
        addNotification("STUDENT", 2L, "NOTICE_OTHER");
        addNotification("DEPARTMENT", departmentId, "NOTICE_DEPARTMENT");
        addNotification("LEVEL", (long) level, "NOTICE_LEVEL");

        List<String[]> notifications = portalService.studentNotifications(student);
        assertEquals(4, notifications.size());
        assertTrue(containsTitle(notifications, "NOTICE_ALL"));
        assertTrue(containsTitle(notifications, "NOTICE_OWN"));
        assertTrue(containsTitle(notifications, "NOTICE_DEPARTMENT"));
        assertTrue(containsTitle(notifications, "NOTICE_LEVEL"));
        assertFalse(containsTitle(notifications, "NOTICE_OTHER"));
    }

    /** بيعرض الجدول الخاص بالقسم والفرقة المرتبطين بالطالب فقط. */
    @Test
    void showsScheduleForTheCurrentStudentsCohortOnly() throws Exception {
        long otherDepartment = findOtherDepartment();
        addSchedule(departmentId, level, "SCHEDULE_OWN");
        addSchedule(otherDepartment, level, "SCHEDULE_OTHER");

        List<String[]> schedule = portalService.studentSchedule(student);
        assertEquals(1, schedule.size());
        assertEquals("SCHEDULE_OWN", schedule.get(0)[8]);
    }

    /** بيخفي النتيجة اختياريًا لما يكون على الطالب رسوم غير مسددة بس. */
    @Test
    void blocksGradesOnlyWhenTheSettingIsEnabledAndFeesAreOutstanding() throws Exception {
        addFee(student.linkedId(), "FEE_OWN");
        assertDoesNotThrow(() -> {
            portalService.studentGrades(student);
        });
        setResultsBlockSetting("1");
        assertThrows(PortalService.ResultsBlockedException.class,
                () -> portalService.studentGrades(student));
        markFeesPaid();
        assertDoesNotThrow(() -> {
            portalService.studentGrades(student);
        });
    }

    /** بيغير إعداد حجب النتائج من قاعدة البيانات المؤقتة للاختبار. */
    private void setResultsBlockSetting(String value) throws Exception {
        try (Connection connection = database.getConnection();
             PreparedStatement update = connection.prepareStatement(
                     "UPDATE system_settings SET setting_value=? WHERE setting_key=?")) {
            update.setString(1, value);
            update.setString(2, "block_results_when_unpaid");
            update.executeUpdate();
        }
    }

    /** بيقفل مديونية الاختبار عشان نتأكد إن النتيجة رجعت تظهر. */
    private void markFeesPaid() throws Exception {
        try (Connection connection = database.getConnection();
             PreparedStatement update = connection.prepareStatement(
                     "UPDATE student_fees SET paid_amount=amount WHERE student_id=?")) {
            update.setLong(1, student.linkedId());
            update.executeUpdate();
        }
    }

    /** بيرجع قسمًا مختلفًا عن قسم الطالب للاختبار. */
    private long findOtherDepartment() throws Exception {
        try (Connection connection = database.getConnection();
             PreparedStatement query = connection.prepareStatement(
                     "SELECT id FROM departments WHERE id<>? ORDER BY id LIMIT 1")) {
            query.setLong(1, departmentId);
            try (ResultSet result = query.executeQuery()) {
                result.next();
                return result.getLong(1);
            }
        }
    }

    /** بيضيف موعدًا تجريبيًا لقسم وفرقة محددين. */
    private void addSchedule(long scheduledDepartment, int scheduledLevel, String instructor)
            throws Exception {
        try (Connection connection = database.getConnection();
             PreparedStatement insert = connection.prepareStatement(
                     "INSERT INTO student_schedule(event_type, course_id, department_id, level, term, "
                             + "study_day, start_time, end_time, instructor) "
                             + "VALUES('محاضرة', 1, ?, ?, 'فصل تجريبي', 'الأحد', '09:00', '10:00', ?)")) {
            insert.setLong(1, scheduledDepartment);
            insert.setInt(2, scheduledLevel);
            insert.setString(3, instructor);
            insert.executeUpdate();
        }
    }

    /** بيتأكد إن عنوانًا محددًا موجود ضمن قائمة التنبيهات. */
    private boolean containsTitle(List<String[]> rows, String title) {
        return rows.stream().anyMatch(row -> title.equals(row[0]));
    }

    /** بيضيف مادة مسجلة لاختبار العزل بين الحسابات. */
    private void addEnrollment(long studentId, String term) throws Exception {
        try (Connection connection = database.getConnection();
             PreparedStatement insert = connection.prepareStatement(
                     "INSERT INTO student_enrollments(student_id, course_id, term) VALUES(?, 1, ?)")) {
            insert.setLong(1, studentId);
            insert.setString(2, term);
            insert.executeUpdate();
        }
    }

    /** بيضيف رسومًا بعلامة مميزة لاختبار العزل بين الحسابات. */
    private void addFee(long studentId, String name) throws Exception {
        try (Connection connection = database.getConnection();
             PreparedStatement insert = connection.prepareStatement(
                     "INSERT INTO student_fees(student_id, fee_name, amount, due_date) "
                             + "VALUES(?, ?, 100, ?)")) {
            insert.setLong(1, studentId);
            insert.setString(2, name);
            insert.setString(3, LocalDate.now().minusDays(1).toString());
            insert.executeUpdate();
        }
    }

    /** بيضيف سجل حضور بعلامة مميزة لاختبار العزل بين الحسابات. */
    private void addAttendance(long studentId, String note) throws Exception {
        try (Connection connection = database.getConnection();
             PreparedStatement insert = connection.prepareStatement(
                     "INSERT INTO student_attendance(student_id, course_id, attendance_date, "
                             + "attendance_status, notes) VALUES(?, 1, '2026-11-13', 'حاضر', ?)")) {
            insert.setLong(1, studentId);
            insert.setString(2, note);
            insert.executeUpdate();
        }
    }

    /** بيضيف مستندًا بعلامة مميزة لاختبار العزل بين الحسابات. */
    private void addDocument(long studentId, String note) throws Exception {
        try (Connection connection = database.getConnection();
             PreparedStatement insert = connection.prepareStatement(
                     "INSERT INTO student_documents(student_id, document_type, notes) VALUES(?, 'شهادة', ?)")) {
            insert.setLong(1, studentId);
            insert.setString(2, note);
            insert.executeUpdate();
        }
    }

    /** بيضيف تنبيهًا موجهًا للاختبار دون خلط بيانات الطلاب. */
    private void addNotification(String targetType, Long targetId, String title) throws Exception {
        try (Connection connection = database.getConnection();
             PreparedStatement insert = connection.prepareStatement(
                     "INSERT INTO student_notifications(target_type, target_id, title, body) "
                             + "VALUES(?, ?, ?, 'نص تجريبي')")) {
            insert.setString(1, targetType);
            if (targetId == null) insert.setNull(2, java.sql.Types.INTEGER);
            else insert.setLong(2, targetId);
            insert.setString(3, title);
            insert.executeUpdate();
        }
    }
}
