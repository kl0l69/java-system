# UniSmart — مخطط قاعدة SQLite

المخطط بيتنفذ تلقائيًا من `src/main/resources/db/schema.sql`، والبيانات بتتخزن في `data/unismart.db`. مفيش MySQL أو خطوات استيراد مطلوبة.

## العلاقات الأساسية

- الكلية بتضم أقسام، والقسم بيرتبط بطلاب وموظفين ومواد.
- الطالب والموظف بيتربطوا بحساب دخول من خلال `users.linked_type` و`users.linked_id`.
- كل دور ليه صلاحيات وحدات في `role_permissions`، وكلمة المرور في `users` محفوظة كهاش PBKDF2.
- الدرجة بتربط طالب بمادة وفصل دراسي، ومكونات الدرجات محددة بـ 30 و20 و50.
- الطلبات والإجازات والحضور مربوطين برقم الطالب أو الموظف صاحبهم.
- عمليات النظام والمحادثات مرتبطة بحساب المستخدم، والإعلانات بتحدد الدور المستهدف.

## رسم العلاقات

```mermaid
erDiagram
    COLLEGES ||--o{ DEPARTMENTS : contains
    DEPARTMENTS ||--o{ STUDENTS : registers
    DEPARTMENTS o|--o{ EMPLOYEES : employs
    DEPARTMENTS ||--o{ COURSES : offers
    ROLES ||--o{ USERS : assigns
    ROLES ||--o{ ROLE_PERMISSIONS : grants
    USERS ||--o{ AI_CHATS : asks
    USERS o|--o{ AUDIT_LOG : performs
    USERS o|--o{ ANNOUNCEMENTS : creates
    STUDENTS ||--o{ GRADES : receives
    COURSES ||--o{ GRADES : assesses
    STUDENTS ||--o{ STUDENT_REQUESTS : submits
    USERS o|--o{ STUDENT_REQUESTS : reviews
    EMPLOYEES ||--o{ EMPLOYEE_LEAVES : requests
    EMPLOYEES ||--o{ EMPLOYEE_ATTENDANCE : records
    USERS o|--o{ INCIDENTS : reports
    USERS o|--o{ SECURITY_LOGS : records
```

## مجموعات الجداول

| الجزء | الجداول |
|---|---|
| الدخول والصلاحيات | `roles`, `users`, `role_permissions` |
| الكليات والأشخاص | `colleges`, `departments`, `students`, `employees`, `courses` |
| الكنترول | `grades` |
| شئون الطلاب | `student_requests` |
| شئون الموظفين | `employee_leaves`, `employee_attendance` |
| الأمن | `security_logs`, `visitors`, `incidents` |
| خدمات مشتركة | `announcements`, `knowledge_base`, `ai_chats`, `audit_log` |

## قواعد مهمة

- خدمات Java بتستخدم `PreparedStatement` عند التعامل مع قيم المستخدم.
- رقم الطالب والموظف القومي لازم يبقى 14 رقم، والدرجات بتتراجع قبل الحفظ.
- نتيجة الطالب بتتحسب في خدمة الكنترول، ومش مسموح للمساعد يغير بيانات.
- استعلامات بوابة الطالب والموظف بتاخد رقم الشخص من جلسة الدخول، مش من إدخال المستخدم.
- المساعد الأونلاين بياخد سياق المستخدم الحالي بس، ومفتاح API مش بيتخزن في SQLite.
- الحذف المباشر بيتمنع لو السجل مرتبط ببيانات تانية، وسجل العمليات بيوثق عمليات التعديل.
