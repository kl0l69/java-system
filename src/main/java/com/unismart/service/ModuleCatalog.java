package com.unismart.service;

import com.unismart.model.ModuleDefinition;
import com.unismart.model.RecordField;
import java.util.ArrayList;
import java.util.List;

/** مصدر موحد لأسماء الوحدات وحقولها بدل تكرار تعريف كل جدول في الواجهة. */
public final class ModuleCatalog {
    private static final List<ModuleDefinition> MODULES = createModules();

    /** بنمنع إنشاء نسخة لأن تعريف الوحدات ثابت على مستوى التطبيق. */
    private ModuleCatalog() {
    }

    /** بيرجع كل الوحدات عشان مدير النظام يقدر يدير بياناتها. */
    public static List<ModuleDefinition> all() {
        return new ArrayList<>(MODULES);
    }

    /** بيدور على الوحدة بكودها ويرجع null لو مش موجودة. */
    public static ModuleDefinition find(String code) {
        for (ModuleDefinition module : MODULES) {
            if (module.code().equals(code)) return module;
        }
        return null;
    }

    /** بيجهز تعريفات الجداول القابلة لإعادة الاستخدام في الشاشات. */
    private static List<ModuleDefinition> createModules() {
        List<ModuleDefinition> modules = new ArrayList<>();
        addOrganizationModules(modules);
        addAcademicModules(modules);
        addPeopleModules(modules);
        addSecurityModules(modules);
        addAdministrationModules(modules);
        return modules;
    }

    /** بيضيف تعريفات الكليات والأقسام والطلاب والموظفين. */
    private static void addOrganizationModules(List<ModuleDefinition> modules) {
        modules.add(module("colleges", "شئون الكليات", "colleges",
                fields("name:اسم الكلية:TEXT:true", "dean_name:اسم العميد:TEXT:true",
                        "address:العنوان:TEXT:false")));
        modules.add(module("departments", "شئون الأقسام", "departments",
                fields("college_id:رقم الكلية:INTEGER:true", "name:اسم القسم:TEXT:true",
                        "head_name:رئيس القسم:TEXT:false")));
        modules.add(module("students", "شئون الطلاب", "students",
                fields("national_id:الرقم القومي:NATIONAL_ID:true", "full_name:اسم الطالب:TEXT:true",
                        "department_id:رقم القسم:INTEGER:true", "program:البرنامج:TEXT:false",
                        "level:الفرقة:LEVEL:true", "email:البريد الإلكتروني:EMAIL:false",
                        "phone:الهاتف:TEXT:false", "address:العنوان:TEXT:false",
                        "guardian_name:اسم ولي الأمر:TEXT:false",
                        "guardian_phone:هاتف ولي الأمر:TEXT:false",
                        "admission_date:تاريخ الالتحاق:DATE:false",
                        "status:حالة الطالب:STUDENT_STATUS:true")));
        modules.add(module("employees", "شئون الموظفين", "employees",
                fields("national_id:الرقم القومي:NATIONAL_ID:true", "full_name:اسم الموظف:TEXT:true",
                        "department_id:رقم القسم:INTEGER:false", "job_title:المسمى الوظيفي:TEXT:true",
                        "email:البريد الإلكتروني:EMAIL:false", "salary:الراتب:DECIMAL:true")));
    }

    /** بيضيف المواد والنتائج وطلبات الطلاب. */
    private static void addAcademicModules(List<ModuleDefinition> modules) {
        modules.add(module("courses", "المواد الدراسية", "courses",
                fields("code:كود المادة:TEXT:true", "name:اسم المادة:TEXT:true",
                        "department_id:رقم القسم:INTEGER:true", "credit_hours:الساعات:INTEGER:true")));
        modules.add(gradeModule());
        modules.add(module("student_requests", "طلبات الطلاب", "student_requests",
                fields("student_id:رقم الطالب:INTEGER:true", "request_type:نوع الطلب:TEXT:true",
                        "details:التفاصيل:TEXT:true", "status:الحالة:TEXT:true")));
        modules.add(module("student_enrollments", "تسجيل المواد", "student_enrollments",
                fields("student_id:رقم الطالب:INTEGER:true", "course_id:رقم المادة:INTEGER:true",
                        "term:الفصل الدراسي:TEXT:true",
                        "status:حالة التسجيل:ENROLLMENT_STATUS:true")));
        modules.add(studentFeesModule());
        modules.add(module("student_attendance", "حضور الطلاب", "student_attendance",
                fields("student_id:رقم الطالب:INTEGER:true", "course_id:رقم المادة:INTEGER:true",
                        "attendance_date:التاريخ:DATE:true",
                        "attendance_status:الحالة:ATTENDANCE_STATUS:true",
                        "notes:ملاحظات:TEXT:false")));
        modules.add(module("student_schedule", "الجدول الدراسي والامتحانات", "student_schedule",
                fields("event_type:نوع الموعد:EVENT_TYPE:true", "course_id:رقم المادة:INTEGER:true",
                        "department_id:رقم القسم:INTEGER:true", "level:الفرقة:LEVEL:true",
                        "term:الفصل الدراسي:TEXT:true", "study_day:اليوم:STUDY_DAY:false",
                        "event_date:تاريخ الامتحان:DATE:false", "start_time:من الساعة:TIME:true",
                        "end_time:إلى الساعة:TIME:true", "room:المكان:TEXT:false",
                        "instructor:المحاضر:TEXT:false")));
        modules.add(module("student_documents", "مستندات الطلاب", "student_documents",
                fields("student_id:رقم الطالب:INTEGER:true", "document_type:نوع المستند:DOCUMENT_TYPE:true",
                        "reference_number:رقم المستند:TEXT:false", "issue_date:تاريخ الإصدار:DATE:false",
                        "expiry_date:تاريخ الانتهاء:DATE:false", "notes:ملاحظات:TEXT:false")));
        modules.add(module("student_notifications", "تنبيهات الطلاب", "student_notifications",
                fields("target_type:موجه إلى:TARGET_TYPE:true", "target_id:رقم الطالب/القسم/الفرقة:INTEGER:false",
                        "title:عنوان التنبيه:TEXT:true", "body:نص التنبيه:TEXT:true",
                        "expires_at:تاريخ الانتهاء:DATE:false")));
    }

    /** بيضيف طلبات الإجازات وحضور وانصراف الموظفين. */
    private static void addPeopleModules(List<ModuleDefinition> modules) {
        modules.add(module("employee_leaves", "طلبات الإجازات", "employee_leaves",
                fields("employee_id:رقم الموظف:INTEGER:true", "leave_type:نوع الإجازة:TEXT:true",
                        "start_date:بداية الإجازة:DATE:true", "end_date:نهاية الإجازة:DATE:true",
                        "reason:السبب:TEXT:true", "status:الحالة:TEXT:true")));
        modules.add(module("employee_attendance", "حضور الموظفين", "employee_attendance",
                fields("employee_id:رقم الموظف:INTEGER:true", "work_date:التاريخ:DATE:true",
                        "check_in:الحضور:TEXT:false", "check_out:الانصراف:TEXT:false")));
    }

    /** بيضيف وحدات سجل الأمن والزوار والحوادث. */
    private static void addSecurityModules(List<ModuleDefinition> modules) {
        modules.add(module("security_logs", "سجل الدخول والخروج", "security_logs",
                fields("person_name:الاسم:TEXT:true", "movement:الحركة:MOVEMENT:true",
                        "gate_name:البوابة:TEXT:true", "occurred_at:التوقيت:TEXT:false")));
        modules.add(module("visitors", "الزوار", "visitors",
                fields("full_name:اسم الزائر:TEXT:true", "national_id:الرقم القومي:NATIONAL_ID:true",
                        "host_name:المستضيف:TEXT:true", "purpose:الغرض:TEXT:true",
                        "check_in:وقت الدخول:TEXT:false", "check_out:وقت الخروج:TEXT:false")));
        modules.add(module("incidents", "البلاغات والحوادث", "incidents",
                fields("title:عنوان البلاغ:TEXT:true", "details:التفاصيل:TEXT:true",
                        "severity:الخطورة:TEXT:true", "status:الحالة:TEXT:true")));
    }

    /** بيضيف الإعلانات وإدارة المستخدمين والصلاحيات وسجل العمليات. */
    private static void addAdministrationModules(List<ModuleDefinition> modules) {
        modules.add(module("announcements", "الإعلانات", "announcements",
                fields("title:عنوان الإعلان:TEXT:true", "body:نص الإعلان:TEXT:true",
                        "target_role:موجه إلى:ROLE:true")));
        modules.add(userModule());
        modules.add(permissionModule());
        modules.add(systemSettingsModule());
        modules.add(readOnlyModule("audit_log", "سجل العمليات", "audit_log",
                fields("user_id:رقم المستخدم:INTEGER:false", "action:العملية:TEXT:true",
                        "entity:الوحدة:TEXT:true", "entity_id:رقم السجل:INTEGER:false",
                        "details:التفاصيل:TEXT:false", "created_at:التوقيت:TEXT:false")));
        modules.add(module("knowledge_base", "قاعدة معرفة المساعد", "knowledge_base",
                fields("category:التصنيف:TEXT:true", "question:السؤال:TEXT:true",
                        "answer:الإجابة:TEXT:true", "keywords:كلمات البحث:TEXT:false")));
    }

    /** بيجهز شاشة الكنترول مع حقول الدرجات المحسوبة للعرض فقط. */
    private static ModuleDefinition gradeModule() {
        List<RecordField> shown = fields("student_id:رقم الطالب:INTEGER:true",
                "course_id:رقم المادة:INTEGER:true", "term:الفصل الدراسي:TEXT:true",
                "coursework:أعمال السنة:SCORE_30:true", "practical:العملي:SCORE_20:true",
                "final_exam:النهائي:SCORE_50:true", "total:المجموع:TEXT:false",
                "letter_grade:التقدير:TEXT:false", "gpa:المعدل:TEXT:false");
        List<RecordField> editable = new ArrayList<>(shown.subList(0, 6));
        return new ModuleDefinition("grades", "الكنترول والنتائج", "grades", shown, editable, false);
    }

    /** بيحسب حالة الفاتورة في قاعدة البيانات ويمنع تعديلها يدويًا. */
    private static ModuleDefinition studentFeesModule() {
        List<RecordField> shown = fields("student_id:رقم الطالب:INTEGER:true",
                "fee_name:بند الرسوم:TEXT:true", "amount:المبلغ بالجنيه:DECIMAL:true",
                "paid_amount:المدفوع بالجنيه:DECIMAL:true", "due_date:تاريخ الاستحقاق:DATE:true",
                "status:حالة السداد:TEXT:false", "notes:ملاحظات:TEXT:false");
        List<RecordField> editable = new ArrayList<>(shown);
        editable.removeIf(field -> "status".equals(field.key()));
        return new ModuleDefinition("student_fees", "الرسوم والمدفوعات", "student_fees",
                shown, editable, false);
    }

    /** بيجهز المستخدمين من غير ما يعرض هاش كلمة المرور في الشاشة. */
    private static ModuleDefinition userModule() {
        List<RecordField> userFields = fields("username:اسم المستخدم:TEXT:true",
                "role_code:الدور:ROLE:true", "display_name:الاسم الظاهر:TEXT:true",
                "linked_type:نوع الربط:TEXT:false", "linked_id:رقم الربط:INTEGER:false",
                "active:الحساب نشط:BOOLEAN:true");
        return new ModuleDefinition("users", "إدارة المستخدمين", "users", userFields,
                userFields, false);
    }

    /** بيجهز شاشة صلاحيات الوحدات لكل دور. */
    private static ModuleDefinition permissionModule() {
        List<RecordField> permissionFields = fields("role_code:الدور:ROLE:true",
                "module_code:كود الوحدة:TEXT:true", "can_view:عرض:BOOLEAN:true",
                "can_add:إضافة:BOOLEAN:true", "can_edit:تعديل:BOOLEAN:true",
                "can_delete:مسح:BOOLEAN:true");
        return new ModuleDefinition("role_permissions", "إدارة الصلاحيات", "role_permissions",
                permissionFields, permissionFields, false);
    }

    /** بيخلي الأدمن يغيّر قيمة إعداد محدد من غير إضافة أو مسح الإعداد نفسه. */
    private static ModuleDefinition systemSettingsModule() {
        List<RecordField> shown = fields("setting_key:اسم الإعداد:TEXT:true",
                "setting_value:القيمة (1 تشغيل، 0 إيقاف):TEXT:true");
        return new ModuleDefinition("system_settings", "إعدادات النظام", "system_settings",
                shown, List.of(shown.get(1)), false);
    }

    /** بيجهز وحدة عرض من غير أزرار إضافة أو تعديل أو مسح. */
    private static ModuleDefinition readOnlyModule(String code, String title, String table,
            List<RecordField> fields) {
        return new ModuleDefinition(code, title, table, fields, List.of(), true);
    }

    /** بيبني تعريف وحدة عادية وبيستخدم حقولها في العرض والتعديل. */
    private static ModuleDefinition module(String code, String title, String table,
            List<RecordField> fields) {
        return new ModuleDefinition(code, title, table, fields, fields, false);
    }

    /** بيحول تعريفات الخانات المختصرة لكائنات مفهومة للشاشة والخدمات. */
    private static List<RecordField> fields(String... definitions) {
        List<RecordField> result = new ArrayList<>();
        for (String definition : definitions) {
            String[] parts = definition.split(":", 4);
            result.add(new RecordField(parts[0], parts[1], parts[2], Boolean.parseBoolean(parts[3])));
        }
        return result;
    }
}
