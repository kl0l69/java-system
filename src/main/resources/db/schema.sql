-- جداول النظام الأساسية على SQLite
CREATE TABLE IF NOT EXISTS roles (
    code TEXT PRIMARY KEY,
    name_ar TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS users (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    username TEXT NOT NULL UNIQUE,
    password_hash TEXT NOT NULL,
    role_code TEXT NOT NULL REFERENCES roles(code),
    display_name TEXT NOT NULL,
    linked_type TEXT,
    linked_id INTEGER,
    active INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0, 1)),
    failed_attempts INTEGER NOT NULL DEFAULT 0 CHECK (failed_attempts BETWEEN 0 AND 5),
    locked_until INTEGER,
    last_login_at TEXT
);

CREATE TABLE IF NOT EXISTS role_permissions (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    role_code TEXT NOT NULL REFERENCES roles(code) ON DELETE CASCADE,
    module_code TEXT NOT NULL,
    can_view INTEGER NOT NULL DEFAULT 0 CHECK (can_view IN (0, 1)),
    can_add INTEGER NOT NULL DEFAULT 0 CHECK (can_add IN (0, 1)),
    can_edit INTEGER NOT NULL DEFAULT 0 CHECK (can_edit IN (0, 1)),
    can_delete INTEGER NOT NULL DEFAULT 0 CHECK (can_delete IN (0, 1)),
    UNIQUE (role_code, module_code)
);

CREATE TABLE IF NOT EXISTS colleges (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT NOT NULL UNIQUE,
    dean_name TEXT NOT NULL DEFAULT '',
    address TEXT NOT NULL DEFAULT ''
);

CREATE TABLE IF NOT EXISTS departments (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    college_id INTEGER NOT NULL REFERENCES colleges(id),
    name TEXT NOT NULL,
    head_name TEXT NOT NULL DEFAULT '',
    UNIQUE (college_id, name)
);

CREATE TABLE IF NOT EXISTS students (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    national_id TEXT NOT NULL UNIQUE
        CHECK (length(national_id) = 14 AND national_id NOT GLOB '*[^0-9]*'),
    full_name TEXT NOT NULL,
    department_id INTEGER NOT NULL REFERENCES departments(id),
    program TEXT NOT NULL DEFAULT '',
    level INTEGER NOT NULL DEFAULT 1 CHECK (level BETWEEN 1 AND 6),
    email TEXT NOT NULL DEFAULT '',
    phone TEXT NOT NULL DEFAULT '',
    address TEXT NOT NULL DEFAULT '',
    guardian_name TEXT NOT NULL DEFAULT '',
    guardian_phone TEXT NOT NULL DEFAULT '',
    admission_date TEXT NOT NULL DEFAULT '',
    status TEXT NOT NULL DEFAULT 'نشط'
        CHECK (status IN ('نشط', 'موقوف', 'متخرج'))
);

CREATE TABLE IF NOT EXISTS employees (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    national_id TEXT NOT NULL UNIQUE
        CHECK (length(national_id) = 14 AND national_id NOT GLOB '*[^0-9]*'),
    full_name TEXT NOT NULL,
    department_id INTEGER REFERENCES departments(id),
    job_title TEXT NOT NULL,
    email TEXT NOT NULL DEFAULT '',
    salary REAL NOT NULL DEFAULT 0 CHECK (salary >= 0)
);

CREATE TABLE IF NOT EXISTS courses (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    code TEXT NOT NULL UNIQUE,
    name TEXT NOT NULL,
    department_id INTEGER NOT NULL REFERENCES departments(id),
    credit_hours INTEGER NOT NULL DEFAULT 3 CHECK (credit_hours BETWEEN 1 AND 8)
);

CREATE TABLE IF NOT EXISTS grades (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    student_id INTEGER NOT NULL REFERENCES students(id),
    course_id INTEGER NOT NULL REFERENCES courses(id),
    term TEXT NOT NULL,
    coursework REAL NOT NULL CHECK (coursework BETWEEN 0 AND 30),
    practical REAL NOT NULL CHECK (practical BETWEEN 0 AND 20),
    final_exam REAL NOT NULL CHECK (final_exam BETWEEN 0 AND 50),
    total REAL NOT NULL CHECK (total BETWEEN 0 AND 100),
    letter_grade TEXT NOT NULL,
    gpa REAL NOT NULL CHECK (gpa BETWEEN 0 AND 4),
    updated_by INTEGER REFERENCES users(id),
    updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (student_id, course_id, term)
);

CREATE TABLE IF NOT EXISTS student_requests (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    student_id INTEGER NOT NULL REFERENCES students(id),
    request_type TEXT NOT NULL,
    details TEXT NOT NULL,
    status TEXT NOT NULL DEFAULT 'جديد',
    created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_by INTEGER REFERENCES users(id)
);

CREATE TABLE IF NOT EXISTS student_enrollments (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    student_id INTEGER NOT NULL REFERENCES students(id),
    course_id INTEGER NOT NULL REFERENCES courses(id),
    term TEXT NOT NULL,
    status TEXT NOT NULL DEFAULT 'مسجل'
        CHECK (status IN ('مسجل', 'منسحب', 'مكتمل')),
    UNIQUE (student_id, course_id, term)
);

CREATE TABLE IF NOT EXISTS student_fees (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    student_id INTEGER NOT NULL REFERENCES students(id),
    fee_name TEXT NOT NULL,
    amount REAL NOT NULL CHECK (amount > 0),
    paid_amount REAL NOT NULL DEFAULT 0 CHECK (paid_amount >= 0 AND paid_amount <= amount),
    due_date TEXT NOT NULL,
    notes TEXT NOT NULL DEFAULT '',
    status TEXT GENERATED ALWAYS AS (
        CASE
            WHEN paid_amount >= amount THEN 'مدفوع'
            WHEN paid_amount > 0 THEN 'مدفوع جزئيًا'
            ELSE 'غير مدفوع'
        END
    ) VIRTUAL,
    updated_by INTEGER REFERENCES users(id),
    updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS student_attendance (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    student_id INTEGER NOT NULL REFERENCES students(id),
    course_id INTEGER NOT NULL REFERENCES courses(id),
    attendance_date TEXT NOT NULL,
    attendance_status TEXT NOT NULL
        CHECK (attendance_status IN ('حاضر', 'غائب', 'متأخر', 'مأذون')),
    notes TEXT NOT NULL DEFAULT '',
    recorded_by INTEGER REFERENCES users(id),
    UNIQUE (student_id, course_id, attendance_date)
);

CREATE TABLE IF NOT EXISTS student_schedule (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    event_type TEXT NOT NULL CHECK (event_type IN ('محاضرة', 'امتحان')),
    course_id INTEGER NOT NULL REFERENCES courses(id),
    department_id INTEGER NOT NULL REFERENCES departments(id),
    level INTEGER NOT NULL CHECK (level BETWEEN 1 AND 6),
    term TEXT NOT NULL,
    study_day TEXT NOT NULL DEFAULT '',
    event_date TEXT NOT NULL DEFAULT '',
    start_time TEXT NOT NULL,
    end_time TEXT NOT NULL,
    room TEXT NOT NULL DEFAULT '',
    instructor TEXT NOT NULL DEFAULT '',
    CHECK (time(start_time) IS NOT NULL AND time(end_time) IS NOT NULL
        AND time(end_time) > time(start_time)),
    CHECK ((event_type = 'محاضرة' AND study_day <> '')
        OR (event_type = 'امتحان' AND event_date <> ''))
);

CREATE TABLE IF NOT EXISTS student_documents (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    student_id INTEGER NOT NULL REFERENCES students(id),
    document_type TEXT NOT NULL,
    reference_number TEXT NOT NULL DEFAULT '',
    issue_date TEXT NOT NULL DEFAULT '',
    expiry_date TEXT NOT NULL DEFAULT '',
    notes TEXT NOT NULL DEFAULT '',
    created_by INTEGER REFERENCES users(id),
    created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS student_notifications (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    target_type TEXT NOT NULL CHECK (target_type IN ('ALL', 'STUDENT', 'DEPARTMENT', 'LEVEL')),
    target_id INTEGER,
    title TEXT NOT NULL,
    body TEXT NOT NULL,
    expires_at TEXT NOT NULL DEFAULT '',
    created_by INTEGER REFERENCES users(id),
    created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CHECK ((target_type = 'ALL' AND target_id IS NULL)
        OR (target_type <> 'ALL' AND target_id IS NOT NULL))
);

CREATE TABLE IF NOT EXISTS employee_leaves (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    employee_id INTEGER NOT NULL REFERENCES employees(id),
    leave_type TEXT NOT NULL,
    start_date TEXT NOT NULL,
    end_date TEXT NOT NULL,
    reason TEXT NOT NULL,
    status TEXT NOT NULL DEFAULT 'جديد',
    reviewed_by INTEGER REFERENCES users(id),
    CHECK (date(end_date) >= date(start_date))
);

CREATE TABLE IF NOT EXISTS employee_attendance (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    employee_id INTEGER NOT NULL REFERENCES employees(id),
    work_date TEXT NOT NULL,
    check_in TEXT,
    check_out TEXT,
    UNIQUE (employee_id, work_date)
);

CREATE TABLE IF NOT EXISTS security_logs (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    person_name TEXT NOT NULL,
    movement TEXT NOT NULL CHECK (movement IN ('دخول', 'خروج')),
    gate_name TEXT NOT NULL,
    occurred_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
    recorded_by INTEGER REFERENCES users(id)
);

CREATE TABLE IF NOT EXISTS visitors (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    full_name TEXT NOT NULL,
    national_id TEXT NOT NULL
        CHECK (length(national_id) = 14 AND national_id NOT GLOB '*[^0-9]*'),
    host_name TEXT NOT NULL,
    purpose TEXT NOT NULL,
    check_in TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
    check_out TEXT
);

CREATE TABLE IF NOT EXISTS incidents (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    reported_by INTEGER REFERENCES users(id),
    title TEXT NOT NULL,
    details TEXT NOT NULL,
    severity TEXT NOT NULL,
    status TEXT NOT NULL DEFAULT 'مفتوح',
    created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS announcements (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    title TEXT NOT NULL,
    body TEXT NOT NULL,
    target_role TEXT NOT NULL DEFAULT 'ALL',
    created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by INTEGER REFERENCES users(id)
);

CREATE TABLE IF NOT EXISTS knowledge_base (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    category TEXT NOT NULL,
    question TEXT NOT NULL,
    answer TEXT NOT NULL,
    keywords TEXT NOT NULL DEFAULT ''
);

CREATE TABLE IF NOT EXISTS system_settings (
    setting_key TEXT PRIMARY KEY CHECK (setting_key IN ('block_results_when_unpaid')),
    setting_value TEXT NOT NULL CHECK (setting_value IN ('0', '1'))
);

INSERT OR IGNORE INTO system_settings(setting_key, setting_value)
VALUES ('block_results_when_unpaid', '0');

CREATE TABLE IF NOT EXISTS ai_chats (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id INTEGER NOT NULL REFERENCES users(id),
    question TEXT NOT NULL,
    answer TEXT NOT NULL,
    created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS audit_log (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id INTEGER REFERENCES users(id),
    action TEXT NOT NULL,
    entity TEXT NOT NULL,
    entity_id INTEGER,
    details TEXT NOT NULL DEFAULT '',
    created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_students_department ON students(department_id);
CREATE INDEX IF NOT EXISTS idx_grades_student ON grades(student_id);
CREATE INDEX IF NOT EXISTS idx_requests_student ON student_requests(student_id);
CREATE INDEX IF NOT EXISTS idx_enrollments_student_term ON student_enrollments(student_id, term);
CREATE INDEX IF NOT EXISTS idx_fees_student_due ON student_fees(student_id, due_date);
CREATE INDEX IF NOT EXISTS idx_attendance_student_date ON student_attendance(student_id, attendance_date);
CREATE INDEX IF NOT EXISTS idx_schedule_department_level ON student_schedule(department_id, level, term);
CREATE INDEX IF NOT EXISTS idx_documents_student ON student_documents(student_id);
CREATE INDEX IF NOT EXISTS idx_notifications_target ON student_notifications(target_type, target_id);
CREATE INDEX IF NOT EXISTS idx_leaves_employee ON employee_leaves(employee_id);
