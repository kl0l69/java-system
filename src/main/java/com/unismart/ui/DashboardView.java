package com.unismart.ui;

import com.unismart.db.Database;
import com.unismart.model.AuthenticatedUser;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/** لوحة رئيسية بتعرض أرقام سريعة ورسم الطلاب والإعلانات المناسبة للدور. */
public class DashboardView {
    private static final Logger LOGGER = Logger.getLogger(DashboardView.class.getName());
    private final Database database;
    private final AuthenticatedUser user;

    /** بيستقبل قاعدة البيانات والمستخدم عشان يحدد الإعلانات اللي تظهرله. */
    public DashboardView(Database database, AuthenticatedUser user) {
        this.database = database;
        this.user = user;
    }

    /** بيرسم بطاقات الإحصائيات والرسم البياني وآخر الإعلانات. */
    public Parent create() {
        VBox page = new VBox(16);
        page.setPadding(new Insets(20));
        page.setNodeOrientation(javafx.geometry.NodeOrientation.RIGHT_TO_LEFT);
        boolean studentAffairs = "STUDENT_AFFAIRS".equals(user.roleCode());
        Label title = new Label(studentAffairs ? "مركز شئون الطلاب" : "لوحة التحكم");
        title.getStyleClass().add("page-title");
        HBox cards = studentAffairs
                ? new HBox(12, makeCard("إجمالي الطلاب", count("students")),
                        makeCard("طلاب نشطون", count("active_students")),
                        makeCard("طلبات جديدة", count("pending_student_requests")),
                        makeCard("رسوم غير مكتملة", count("unpaid_student_fees")),
                        makeCard("امتحانات قادمة", count("upcoming_exams")))
                : new HBox(12, makeCard("الطلاب", count("students")),
                        makeCard("الموظفين", count("employees")), makeCard("المواد", count("courses")));
        page.getChildren().addAll(title, cards, makeChart(), makeAnnouncements());
        return page;
    }

    /** بيقرأ عدد السجلات لبطاقة إحصائية واحدة. */
    private String count(String table) {
        String sql = switch (table) {
            case "students", "employees", "courses" -> "SELECT COUNT(*) FROM " + table;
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
            return "غير متاح";
        }
    }

    /** بيجهز بطاقة الإحصاء بعنوان ورقم واضحين. */
    private VBox makeCard(String title, String value) {
        Label name = new Label(title);
        Label number = new Label(value);
        number.getStyleClass().add("stat-number");
        VBox card = new VBox(8, name, number);
        card.getStyleClass().add("stat-card");
        card.setPadding(new Insets(18));
        card.setMinWidth(150);
        return card;
    }

    /** بيجهز رسم أعمدة بعدد الطلاب في كل قسم. */
    private BarChart<String, Number> makeChart() {
        CategoryAxis departments = new CategoryAxis();
        NumberAxis students = new NumberAxis();
        departments.setLabel("القسم");
        students.setLabel("عدد الطلاب");
        BarChart<String, Number> chart = new BarChart<>(departments, students);
        chart.setTitle("الطلاب حسب القسم");
        chart.setLegendVisible(false);
        chart.getData().add(loadDepartmentCounts());
        chart.setMinHeight(300);
        return chart;
    }

    /** بيجيب أعداد الطلاب حسب الأقسام المسجلة. */
    private XYChart.Series<String, Number> loadDepartmentCounts() {
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        String sql = "SELECT d.name, COUNT(s.id) FROM departments d "
                + "LEFT JOIN students s ON s.department_id=d.id GROUP BY d.id, d.name";
        try (Connection connection = database.getConnection();
             PreparedStatement query = connection.prepareStatement(sql);
             ResultSet result = query.executeQuery()) {
            while (result.next()) {
                series.getData().add(new XYChart.Data<>(result.getString(1), result.getInt(2)));
            }
        } catch (SQLException exception) {
            showError("مش قادرين نعرض إحصائية الأقسام");
        }
        return series;
    }

    /** بيعرض آخر الإعلانات الموجهة لكل المستخدمين أو للدور الحالي. */
    private VBox makeAnnouncements() {
        VBox box = new VBox(8);
        Label title = new Label("آخر الإعلانات");
        title.getStyleClass().add("section-title");
        box.getChildren().add(title);
        String sql = "SELECT title, body, created_at FROM announcements "
                + "WHERE ?='ADMIN' OR target_role='ALL' OR target_role=? ORDER BY id DESC LIMIT 5";
        try (Connection connection = database.getConnection();
             PreparedStatement query = connection.prepareStatement(sql)) {
            query.setString(1, user.roleCode());
            query.setString(2, user.roleCode());
            try (ResultSet result = query.executeQuery()) {
                while (result.next()) {
                    Label announcement = new Label(result.getString(1) + " — "
                            + result.getString(2) + " (" + result.getString(3) + ")");
                    announcement.setWrapText(true);
                    announcement.getStyleClass().add("announcement-card");
                    box.getChildren().add(announcement);
                }
            }
        } catch (SQLException exception) {
            showError("مش قادرين نقرأ الإعلانات");
        }
        return box;
    }

    /** بيعرض رسالة واضحة لو فشل تحميل بيانات لوحة التحكم. */
    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message);
        alert.setTitle("UniSmart");
        alert.show();
    }
}
