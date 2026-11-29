package com.unismart.service;

import com.unismart.db.Database;
import com.unismart.model.AuthenticatedUser;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/** بيقرأ بيانات البوابة الشخصية وبيحفظ طلبات الطالب وحضور الموظف. */
public class PortalService {
    private final Database database;

    /** بيربط خدمات البوابة بقاعدة البيانات الحالية. */
    public PortalService(Database database) {
        this.database = database;
    }

    /** بيجيب بيانات الطالب الحالي وقسمه من غير ما يقبل رقم طالب من الشاشة. */
    public String[] studentProfile(AuthenticatedUser user) throws SQLException {
        requireRole(user, "STUDENT");
        String sql = "SELECT s.full_name, s.national_id, d.name, s.program, s.level, s.email, "
                + "s.phone, s.address, s.guardian_name, s.guardian_phone, s.admission_date, s.status "
                + "FROM students s JOIN departments d ON d.id=s.department_id WHERE s.id=?";
        return findOne(sql, user.linkedId());
    }

    /** بيجيب نتائج الطالب اللي سجل دخوله بس. */
    public List<String[]> studentGrades(AuthenticatedUser user) throws SQLException {
        requireRole(user, "STUDENT");
        if (hasUnpaidFeesAndResultsAreBlocked(user)) {
            throw new ResultsBlockedException();
        }
        String sql = "SELECT c.name, g.term, g.coursework, g.practical, g.final_exam, "
                + "g.total, g.letter_grade, g.gpa FROM grades g JOIN courses c ON c.id=g.course_id "
                + "WHERE g.student_id=? ORDER BY g.term, c.name";
        return findRows(sql, user.linkedId());
    }

    /** بيمنع عرض النتيجة بس لو الإعداد شغال وعلى الطالب رسوم مستحقة. */
    private boolean hasUnpaidFeesAndResultsAreBlocked(AuthenticatedUser user) throws SQLException {
        String settingSql = "SELECT setting_value FROM system_settings "
                + "WHERE setting_key='block_results_when_unpaid'";
        try (Connection connection = database.getConnection();
             PreparedStatement setting = connection.prepareStatement(settingSql);
             ResultSet result = setting.executeQuery()) {
            if (!result.next()) return false;
            String value = result.getString(1);
            if (!"1".equals(value)) return false;
            return hasUnpaidFees(connection, linkedId(user));
        }
    }

    /** بيتأكد إن فيه فاتورة غير مسددة للطالب الحالي فقط. */
    private boolean hasUnpaidFees(Connection connection, long studentId) throws SQLException {
        String sql = "SELECT EXISTS(SELECT 1 FROM student_fees "
                + "WHERE student_id=? AND paid_amount<amount AND date(due_date)<=date('now'))";
        try (PreparedStatement query = connection.prepareStatement(sql)) {
            query.setLong(1, studentId);
            try (ResultSet result = query.executeQuery()) {
                return result.next() && result.getInt(1) == 1;
            }
        }
    }

    /** بيجيب طلبات الطالب الحالي وحالاتها. */
    public List<String[]> studentRequests(AuthenticatedUser user) throws SQLException {
        requireRole(user, "STUDENT");
        return findRows("SELECT request_type, details, status, created_at FROM student_requests "
                + "WHERE student_id=? ORDER BY id DESC", user.linkedId());
    }

    /** بيجيب المواد المسجلة للطالب الحالي فقط. */
    public List<String[]> studentEnrollments(AuthenticatedUser user) throws SQLException {
        requireRole(user, "STUDENT");
        return findRows("SELECT c.name, e.term, e.status FROM student_enrollments e "
                + "JOIN courses c ON c.id=e.course_id WHERE e.student_id=? "
                + "ORDER BY e.term DESC, c.name", user.linkedId());
    }

    /** بيعرض فواتير الطالب وحالة سدادها من غير بيانات طلاب آخرين. */
    public List<String[]> studentFees(AuthenticatedUser user) throws SQLException {
        requireRole(user, "STUDENT");
        return findRows("SELECT fee_name, amount, paid_amount, amount-paid_amount, status, due_date "
                + "FROM student_fees WHERE student_id=? ORDER BY due_date DESC", user.linkedId());
    }

    /** بيعرض سجل حضور الطالب المسجل دخوله فقط. */
    public List<String[]> studentAttendance(AuthenticatedUser user) throws SQLException {
        requireRole(user, "STUDENT");
        return findRows("SELECT c.name, a.attendance_date, a.attendance_status, a.notes "
                + "FROM student_attendance a JOIN courses c ON c.id=a.course_id "
                + "WHERE a.student_id=? ORDER BY a.attendance_date DESC", user.linkedId());
    }

    /** بيعرض مواعيد الفرقة والقسم المرتبطين بملف الطالب. */
    public List<String[]> studentSchedule(AuthenticatedUser user) throws SQLException {
        requireRole(user, "STUDENT");
        if (user.linkedId() == null) throw new IllegalArgumentException("الحساب مش مربوط ببيانات شخصية");
        String sql = "SELECT ss.event_type, c.name, ss.term, ss.study_day, ss.event_date, "
                + "ss.start_time, ss.end_time, ss.room, ss.instructor "
                + "FROM student_schedule ss JOIN courses c ON c.id=ss.course_id "
                + "JOIN students s ON s.id=? AND s.department_id=ss.department_id AND s.level=ss.level "
                + "ORDER BY ss.term DESC, ss.event_date, ss.study_day, ss.start_time";
        return findRows(sql, user.linkedId());
    }

    /** بيعرض التنبيهات العامة أو المستهدفة للطالب أو قسمه أو فرقته فقط. */
    public List<String[]> studentNotifications(AuthenticatedUser user) throws SQLException {
        requireRole(user, "STUDENT");
        if (user.linkedId() == null) throw new IllegalArgumentException("الحساب مش مربوط ببيانات شخصية");
        String sql = "SELECT n.title, n.body, n.created_at, n.expires_at "
                + "FROM student_notifications n JOIN students s ON s.id=? "
                + "WHERE (n.target_type='ALL' "
                + "OR (n.target_type='STUDENT' AND n.target_id=s.id) "
                + "OR (n.target_type='DEPARTMENT' AND n.target_id=s.department_id) "
                + "OR (n.target_type='LEVEL' AND n.target_id=s.level)) "
                + "AND (n.expires_at='' OR date(n.expires_at)>=date('now')) "
                + "ORDER BY n.id DESC";
        return findRows(sql, user.linkedId());
    }

    /** بيعرض سجل المستندات المرتبط بالطالب الحالي فقط. */
    public List<String[]> studentDocuments(AuthenticatedUser user) throws SQLException {
        requireRole(user, "STUDENT");
        return findRows("SELECT document_type, reference_number, issue_date, expiry_date, notes "
                + "FROM student_documents WHERE student_id=? ORDER BY id DESC", user.linkedId());
    }

    /** بيضيف طلب طالب جديد بالحالة الافتراضية من غير السماح بتغييرها من البوابة. */
    public void addStudentRequest(AuthenticatedUser user, String type, String details)
            throws SQLException {
        requireRole(user, "STUDENT");
        requireText(type, "نوع الطلب");
        requireText(details, "التفاصيل");
        String sql = "INSERT INTO student_requests(student_id, request_type, details) VALUES(?, ?, ?)";
        try (Connection connection = database.getConnection();
             PreparedStatement insert = connection.prepareStatement(sql)) {
            insert.setLong(1, linkedId(user));
            insert.setString(2, type.trim());
            insert.setString(3, details.trim());
            insert.executeUpdate();
            addAudit(connection, user, "تقديم طلب", "student_requests");
        }
    }

    /** بيجيب بيانات الموظف الحالي من غير ما يطلع بيانات موظفين تانيين. */
    public String[] employeeProfile(AuthenticatedUser user) throws SQLException {
        requireRole(user, "EMPLOYEE");
        String sql = "SELECT e.full_name, e.national_id, d.name, e.job_title, e.email "
                + "FROM employees e LEFT JOIN departments d ON d.id=e.department_id WHERE e.id=?";
        return findOne(sql, user.linkedId());
    }

    /** بيجيب إجازات الموظف الحالي وحالة مراجعتها. */
    public List<String[]> employeeLeaves(AuthenticatedUser user) throws SQLException {
        requireRole(user, "EMPLOYEE");
        return findRows("SELECT leave_type, start_date, end_date, reason, status "
                + "FROM employee_leaves WHERE employee_id=? ORDER BY id DESC", user.linkedId());
    }

    /** بيجيب سجل حضور وانصراف الموظف الحالي. */
    public List<String[]> employeeAttendance(AuthenticatedUser user) throws SQLException {
        requireRole(user, "EMPLOYEE");
        return findRows("SELECT work_date, check_in, check_out FROM employee_attendance "
                + "WHERE employee_id=? ORDER BY work_date DESC", user.linkedId());
    }

    /** بيحفظ طلب إجازة للموظف الحالي بعد مراجعة التاريخين. */
    public void addLeave(AuthenticatedUser user, String type, String start, String end, String reason)
            throws SQLException {
        requireRole(user, "EMPLOYEE");
        requireText(type, "نوع الإجازة");
        requireText(reason, "سبب الإجازة");
        validateLeaveDates(start, end);
        insertLeave(user, type, start, end, reason);
    }

    /** بيحفظ طلب إجازة بتاريخ صحيح باستخدام استعلام مجهز. */
    private void insertLeave(AuthenticatedUser user, String type, String start, String end, String reason)
            throws SQLException {
        String sql = "INSERT INTO employee_leaves(employee_id, leave_type, start_date, end_date, reason) "
                + "VALUES(?, ?, ?, ?, ?)";
        try (Connection connection = database.getConnection();
             PreparedStatement insert = connection.prepareStatement(sql)) {
            insert.setLong(1, linkedId(user));
            insert.setString(2, type.trim());
            insert.setString(3, start);
            insert.setString(4, end);
            insert.setString(5, reason.trim());
            insert.executeUpdate();
            addAudit(connection, user, "طلب إجازة", "employee_leaves");
        }
    }

    /** بيسجل حضور أو انصراف الموظف الحالي مرة واحدة في اليوم. */
    public void recordAttendance(AuthenticatedUser user, boolean checkIn) throws SQLException {
        requireRole(user, "EMPLOYEE");
        if (checkIn) recordCheckIn(user);
        else recordCheckOut(user);
    }

    /** بيسجل حضور اليوم من غير ما يسمح بتكرار تسجيل الحضور. */
    private void recordCheckIn(AuthenticatedUser user) throws SQLException {
        String sql = "INSERT OR IGNORE INTO employee_attendance(employee_id, work_date, check_in) "
                + "VALUES(?, ?, ?)";
        try (Connection connection = database.getConnection();
             PreparedStatement insert = connection.prepareStatement(sql)) {
            insert.setLong(1, linkedId(user));
            insert.setString(2, LocalDate.now().toString());
            insert.setString(3, LocalTime.now().withNano(0).toString());
            if (insert.executeUpdate() == 0) throw new IllegalArgumentException("الحضور متسجل النهارده");
            addAudit(connection, user, "تسجيل حضور", "employee_attendance");
        }
    }

    /** بيسجل الانصراف لو الموظف سجل حضور النهارده ولسه ما انصرفش. */
    private void recordCheckOut(AuthenticatedUser user) throws SQLException {
        String sql = "UPDATE employee_attendance SET check_out=? WHERE employee_id=? "
                + "AND work_date=? AND check_out IS NULL";
        try (Connection connection = database.getConnection();
             PreparedStatement update = connection.prepareStatement(sql)) {
            update.setString(1, LocalTime.now().withNano(0).toString());
            update.setLong(2, linkedId(user));
            update.setString(3, LocalDate.now().toString());
            if (update.executeUpdate() == 0) {
                throw new IllegalArgumentException("سجل حضورك الأول أو اتأكد إنك ما سجلتش انصراف قبل كده");
            }
            addAudit(connection, user, "تسجيل انصراف", "employee_attendance");
        }
    }

    /** بيجهز سياق المساعد ببيانات المستخدم نفسه بس. */
    public String personalContext(AuthenticatedUser user) throws SQLException {
        if ("STUDENT".equals(user.roleCode())) return studentContext(user);
        if ("EMPLOYEE".equals(user.roleCode())) return employeeContext(user);
        return "المستخدم: " + user.displayName() + "، الدور: " + user.roleCode();
    }

    /** بيجهز ملخص درجات وطلبات الطالب الحالي فقط للمساعد. */
    private String studentContext(AuthenticatedUser user) throws SQLException {
        List<String[]> grades = studentGrades(user);
        List<String[]> requests = studentRequests(user);
        StringBuilder context = new StringBuilder("بيانات الطالب الحالي ").append(user.displayName());
        for (String[] grade : grades) {
            context.append("\nمادة ").append(grade[0]).append(": ").append(grade[5])
                    .append(" من 100، التقدير ").append(grade[6]).append("، المعدل ").append(grade[7]);
        }
        for (String[] request : requests) {
            context.append("\nطلب ").append(request[0]).append(": الحالة ").append(request[2]);
        }
        return context.toString();
    }

    /** بيجهز ملخص إجازات وحضور الموظف الحالي فقط للمساعد. */
    private String employeeContext(AuthenticatedUser user) throws SQLException {
        List<String[]> leaves = employeeLeaves(user);
        List<String[]> attendance = employeeAttendance(user);
        StringBuilder context = new StringBuilder("بيانات الموظف الحالي ").append(user.displayName());
        for (String[] leave : leaves) {
            context.append("\nإجازة ").append(leave[0]).append(" من ").append(leave[1])
                    .append(" إلى ").append(leave[2]).append(": الحالة ").append(leave[4]);
        }
        for (String[] entry : attendance) {
            context.append("\nحضور ").append(entry[0]).append(": دخول ")
                    .append(entry[1]).append("، خروج ").append(entry[2]);
        }
        return context.toString();
    }

    /** بيقرأ صف واحد من استعلام محدد باستخدام رقم الحساب المرتبط بالمستخدم. */
    private String[] findOne(String sql, Long personId) throws SQLException {
        if (personId == null) throw new IllegalArgumentException("الحساب مش مربوط ببيانات شخصية");
        try (Connection connection = database.getConnection();
             PreparedStatement query = connection.prepareStatement(sql)) {
            query.setLong(1, personId);
            try (ResultSet result = query.executeQuery()) {
                if (!result.next()) return new String[0];
                return readColumns(result);
            }
        }
    }

    /** بيقرأ صفوف جدول شخصي مع تقييد الاستعلام برقم المستخدم الحالي. */
    private List<String[]> findRows(String sql, Long personId) throws SQLException {
        if (personId == null) throw new IllegalArgumentException("الحساب مش مربوط ببيانات شخصية");
        List<String[]> rows = new ArrayList<>();
        try (Connection connection = database.getConnection();
             PreparedStatement query = connection.prepareStatement(sql)) {
            query.setLong(1, personId);
            try (ResultSet result = query.executeQuery()) {
                while (result.next()) rows.add(readColumns(result));
            }
        }
        return rows;
    }

    /** بيحول أعمدة نتيجة الاستعلام لصف نصي للعرض. */
    private String[] readColumns(ResultSet result) throws SQLException {
        int count = result.getMetaData().getColumnCount();
        String[] row = new String[count];
        for (int index = 0; index < count; index++) {
            String value = result.getString(index + 1);
            row[index] = value == null ? "" : value;
        }
        return row;
    }

    /** بيتأكد إن التاريخين بصيغة صحيحة وإن النهاية مش قبل البداية. */
    private void validateLeaveDates(String start, String end) {
        LocalDate startDate;
        LocalDate endDate;
        try {
            startDate = LocalDate.parse(start);
            endDate = LocalDate.parse(end);
        } catch (DateTimeParseException | NullPointerException exception) {
            throw new IllegalArgumentException("اكتب التاريخ بالشكل سنة-شهر-يوم");
        }
        if (endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("نهاية الإجازة ماينفعش تكون قبل بدايتها");
        }
    }

    /** بيتأكد إن المستخدم من الدور المطلوب قبل الوصول لبيانات البوابة. */
    private void requireRole(AuthenticatedUser user, String roleCode) {
        if (!roleCode.equals(user.roleCode())) throw new IllegalArgumentException("الوحدة دي مش متاحة لدورك");
    }

    /** بيرجع الرقم الداخلي المربوط بالحساب الشخصي. */
    private long linkedId(AuthenticatedUser user) {
        if (user.linkedId() == null) throw new IllegalArgumentException("الحساب مش مربوط ببيانات شخصية");
        return user.linkedId();
    }

    /** بيرفض أي خانة مطلوبة فاضية قبل حفظ الطلب. */
    private void requireText(String value, String label) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(label + " مطلوب");
    }

    /** بيكتب العملية الشخصية في سجل التدقيق. */
    private void addAudit(Connection connection, AuthenticatedUser user, String action, String entity)
            throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO audit_log(user_id, action, entity) VALUES(?, ?, ?)")) {
            insert.setLong(1, user.id());
            insert.setString(2, action);
            insert.setString(3, entity);
            insert.executeUpdate();
        }
    }

    /** خطأ محدد عشان الواجهة تقدر تخفي الدرجات من غير ما تعطل باقي البوابة. */
    public static class ResultsBlockedException extends IllegalArgumentException {
        /** بيرجع رسالة مختصرة تشرح سبب إخفاء النتيجة. */
        public ResultsBlockedException() {
            super("النتائج هتظهر بعد تسوية المتأخرات الدراسية");
        }
    }
}
