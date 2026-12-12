package com.unismart.ui;

import com.unismart.db.Database;
import com.unismart.model.AuthenticatedUser;
import com.unismart.model.ModuleDefinition;
import com.unismart.service.AIService;
import com.unismart.service.BackupService;
import com.unismart.service.PasswordService;
import com.unismart.service.PermissionService;
import com.unismart.service.PortalService;
import com.unismart.service.RecordService;
import com.unismart.ui.components.IconButton;
import com.unismart.ui.components.UiIcon;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import javafx.animation.FadeTransition;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Control;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.Duration;

/** الإطار الرئيسي اللي بيعرض القائمة المناسبة للدور وبيتنقل بين الوحدات. */
public class ShellView {
    private final Stage stage;
    private final Database database;
    private final AuthenticatedUser user;
    private final Runnable onLogout;
    private final PermissionService permissionService;
    private final RecordService recordService;
    private final PortalService portalService;
    private final PasswordService passwordService;
    private final BackupService backupService;
    private final AIService aiService;
    private BorderPane root;
    private VBox navigation;
    private ScrollPane navigationScroll;
    private StackPane contentHost;
    private Label pageTitle;
    private Label breadcrumb;
    private Button dashboardButton;
    private Button activeNavigationButton;
    private ToggleButton themeSwitch;
    private final List<Button> moduleButtons = new ArrayList<>();
    private final List<Label> navigationSectionTitles = new ArrayList<>();
    private Label navigationBrandLabel;
    private Button navigationCollapseButton;
    private boolean darkMode;
    private boolean navigationCollapsed;

    /** بيجهز الخدمات المشتركة للجلسة الحالية. */
    public ShellView(Stage stage, Database database, AuthenticatedUser user, Runnable onLogout) {
        this.stage = stage;
        this.database = database;
        this.user = user;
        this.onLogout = onLogout;
        permissionService = new PermissionService(database);
        recordService = new RecordService(database, permissionService);
        portalService = new PortalService(database);
        passwordService = new PasswordService(database);
        backupService = new BackupService(database);
        aiService = new AIService(database, portalService);
    }

    /** بيرسم رأس التطبيق والقائمة الجانبية ومنطقة عرض الشاشات. */
    public Parent create() {
        root = new BorderPane();
        root.setNodeOrientation(javafx.geometry.NodeOrientation.RIGHT_TO_LEFT);
        root.getStyleClass().add("app-shell");
        root.setTop(createHeader());
        root.setRight(createNavigation());
        contentHost = new StackPane();
        contentHost.getStyleClass().add("content-host");
        root.setCenter(contentHost);
        root.widthProperty().addListener((observable, oldValue, newValue) -> {
            double width = newValue.doubleValue();
            if (width < 1080 && !navigationCollapsed) setNavigationCollapsed(true);
            else if (width > 1180 && navigationCollapsed) setNavigationCollapsed(false);
        });
        showDashboard();
        return root;
    }

    /** بيجهز عنوان الصفحة وأوامر المساعد والإعدادات والتنبيهات. */
    private HBox createHeader() {
        pageTitle = new Label("لوحة التحكم");
        pageTitle.getStyleClass().add("page-title");
        breadcrumb = new Label("الرئيسية  /  لوحة التحكم");
        breadcrumb.getStyleClass().add("muted-text");
        VBox identity = new VBox(2, pageTitle, breadcrumb);
        identity.getStyleClass().add("header-page-identity");

        Button assistant = IconButton.create("المساعد الذكي", "assistant", "header-button");
        assistant.setOnAction(event -> showAssistant());
        Button password = IconButton.create("كلمة المرور", "lock", "header-button");
        password.setOnAction(event -> changeOwnPassword());
        HBox actions = new HBox(8, assistant, password);
        if ("ADMIN".equals(user.roleCode())) {
            Button resetPassword = IconButton.create("إعادة تعيين", "user", "header-button");
            resetPassword.setOnAction(event -> resetUserPassword());
            Button backup = IconButton.create("نسخ احتياطي", "export", "header-button");
            backup.setOnAction(event -> createBackup());
            actions.getChildren().addAll(resetPassword, backup);
        }
        Button notifications = IconButton.create("", "bell", "icon-button");
        notifications.setTooltip(new Tooltip("الإشعارات"));
        notifications.setOnAction(event -> openNotifications());

        themeSwitch = new ToggleButton("الوضع الليلي", UiIcon.create("moon", 18));
        themeSwitch.getStyleClass().add("theme-switch");
        themeSwitch.setSelected(darkMode);
        themeSwitch.setOnAction(event -> setTheme(themeSwitch.isSelected()));

        MenuButton account = createAccountMenu();
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(12, identity, spacer, actions, notifications, themeSwitch, account);
        header.setAlignment(Pos.CENTER);
        header.getStyleClass().add("app-header");
        return header;
    }

    /** بيجهز قائمة أيقونات مقسمة حسب نوع الوحدة وصلاحيات الحساب. */
    private ScrollPane createNavigation() {
        navigation = new VBox(5);
        navigation.setPadding(new Insets(14, 11, 14, 11));
        navigation.setPrefWidth(220);
        navigation.setMinWidth(220);
        navigation.setMaxWidth(220);
        navigation.getStyleClass().add("navigation");
        HBox brand = createNavigationBrand();
        navigation.getChildren().add(brand);
        dashboardButton = addNavigationButton(navigation, "لوحة التحكم", "home", this::showDashboard);
        addGroupedModules();
        addSpecialNavigation(navigation, "student_portal", "بوابة الطالب");
        addSpecialNavigation(navigation, "employee_portal", "بوابة الموظف");
        navigationScroll = new ScrollPane(navigation);
        navigationScroll.setFitToWidth(true);
        navigationScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        navigationScroll.getStyleClass().add("navigation-scroll");
        navigationScroll.setPrefWidth(244);
        navigationScroll.setMinWidth(244);
        return navigationScroll;
    }

    /** بيضيف الوحدات في مجموعات ثابتة بدل تكرار عنوان القسم. */
    private void addGroupedModules() {
        try {
            List<ModuleDefinition> modules = permissionService.visibleModules(user.roleCode());
            String[] groups = {"الأكاديمي", "الإدارة", "الموارد البشرية", "الأمن"};
            for (String group : groups) {
                boolean groupAdded = false;
                for (ModuleDefinition module : modules) {
                    if ("dashboard".equals(module.code()) || !group.equals(moduleGroup(module.code()))) continue;
                    if (!groupAdded) navigation.getChildren().add(sectionLabel(group));
                    addModuleButton(navigation, module);
                    groupAdded = true;
                }
            }
        } catch (SQLException exception) {
            showError("مش قادرين نقرأ صلاحيات الحساب");
        }
    }

    /** بيبني رأس القائمة مع اسم النظام وزر الطي. */
    private HBox createNavigationBrand() {
        navigationBrandLabel = new Label("UniSmart");
        navigationBrandLabel.getStyleClass().add("nav-brand-name");
        navigationCollapseButton = IconButton.create("", "menu", "nav-collapse-button");
        navigationCollapseButton.setTooltip(new Tooltip("طي القائمة"));
        navigationCollapseButton.setOnAction(event -> setNavigationCollapsed(!navigationCollapsed));
        HBox brand = new HBox(8, navigationBrandLabel, navigationCollapseButton);
        brand.setAlignment(Pos.CENTER);
        brand.getStyleClass().add("nav-brand");
        HBox.setHgrow(navigationBrandLabel, Priority.ALWAYS);
        return brand;
    }

    /** بيضيف عنوان مجموعة للقائمة الجانبية. */
    private Label sectionLabel(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("nav-section-title");
        navigationSectionTitles.add(label);
        return label;
    }

    /** بيضيف زر تنقل عام بأيقونة وبيسجل حالته النشطة. */
    private Button addNavigationButton(VBox parent, String label, String icon, Runnable action) {
        Button button = IconButton.create(label, icon, "navigation-button");
        button.setMaxWidth(Double.MAX_VALUE);
        button.setOnAction(event -> action.run());
        button.setUserData("لوحة التحكم".equals(label) ? "dashboard" : label);
        button.setAccessibleText(label);
        parent.getChildren().add(button);
        if ("لوحة التحكم".equals(label)) moduleButtons.add(button);
        return button;
    }

    /** بيضيف زر وحدة متاحة للدور الحالي. */
    private void addModuleButton(VBox navigation, ModuleDefinition module) {
        Button button = IconButton.create(module.title(), moduleIcon(module.code()), "navigation-button");
        button.setMaxWidth(Double.MAX_VALUE);
        button.setUserData(module.code());
        button.setAccessibleText(module.title());
        button.setTooltip(new Tooltip(module.title()));
        button.setOnAction(event -> showModule(module));
        navigation.getChildren().add(button);
        moduleButtons.add(button);
    }

    /** بيظهر البوابة الشخصية بس لو دور الحساب واخد صلاحية عرضها. */
    private void addSpecialNavigation(VBox navigation, String code, String label) {
        try {
            if (!permissionService.permission(user.roleCode(), code).canView()) return;
            String icon = "student_portal".equals(code) ? "graduation" : "user";
            Button button = addNavigationButton(navigation, label, icon, () -> showPortal(code));
            button.setUserData(code);
            button.setAccessibleText(label);
            button.setTooltip(new Tooltip(label));
            button.setOnAction(event -> showPortal(code));
        } catch (SQLException exception) {
            showError("مش قادرين نقرأ صلاحية البوابة");
        }
    }

    /** بيعرض لوحة الإحصائيات كأول شاشة بعد تسجيل الدخول. */
    private void showDashboard() {
        setContent(new DashboardView(database, user).create(), "لوحة التحكم", dashboardButton);
    }

    /** بيفتح جدول الوحدة المحددة في مساحة العرض. */
    private void showModule(ModuleDefinition module) {
        Button button = findNavigationButton(module.code());
        setContent(new RecordTableView(module, user, recordService, permissionService, stage).create(),
                module.title(), button);
    }

    /** بيفتح البوابة الشخصية بعد التأكد من الدور والصلاحية. */
    private void showPortal(String moduleCode) {
        try {
            permissionService.require(user.roleCode(), moduleCode, "view");
            String title = "student_portal".equals(moduleCode) ? "بوابة الطالب" : "بوابة الموظف";
            setContent(new PortalView(user, portalService, stage, onLogout,
                    this::toggleTheme).create(), title,
                    findNavigationButton(moduleCode));
        } catch (SQLException | IllegalArgumentException exception) {
            showError(exception.getMessage());
        }
    }

    /** بيفتح مساعد المحادثة جوه مساحة المحتوى. */
    private void showAssistant() {
        setContent(new AIChatView(user, aiService).create(), "المساعد الذكي", null);
    }

    /** بيجيب زر الوحدة عشان يفضل محدد في القائمة بعد فتحها. */
    private Button findNavigationButton(String code) {
        for (Button button : moduleButtons) {
            if (code.equals(button.getUserData())) return button;
        }
        return null;
    }

    /** بيحدد الشاشة الحالية وبيعمل انتقال خفيف للمحتوى الجديد. */
    private void setContent(Parent view, String title, Button activeButton) {
        pageTitle.setText(title);
        breadcrumb.setText("الرئيسية  /  " + title);
        if (activeNavigationButton != null) activeNavigationButton.getStyleClass().remove("active");
        activeNavigationButton = activeButton;
        if (activeNavigationButton != null && !activeNavigationButton.getStyleClass().contains("active")) {
            activeNavigationButton.getStyleClass().add("active");
        }
        contentHost.getChildren().setAll(view);
        FadeTransition fade = new FadeTransition(Duration.millis(180), view);
        fade.setFromValue(0);
        fade.setToValue(1);
        fade.play();
    }

    /** بيطوي القائمة لأيقونات بس وبيعمل حركة عرض قصيرة. */
    private void setNavigationCollapsed(boolean collapsed) {
        if (navigation == null || navigationScroll == null || navigationCollapsed == collapsed) return;
        navigationCollapsed = collapsed;
        double targetWidth = collapsed ? 76 : 244;
        navigationBrandLabel.setVisible(!collapsed);
        navigationBrandLabel.setManaged(!collapsed);
        for (Label label : navigationSectionTitles) {
            label.setVisible(!collapsed);
            label.setManaged(!collapsed);
        }
        for (Button button : moduleButtons) {
            String title = button.getAccessibleText();
            if (collapsed) {
                button.setText("");
                button.setTooltip(new Tooltip(title));
            } else {
                button.setText(title);
                button.setTooltip(null);
            }
        }
        navigationCollapseButton.setTooltip(new Tooltip(collapsed ? "فتح القائمة" : "طي القائمة"));
        navigation.setMinWidth(70);
        navigation.setMaxWidth(250);
        navigationScroll.setMinWidth(70);
        navigationScroll.setMaxWidth(250);
        Timeline animation = new Timeline(new KeyFrame(Duration.millis(190),
                new KeyValue(navigation.prefWidthProperty(), targetWidth),
                new KeyValue(navigationScroll.prefWidthProperty(), targetWidth)));
        animation.setOnFinished(event -> {
            navigation.setMinWidth(targetWidth);
            navigation.setMaxWidth(targetWidth);
            navigationScroll.setMinWidth(targetWidth);
            navigationScroll.setMaxWidth(targetWidth);
        });
        animation.play();
    }

    /** بيختار مجموعة مناسبة لعرض الوحدة في القائمة. */
    private String moduleGroup(String code) {
        return switch (code) {
            case "students", "student_requests", "courses", "grades", "student_fees",
                    "student_enrollments", "student_attendance", "student_schedule",
                    "student_documents", "student_notifications" -> "الأكاديمي";
            case "employees", "employee_attendance", "employee_leaves" -> "الموارد البشرية";
            case "audit_log", "security_logs", "visitors", "incidents" -> "الأمن";
            default -> "الإدارة";
        };
    }

    /** بيختار أيقونة مناسبة للوحدة من الأيقونات المضمّنة. */
    private String moduleIcon(String code) {
        return switch (code) {
            case "students", "student_portal" -> "graduation";
            case "departments", "colleges" -> "building";
            case "employees", "employee_portal", "users" -> "users";
            case "courses", "student_enrollments" -> "book";
            case "grades" -> "grade";
            case "student_requests", "employee_leaves" -> "request";
            case "student_attendance" -> "bell";
            case "employee_attendance" -> "clock";
            case "student_schedule" -> "calendar";
            case "student_documents" -> "file";
            case "student_notifications", "announcements" -> "bell";
            case "student_fees" -> "wallet";
            case "role_permissions", "settings", "system_settings" -> "settings";
            case "audit_log", "security_logs", "incidents" -> "shield";
            case "visitors" -> "users";
            case "knowledge_base" -> "book";
            default -> "school";
        };
    }

    /** بيجهز قائمة المستخدم المصغرة مع الاسم والدور والخروج. */
    private MenuButton createAccountMenu() {
        String displayName = user.displayName() == null || user.displayName().isBlank()
                ? user.username() : user.displayName();
        Label avatarText = new Label(initialOf(displayName));
        avatarText.getStyleClass().add("user-avatar-text");
        StackPane avatar = new StackPane(avatarText);
        avatar.getStyleClass().add("user-avatar");
        Label nameLabel = new Label(displayName);
        nameLabel.getStyleClass().add("account-name");
        Label roleLabel = new Label(roleName(user.roleCode()));
        roleLabel.getStyleClass().add("account-role");
        VBox identity = new VBox(1, nameLabel, roleLabel);
        identity.setAlignment(Pos.CENTER_RIGHT);
        HBox content = new HBox(9, avatar, identity);
        content.setAlignment(Pos.CENTER);
        MenuButton menu = new MenuButton("", content);
        menu.setTooltip(new Tooltip(displayName + " • " + roleName(user.roleCode())));
        menu.getStyleClass().add("account-menu");
        MenuItem profile = new MenuItem("الملف الشخصي", UiIcon.create("user", 16));
        profile.setOnAction(event -> openProfile());
        MenuItem password = new MenuItem("تغيير كلمة المرور", UiIcon.create("lock", 16));
        password.setOnAction(event -> changeOwnPassword());
        MenuItem logout = new MenuItem("تسجيل الخروج", UiIcon.create("logout", 16));
        logout.setOnAction(event -> onLogout.run());
        menu.getItems().addAll(profile, password, logout);
        return menu;
    }

    /** بيرجع أول حرف من الاسم لعرضه في دائرة الحساب. */
    private String initialOf(String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) return "؟";
        int index = 0;
        while (index < trimmed.length() && !Character.isLetterOrDigit(trimmed.charAt(index))) index++;
        return index < trimmed.length() ? trimmed.substring(index, index + 1) : trimmed.substring(0, 1);
    }

    /** بيفتح بوابة المستخدم كملفه الشخصي لو عنده صلاحية عليها. */
    private void openProfile() {
        String code = switch (user.roleCode()) {
            case "STUDENT" -> "student_portal";
            case "EMPLOYEE" -> "employee_portal";
            default -> null;
        };
        if (code == null) showInfo("الملف الشخصي متاح لحسابات الطلاب والموظفين");
        else showPortal(code);
    }

    /** بيفتح الإعلانات المتاحة أو البوابة الشخصية كمركز للإشعارات. */
    private void openNotifications() {
        if ("STUDENT".equals(user.roleCode())) {
            showPortal("student_portal");
            return;
        }
        try {
            for (ModuleDefinition module : permissionService.visibleModules(user.roleCode())) {
                if ("announcements".equals(module.code())) {
                    showModule(module);
                    return;
                }
            }
            showInfo("مفيش إشعارات جديدة دلوقتي");
        } catch (SQLException exception) {
            showError("مش قادرين نقرأ الإشعارات");
        }
    }

    /** بيفتح نموذج تغيير كلمة مرور المستخدم الحالي. */
    private void changeOwnPassword() {
        String[] values = passwordForm("تغيير كلمة المرور", "كلمة المرور الحالية", "الجديدة");
        if (values == null) return;
        try {
            passwordService.changeOwnPassword(user, values[0], values[1]);
            showInfo("اتغيرت كلمة المرور بنجاح");
        } catch (SQLException | IllegalArgumentException exception) {
            showError(exception.getMessage());
        }
    }

    /** بيفتح نموذج إعادة تعيين كلمة مرور حساب من اختيار الأدمن. */
    private void resetUserPassword() {
        String[] values = passwordForm("إعادة تعيين كلمة مرور", "اسم المستخدم", "كلمة المرور الجديدة");
        if (values == null) return;
        try {
            passwordService.resetPassword(user, values[0], values[1]);
            showInfo("تم إعادة تعيين كلمة المرور بنجاح");
        } catch (SQLException | IllegalArgumentException exception) {
            showError(exception.getMessage());
        }
    }

    /** بيجمع بيانات نموذج تغيير كلمة المرور من غير إظهارها كنص عادي. */
    private String[] passwordForm(String title, String firstLabel, String secondLabel) {
        Dialog<String[]> dialog = new Dialog<>();
        dialog.setTitle(title);
        dialog.initOwner(stage);
        ButtonType save = new ButtonType("حفظ", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(save, ButtonType.CANCEL);
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        Control first = title.startsWith("إعادة") ? new TextField() : new PasswordField();
        PasswordField second = new PasswordField();
        grid.addRow(0, new Label(firstLabel), first);
        grid.addRow(1, new Label(secondLabel), second);
        dialog.getDialogPane().setContent(grid);
        Control firstField = first;
        dialog.setResultConverter(button -> button == save
                ? new String[]{readInput(firstField), second.getText()} : null);
        return dialog.showAndWait().orElse(null);
    }

    /** بيقرأ القيمة من خانة اسم أو كلمة مرور في النموذج. */
    private String readInput(Control field) {
        if (field instanceof TextField textField) return textField.getText();
        return ((PasswordField) field).getText();
    }

    /** بيفتح اختيار مكان حفظ نسخة SQLite احتياطية. */
    private void createBackup() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("حفظ نسخة احتياطية");
        chooser.setInitialFileName("unismart-backup.db");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("SQLite", "*.db"));
        java.io.File file = chooser.showSaveDialog(stage);
        if (file == null) return;
        try {
            backupService.createBackup(file.toPath());
            showInfo("اتحفظت النسخة الاحتياطية");
        } catch (IOException | SQLException | IllegalArgumentException exception) {
            showError(exception.getMessage());
        }
    }

    /** بيبدل الوضع الليلي من السويتش وبيسيب الألوان للستايل. */
    private void setTheme(boolean enabled) {
        darkMode = enabled;
        if (darkMode && !root.getStyleClass().contains("dark-theme")) {
            root.getStyleClass().add("dark-theme");
        } else if (!darkMode) {
            root.getStyleClass().remove("dark-theme");
        }
    }

    /** بيبدل الوضع من لوحة الطالب كمان مع مزامنة السويتش العلوي. */
    private void toggleTheme() {
        themeSwitch.setSelected(!themeSwitch.isSelected());
        setTheme(themeSwitch.isSelected());
    }

    /** بيرجع الاسم العربي للدور عشان يظهر في رأس التطبيق. */
    private String roleName(String roleCode) {
        return switch (roleCode) {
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

    /** بيعرض رسالة خطأ للمستخدم في نافذة منبثقة. */
    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message == null ? "حصلت مشكلة" : message);
        alert.setTitle("UniSmart");
        alert.initOwner(stage);
        alert.showAndWait();
    }

    /** بيعرض نتيجة ناجحة في نافذة منبثقة. */
    private void showInfo(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, message);
        alert.setTitle("UniSmart");
        alert.initOwner(stage);
        alert.showAndWait();
    }
}
