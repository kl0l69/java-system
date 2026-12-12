package com.unismart.db;

import com.unismart.util.PasswordUtil;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Locale;
import java.util.HashSet;
import java.util.Set;

/** مسؤول عن فتح SQLite وإنشاء الجداول والبيانات التجريبية أول مرة. */
public class Database {
    private final Path databaseFile;

    /** بيجهز الاتصال على ملف قاعدة البيانات الافتراضي المطلوب للمشروع. */
    public Database() {
        this(Path.of("data", "unismart.db"));
    }

    /** بيسمح للاختبارات تحدد ملف قاعدة بيانات مؤقت من غير لمس بيانات المستخدم. */
    public Database(Path databaseFile) {
        this.databaseFile = databaseFile;
    }

    /** بينشئ المجلد والجداول وبيحط بيانات تجريبية لو أول تشغيل. */
    public void initialize() throws IOException, SQLException {
        Files.createDirectories(databaseFile.toAbsolutePath().getParent());
        try (Connection connection = getConnection()) {
            runSchema(connection);
            ensureStudentProfileColumns(connection);
            seedWhenEmpty(connection);
            seedPermissions(connection);
        }
    }

    /** بيضيف حقول الملف الشخصي الجديدة لقواعد البيانات الموجودة من غير المساس ببياناتها. */
    private void ensureStudentProfileColumns(Connection connection) throws SQLException {
        Set<String> columns = new HashSet<>();
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("PRAGMA table_info(students)")) {
            while (result.next()) columns.add(result.getString("name"));
        }
        String[][] additions = {
            {"phone", "TEXT NOT NULL DEFAULT ''"},
            {"address", "TEXT NOT NULL DEFAULT ''"},
            {"guardian_name", "TEXT NOT NULL DEFAULT ''"},
            {"guardian_phone", "TEXT NOT NULL DEFAULT ''"},
            {"admission_date", "TEXT NOT NULL DEFAULT ''"},
            {"status", "TEXT NOT NULL DEFAULT 'نشط'"}
        };
        try (Statement statement = connection.createStatement()) {
            for (String[] addition : additions) {
                if (!columns.contains(addition[0])) {
                    statement.execute("ALTER TABLE students ADD COLUMN "
                            + addition[0] + " " + addition[1]);
                }
            }
        }
    }

    /** بيفتح اتصال SQLite وبيشغل قيود العلاقات على الاتصال الحالي. */
    public Connection getConnection() throws SQLException {
        String url = "jdbc:sqlite:" + databaseFile.toAbsolutePath();
        Connection connection = DriverManager.getConnection(url);
        enableForeignKeys(connection);
        return connection;
    }

    /** بيقرأ ملف إنشاء الجداول وينفذ أوامره واحدة واحدة. */
    private void runSchema(Connection connection) throws IOException, SQLException {
        String schema = readSchema();
        String[] commands = schema.split(";");
        try (Statement statement = connection.createStatement()) {
            for (String command : commands) {
                if (!command.isBlank()) {
                    statement.execute(command);
                }
            }
        }
    }

    /** بيقرأ مخطط SQLite من موارد المشروع بترميز UTF-8. */
    private String readSchema() throws IOException {
        InputStream input = Database.class.getResourceAsStream("/db/schema.sql");
        if (input == null) {
            throw new IOException("ملف قاعدة البيانات مش موجود جوه موارد التطبيق");
        }
        StringBuilder text = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(input, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                text.append(line).append('\n');
            }
        }
        return text.toString();
    }

    /** بيشغل قيود المفاتيح الأجنبية لكل اتصال جديد بقاعدة البيانات. */
    private void enableForeignKeys(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
            statement.execute("PRAGMA busy_timeout = 5000");
        }
    }

    /** بيحط بيانات العرض التجريبية مرة واحدة لما جدول المستخدمين يكون فاضي. */
    private void seedWhenEmpty(Connection connection) throws SQLException {
        if (countUsers(connection) > 0) {
            return;
        }
        connection.setAutoCommit(false);
        try {
            seedRoles(connection);
            seedOrganization(connection);
            seedPeople(connection);
            seedCoursesAndGrades(connection);
            seedStudentLife(connection);
            seedAccounts(connection);
            seedPermissions(connection);
            seedAnnouncements(connection);
            seedKnowledge(connection);
            connection.commit();
        } catch (SQLException exception) {
            connection.rollback();
            throw exception;
        } finally {
            connection.setAutoCommit(true);
        }
    }

    /** بيحسب الحسابات الموجودة عشان ما نكررش البيانات التجريبية. */
    private int countUsers(Connection connection) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement("SELECT COUNT(*) FROM users");
             ResultSet result = query.executeQuery()) {
            return result.getInt(1);
        }
    }

    /** بيضيف أدوار الدخول اللي الواجهة بتعرضها للمستخدم. */
    private void seedRoles(Connection connection) throws SQLException {
        String[][] roles = {
            {"ADMIN", "مدير النظام"}, {"COLLEGES", "شئون الكليات"},
            {"DEPARTMENTS", "شئون الأقسام"}, {"STUDENT_AFFAIRS", "شئون الطلاب"},
            {"HR", "شئون الموظفين"}, {"CONTROL", "الكنترول"},
            {"SECURITY", "الأمن"}, {"STUDENT", "طالب"}, {"EMPLOYEE", "موظف أو دكتور"}
        };
        for (String[] role : roles) {
            insertRole(connection, role[0], role[1]);
        }
    }

    /** بيحفظ دور واحد باستخدام استعلام مجهز. */
    private void insertRole(Connection connection, String code, String name) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO roles(code, name_ar) VALUES(?, ?)")) {
            insert.setString(1, code);
            insert.setString(2, name);
            insert.executeUpdate();
        }
    }

    /** بيضيف كليات وأقسام تجريبية بيرتبط بيها الطلاب والموظفين. */
    private void seedOrganization(Connection connection) throws SQLException {
        insertCollege(connection, "تكنولوجيا المعلومات", "د. هالة محمود", "برج العرب");
        insertCollege(connection, "تكنولوجيا الصناعة والطاقة", "د. أحمد علي", "برج العرب");
        insertDepartment(connection, 1, "نظم معلومات", "م. منى إبراهيم");
        insertDepartment(connection, 1, "علوم حاسب", "م. كريم حسن");
        insertDepartment(connection, 2, "ميكاترونكس", "م. سامح فؤاد");
        insertDepartment(connection, 2, "تبريد وتكييف", "م. نجلاء يوسف");
    }

    /** بيضيف كلية ببياناتها الأساسية. */
    private void insertCollege(Connection connection, String name, String dean, String address)
            throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO colleges(name, dean_name, address) VALUES(?, ?, ?)")) {
            insert.setString(1, name);
            insert.setString(2, dean);
            insert.setString(3, address);
            insert.executeUpdate();
        }
    }

    /** بيضيف قسم تابع لكلية محددة. */
    private void insertDepartment(Connection connection, int collegeId, String name, String head)
            throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO departments(college_id, name, head_name) VALUES(?, ?, ?)")) {
            insert.setInt(1, collegeId);
            insert.setString(2, name);
            insert.setString(3, head);
            insert.executeUpdate();
        }
    }

    /** بيضيف ثمانية طلاب وثلاثة موظفين بأرقام تجريبية صحيحة. */
    private void seedPeople(Connection connection) throws SQLException {
        String[] names = {"مريم أحمد", "عمر محمد", "سارة محمود", "يوسف علي",
            "نورهان حسن", "زياد إبراهيم", "ملك خالد", "آدم سمير"};
        for (int index = 0; index < names.length; index++) {
            insertStudent(connection, index, names[index]);
        }
        insertEmployee(connection, 1, "د. هالة محمود", "عميدة الكلية", 12000);
        insertEmployee(connection, 2, "م. كريم حسن", "مدرس مساعد", 9000);
        insertEmployee(connection, 3, "م. سامح فؤاد", "مهندس", 8500);
    }

    /** بيضيف طالب تجريبي ويربطه بقسم من الأقسام الموجودة. */
    private void insertStudent(Connection connection, int index, String name) throws SQLException {
        String nationalId = String.format(Locale.ROOT, "%014d", 30001011234561L + index);
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO students(national_id, full_name, department_id, program, level, email) "
                        + "VALUES(?, ?, ?, ?, ?, ?)")) {
            insert.setString(1, nationalId);
            insert.setString(2, name);
            insert.setInt(3, index % 2 + 1);
            insert.setString(4, "تكنولوجيا المعلومات");
            insert.setInt(5, index % 4 + 1);
            insert.setString(6, "student" + (index + 1) + "@unismart.local");
            insert.executeUpdate();
        }
    }

    /** بيضيف موظف تجريبي بقسمه ومسمى وظيفته. */
    private void insertEmployee(Connection connection, int index, String name, String title, double salary)
            throws SQLException {
        String nationalId = String.format(Locale.ROOT, "%014d", 28001011234561L + index);
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO employees(national_id, full_name, department_id, job_title, salary) "
                        + "VALUES(?, ?, ?, ?, ?)")) {
            insert.setString(1, nationalId);
            insert.setString(2, name);
            insert.setInt(3, index % 2 + 1);
            insert.setString(4, title);
            insert.setDouble(5, salary);
            insert.executeUpdate();
        }
    }

    /** بيضيف المواد ودرجات تجريبية لكل طالب عشان الكنترول يشتغل من أول تشغيل. */
    private void seedCoursesAndGrades(Connection connection) throws SQLException {
        insertCourse(connection, "CS101", "مقدمة في البرمجة", 1);
        insertCourse(connection, "IS201", "قواعد البيانات", 1);
        insertCourse(connection, "MA101", "رياضيات", 2);
        for (int studentId = 1; studentId <= 8; studentId++) {
            for (int courseId = 1; courseId <= 3; courseId++) {
                insertGrade(connection, studentId, courseId);
            }
        }
    }

    /** بيضيف مادة مرتبطة بقسم. */
    private void insertCourse(Connection connection, String code, String name, int departmentId)
            throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO courses(code, name, department_id) VALUES(?, ?, ?)")) {
            insert.setString(1, code);
            insert.setString(2, name);
            insert.setInt(3, departmentId);
            insert.executeUpdate();
        }
    }

    /** بيحسب درجات تجريبية ويحفظ الإجمالي والتقدير والمعدل. */
    private void insertGrade(Connection connection, int studentId, int courseId) throws SQLException {
        double coursework = 20 + studentId % 10;
        double practical = 14 + courseId;
        double finalExam = 34 + (studentId + courseId) % 17;
        double total = coursework + practical + finalExam;
        String letter = gradeLetter(total);
        double gpa = gradeGpa(total);
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO grades(student_id, course_id, term, coursework, practical, final_exam, "
                        + "total, letter_grade, gpa) VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            insert.setInt(1, studentId);
            insert.setInt(2, courseId);
            insert.setString(3, "الفصل الأول 2025");
            insert.setDouble(4, coursework);
            insert.setDouble(5, practical);
            insert.setDouble(6, finalExam);
            insert.setDouble(7, total);
            insert.setString(8, letter);
            insert.setDouble(9, gpa);
            insert.executeUpdate();
        }
    }

    /** بيضيف بيانات التشغيل اليومية للتسجيل والرسوم والحضور والجدول والمستندات والتنبيهات. */
    private void seedStudentLife(Connection connection) throws SQLException {
        seedEnrollments(connection);
        seedFees(connection);
        seedAttendance(connection);
        seedSchedule(connection);
        seedDocuments(connection);
        seedNotifications(connection);
        seedEmployeeRecords(connection);
        seedSecurityRecords(connection);
    }

    /** بيربط كل طالب تجريبي بالمواد المسجلة في الفصل الحالي. */
    private void seedEnrollments(Connection connection) throws SQLException {
        String sql = "INSERT INTO student_enrollments(student_id, course_id, term, status) "
                + "VALUES(?, ?, ?, ?)";
        try (PreparedStatement insert = connection.prepareStatement(sql)) {
            for (int studentId = 1; studentId <= 8; studentId++) {
                for (int courseId = 1; courseId <= 3; courseId++) {
                    insert.setInt(1, studentId);
                    insert.setInt(2, courseId);
                    insert.setString(3, "الفصل الأول 2025");
                    insert.setString(4, studentId == 8 && courseId == 3 ? "منسحب" : "مسجل");
                    insert.executeUpdate();
                }
            }
        }
    }

    /** بيضيف فواتير الرسوم والمدفوع منها لكل طالب. */
    private void seedFees(Connection connection) throws SQLException {
        String[][] fees = {
            {"رسوم الفصل الدراسي", "15000", "10000", "2026-12-25"},
            {"أنشطة طلابية", "1200", "1200", "2026-12-10"},
            {"تأمين المعامل", "600", "0", "2027-01-20"}
        };
        String sql = "INSERT INTO student_fees(student_id, fee_name, amount, paid_amount, due_date) "
                + "VALUES(?, ?, ?, ?, ?)";
        try (PreparedStatement insert = connection.prepareStatement(sql)) {
            for (int studentId = 1; studentId <= 8; studentId++) {
                for (String[] fee : fees) {
                    insert.setInt(1, studentId);
                    insert.setString(2, fee[0]);
                    insert.setDouble(3, Double.parseDouble(fee[1]));
                    insert.setDouble(4, Double.parseDouble(fee[2]));
                    insert.setString(5, fee[3]);
                    insert.executeUpdate();
                }
            }
        }
    }

    /** بيضيف سجل حضور تجريبي لكل طالب في مواده الثلاثة. */
    private void seedAttendance(Connection connection) throws SQLException {
        String[] dates = {"2026-11-02", "2026-11-09", "2026-11-16", "2026-11-23", "2026-11-30",
            "2026-12-07"};
        String[] statuses = {"حاضر", "حاضر", "متأخر", "حاضر", "غائب", "حاضر"};
        String sql = "INSERT INTO student_attendance(student_id, course_id, attendance_date, "
                + "attendance_status, notes) VALUES(?, ?, ?, ?, ?)";
        try (PreparedStatement insert = connection.prepareStatement(sql)) {
            for (int studentId = 1; studentId <= 8; studentId++) {
                for (int courseId = 1; courseId <= 3; courseId++) {
                    for (int day = 0; day < dates.length; day++) {
                        insert.setInt(1, studentId);
                        insert.setInt(2, courseId);
                        insert.setString(3, dates[day]);
                        insert.setString(4, statuses[(day + courseId) % statuses.length]);
                        insert.setString(5, "");
                        insert.executeUpdate();
                    }
                }
            }
        }
    }

    /** بيضيف جدول المحاضرات والامتحانات لكل قسم وفرقة. */
    private void seedSchedule(Connection connection) throws SQLException {
        String[][] lectures = {
            {"1", "الأحد", "09:00", "10:30", "قاعة 101", "م. كريم حسن"},
            {"1", "الثلاثاء", "11:00", "12:30", "معمل 204", "م. منى إبراهيم"},
            {"2", "الاثنين", "09:00", "10:30", "مدرج 2", "م. سامح فؤاد"}
        };
        String lectureSql = "INSERT INTO student_schedule(event_type, course_id, department_id, "
                + "level, term, study_day, event_date, start_time, end_time, room, instructor) "
                + "VALUES('محاضرة', ?, ?, ?, ?, ?, '', ?, ?, ?, ?)";
        String examSql = "INSERT INTO student_schedule(event_type, course_id, department_id, "
                + "level, term, study_day, event_date, start_time, end_time, room, instructor) "
                + "VALUES('امتحان', ?, ?, ?, ?, '', ?, ?, ?, ?, ?)";
        try (PreparedStatement lecture = connection.prepareStatement(lectureSql);
             PreparedStatement exam = connection.prepareStatement(examSql)) {
            for (int courseId = 1; courseId <= 3; courseId++) {
                String[] row = lectures[courseId - 1];
                int departmentId = Integer.parseInt(row[0]);
                for (int level = 1; level <= 4; level++) {
                    lecture.setInt(1, courseId);
                    lecture.setInt(2, departmentId);
                    lecture.setInt(3, level);
                    lecture.setString(4, "الفصل الأول 2025");
                    lecture.setString(5, row[1]);
                    lecture.setString(6, row[2]);
                    lecture.setString(7, row[3]);
                    lecture.setString(8, row[4]);
                    lecture.setString(9, row[5]);
                    lecture.executeUpdate();

                    exam.setInt(1, courseId);
                    exam.setInt(2, departmentId);
                    exam.setInt(3, level);
                    exam.setString(4, "الفصل الأول 2025");
                    exam.setString(5, String.format(Locale.ROOT, "2027-01-%02d", 10 + courseId));
                    exam.setString(6, "09:00");
                    exam.setString(7, "11:00");
                    exam.setString(8, "قاعة الامتحانات");
                    exam.setString(9, row[5]);
                    exam.executeUpdate();
                }
            }
        }
    }

    /** بيضيف مستندات الطلاب التجريبية. */
    private void seedDocuments(Connection connection) throws SQLException {
        String sql = "INSERT INTO student_documents(student_id, document_type, reference_number, "
                + "issue_date, expiry_date, notes) VALUES(?, ?, ?, ?, ?, ?)";
        try (PreparedStatement insert = connection.prepareStatement(sql)) {
            for (int studentId = 1; studentId <= 8; studentId++) {
                insert.setInt(1, studentId);
                insert.setString(2, "إثبات قيد");
                insert.setString(3, String.format(Locale.ROOT, "UNI-2026-%03d", studentId));
                insert.setString(4, "2026-09-20");
                insert.setString(5, "2027-09-20");
                insert.setString(6, "ساري");
                insert.executeUpdate();

                insert.setInt(1, studentId);
                insert.setString(2, "بطاقة طالب");
                insert.setString(3, String.format(Locale.ROOT, "CARD-2026-%03d", studentId));
                insert.setString(4, "2026-10-01");
                insert.setString(5, "2027-10-01");
                insert.setString(6, "");
                insert.executeUpdate();
            }
        }
    }

    /** بيضيف تنبيهات موجهة للجميع وللقسم وللفرقة ولطالب محدد. */
    private void seedNotifications(Connection connection) throws SQLException {
        String sql = "INSERT INTO student_notifications(target_type, target_id, title, body, "
                + "expires_at) VALUES(?, ?, ?, ?, ?)";
        try (PreparedStatement insert = connection.prepareStatement(sql)) {
            insertRow(insert, "ALL", null, "بدء تسجيل المقررات",
                    "تسجيل المقررات للفصل الثاني متاح من الأحد حتى الخميس على بوابة الطالب.",
                    "2027-02-15");
            insertRow(insert, "DEPARTMENT", 1, "ورشة قواعد البيانات",
                    "ورشة عملية لقسم نظم المعلومات في معمل 204 يوم الثلاثاء الساعة الحادية عشرة.",
                    "2027-01-30");
            insertRow(insert, "LEVEL", 2, "مراجعة قبل الامتحان",
                    "مراجعة مفتوحة لمقرر قواعد البيانات قبل الامتحان النهائي في المدرج الثاني.",
                    "2027-01-15");
            insertRow(insert, "STUDENT", 1, "تحديث بياناتك",
                    "يرجى تحديث رقم الهاتف والعنوان من صفحة الملف الشخصي قبل نهاية الشهر.",
                    "2027-01-05");
        }
    }

    /** بيكتب صف تنبيه واحد بالمعاملات المطلوبة. */
    private void insertRow(PreparedStatement insert, String targetType, Integer targetId,
            String title, String body, String expiresAt) throws SQLException {
        insert.setString(1, targetType);
        if (targetId == null) insert.setNull(2, java.sql.Types.INTEGER);
        else insert.setInt(2, targetId);
        insert.setString(3, title);
        insert.setString(4, body);
        insert.setString(5, expiresAt);
        insert.executeUpdate();
    }

    /** بيضيف إجازات وسجل حضور للموظفين التجريبيين. */
    private void seedEmployeeRecords(Connection connection) throws SQLException {
        String leaveSql = "INSERT INTO employee_leaves(employee_id, leave_type, start_date, "
                + "end_date, reason, status) VALUES(?, ?, ?, ?, ?, ?)";
        try (PreparedStatement insert = connection.prepareStatement(leaveSql)) {
            insert.setInt(1, 1);
            insert.setString(2, "إجازة اعتيادية");
            insert.setString(3, "2026-11-10");
            insert.setString(4, "2026-11-12");
            insert.setString(5, "ظروف عائلية");
            insert.setString(6, "معتمد");
            insert.executeUpdate();

            insert.setInt(1, 1);
            insert.setString(2, "إجازة مرضية");
            insert.setString(3, "2026-10-05");
            insert.setString(4, "2026-10-06");
            insert.setString(5, "تقرير طبي");
            insert.setString(6, "معتمد");
            insert.executeUpdate();

            insert.setInt(1, 2);
            insert.setString(2, "إجازة اعتيادية");
            insert.setString(3, "2027-01-04");
            insert.setString(4, "2027-01-06");
            insert.setString(5, "سفر");
            insert.setString(6, "جديد");
            insert.executeUpdate();
        }
        String attendanceSql = "INSERT INTO employee_attendance(employee_id, work_date, check_in, "
                + "check_out) VALUES(?, ?, ?, ?)";
        String[] workDays = {"2026-12-07", "2026-12-08", "2026-12-09", "2026-12-10",
            "2026-12-11"};
        try (PreparedStatement insert = connection.prepareStatement(attendanceSql)) {
            for (int employeeId = 1; employeeId <= 3; employeeId++) {
                for (int day = 0; day < workDays.length; day++) {
                    insert.setInt(1, employeeId);
                    insert.setString(2, workDays[day]);
                    insert.setString(3, String.format(Locale.ROOT, "08:%02d", 45 + day % 10));
                    insert.setString(4, String.format(Locale.ROOT, "16:%02d", 50 + day % 8));
                    insert.executeUpdate();
                }
            }
        }
    }

    /** بيضيف حركات الأمن والزوار والبلاغات التجريبية. */
    private void seedSecurityRecords(Connection connection) throws SQLException {
        String logSql = "INSERT INTO security_logs(person_name, movement, gate_name, occurred_at) "
                + "VALUES(?, ?, ?, ?)";
        String[][] movements = {
            {"مريم أحمد", "دخول", "البوابة الرئيسية", "2026-12-10 08:15:00"},
            {"عمر محمد", "دخول", "بوابة الكلية", "2026-12-10 08:40:00"},
            {"د. هالة محمود", "دخول", "البوابة الرئيسية", "2026-12-10 09:05:00"},
            {"عمر محمد", "خروج", "بوابة الكلية", "2026-12-10 15:20:00"},
            {"سارة محمود", "دخول", "بوابة المعامل", "2026-12-11 10:10:00"},
            {"سارة محمود", "خروج", "بوابة المعامل", "2026-12-11 13:45:00"}
        };
        try (PreparedStatement insert = connection.prepareStatement(logSql)) {
            for (String[] movement : movements) {
                insert.setString(1, movement[0]);
                insert.setString(2, movement[1]);
                insert.setString(3, movement[2]);
                insert.setString(4, movement[3]);
                insert.executeUpdate();
            }
        }
        String visitorSql = "INSERT INTO visitors(full_name, national_id, host_name, purpose, "
                + "check_in, check_out) VALUES(?, ?, ?, ?, ?, ?)";
        try (PreparedStatement insert = connection.prepareStatement(visitorSql)) {
            insert.setString(1, "خالد عبد الله");
            insert.setString(2, "29001011234571");
            insert.setString(3, "د. هالة محمود");
            insert.setString(4, "اجتماع مجلس الكلية");
            insert.setString(5, "2026-12-10 10:00:00");
            insert.setString(6, "2026-12-10 12:30:00");
            insert.executeUpdate();

            insert.setString(1, "هند مصطفى");
            insert.setString(2, "29501011234582");
            insert.setString(3, "م. كريم حسن");
            insert.setString(4, "صيانة معمل الحاسب");
            insert.setString(5, "2026-12-11 09:30:00");
            insert.setString(6, null);
            insert.executeUpdate();
        }
        String incidentSql = "INSERT INTO incidents(title, details, severity, status) "
                + "VALUES(?, ?, ?, ?)";
        try (PreparedStatement insert = connection.prepareStatement(incidentSql)) {
            insert.setString(1, "تأخر فتح بوابة المعامل");
            insert.setString(2, "البوابة الجانبية للمعامل فضلت مقفولة ربع ساعة عن موعدها.");
            insert.setString(3, "منخفض");
            insert.setString(4, "مغلق");
            insert.executeUpdate();

            insert.setString(1, "تكرار دخول من غير بطاقة");
            insert.setString(2, "طالب دخل من بوابة الزوار مرتين في نفس الأسبوع.");
            insert.setString(3, "متوسط");
            insert.setString(4, "قيد المتابعة");
            insert.executeUpdate();
        }
    }

    /** بيرجع التقدير الحرفي المناسب للدرجة النهائية. */
    private String gradeLetter(double total) {
        if (total >= 95) return "A+";
        if (total >= 90) return "A";
        if (total >= 85) return "B+";
        if (total >= 80) return "B";
        if (total >= 75) return "C+";
        if (total >= 70) return "C";
        if (total >= 65) return "D+";
        if (total >= 60) return "D";
        return "F";
    }

    /** بيحول الدرجة لمعدل من أربعة بشكل بسيط للبيانات التجريبية. */
    private double gradeGpa(double total) {
        if (total >= 95) return 4.0;
        if (total >= 90) return 3.7;
        if (total >= 85) return 3.3;
        if (total >= 80) return 3.0;
        if (total >= 75) return 2.7;
        if (total >= 70) return 2.3;
        if (total >= 65) return 2.0;
        if (total >= 60) return 1.7;
        return 0.0;
    }

    /** بيضيف حساب الأدمن وحسابات الأقسام والطلاب والموظفين بكلمات المرور المطلوبة. */
    private void seedAccounts(Connection connection) throws SQLException {
        addUser(connection, "admin", "admin123", "ADMIN", "مدير النظام", null, null);
        addUser(connection, "colleges", "1234", "COLLEGES", "شئون الكليات", null, null);
        addUser(connection, "departments", "1234", "DEPARTMENTS", "شئون الأقسام", null, null);
        addUser(connection, "student_affairs", "1234", "STUDENT_AFFAIRS", "شئون الطلاب", null, null);
        addUser(connection, "hr", "1234", "HR", "شئون الموظفين", null, null);
        addUser(connection, "control", "1234", "CONTROL", "الكنترول", null, null);
        addUser(connection, "security", "1234", "SECURITY", "الأمن", null, null);
        addStudentAccounts(connection);
        addUser(connection, "employee01", "1234", "EMPLOYEE", "د. هالة محمود", "EMPLOYEE", 1L);
        addUser(connection, "doctor01", "1234", "EMPLOYEE", "م. كريم حسن", "EMPLOYEE", 2L);
    }

    /** بيضيف حسابات الدخول للطلاب التجريبيين. */
    private void addStudentAccounts(Connection connection) throws SQLException {
        for (int studentId = 1; studentId <= 8; studentId++) {
            String username = String.format(Locale.ROOT, "student%02d", studentId);
            String name = findStudentName(connection, studentId);
            addUser(connection, username, "1234", "STUDENT", name, "STUDENT", (long) studentId);
        }
    }

    /** بيجيب اسم الطالب عشان يظهر في حسابه بعد تسجيل الدخول. */
    private String findStudentName(Connection connection, int studentId) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement(
                "SELECT full_name FROM students WHERE id = ?")) {
            query.setInt(1, studentId);
            try (ResultSet result = query.executeQuery()) {
                return result.next() ? result.getString(1) : "طالب";
            }
        }
    }

    /** بيحفظ حساب جديد وبيخزن كلمة المرور كهاش مش كنص واضح. */
    private void addUser(Connection connection, String username, String password, String role,
            String displayName, String linkedType, Long linkedId) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO users(username, password_hash, role_code, display_name, linked_type, linked_id) "
                        + "VALUES(?, ?, ?, ?, ?, ?)")) {
            insert.setString(1, username);
            insert.setString(2, PasswordUtil.hashPassword(password));
            insert.setString(3, role);
            insert.setString(4, displayName);
            insert.setString(5, linkedType);
            if (linkedId == null) insert.setNull(6, java.sql.Types.INTEGER);
            else insert.setLong(6, linkedId);
            insert.executeUpdate();
        }
    }

    /** بيحدد الوحدات اللي كل دور يقدر يشوفها في القائمة الرئيسية. */
    private void seedPermissions(Connection connection) throws SQLException {
        String[] all = {"dashboard", "colleges", "departments", "students", "employees", "courses",
            "grades", "student_requests", "student_enrollments", "student_fees",
            "student_attendance", "student_schedule", "student_documents", "student_notifications",
            "employee_leaves", "employee_attendance", "security_logs", "visitors", "incidents",
            "announcements", "users", "role_permissions", "audit_log", "knowledge_base",
            "student_portal", "employee_portal"};
        grant(connection, "ADMIN", all, true, true, true, true);
        grant(connection, "ADMIN", new String[]{"system_settings"}, true, false, true, false);
        grant(connection, "COLLEGES", new String[]{"dashboard", "colleges", "departments", "announcements"},
                true, true, true, false);
        grant(connection, "DEPARTMENTS", new String[]{"dashboard", "departments", "students", "employees",
            "courses", "announcements"}, true, true, true, false);
        grant(connection, "STUDENT_AFFAIRS", new String[]{"dashboard", "students", "student_requests",
            "student_enrollments", "student_fees", "student_attendance", "student_schedule",
            "student_documents", "student_notifications", "announcements"}, true, true, true, false);
        grant(connection, "STUDENT_AFFAIRS", new String[]{"departments", "courses", "grades"},
                true, false, false, false);
        grant(connection, "HR", new String[]{"dashboard", "employees", "employee_leaves",
            "employee_attendance", "announcements"}, true, true, true, false);
        grant(connection, "CONTROL", new String[]{"dashboard", "students", "courses", "grades",
            "announcements"}, true, true, true, false);
        grant(connection, "SECURITY", new String[]{"dashboard", "security_logs", "visitors",
            "incidents"}, true, true, true, false);
        grant(connection, "STUDENT", new String[]{"dashboard", "student_portal", "announcements"},
                true, false, false, false);
        grant(connection, "EMPLOYEE", new String[]{"dashboard", "employee_portal", "announcements"},
                true, false, false, false);
    }

    /** بيحط صلاحيات عرض وتعديل لكل وحدة لدور معين. */
    private void grant(Connection connection, String role, String[] modules, boolean view,
            boolean add, boolean edit, boolean delete) throws SQLException {
        for (String module : modules) {
            try (PreparedStatement insert = connection.prepareStatement(
                    "INSERT OR IGNORE INTO role_permissions(role_code, module_code, can_view, can_add, can_edit, can_delete) "
                            + "VALUES(?, ?, ?, ?, ?, ?)")) {
                insert.setString(1, role);
                insert.setString(2, module);
                insert.setInt(3, view ? 1 : 0);
                insert.setInt(4, add ? 1 : 0);
                insert.setInt(5, edit ? 1 : 0);
                insert.setInt(6, delete ? 1 : 0);
                insert.executeUpdate();
            }
        }
    }

    /** بيضيف إعلانات وأسئلة شائعة عربية عشان تظهر في أول تشغيل. */
    private void seedAnnouncements(Connection connection) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO announcements(title, body, target_role) VALUES(?, ?, ?)")) {
            insert.setString(1, "بداية الفصل الدراسي");
            insert.setString(2, "تابعوا جدول المحاضرات من خلال بوابة النظام.");
            insert.setString(3, "ALL");
            insert.executeUpdate();
            insert.setString(1, "مواعيد الكنترول");
            insert.setString(2, "تقدر تراجع نتيجتك من بوابة الطالب بعد اعتمادها.");
            insert.setString(3, "STUDENT");
            insert.executeUpdate();
        }
    }

    /** بيضيف إجابات محلية للمساعد الذكي من غير إرسال بيانات لأي خدمة خارجية. */
    private void seedKnowledge(Connection connection) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO knowledge_base(category, question, answer, keywords) VALUES(?, ?, ?, ?)")) {
            insert.setString(1, "النظام");
            insert.setString(2, "إزاي أطلع النتيجة؟");
            insert.setString(3, "افتح بوابة الطالب واختار نتيجتي، وهتلاقي الدرجات والمعدل.");
            insert.setString(4, "نتيجة درجات المعدل GPA");
            insert.executeUpdate();
            insert.setString(2, "إزاي أقدم طلب؟");
            insert.setString(3, "من بوابة الطالب اختار طلباتي، واكتب نوع الطلب والتفاصيل.");
            insert.setString(4, "طلب الطلب إثبات قيد تظلم");
            insert.executeUpdate();
            insert.setString(2, "إزاي أسجل الحضور؟");
            insert.setString(3, "من بوابة الموظف استخدم زر تسجيل حضور، وفي نهاية اليوم استخدم تسجيل انصراف.");
            insert.setString(4, "حضور الحضور انصراف الموظف");
            insert.executeUpdate();
        }
    }
}
