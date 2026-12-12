package com.unismart.ui;

import com.unismart.model.AuthenticatedUser;
import com.unismart.service.PortalService;
import com.unismart.ui.components.IconButton;
import com.unismart.ui.components.UiIcon;
import com.unismart.util.CsvExporter;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.concurrent.Task;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;

/** بوابة الطالب والموظف وبتعرض بيانات صاحب الحساب بس. */
public class PortalView {
    private final AuthenticatedUser user;
    private final PortalService portalService;
    private final Window owner;
    private final Runnable onLogout;
    private final Runnable onThemeToggle;
    private BorderPane root;
    private VBox studentContent;
    private StackPane studentMenuOverlay;
    private final List<Button> studentNavigationButtons = new ArrayList<>();
    private String selectedStudentSection = "home";

    /** بيربط البوابة بمستخدم الجلسة وبخدمة البيانات الشخصية. */
    public PortalView(AuthenticatedUser user, PortalService portalService, Window owner,
            Runnable onLogout, Runnable onThemeToggle) {
        this.user = user;
        this.portalService = portalService;
        this.owner = owner;
        this.onLogout = onLogout;
        this.onThemeToggle = onThemeToggle;
    }

    /** بيختار شاشة الطالب أو الموظف حسب الدور اللي سجل دخوله. */
    public Parent create() {
        root = new BorderPane();
        root.setPadding("STUDENT".equals(user.roleCode()) ? Insets.EMPTY : new Insets(18));
        root.setNodeOrientation(javafx.geometry.NodeOrientation.RIGHT_TO_LEFT);
        root.getStyleClass().add("page-background");
        reload();
        return root;
    }

    /** بيعيد تحميل بيانات البوابة بعد إضافة طلب أو حضور. */
    private void reload() {
        if ("STUDENT".equals(user.roleCode())) root.setCenter(studentPage());
        else root.setCenter(employeePage());
    }

    /** بيجهز لوحة الطالب وباقي خدماته من بيانات الحساب الحالي بس. */
    private Parent studentPage() {
        VBox loading = new VBox(12, new ProgressIndicator(), new Label("بنحمّل بياناتك الدراسية..."));
        loading.setAlignment(Pos.CENTER);
        loading.getStyleClass().add("student-loading");
        Task<StudentPortalData> task = new Task<>() {
            @Override
            protected StudentPortalData call() throws SQLException {
                return loadStudentData();
            }
        };
        task.setOnSucceeded(event -> root.setCenter(createStudentPortal(task.getValue())));
        task.setOnFailed(event -> {
            Throwable error = task.getException();
            root.setCenter(errorLabel(error == null ? null : error.getMessage()));
        });
        Thread worker = new Thread(task, "unismart-student-portal");
        worker.setDaemon(true);
        worker.start();
        return loading;
    }

    /** بيجمع بيانات البوابة اللي يملكها الطالب الحالي في تحميل واحد. */
    private StudentPortalData loadStudentData() throws SQLException {
        List<String[]> grades;
        boolean resultsBlocked = false;
        try {
            grades = portalService.studentGrades(user);
        } catch (PortalService.ResultsBlockedException exception) {
            grades = List.of();
            resultsBlocked = true;
        }
        return new StudentPortalData(portalService.studentProfile(user),
                portalService.studentEnrollments(user), portalService.studentSchedule(user),
                portalService.studentFees(user), portalService.studentAttendance(user),
                grades, resultsBlocked, portalService.studentRequests(user),
                portalService.studentDocuments(user), portalService.studentNotifications(user));
    }

    /** بيبني رأس البوابة ومحتواها وشريط التنقل السفلي وقائمة الخدمات. */
    private Parent createStudentPortal(StudentPortalData data) {
        studentNavigationButtons.clear();
        BorderPane layout = new BorderPane();
        layout.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        layout.getStyleClass().add("student-portal");
        studentContent = new VBox(16);
        studentContent.setPadding(new Insets(16, 16, 44, 16));
        ScrollPane scroll = new ScrollPane(studentContent);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("student-content-scroll");
        layout.setCenter(scroll);
        layout.setBottom(studentBottomNavigation(data));
        StackPane portal = new StackPane(layout, serviceMenu(data));
        portal.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        showStudentSection("home", data);
        return portal;
    }

    /** بيجهز شريط تنقل سفلي لخمس وجهات حقيقية في بوابة الطالب. */
    private HBox studentBottomNavigation(StudentPortalData data) {
        HBox navigation = new HBox(4,
                studentNavigationButton("الرئيسية", "home", "home", data),
                studentNavigationButton("المقررات", "book", "enrollments", data),
                studentNavigationButton("النتائج", "chart", "grades", data),
                studentNavigationButton("الجدول", "calendar", "schedule", data),
                studentNavigationButton("المزيد", "menu", "more", data));
        navigation.setAlignment(Pos.CENTER);
        navigation.getStyleClass().add("student-bottom-navigation");
        return navigation;
    }

    /** بيجهز عنصر تنقل سفلي ويربطه بصفحة أو بقائمة الخدمات. */
    private Button studentNavigationButton(String label, String icon, String code,
            StudentPortalData data) {
        VBox graphic = new VBox(4, UiIcon.create(icon, 19), new Label(label));
        graphic.setAlignment(Pos.CENTER);
        Button button = new Button("", graphic);
        button.setAccessibleText(label);
        button.setUserData(code);
        button.getStyleClass().add("student-nav-button");
        HBox.setHgrow(button, Priority.ALWAYS);
        button.setOnAction(event -> {
            if ("more".equals(code)) openServiceMenu();
            else showStudentSection(code, data);
        });
        studentNavigationButtons.add(button);
        return button;
    }

    /** بيعرض محتوى القسم المختار من غير ما يخلط بيانات الطالب بصفحات تانية. */
    private void showStudentSection(String code, StudentPortalData data) {
        selectedStudentSection = code;
        studentContent.getChildren().setAll(studentSection(code, data));
        updateStudentNavigation();
    }

    /** بيبني محتوى كل وجهة حسب بيانات البوابة المحملة. */
    private VBox studentSection(String code, StudentPortalData data) {
        return switch (code) {
            case "enrollments" -> sectionPage("مقرراتي", "المواد المسجلة والفصل الدراسي",
                    SimpleTableView.create(List.of("المادة", "الفصل الدراسي", "حالة التسجيل"),
                            data.enrollments()));
            case "grades" -> gradesPage(data);
            case "schedule" -> sectionPage("الجدول الدراسي", "المحاضرات ومواعيد الامتحانات",
                    SimpleTableView.create(scheduleHeaders(), data.schedule()));
            case "exams" -> sectionPage("جدول الامتحانات", "مواعيد الامتحانات المسجلة لفرقتك",
                    SimpleTableView.create(scheduleHeaders(), rowsOfType(data.schedule(), "امتحان")));
            case "fees" -> feesPage(data);
            case "attendance" -> sectionPage("الحضور", "سجل حضورك في المواد",
                    SimpleTableView.create(List.of("المادة", "التاريخ", "الحالة", "ملاحظات"),
                            data.attendance()));
            case "requests" -> requestsPage(data);
            case "documents" -> sectionPage("مستنداتي", "بيانات المستندات المرتبطة بحسابك",
                    SimpleTableView.create(List.of("نوع المستند", "رقم المستند", "الإصدار",
                            "الانتهاء", "ملاحظات"), data.documents()));
            case "notifications" -> sectionPage("التنبيهات", "آخر التنبيهات الموجهة لحسابك",
                    SimpleTableView.create(List.of("العنوان", "التفاصيل", "تاريخ النشر",
                            "ينتهي في"), data.notifications()));
            case "profile" -> sectionPage("ملفي الشخصي", "بياناتك المسجلة في UniSmart",
                    profileCard(data.profile(), studentProfileLabels()));
            default -> studentDashboard(data);
        };
    }

    /** بيجمع بيانات الهوية والمعدل والخدمات في واجهة البداية. */
    private VBox studentDashboard(StudentPortalData data) {
        VBox page = new VBox(16, studentWelcome(data), studentStatistics(data),
                dashboardShortcuts(data), recentNotifications(data));
        page.getStyleClass().add("student-dashboard");
        return page;
    }

    /** بيجهز بطاقة ترحيب بالطالب والبرنامج والفرقة. */
    private VBox studentWelcome(StudentPortalData data) {
        Label eyebrow = new Label("مساحة الطالب");
        eyebrow.getStyleClass().add("student-hero-eyebrow");
        Label welcome = new Label("مرحبًا بعودتك، " + user.displayName());
        welcome.getStyleClass().add("student-hero-title");
        welcome.setWrapText(true);
        Label details = new Label(valueAt(data.profile(), 3, "برنامجك الدراسي"));
        details.getStyleClass().add("student-hero-detail");
        Label level = new Label("الفرقة " + valueAt(data.profile(), 4, "—"));
        level.getStyleClass().add("student-hero-detail");
        Label account = new Label("رقم الحساب: " + user.username());
        account.getStyleClass().add("student-hero-detail");
        Button courses = IconButton.create("مقرراتي", "book", "student-hero-action");
        courses.setOnAction(event -> showStudentSection("enrollments", data));
        Button schedule = IconButton.create("جدولي الدراسي", "calendar", "student-hero-action");
        schedule.setOnAction(event -> showStudentSection("schedule", data));
        HBox actions = new HBox(8, courses, schedule);
        VBox hero = new VBox(8, eyebrow, welcome, details, level, account, actions);
        hero.getStyleClass().add("student-hero");
        return hero;
    }

    /** بيعرض أرقام سريعة عن المعدل والمواد والرسوم والتنبيهات. */
    private FlowPane studentStatistics(StudentPortalData data) {
        FlowPane cards = new FlowPane(10, 10);
        cards.getStyleClass().add("student-statistics");
        cards.getChildren().addAll(
                studentStat("المعدل التراكمي",
                        data.resultsBlocked() ? "موقوف مؤقتًا" : averageGpa(data.grades()), "grade"),
                studentStat("مواد مسجلة", Integer.toString(data.enrollments().size()), "book"),
                studentStat("متبقي الرسوم", outstandingFees(data.fees()), "wallet"),
                studentStat("تنبيهات جديدة", Integer.toString(data.notifications().size()), "bell"));
        return cards;
    }

    /** بيبني بطاقة رقمية صغيرة بالأيقونة والقيمة. */
    private VBox studentStat(String label, String value, String icon) {
        Label caption = new Label(label);
        Label number = new Label(value);
        number.getStyleClass().add("student-stat-value");
        VBox card = new VBox(8, UiIcon.create(icon, 20), caption, number);
        card.getStyleClass().add("student-stat-card");
        card.setAlignment(Pos.CENTER_RIGHT);
        return card;
    }

    /** بيعرض روابط سريعة لأهم خدمات الطالب المتاحة. */
    private VBox dashboardShortcuts(StudentPortalData data) {
        VBox section = new VBox(10);
        section.getChildren().add(sectionHeading("خدماتك السريعة"));
        FlowPane links = new FlowPane(9, 9);
        links.getChildren().addAll(
                dashboardTile("النتائج", "chart", "grades", data),
                dashboardTile("الامتحانات", "calendar", "exams", data),
                dashboardTile("الرسوم الدراسية", "wallet", "fees", data),
                dashboardTile("طلباتي", "request", "requests", data));
        section.getChildren().add(links);
        return section;
    }

    /** بيعمل بطاقة خدمة تفتح القسم المقابل داخل البوابة. */
    private Button dashboardTile(String title, String icon, String code, StudentPortalData data) {
        Button tile = new Button(title, UiIcon.create(icon, 20));
        tile.getStyleClass().add("student-dashboard-tile");
        tile.setOnAction(event -> showStudentSection(code, data));
        return tile;
    }

    /** بيعرض آخر التنبيهات بدل ترك الطالب يبحث عنها بين الجداول. */
    private VBox recentNotifications(StudentPortalData data) {
        VBox section = new VBox(9);
        section.getChildren().add(sectionHeading("آخر التنبيهات"));
        if (data.notifications().isEmpty()) {
            section.getChildren().add(new Label("مفيش تنبيهات جديدة دلوقتي"));
            return section;
        }
        int limit = Math.min(3, data.notifications().size());
        for (int index = 0; index < limit; index++) {
            String[] notification = data.notifications().get(index);
            Label item = new Label(notification[0] + "  •  " + notification[1]);
            item.setWrapText(true);
            item.getStyleClass().add("student-notice-card");
            section.getChildren().add(item);
        }
        return section;
    }

    /** بيبني صفحة النتائج مع اختصار تصدير كشف الدرجات. */
    private VBox gradesPage(StudentPortalData data) {
        if (data.resultsBlocked()) {
            return sectionPage("نتيجتي ومعدلي", "الدرجات مخفية حسب سياسة الجامعة",
                    errorLabel("النتائج هتظهر بعد تسوية المتأخرات الدراسية"));
        }
        VBox page = sectionPage("نتيجتي ومعدلي", "درجاتك وتقديراتك المسجلة",
                SimpleTableView.create(List.of("المادة", "الفصل", "أعمال السنة", "العملي",
                        "النهائي", "المجموع", "التقدير", "GPA"), data.grades()));
        page.getChildren().add(1, button("تصدير كشف الدرجات", this::exportGrades));
        return page;
    }

    /** بيعرض الفواتير والمدفوع والمتبقي بالجنيه المصري. */
    private VBox feesPage(StudentPortalData data) {
        VBox page = sectionPage("الرسوم الدراسية", "متابعة الفواتير ومواعيد الاستحقاق",
                SimpleTableView.create(List.of("بند الرسوم", "المبلغ", "المدفوع", "المتبقي",
                        "الحالة", "الاستحقاق"), data.fees()));
        page.getChildren().add(1, new Label("إجمالي المتبقي: " + outstandingFees(data.fees()) + " ج.م"));
        return page;
    }

    /** بيعرض الطلبات ويتيح للطالب تقديم طلب جديد. */
    private VBox requestsPage(StudentPortalData data) {
        VBox page = sectionPage("طلباتي", "تابع حالة طلباتك وقدّم طلبًا جديدًا",
                SimpleTableView.create(List.of("نوع الطلب", "التفاصيل", "الحالة", "تاريخ التقديم"),
                        data.requests()));
        page.getChildren().add(1, button("تقديم طلب جديد", this::addStudentRequest));
        return page;
    }

    /** بيجهز عنوان ووصف ومحتوى ثابت لأي قسم في بوابة الطالب. */
    private VBox sectionPage(String title, String description, Parent content) {
        Label heading = title(title);
        Label detail = new Label(description);
        detail.getStyleClass().add("muted-text");
        detail.setWrapText(true);
        VBox body = new VBox(content);
        body.getStyleClass().add("panel-card");
        body.setPadding(new Insets(16));
        VBox page = new VBox(12, heading, detail, body);
        page.getStyleClass().add("student-section-page");
        return page;
    }

    /** بيرجع قائمة الخدمات كلوحة سفلية قابلة للإغلاق. */
    private StackPane serviceMenu(StudentPortalData data) {
        VBox sheet = new VBox(14);
        sheet.setMaxWidth(680);
        sheet.setMaxHeight(620);
        sheet.getStyleClass().add("student-service-sheet");
        Label handle = new Label(" ");
        handle.getStyleClass().add("student-sheet-handle");
        Button close = IconButton.create("إغلاق", "close", "secondary-button");
        close.setOnAction(event -> closeServiceMenu());
        HBox heading = new HBox(8, title("كل خدمات الطالب"), new Region(), close);
        HBox.setHgrow(heading.getChildren().get(1), Priority.ALWAYS);
        VBox services = new VBox(14);
        addServiceGroup(services, "التعلّم", data,
                new ServiceTile("المقررات", "book", "enrollments"),
                new ServiceTile("النتائج", "chart", "grades"),
                new ServiceTile("الجدول الدراسي", "calendar", "schedule"),
                new ServiceTile("جدول الامتحانات", "calendar", "exams"));
        addServiceGroup(services, "الجامعة", data,
                new ServiceTile("الإشعارات", "bell", "notifications"),
                new ServiceTile("الحضور", "clock", "attendance"),
                new ServiceTile("ملفي الشخصي", "user", "profile"));
        addServiceGroup(services, "الخدمات", data,
                new ServiceTile("الرسوم الدراسية", "wallet", "fees"),
                new ServiceTile("طلباتي", "request", "requests"),
                new ServiceTile("مستنداتي", "file", "documents"));
        ScrollPane list = new ScrollPane(services);
        list.setFitToWidth(true);
        list.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(list, Priority.ALWAYS);
        sheet.getChildren().addAll(handle, heading, list, serviceMenuFooter(data));

        Region backdrop = new Region();
        backdrop.getStyleClass().add("student-sheet-backdrop");
        backdrop.setOnMouseClicked(event -> closeServiceMenu());
        studentMenuOverlay = new StackPane(backdrop, sheet);
        studentMenuOverlay.setVisible(false);
        studentMenuOverlay.setManaged(false);
        StackPane.setAlignment(sheet, Pos.BOTTOM_CENTER);
        return studentMenuOverlay;
    }

    /** بيضيف اختصار الوضع الليلي واللغة والملف الشخصي والخروج. */
    private FlowPane serviceMenuFooter(StudentPortalData data) {
        Label language = new Label("العربية");
        language.getStyleClass().add("student-language-chip");
        Button theme = IconButton.create("الوضع الليلي", "moon", "secondary-button");
        theme.setOnAction(event -> onThemeToggle.run());
        Button profile = IconButton.create("الملف الشخصي", "user", "secondary-button");
        profile.setOnAction(event -> {
            closeServiceMenu();
            showStudentSection("profile", data);
        });
        Button logout = IconButton.create("تسجيل الخروج", "logout", "danger-button");
        logout.setOnAction(event -> onLogout.run());
        FlowPane footer = new FlowPane(8, 8, language, theme, profile, logout);
        footer.setAlignment(Pos.CENTER);
        footer.getStyleClass().add("student-sheet-footer");
        return footer;
    }

    /** بيظهر لوحة الخدمات فوق محتوى البوابة. */
    private void openServiceMenu() {
        studentMenuOverlay.setManaged(true);
        studentMenuOverlay.setVisible(true);
    }

    /** بيقفل لوحة الخدمات ويرجع للصفحة الحالية. */
    private void closeServiceMenu() {
        studentMenuOverlay.setVisible(false);
        studentMenuOverlay.setManaged(false);
    }

    /** بيضيف مجموعة خدمات بعنوان وشبكة بطاقات قابلة للفتح. */
    private void addServiceGroup(VBox parent, String title, StudentPortalData data,
            ServiceTile... tiles) {
        VBox group = new VBox(8);
        group.getChildren().add(sectionHeading(title));
        FlowPane grid = new FlowPane(9, 9);
        grid.getStyleClass().add("student-service-grid");
        for (ServiceTile tile : tiles) grid.getChildren().add(serviceTile(tile, data));
        group.getChildren().add(grid);
        parent.getChildren().add(group);
    }

    /** بيجهز بطاقة خدمة بأيقونة وعنوان داخل قائمة المزيد. */
    private Button serviceTile(ServiceTile tile, StudentPortalData data) {
        Label title = new Label(tile.title());
        title.setWrapText(true);
        VBox graphic = new VBox(8, UiIcon.create(tile.icon(), 20), title);
        graphic.setAlignment(Pos.CENTER);
        Button button = new Button("", graphic);
        button.setAccessibleText(tile.title());
        button.getStyleClass().add("student-service-tile");
        button.setOnAction(event -> {
            closeServiceMenu();
            showStudentSection(tile.code(), data);
        });
        return button;
    }

    /** بيحدّث حالة العنصر النشط في شريط التنقل السفلي. */
    private void updateStudentNavigation() {
        for (Button button : studentNavigationButtons) {
            boolean active = selectedStudentSection.equals(button.getUserData());
            if (active && !button.getStyleClass().contains("active")) {
                button.getStyleClass().add("active");
            } else if (!active) {
                button.getStyleClass().remove("active");
            }
        }
    }

    /** بيحسب متوسط المعدل أو يعرض قيمة واضحة لو البيانات مش رقمية. */
    private String averageGpa(List<String[]> grades) {
        if (grades.isEmpty()) return "—";
        double total = 0;
        try {
            for (String[] grade : grades) total += Double.parseDouble(grade[7]);
        } catch (NumberFormatException | ArrayIndexOutOfBoundsException exception) {
            return "غير متاح";
        }
        return String.format(java.util.Locale.ROOT, "%.2f / 4", total / grades.size());
    }

    /** بيحسب إجمالي المبالغ المتبقية من فواتير الطالب. */
    private String outstandingFees(List<String[]> fees) {
        double total = 0;
        try {
            for (String[] fee : fees) total += Double.parseDouble(fee[3]);
        } catch (NumberFormatException | ArrayIndexOutOfBoundsException exception) {
            return "غير متاح";
        }
        return String.format(java.util.Locale.ROOT, "%.2f", total);
    }

    /** بيرجع قيمة من ملف الطالب أو بديلًا بصريًا لو البيانات ناقصة. */
    private String valueAt(String[] values, int index, String fallback) {
        return index < values.length && !values[index].isBlank() ? values[index] : fallback;
    }

    /** بيرجع عناوين أعمدة الجدول الدراسي والامتحانات. */
    private List<String> scheduleHeaders() {
        return List.of("النوع", "المادة", "الفصل", "اليوم", "التاريخ", "من", "إلى",
                "المكان", "المحاضر");
    }

    /** بيفلتر مواعيد الامتحانات من جدول الطالب من غير تغيير المصدر. */
    private List<String[]> rowsOfType(List<String[]> rows, String eventType) {
        List<String[]> filtered = new ArrayList<>();
        for (String[] row : rows) {
            if (eventType.equals(row[0])) filtered.add(row);
        }
        return filtered;
    }

    /** بيرجع عناوين بيانات الطالب بالترتيب اللي الخدمة بترجعه. */
    private List<String> studentProfileLabels() {
        return List.of("الاسم", "الرقم القومي", "القسم", "البرنامج", "الفرقة", "البريد",
                "الهاتف", "العنوان", "ولي الأمر", "هاتف ولي الأمر", "تاريخ الالتحاق", "الحالة");
    }

    /** بيانات الطالب وخدماته الشخصية المستخدمة في أقسام البوابة. */
    private record StudentPortalData(String[] profile, List<String[]> enrollments,
            List<String[]> schedule, List<String[]> fees, List<String[]> attendance,
            List<String[]> grades, boolean resultsBlocked, List<String[]> requests, List<String[]> documents,
            List<String[]> notifications) {
    }

    /** عنوان وأيقونة الوجهة اللي بتظهر في شبكة خدمات الطالب. */
    private record ServiceTile(String title, String icon, String code) {
    }

    /** بيعرض بيانات الموظف والإجازات والحضور وأزرار التسجيل. */
    private Parent employeePage() {
        VBox page = new VBox(16);
        page.setPadding(new Insets(4));
        page.getStyleClass().add("employee-page");
        try {
            String[] profile = portalService.employeeProfile(user);
            page.getChildren().add(employeeHero(profile));
            page.getChildren().add(panel("بياناتي", "بياناتك الوظيفية المسجلة في النظام",
                    profileCard(profile, List.of("الاسم", "الرقم القومي", "القسم", "المسمى الوظيفي",
                            "البريد"))));
            page.getChildren().add(panel("إجازاتي", "الطلبات المسجلة وحالتها",
                    SimpleTableView.create(List.of("نوع الإجازة", "من", "إلى", "السبب", "الحالة"),
                            portalService.employeeLeaves(user))));
            page.getChildren().add(panel("سجل الحضور", "حضورك وانصرافك في آخر الأيام",
                    SimpleTableView.create(List.of("التاريخ", "الحضور", "الانصراف"),
                            portalService.employeeAttendance(user))));
        } catch (SQLException | IllegalArgumentException exception) {
            page.getChildren().add(errorLabel(exception.getMessage()));
        }
        ScrollPane scroll = new ScrollPane(page);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("student-content-scroll");
        return scroll;
    }

    /** بيعرض ترحيبًا ببيانات الموظف وأزرار الحضور والإجازة. */
    private VBox employeeHero(String[] profile) {
        Label eyebrow = new Label("مساحة الموظف");
        eyebrow.getStyleClass().add("student-hero-eyebrow");
        String name = profile.length > 0 && !profile[0].isBlank() ? profile[0] : user.displayName();
        Label welcome = new Label("مرحبًا، " + name);
        welcome.getStyleClass().add("student-hero-title");
        welcome.setWrapText(true);
        String jobTitle = profile.length > 3 && !profile[3].isBlank() ? profile[3] : "موظف";
        String department = profile.length > 2 && !profile[2].isBlank() ? profile[2] : "—";
        Label jobLabel = new Label(jobTitle);
        jobLabel.getStyleClass().add("student-hero-detail");
        Label separator = new Label("•");
        separator.getStyleClass().add("student-hero-detail");
        Label departmentLabel = new Label(department);
        departmentLabel.getStyleClass().add("student-hero-detail");
        HBox details = new HBox(8, jobLabel, separator, departmentLabel);
        details.setAlignment(Pos.CENTER_RIGHT);
        Button leave = IconButton.create("طلب إجازة", "request", "student-hero-action");
        leave.setOnAction(event -> addLeave());
        Button checkIn = IconButton.create("تسجيل حضور", "clock", "student-hero-action");
        checkIn.setOnAction(event -> markAttendance(true));
        Button checkOut = IconButton.create("تسجيل انصراف", "logout", "student-hero-action");
        checkOut.setOnAction(event -> markAttendance(false));
        HBox actions = new HBox(8, leave, checkIn, checkOut);
        VBox hero = new VBox(8, eyebrow, welcome, details, actions);
        hero.getStyleClass().add("student-hero");
        return hero;
    }

    /** بيجهز بطاقة بيضاء بعنوان ووصف ومحتوى لعناصر البوابة. */
    private VBox panel(String title, String subtitle, Parent content) {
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

    /** بيبني بطاقة بيانات شخصية بعناوين وقيم في صفوف مرتبة. */
    private Parent profileCard(String[] values, List<String> labels) {
        boolean singleRow = labels.size() <= 5;
        javafx.scene.layout.Pane grid = singleRow ? new HBox(12) : new FlowPane(12, 10);
        grid.getStyleClass().add("profile-grid");
        if (values.length == 0) return grid;
        for (int index = 0; index < labels.size() && index < values.length; index++) {
            Label caption = new Label(labels.get(index));
            caption.getStyleClass().add("profile-caption");
            Label value = new Label(values[index] == null || values[index].isBlank()
                    ? "—" : values[index]);
            value.getStyleClass().add("profile-value");
            value.setWrapText(true);
            VBox cell = new VBox(4, caption, value);
            cell.getStyleClass().add("profile-cell");
            if (singleRow) {
                cell.setMinWidth(150);
                cell.setMaxWidth(Double.MAX_VALUE);
                HBox.setHgrow(cell, Priority.ALWAYS);
            } else {
                cell.setMinWidth(190);
                cell.setPrefWidth(210);
            }
            grid.getChildren().add(cell);
        }
        return grid;
    }

    /** بيضيف طلب طالب بعد ما ياخد نوعه وتفاصيله من نموذج واحد. */
    private void addStudentRequest() {
        String[] values = showForm("طلب جديد", "نوع الطلب", "التفاصيل");
        if (values == null) return;
        runPortalAction(() -> portalService.addStudentRequest(user, values[0], values[1]));
    }

    /** بيضيف طلب إجازة بعد إدخال النوع والتاريخين والسبب. */
    private void addLeave() {
        String[] values = showForm("طلب إجازة", "نوع الإجازة", "من (سنة-شهر-يوم)",
                "إلى (سنة-شهر-يوم)", "السبب");
        if (values == null) return;
        runPortalAction(() -> portalService.addLeave(user, values[0], values[1], values[2], values[3]));
    }

    /** بيسجل حضور أو انصراف ويحدث بيانات الشاشة. */
    private void markAttendance(boolean checkIn) {
        runPortalAction(() -> portalService.recordAttendance(user, checkIn));
    }

    /** بيشغل عملية البوابة ويعرض نجاحها أو سبب فشلها للمستخدم. */
    private void runPortalAction(PortalAction action) {
        try {
            action.run();
            showMessage("اتسجلت العملية بنجاح", Alert.AlertType.INFORMATION);
            reload();
        } catch (SQLException | IllegalArgumentException exception) {
            showMessage(exception.getMessage(), Alert.AlertType.ERROR);
        }
    }

    /** بيجمع قيم نموذج بسيط ويعيد null لو المستخدم قفله. */
    private String[] showForm(String title, String... labels) {
        Dialog<String[]> dialog = new Dialog<>();
        dialog.setTitle(title);
        dialog.initOwner(owner);
        ButtonType save = new ButtonType("حفظ", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(save, ButtonType.CANCEL);
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(14));
        List<TextField> fields = createFormFields(grid, labels);
        dialog.getDialogPane().setContent(grid);
        dialog.setResultConverter(button -> button == save ? formValues(fields) : null);
        return dialog.showAndWait().orElse(null);
    }

    /** بيحط خانات الإدخال جوه نموذج الطلب. */
    private List<TextField> createFormFields(GridPane grid, String[] labels) {
        List<TextField> fields = new ArrayList<>();
        for (int index = 0; index < labels.length; index++) {
            TextField field = new TextField();
            grid.addRow(index, new Label(labels[index]), field);
            fields.add(field);
        }
        return fields;
    }

    /** بيجمع القيم المدخلة بالترتيب اللي الخدمة متوقعاه. */
    private String[] formValues(List<TextField> fields) {
        String[] values = new String[fields.size()];
        for (int index = 0; index < fields.size(); index++) values[index] = fields.get(index).getText();
        return values;
    }

    /** بيفتح اختيار مكان حفظ كشف درجات الطالب. */
    private void exportGrades() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("حفظ كشف الدرجات");
        chooser.setInitialFileName("كشف-درجات.csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV", "*.csv"));
        java.io.File file = chooser.showSaveDialog(owner);
        if (file == null) return;
        exportGradesTo(file.toPath());
    }

    /** بيصدر درجات المستخدم الحالي بس في ملف CSV. */
    private void exportGradesTo(java.nio.file.Path path) {
        try {
            List<String[]> grades = portalService.studentGrades(user);
            CsvExporter.export(path, List.of("المادة", "الفصل", "أعمال السنة", "العملي",
                    "النهائي", "المجموع", "التقدير", "GPA"), grades);
            showMessage("اتحفظ كشف الدرجات", Alert.AlertType.INFORMATION);
        } catch (SQLException | IOException exception) {
            showMessage("مش قادرين نحفظ كشف الدرجات", Alert.AlertType.ERROR);
        }
    }

    /** بيعمل زر صغير مربوط بالعملية المطلوبة. */
    private Button button(String text, Runnable action) {
        Button button = new Button(text);
        button.setOnAction(event -> action.run());
        return button;
    }

    /** بيرجع عنوان الصفحة بتنسيق ثابت. */
    private Label title(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("page-title");
        return label;
    }

    /** بيرجع عنوان قسم داخل البوابة. */
    private Label sectionHeading(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("section-title");
        return label;
    }

    /** بيعرض نص خطأ داخل الصفحة لو تعذر تحميل بياناتها. */
    private Label errorLabel(String text) {
        Label label = new Label(text == null ? "تعذر تحميل بيانات الحساب" : text);
        label.getStyleClass().add("error-text");
        return label;
    }

    /** بيعرض نافذة نجاح أو خطأ للعملية الحالية. */
    private void showMessage(String text, Alert.AlertType type) {
        Alert alert = new Alert(type, text == null ? "حصلت مشكلة أثناء تنفيذ العملية" : text);
        alert.setTitle("UniSmart");
        alert.initOwner(owner);
        alert.showAndWait();
    }

    /** واجهة صغيرة عشان شغل البوابة يتعامل مع الأخطاء من مكان واحد. */
    @FunctionalInterface
    private interface PortalAction {
        /** بينفذ العملية اللي المستخدم اختارها. */
        void run() throws SQLException;
    }
}
