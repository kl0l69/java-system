package com.unismart.ui;

import com.unismart.db.Database;
import com.unismart.model.AuthenticatedUser;
import com.unismart.ui.components.UiIcon;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** لوحة رئيسية بتعرض أرقام سريعة وتوزيع الطلاب على الأقسام وآخر الإعلانات. */
public class DashboardView {
    private static final Logger LOGGER = Logger.getLogger(DashboardView.class.getName());
    private static final DateTimeFormatter STAMP =
            DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.forLanguageTag("ar-EG-u-nu-latn"));
    private static final DateTimeFormatter TODAY =
            DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.forLanguageTag("ar-EG-u-nu-latn"));
    private final Database database;
    private final AuthenticatedUser user;

    /** بيستقبل قاعدة البيانات والمستخدم عشان يحدد الإعلانات اللي تظهرله. */
    public DashboardView(Database database, AuthenticatedUser user) {
        this.database = database;
        this.user = user;
    }

    /** بيرسم الترحيب وبطاقات الإحصائيات والتوزيع والإعلانات داخل مساحة قابلة للتمرير. */
    public Parent create() {
        VBox page = new VBox(16, welcome(), statistics(), analysisRow());
        page.setPadding(new Insets(20));
        page.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        page.getStyleClass().add("dashboard-page");
        ScrollPane scroll = new ScrollPane(page);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("dashboard-scroll");
        return scroll;
    }

    /** بيعرض ترحيبًا قصيرًا بالدور والتاريخ الحالي بدل تكرار عنوان الصفحة. */
    private VBox welcome() {
        Label eyebrow = new Label("مساحة العمل");
        eyebrow.getStyleClass().add("dashboard-hero-eyebrow");
        Label greeting = new Label("أهلاً، " + displayName());
        greeting.getStyleClass().add("dashboard-hero-title");
        greeting.setWrapText(true);
        Label meta = new Label(roleName() + "  •  " + TODAY.format(LocalDate.now()));
        meta.getStyleClass().add("dashboard-hero-meta");
        meta.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        VBox hero = new VBox(7, eyebrow, greeting, meta);
        hero.getStyleClass().add("dashboard-hero");
        return hero;
    }

    /** بيجمع بطاقات الأرقام المناسبة لدور الحساب الحالي. */
    private FlowPane statistics() {
        FlowPane cards = new FlowPane(12, 12);
        cards.getStyleClass().add("dashboard-statistics");
        if ("STUDENT_AFFAIRS".equals(user.roleCode())) {
            cards.getChildren().addAll(
                    statCard("إجمالي الطلاب", count("students"), "graduation", "primary"),
                    statCard("طلاب نشطون", count("active_students"), "shield", "success"),
                    statCard("طلبات جديدة", count("pending_student_requests"), "request", "info"),
                    statCard("رسوم غير مكتملة", count("unpaid_student_fees"), "wallet", "warning"),
                    statCard("امتحانات قادمة", count("upcoming_exams"), "calendar", "secondary"));
            return cards;
        }
        cards.getChildren().addAll(
                statCard("الطلاب", count("students"), "graduation", "primary"),
                statCard("الموظفون", count("employees"), "users", "secondary"),
                statCard("المواد", count("courses"), "book", "info"),
                statCard("الأقسام", count("departments"), "building", "warning"),
                statCard("الإعلانات", count("announcements"), "bell", "success"));
        return cards;
    }

    /** بيبني بطاقة إحصائية واحدة بأيقونة ملونة ورقم واضح. */
    private VBox statCard(String label, String value, String icon, String tone) {
        VBox iconBox = new VBox(UiIcon.create(icon, 20));
        iconBox.setAlignment(Pos.CENTER);
        iconBox.getStyleClass().addAll("stat-icon", "tone-" + tone);
        Label name = new Label(label);
        name.getStyleClass().add("stat-label");
        Label number = new Label(value);
        number.getStyleClass().add("stat-number");
        HBox top = new HBox(10, iconBox, name);
        top.setAlignment(Pos.CENTER_RIGHT);
        VBox card = new VBox(10, top, number);
        card.getStyleClass().add("stat-card");
        card.setMinWidth(150);
        card.setPrefWidth(176);
        return card;
    }

    /** بيحط توزيع الطلاب على الأقسام جنب آخر الإعلانات. */
    private HBox analysisRow() {
        VBox departments = card("الطلاب حسب القسم", "توزيع الطلاب المسجلين على أقسام الكليات",
                departmentBars());
        VBox announcements = card("آخر الإعلانات", "أحدث ما نُشر في لوحة الإعلانات", announcementList());
        HBox.setHgrow(departments, Priority.ALWAYS);
        HBox.setHgrow(announcements, Priority.ALWAYS);
        departments.setMaxWidth(Double.MAX_VALUE);
        announcements.setMaxWidth(Double.MAX_VALUE);
        departments.setPrefWidth(0);
        announcements.setPrefWidth(0);
        HBox row = new HBox(14, departments, announcements);
        row.getStyleClass().add("dashboard-analysis");
        return row;
    }

    /** بيجهز بطاقة بيضاء بعنوان ووصف ومحتوى. */
    private VBox card(String title, String subtitle, Parent content) {
        Label heading = new Label(title);
        heading.getStyleClass().add("section-title");
        Label detail = new Label(subtitle);
        detail.getStyleClass().add("muted-text");
        detail.setWrapText(true);
        VBox box = new VBox(12, heading, detail, content);
        box.getStyleClass().add("panel-card");
        box.setPadding(new Insets(18));
        return box;
    }

    /** بيرسم شريطًا أفقيًا لكل قسم بنسبة عدد طلابه. */
    private VBox departmentBars() {
        VBox bars = new VBox(10);
        List<String[]> rows = loadDepartmentCounts();
        int total = 0;
        int max = 0;
        for (String[] row : rows) {
            int value = Integer.parseInt(row[1]);
            total += value;
            max = Math.max(max, value);
        }
        if (total == 0) {
            Label empty = new Label("لا توجد بيانات طلاب مسجلة حتى الآن.");
            empty.getStyleClass().add("muted-text");
            bars.getChildren().add(empty);
            return bars;
        }
        for (String[] row : rows) {
            int value = Integer.parseInt(row[1]);
            Label name = new Label(row[0]);
            name.getStyleClass().add("chart-row-label");
            name.setMinWidth(120);
            name.setMaxWidth(120);
            name.setAlignment(Pos.CENTER_RIGHT);
            ProgressBar bar = new ProgressBar(max == 0 ? 0 : (double) value / max);
            bar.getStyleClass().add("chart-bar");
            if (value == 0) bar.getStyleClass().add("chart-bar-empty");
            bar.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(bar, Priority.ALWAYS);
            Label amount = new Label(Integer.toString(value));
            amount.getStyleClass().add("chart-row-value");
            amount.setMinWidth(32);
            amount.setAlignment(Pos.CENTER_LEFT);
            HBox line = new HBox(10, name, bar, amount);
            line.setAlignment(Pos.CENTER);
            bars.getChildren().add(line);
        }
        Label note = new Label("إجمالي الطلاب: " + total);
        note.getStyleClass().add("muted-text");
        bars.getChildren().add(note);
        return bars;
    }

    /** بيعرض آخر الإعلانات المتاحة للدور الحالي كبطاقات قصيرة. */
    private VBox announcementList() {
        VBox list = new VBox(9);
        String sql = "SELECT title, body, created_at FROM announcements "
                + "WHERE ?='ADMIN' OR target_role='ALL' OR target_role=? ORDER BY id DESC LIMIT 4";
        try (Connection connection = database.getConnection();
             PreparedStatement query = connection.prepareStatement(sql)) {
            query.setString(1, user.roleCode());
            query.setString(2, user.roleCode());
            try (ResultSet result = query.executeQuery()) {
                while (result.next()) {
                    Label title = new Label(result.getString(1));
                    title.getStyleClass().add("announcement-title");
                    title.setWrapText(true);
                    Label body = new Label(result.getString(2));
                    body.getStyleClass().add("announcement-body");
                    body.setWrapText(true);
                    Label date = new Label(formatStamp(result.getString(3)));
                    date.getStyleClass().add("announcement-date");
                    date.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
                    VBox item = new VBox(5, title, body, date);
                    item.getStyleClass().add("announcement-card");
                    item.setPadding(new Insets(12));
                    list.getChildren().add(item);
                }
            }
        } catch (SQLException exception) {
            showError("تعذر عرض الإعلانات");
        }
        if (list.getChildren().isEmpty()) {
            Label empty = new Label("لا توجد إعلانات منشورة حتى الآن.");
            empty.getStyleClass().add("muted-text");
            list.getChildren().add(empty);
        }
        return list;
    }

    /** بيحول ختم الوقت المخزن في قاعدة البيانات لتاريخ مقروء، وبيرجع النص كما هو لو مش معروف شكله. */
    private String formatStamp(String stored) {
        if (stored == null || stored.isBlank()) return "";
        String value = stored.trim();
        for (String pattern : new String[]{"yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd'T'HH:mm:ss"}) {
            try {
                java.time.LocalDateTime stamp = java.time.LocalDateTime.parse(value,
                        DateTimeFormatter.ofPattern(pattern));
                return STAMP.format(stamp);
            } catch (java.time.format.DateTimeParseException ignored) {
                // بنجرب الشكل اللي بعده
            }
        }
        return value;
    }

    /** بيقرأ أعداد الطلاب حسب الأقسام مرتبة تنازليًا. */
    private List<String[]> loadDepartmentCounts() {
        List<String[]> rows = new ArrayList<>();
        String sql = "SELECT d.name, COUNT(s.id) FROM departments d "
                + "LEFT JOIN students s ON s.department_id=d.id GROUP BY d.id, d.name "
                + "ORDER BY COUNT(s.id) DESC, d.name";
        try (Connection connection = database.getConnection();
             PreparedStatement query = connection.prepareStatement(sql);
             ResultSet result = query.executeQuery()) {
            while (result.next()) {
                rows.add(new String[]{result.getString(1), Integer.toString(result.getInt(2))});
            }
        } catch (SQLException exception) {
            showError("تعذر تحميل توزيع الطلاب على الأقسام");
        }
        return rows;
    }

    /** بيقرأ عدد السجلات لبطاقة إحصائية واحدة. */
    private String count(String table) {
        String sql = switch (table) {
            case "students", "employees", "courses", "departments", "announcements" ->
                "SELECT COUNT(*) FROM " + table;
            case "active_students" ->
                "SELECT COUNT(*) FROM students WHERE status='نشط'";
            case "pending_student_requests" ->
                "SELECT COUNT(*) FROM student_requests WHERE status='جديد'";
            case "unpaid_student_fees" ->
                "SELECT COUNT(*) FROM student_fees WHERE paid_amount < amount";
            case "upcoming_exams" ->
                "SELECT COUNT(*) FROM student_schedule WHERE event_type='امتحان' "
                        + "AND date(event_date) >= date('now')";
            default -> throw new IllegalArgumentException("اسم جدول غير مسموح");
        };
        try (Connection connection = database.getConnection();
             PreparedStatement query = connection.prepareStatement(sql);
             ResultSet result = query.executeQuery()) {
            return Integer.toString(result.getInt(1));
        } catch (SQLException exception) {
            LOGGER.log(Level.WARNING, "تعذر تحميل رقم الإحصائية " + table, exception);
            return "—";
        }
    }

    /** بيرجع اسم المستخدم للعرض أو اسم حسابه لو الاسم فاضي. */
    private String displayName() {
        return user.displayName() == null || user.displayName().isBlank()
                ? user.username() : user.displayName();
    }

    /** بيرجع الاسم العربي لدور الحساب الحالي. */
    private String roleName() {
        return switch (user.roleCode()) {
            case "ADMIN" -> "مدير النظام";
            case "COLLEGES" -> "شئون الكليات";
            case "DEPARTMENTS" -> "شئون الأقسام";
            case "STUDENT_AFFAIRS" -> "شئون الطلاب";
            case "HR" -> "شئون الموظفين";
            case "CONTROL" -> "الكنترول";
            case "SECURITY" -> "الأمن";
            case "STUDENT" -> "طالب";
            case "EMPLOYEE" -> "موظف أو دكتور";
            default -> "مستخدم";
        };
    }

    /** بيعرض رسالة واضحة لو فشل تحميل بيانات لوحة التحكم. */
    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message);
        alert.setTitle("UniSmart");
        alert.show();
    }
}
