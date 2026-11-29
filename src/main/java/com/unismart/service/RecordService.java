package com.unismart.service;

import com.unismart.db.Database;
import com.unismart.model.AuthenticatedUser;
import com.unismart.model.ModuleDefinition;
import com.unismart.model.RecordField;
import com.unismart.model.TableRecord;
import com.unismart.util.PasswordUtil;
import com.unismart.util.ValidationUtil;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** بينفذ بحث وإضافة وتعديل ومسح الجداول من خلال تعريفات الوحدات. */
public class RecordService {
    private final Database database;
    private final PermissionService permissionService;

    /** بيربط خدمة السجلات بقاعدة البيانات وخدمة الصلاحيات. */
    public RecordService(Database database, PermissionService permissionService) {
        this.database = database;
        this.permissionService = permissionService;
    }

    /** بيمنع مدير النظام من تعطيل حسابه أو تغيير دوره من الجلسة الحالية. */
    private void protectCurrentAdmin(ModuleDefinition module, long recordId,
            Map<String, String> values, AuthenticatedUser user) {
        if (!"users".equals(module.code()) || recordId != user.id()) return;
        if (!user.roleCode().equals(values.get("role_code"))
                || "0".equals(values.get("active"))) {
            throw new IllegalArgumentException("ماينفعش تغيّر دور أو توقف الحساب اللي داخل بيه");
        }
    }

    /** بيجيب السجلات المطابقة لكلمة البحث بعد التأكد من صلاحية العرض. */
    public List<TableRecord> findRecords(ModuleDefinition module, String search,
            AuthenticatedUser user) throws SQLException {
        permissionService.require(user.roleCode(), module.code(), "view");
        String sql = selectSql(module, search, user);
        List<TableRecord> records = new ArrayList<>();
        try (Connection connection = database.getConnection();
             PreparedStatement query = connection.prepareStatement(sql)) {
            setSearchParameters(query, module, search, user);
            try (ResultSet result = query.executeQuery()) {
                while (result.next()) records.add(readRecord(result, module));
            }
        }
        return records;
    }

    /** بيضيف سجل جديد أو بيعدل سجل موجود وبيسجل العملية في سجل التدقيق. */
    public void save(ModuleDefinition module, long recordId, Map<String, String> values,
            AuthenticatedUser user) throws SQLException {
        String action = recordId == 0 ? "add" : "edit";
        permissionService.require(user.roleCode(), module.code(), action);
        validateValues(module.editableFields(), values);
        validateCrossFields(module, values);
        if ("student_notifications".equals(module.code())) {
            validateNotificationTarget(values);
        }
        if ("student_schedule".equals(module.code())) validateScheduleConflicts(recordId, values);
        protectCurrentAdmin(module, recordId, values, user);
        if ("grades".equals(module.code())) {
            saveGrade(recordId, values, user);
            return;
        }
        saveRegularRecord(module, recordId, values, user);
    }

    /** بيمسح سجل بعد التأكد من الصلاحية ومنع حذف حساب المستخدم الحالي. */
    public void delete(ModuleDefinition module, long recordId, AuthenticatedUser user)
            throws SQLException {
        permissionService.require(user.roleCode(), module.code(), "delete");
        if ("users".equals(module.code()) && recordId == user.id()) {
            throw new IllegalArgumentException("ماينفعش تمسح الحساب اللي داخل بيه");
        }
        try (Connection connection = database.getConnection()) {
            String sql = "DELETE FROM " + module.tableName() + " WHERE id = ?";
            try (PreparedStatement delete = connection.prepareStatement(sql)) {
                delete.setLong(1, recordId);
                if (delete.executeUpdate() == 0) throw new IllegalArgumentException("السجل مش موجود");
            }
            writeAudit(connection, user.id(), "مسح", module.tableName(), recordId);
        } catch (SQLException exception) {
            if (isForeignKeyError(exception)) {
                throw new IllegalArgumentException("مينفعش تمسح السجل ده عشان مرتبط ببيانات تانية");
            }
            throw exception;
        }
    }

    /** بيجهز استعلام البحث من غير ما يدخل نص المستخدم في أسماء الأعمدة. */
    private String selectSql(ModuleDefinition module, String search, AuthenticatedUser user) {
        StringBuilder sql = new StringBuilder("SELECT id");
        for (RecordField field : module.displayFields()) sql.append(", ").append(field.key());
        sql.append(" FROM ").append(module.tableName());
        boolean hasWhere = false;
        boolean filterAnnouncements = "announcements".equals(module.code())
                && !"ADMIN".equals(user.roleCode());
        if (filterAnnouncements) {
            sql.append(" WHERE (target_role = 'ALL' OR target_role = ?)");
            hasWhere = true;
        }
        if (search != null && !search.isBlank()) {
            sql.append(hasWhere ? " AND (" : " WHERE (");
            for (int index = 0; index < module.displayFields().size(); index++) {
                if (index > 0) sql.append(" OR ");
                sql.append("CAST(").append(module.displayFields().get(index).key())
                        .append(" AS TEXT) LIKE ?");
            }
            sql.append(")");
        }
        sql.append(" ORDER BY id DESC");
        return sql.toString();
    }

    /** بيكرر قيمة البحث لكل خانة ظاهرة في الجدول. */
    private void setSearchParameters(PreparedStatement query, ModuleDefinition module, String search,
            AuthenticatedUser user)
            throws SQLException {
        int parameter = 1;
        if ("announcements".equals(module.code()) && !"ADMIN".equals(user.roleCode())) {
            query.setString(parameter++, user.roleCode());
        }
        if (search == null || search.isBlank()) return;
        String pattern = "%" + search.trim() + "%";
        for (int index = 0; index < module.displayFields().size(); index++) {
            query.setString(parameter++, pattern);
        }
    }

    /** بيحول نتيجة SQL لصف قابل للعرض في جدول JavaFX. */
    private TableRecord readRecord(ResultSet result, ModuleDefinition module) throws SQLException {
        Map<String, String> values = new LinkedHashMap<>();
        for (RecordField field : module.displayFields()) {
            String value = result.getString(field.key());
            values.put(field.key(), value == null ? "" : value);
        }
        return new TableRecord(result.getLong("id"), values);
    }

    /** بيتأكد من الخانات المطلوبة والأرقام والتواريخ قبل أي حفظ. */
    private void validateValues(List<RecordField> fields, Map<String, String> values) {
        for (RecordField field : fields) validateField(field, values.get(field.key()));
    }

    /** بيتحقق من قيمة خانة واحدة وبيدي رسالة مناسبة لنوعها. */
    private void validateField(RecordField field, String value) {
        String text = value == null ? "" : value.trim();
        if (field.required() && text.isEmpty()) throw invalid(field, "مطلوبة");
        if (text.isEmpty()) return;
        if ("NATIONAL_ID".equals(field.type()) && !ValidationUtil.isNationalId(text)) {
            throw invalid(field, "لازم يكون 14 رقم");
        }
        if ("EMAIL".equals(field.type()) && !ValidationUtil.isEmail(text)) {
            throw invalid(field, "راجع صيغة البريد الإلكتروني");
        }
        if ("DATE".equals(field.type()) && !ValidationUtil.isDate(text)) {
            throw invalid(field, "اكتب التاريخ بالشكل سنة-شهر-يوم");
        }
        if ("TIME".equals(field.type())) {
            try {
                LocalTime.parse(text);
            } catch (java.time.format.DateTimeParseException exception) {
                throw invalid(field, "اكتب الوقت بالشكل ساعة:دقيقة");
            }
        }
        validateChoice(field, text);
        validateNumber(field, text);
    }

    /** بيتأكد إن الحالات والحركات والأدوار من الاختيارات المعروفة للنظام. */
    private void validateChoice(RecordField field, String value) {
        if ("MOVEMENT".equals(field.type())
                && !value.equals("دخول") && !value.equals("خروج")) {
            throw invalid(field, "اختار دخول أو خروج");
        }
        if ("BOOLEAN".equals(field.type())
                && !value.equals("0") && !value.equals("1")
                && !value.equalsIgnoreCase("true") && !value.equalsIgnoreCase("false")) {
            throw invalid(field, "اكتب 1 أو 0");
        }
        if ("ROLE".equals(field.type()) && !isKnownRole(value)) {
            throw invalid(field, "اختار دور موجود في النظام أو ALL");
        }
        if ("STUDENT_STATUS".equals(field.type())
                && !List.of("نشط", "موقوف", "متخرج").contains(value)) {
            throw invalid(field, "اختار نشط أو موقوف أو متخرج");
        }
        if ("ENROLLMENT_STATUS".equals(field.type())
                && !List.of("مسجل", "منسحب", "مكتمل").contains(value)) {
            throw invalid(field, "اختار حالة تسجيل صحيحة");
        }
        if ("ATTENDANCE_STATUS".equals(field.type())
                && !List.of("حاضر", "غائب", "متأخر", "مأذون").contains(value)) {
            throw invalid(field, "اختار حاضر أو غائب أو متأخر أو مأذون");
        }
        if ("EVENT_TYPE".equals(field.type())
                && !List.of("محاضرة", "امتحان").contains(value)) {
            throw invalid(field, "اختار محاضرة أو امتحان");
        }
        if ("STUDY_DAY".equals(field.type())
                && !List.of("الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت")
                        .contains(value)) {
            throw invalid(field, "اختار يومًا صحيحًا");
        }
        if ("DOCUMENT_TYPE".equals(field.type())
                && !List.of("شهادة", "إثبات قيد", "بطاقة", "إيصال", "أخرى").contains(value)) {
            throw invalid(field, "اختار نوع مستند صحيحًا");
        }
        if ("TARGET_TYPE".equals(field.type())
                && !List.of("ALL", "STUDENT", "DEPARTMENT", "LEVEL").contains(value)) {
            throw invalid(field, "اختار الجميع أو طالب أو قسم أو فرقة");
        }
    }

    /** بيتأكد إن كود الدور موجود ضمن أدوار النظام المعروفة. */
    private boolean isKnownRole(String value) {
        String[] roles = {"ALL", "ADMIN", "COLLEGES", "DEPARTMENTS", "STUDENT_AFFAIRS",
            "HR", "CONTROL", "SECURITY", "STUDENT", "EMPLOYEE"};
        for (String role : roles) if (role.equals(value)) return true;
        return false;
    }

    /** بيتأكد إن نهاية طلب الإجازة مش قبل بدايته. */
    private void validateCrossFields(ModuleDefinition module, Map<String, String> values) {
        if ("employee_leaves".equals(module.code())) {
            LocalDate start = LocalDate.parse(values.get("start_date"));
            LocalDate end = LocalDate.parse(values.get("end_date"));
            if (end.isBefore(start)) {
                throw new IllegalArgumentException("نهاية الإجازة ماينفعش تكون قبل بدايتها");
            }
        }
        if ("student_schedule".equals(module.code())) {
            boolean exam = "امتحان".equals(values.get("event_type"));
            if (exam && (values.get("event_date") == null || values.get("event_date").isBlank())) {
                throw new IllegalArgumentException("تاريخ الامتحان مطلوب");
            }
            if (!exam && (values.get("study_day") == null || values.get("study_day").isBlank())) {
                throw new IllegalArgumentException("يوم المحاضرة مطلوب");
            }
            if (!LocalTime.parse(values.get("end_time")).isAfter(LocalTime.parse(values.get("start_time")))) {
                throw new IllegalArgumentException("وقت النهاية لازم يكون بعد وقت البداية");
            }
        }
        if ("student_notifications".equals(module.code())) {
            boolean allStudents = "ALL".equals(values.get("target_type"));
            boolean hasTarget = values.get("target_id") != null && !values.get("target_id").isBlank();
            if (allStudents == hasTarget) {
                throw new IllegalArgumentException(allStudents
                        ? "اترك رقم الاستهداف فارغًا عند الإرسال للجميع"
                        : "رقم الطالب أو القسم أو الفرقة مطلوب");
            }
        }
        if ("student_fees".equals(module.code())) {
            double amount = Double.parseDouble(values.get("amount"));
            double paid = Double.parseDouble(values.get("paid_amount"));
            if (amount <= 0) throw new IllegalArgumentException("مبلغ الرسوم لازم يكون أكبر من صفر");
            if (paid > amount) throw new IllegalArgumentException("المبلغ المدفوع ماينفعش يتجاوز الرسوم");
        }
        if ("student_documents".equals(module.code())
                && values.get("issue_date") != null && !values.get("issue_date").isBlank()
                && values.get("expiry_date") != null && !values.get("expiry_date").isBlank()) {
            LocalDate issued = LocalDate.parse(values.get("issue_date"));
            LocalDate expiry = LocalDate.parse(values.get("expiry_date"));
            if (expiry.isBefore(issued)) {
                throw new IllegalArgumentException("تاريخ الانتهاء ماينفعش يكون قبل تاريخ الإصدار");
            }
        }
    }

    /** بيمنع تداخل موعد مع موعد لنفس الفرقة أو القاعة في الفصل نفسه. */
    private void validateScheduleConflicts(long recordId, Map<String, String> values)
            throws SQLException {
        String sql = "SELECT COUNT(*) FROM student_schedule WHERE term=? AND "
                + "((event_type='محاضرة' AND ?='محاضرة' AND study_day=?) "
                + "OR (event_type='امتحان' AND ?='امتحان' AND event_date=?)) "
                + "AND start_time < ? AND end_time > ? "
                + "AND ((department_id=? AND level=?) OR (room=? AND ? <> '')) "
                + "AND id <> ?";
        try (Connection connection = database.getConnection();
             PreparedStatement query = connection.prepareStatement(sql)) {
            query.setString(1, values.get("term"));
            query.setString(2, values.get("event_type"));
            query.setString(3, values.get("study_day"));
            query.setString(4, values.get("event_type"));
            query.setString(5, values.get("event_date"));
            query.setString(6, values.get("end_time"));
            query.setString(7, values.get("start_time"));
            query.setString(8, values.get("department_id"));
            query.setString(9, values.get("level"));
            query.setString(10, values.get("room"));
            query.setString(11, values.get("room"));
            query.setLong(12, recordId);
            try (ResultSet result = query.executeQuery()) {
                if (result.next() && result.getInt(1) > 0) {
                    throw new IllegalArgumentException("فيه موعد متداخل لنفس الفرقة أو القاعة");
                }
            }
        }
    }

    /** بيتأكد إن رقم الطالب أو القسم المستهدف موجود قبل حفظ التنبيه. */
    private void validateNotificationTarget(Map<String, String> values) throws SQLException {
        String table = switch (values.get("target_type")) {
            case "STUDENT" -> "students";
            case "DEPARTMENT" -> "departments";
            default -> null;
        };
        if ("LEVEL".equals(values.get("target_type"))) {
            int level = Integer.parseInt(values.get("target_id"));
            if (level < 1 || level > 6) {
                throw new IllegalArgumentException("الفرقة المستهدفة لازم تكون من 1 لـ 6");
            }
        } else if (table != null) {
            String sql = "SELECT EXISTS(SELECT 1 FROM " + table + " WHERE id=?)";
            try (Connection connection = database.getConnection();
                 PreparedStatement query = connection.prepareStatement(sql)) {
                query.setString(1, values.get("target_id"));
                try (ResultSet result = query.executeQuery()) {
                    if (!result.next() || result.getInt(1) != 1) {
                        throw new IllegalArgumentException("رقم الاستهداف غير موجود");
                    }
                }
            }
        }
    }

    /** بيتأكد إن الرقم صحيح وداخل مدى الدرجة أو الفرقة المطلوب. */
    private void validateNumber(RecordField field, String value) {
        try {
            double number = Double.parseDouble(value);
            if (!Double.isFinite(number)) throw invalid(field, "اكتب رقم محدود وصحيح");
            if ("INTEGER".equals(field.type()) && number != Math.floor(number)) {
                throw invalid(field, "لازم يكون رقم صحيح");
            }
            if ("INTEGER".equals(field.type()) && number < 1) {
                throw invalid(field, "الرقم لازم يكون أكبر من صفر");
            }
            if ("DECIMAL".equals(field.type()) && number < 0) {
                throw invalid(field, "القيمة ماينفعش تكون بالسالب");
            }
            if ("LEVEL".equals(field.type()) && (number < 1 || number > 6)) {
                throw invalid(field, "الفرقة لازم تكون من 1 لـ 6");
            }
            checkScoreRange(field, number);
        } catch (NumberFormatException exception) {
            if (isNumericType(field.type())) throw invalid(field, "اكتب رقم صحيح");
        }
    }

    /** بيطبق حدود مكونات درجات الكنترول. */
    private void checkScoreRange(RecordField field, double value) {
        double maximum = switch (field.type()) {
            case "SCORE_30" -> 30;
            case "SCORE_20" -> 20;
            case "SCORE_50" -> 50;
            default -> Double.MAX_VALUE;
        };
        if (value < 0 || value > maximum) throw invalid(field, "الدرجة خارج الحد المسموح");
    }

    /** بيحدد أنواع الخانات اللي لازم تتحول لأرقام. */
    private boolean isNumericType(String type) {
        return type.equals("INTEGER") || type.equals("DECIMAL") || type.equals("LEVEL")
                || type.startsWith("SCORE_");
    }

    /** بيجهز رسالة تحقق باسم الخانة اللي فيها المشكلة. */
    private IllegalArgumentException invalid(RecordField field, String reason) {
        return new IllegalArgumentException(field.label() + ": " + reason);
    }

    /** بيضيف أو يعدل سجل عادي مع تحويل المستخدم النشط لسجل مستخدم. */
    private void saveRegularRecord(ModuleDefinition module, long recordId,
            Map<String, String> values, AuthenticatedUser user) throws SQLException {
        if (recordId == 0) insertRecord(module, values, user);
        else updateRecord(module, recordId, values, user);
    }

    /** بيضيف سجل جديد بأعمدته المحددة في تعريف الوحدة. */
    private void insertRecord(ModuleDefinition module, Map<String, String> values,
            AuthenticatedUser user) throws SQLException {
        List<RecordField> fields = module.editableFields();
        String sql = insertSql(module, fields);
        try (Connection connection = database.getConnection();
             PreparedStatement insert = connection.prepareStatement(sql)) {
            bindFields(insert, module, fields, values);
            int next = fields.size() + 1;
            if ("users".equals(module.code())) insert.setString(next++, PasswordUtil.hashPassword("1234"));
            if ("announcements".equals(module.code())
                    || "student_notifications".equals(module.code())) insert.setLong(next++, user.id());
            if ("incidents".equals(module.code())) insert.setLong(next++, user.id());
            if ("student_attendance".equals(module.code())
                    || "student_documents".equals(module.code())
                    || "student_fees".equals(module.code())) insert.setLong(next++, user.id());
            insert.executeUpdate();
            writeAudit(connection, user.id(), "إضافة", module.tableName(), lastInsertedId(connection));
        }
    }

    /** بيولد جملة الإضافة من أسماء الحقول الثابتة المسموح بيها. */
    private String insertSql(ModuleDefinition module, List<RecordField> fields) {
        StringBuilder columns = new StringBuilder();
        StringBuilder marks = new StringBuilder();
        for (RecordField field : fields) {
            addColumn(columns, field.key());
            addMark(marks);
        }
        if ("users".equals(module.code())) addExtra(columns, marks, "password_hash");
        if ("announcements".equals(module.code())) addExtra(columns, marks, "created_by");
        if ("incidents".equals(module.code())) addExtra(columns, marks, "reported_by");
        if ("student_notifications".equals(module.code())
                || "student_documents".equals(module.code())) {
            addExtra(columns, marks, "created_by");
        }
        if ("student_attendance".equals(module.code())) addExtra(columns, marks, "recorded_by");
        if ("student_fees".equals(module.code())) addExtra(columns, marks, "updated_by");
        return "INSERT INTO " + module.tableName() + "(" + columns + ") VALUES(" + marks + ")";
    }

    /** بيضيف اسم عمود وفاصلة لو فيه أعمدة قبله. */
    private void addColumn(StringBuilder columns, String key) {
        if (columns.length() > 0) columns.append(", ");
        columns.append(key);
    }

    /** بيضيف علامة مجهزة وفاصلة لو فيه قيم قبلها. */
    private void addMark(StringBuilder marks) {
        if (marks.length() > 0) marks.append(", ");
        marks.append('?');
    }

    /** بيضيف عمود تلقائي زي صاحب الإعلان أو كلمة المرور. */
    private void addExtra(StringBuilder columns, StringBuilder marks, String key) {
        addColumn(columns, key);
        addMark(marks);
    }

    /** بيحط قيم الخانات داخل PreparedStatement حسب ترتيب تعريف الوحدة. */
    private void bindFields(PreparedStatement query, ModuleDefinition module, List<RecordField> fields,
            Map<String, String> values) throws SQLException {
        for (int index = 0; index < fields.size(); index++) {
            RecordField field = fields.get(index);
            String value = values.get(field.key());
            if ("BOOLEAN".equals(field.type())) value = booleanValue(value);
            bindField(query, index + 1, module, field, value);
        }
    }

    /** بيحول الخانة الفاضية لقيمة مناسبة لنوع العمود بدل كسر قيد SQLite. */
    private void bindField(PreparedStatement query, int index, ModuleDefinition module,
            RecordField field, String value) throws SQLException {
        if (value != null && !value.isBlank()) {
            query.setString(index, value.trim());
            return;
        }
        if ("INTEGER".equals(field.type())) query.setNull(index, Types.INTEGER);
        else query.setString(index, defaultText(module, field));
    }

    /** بيحط وقت حالي للأحداث اللي ماينفعش تتسجل من غير توقيت. */
    private String defaultText(ModuleDefinition module, RecordField field) {
        if ("security_logs".equals(module.code()) && "occurred_at".equals(field.key())) {
            return LocalDateTime.now().withNano(0).toString().replace('T', ' ');
        }
        if ("visitors".equals(module.code()) && "check_in".equals(field.key())) {
            return LocalDateTime.now().withNano(0).toString().replace('T', ' ');
        }
        return "";
    }

    /** بيحول قيم الصلاحية المكتوبة للمستخدم لصفر أو واحد. */
    private String booleanValue(String value) {
        return "true".equalsIgnoreCase(value) || "1".equals(value) ? "1" : "0";
    }

    /** بيعدل سجل موجود مع الاحتفاظ بالأعمدة الداخلية اللي مش ظاهرة. */
    private void updateRecord(ModuleDefinition module, long recordId, Map<String, String> values,
            AuthenticatedUser user) throws SQLException {
        StringBuilder sql = new StringBuilder("UPDATE ").append(module.tableName()).append(" SET ");
        for (int index = 0; index < module.editableFields().size(); index++) {
            if (index > 0) sql.append(", ");
            sql.append(module.editableFields().get(index).key()).append(" = ?");
        }
        if ("student_fees".equals(module.code())) {
            sql.append(", updated_by = ?, updated_at = CURRENT_TIMESTAMP");
        }
        sql.append(" WHERE id = ?");
        try (Connection connection = database.getConnection();
             PreparedStatement update = connection.prepareStatement(sql.toString())) {
            bindFields(update, module, module.editableFields(), values);
            int parameter = module.editableFields().size() + 1;
            if ("student_fees".equals(module.code())) update.setLong(parameter++, user.id());
            update.setLong(parameter, recordId);
            if (update.executeUpdate() == 0) throw new IllegalArgumentException("السجل مش موجود");
            writeAudit(connection, user.id(), "تعديل", module.tableName(), recordId);
        }
    }

    /** بيحسب إجمالي وتقدير ومعدل الكنترول ويحفظهم مع درجات الأجزاء. */
    private void saveGrade(long recordId, Map<String, String> values, AuthenticatedUser user)
            throws SQLException {
        double coursework = Double.parseDouble(values.get("coursework"));
        double practical = Double.parseDouble(values.get("practical"));
        double finalExam = Double.parseDouble(values.get("final_exam"));
        GradeCalculator.GradeResult grade = GradeCalculator.calculate(coursework, practical, finalExam);
        if (recordId == 0) insertGrade(values, user, grade);
        else updateGrade(recordId, values, user, grade);
    }

    /** بيضيف درجة جديدة ومعاها القيم المحسوبة تلقائي. */
    private void insertGrade(Map<String, String> values, AuthenticatedUser user,
            GradeCalculator.GradeResult grade) throws SQLException {
        String sql = "INSERT INTO grades(student_id, course_id, term, coursework, practical, final_exam, "
                + "total, letter_grade, gpa, updated_by) VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection connection = database.getConnection();
             PreparedStatement insert = connection.prepareStatement(sql)) {
            bindGrade(insert, values, user, grade);
            insert.executeUpdate();
            writeAudit(connection, user.id(), "إضافة", "grades", lastInsertedId(connection));
        }
    }

    /** بيحدث مكونات درجة موجودة وبيحسب الناتج من جديد. */
    private void updateGrade(long recordId, Map<String, String> values, AuthenticatedUser user,
            GradeCalculator.GradeResult grade) throws SQLException {
        String sql = "UPDATE grades SET student_id=?, course_id=?, term=?, coursework=?, practical=?, "
                + "final_exam=?, total=?, letter_grade=?, gpa=?, updated_by=?, updated_at=CURRENT_TIMESTAMP "
                + "WHERE id=?";
        try (Connection connection = database.getConnection();
             PreparedStatement update = connection.prepareStatement(sql)) {
            bindGrade(update, values, user, grade);
            update.setLong(11, recordId);
            if (update.executeUpdate() == 0) throw new IllegalArgumentException("السجل مش موجود");
            writeAudit(connection, user.id(), "تعديل", "grades", recordId);
        }
    }

    /** بيربط قيم الدرجات ومعرف المستخدم باستعلام حفظ نتيجة الكنترول. */
    private void bindGrade(PreparedStatement query, Map<String, String> values,
            AuthenticatedUser user, GradeCalculator.GradeResult grade) throws SQLException {
        query.setString(1, values.get("student_id").trim());
        query.setString(2, values.get("course_id").trim());
        query.setString(3, values.get("term").trim());
        query.setDouble(4, Double.parseDouble(values.get("coursework")));
        query.setDouble(5, Double.parseDouble(values.get("practical")));
        query.setDouble(6, Double.parseDouble(values.get("final_exam")));
        query.setDouble(7, grade.total());
        query.setString(8, grade.letterGrade());
        query.setDouble(9, grade.gpa());
        query.setLong(10, user.id());
    }

    /** بيجيب رقم آخر سجل اتضاف على نفس الاتصال. */
    private long lastInsertedId(Connection connection) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement("SELECT last_insert_rowid()");
             ResultSet result = query.executeQuery()) {
            return result.getLong(1);
        }
    }

    /** بيسجل الإضافة والتعديل والمسح عشان مدير النظام يراجع تاريخ العمليات. */
    private void writeAudit(Connection connection, long userId, String action, String entity,
            long entityId) throws SQLException {
        String sql = "INSERT INTO audit_log(user_id, action, entity, entity_id) VALUES(?, ?, ?, ?)";
        try (PreparedStatement insert = connection.prepareStatement(sql)) {
            insert.setLong(1, userId);
            insert.setString(2, action);
            insert.setString(3, entity);
            if (entityId > 0) insert.setLong(4, entityId);
            else insert.setNull(4, Types.INTEGER);
            insert.executeUpdate();
        }
    }

    /** بيتعرف على أخطاء حذف سجل مربوط بسجلات تانية. */
    private boolean isForeignKeyError(SQLException exception) {
        return exception.getMessage() != null
                && exception.getMessage().toLowerCase().contains("foreign key");
    }
}
