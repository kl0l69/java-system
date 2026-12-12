package com.unismart.ui;

import com.unismart.db.Database;
import com.unismart.model.AuthenticatedUser;
import com.unismart.model.LoginResult;
import com.unismart.service.AuthenticationService;
import com.unismart.ui.components.IconButton;
import com.unismart.ui.components.UiIcon;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** شاشة دخول مقسومة لهوية البراند ونموذج مناسب لكل أدوار الجامعة. */
public class LoginView {
    private static final double BRAND_TEXT_WIDTH = 330;
    private final Database database;
    private final Consumer<AuthenticatedUser> onLogin;
    private final AuthenticationService authenticationService;
    private final ToggleGroup roleGroup = new ToggleGroup();
    private final TextField usernameField = new TextField();
    private final PasswordField passwordField = new PasswordField();
    private final TextField visiblePasswordField = new TextField();
    private final Label errorLabel = new Label();
    private final List<RoleOption> roles = new ArrayList<>();
    private RoleOption selectedRole;

    /** بيجهز خدمات الدخول ورد الفعل اللي هيحصل بعد نجاحه. */
    public LoginView(Database database, Consumer<AuthenticatedUser> onLogin) {
        this.database = database;
        this.onLogin = onLogin;
        this.authenticationService = new AuthenticationService(database);
    }

    /** بيرسم واجهة RTL مقسومة بين تعريف النظام وتسجيل الدخول. */
    public Parent create() {
        HBox root = new HBox(0);
        root.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        root.getStyleClass().add("login-root");
        root.getChildren().addAll(createBrandPanel(), createLoginPanel());
        return root;
    }

    /** بيبني لوحة الهوية والمميزات الأساسية بهوية UniSmart. */
    private VBox createBrandPanel() {
        VBox brand = new VBox(22);
        brand.setAlignment(Pos.CENTER_RIGHT);
        brand.setPadding(new Insets(54));
        brand.setPrefWidth(470);
        brand.setMinWidth(360);
        brand.getStyleClass().add("login-brand-panel");
        brand.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        HBox logo = new HBox(12, brandMark(), brandWordmark());
        logo.setAlignment(Pos.CENTER_RIGHT);
        VBox headline = brandHeadline();
        VBox description = brandDescription();

        VBox features = new VBox(10,
                feature("shield", "بياناتك وصلاحياتك محفوظة"),
                feature("book", "كل الخدمات الأكاديمية مترابطة"),
                feature("assistant", "مساعد ذكي بالعربي"));
        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        HBox footer = brandFooter();
        brand.getChildren().addAll(logo, spacer, headline, description, features, spacer(), footer);
        return brand;
    }

    /** بيبني عنوان البراند في سطرين منفصلين عشان العرض ما يتقصش في النافذة. */
    private VBox brandHeadline() {
        VBox headline = new VBox(4);
        headline.setAlignment(Pos.CENTER_RIGHT);
        headline.getStyleClass().add("brand-headline-block");
        for (String line : new String[]{"جامعتك كلها", "في مكان واحد"}) {
            headline.getChildren().add(brandText(line, "brand-headline"));
        }
        return headline;
    }

    /** بيرجع سطر نص عربي بعرض اللوحة واتجاه من اليمين للشمال. */
    private Label brandText(String text, String styleClass) {
        Label label = new Label(text);
        label.getStyleClass().add(styleClass);
        label.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        label.setAlignment(Pos.CENTER_RIGHT);
        return label;
    }

    /** بيرجع وصف النظام كنص يلتف داخل عرض اللوحة من غير ما يتجاوزها. */
    private VBox brandDescription() {
        VBox description = new VBox(3);
        description.setAlignment(Pos.CENTER_RIGHT);
        description.getStyleClass().add("brand-description-block");
        for (String line : new String[]{"نظام واحد لإدارة الجامعة والدراسة", "وخدمات الطلاب في كل يوم."}) {
            description.getChildren().add(brandText(line, "brand-description"));
        }
        return description;
    }

    /** بيبني سطر التذييل من نصين منفصلين عشان اتجاه العربية ما يلخبطش الفاصل. */
    private HBox brandFooter() {
        Label footerBrand = new Label("UniSmart");
        footerBrand.getStyleClass().add("brand-footer-brand");
        Region dot = new Region();
        dot.getStyleClass().add("brand-footer-dot");
        Label footerText = brandText("إدارة جامعية أذكى", "brand-footer-text");
        HBox footer = new HBox(9, footerBrand, dot, footerText);
        footer.setAlignment(Pos.CENTER_RIGHT);
        footer.getStyleClass().add("brand-footer");
        return footer;
    }

    /** بيبني علامة الشعار داخل مربع زجاجي بسيط. */
    private StackPane brandMark() {
        StackPane mark = new StackPane(UiIcon.create("graduation", 34));
        mark.getStyleClass().add("brand-mark");
        return mark;
    }

    /** بيجهز اسم العلامة المكتوب جنب الشعار. */
    private Label brandWordmark() {
        Label wordmark = new Label("UniSmart");
        wordmark.getStyleClass().add("brand-wordmark");
        return wordmark;
    }

    /** بيضيف ميزة قصيرة بأيقونتها للوحة البراندنج. */
    private HBox feature(String icon, String text) {
        HBox feature = new HBox(10, UiIcon.create(icon, 18), brandText(text, "brand-feature-text"));
        feature.setAlignment(Pos.CENTER_RIGHT);
        feature.getStyleClass().add("brand-feature");
        return feature;
    }

    /** بيبني كارت الدخول والحقول واختيار الدور. */
    private VBox createLoginPanel() {
        VBox card = new VBox(11);
        card.setAlignment(Pos.CENTER_RIGHT);
        card.setMaxWidth(560);
        card.setPadding(new Insets(30));
        card.getStyleClass().add("login-card");
        card.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);

        errorLabel.getStyleClass().add("login-error");
        errorLabel.setWrapText(true);
        errorLabel.setManaged(false);
        errorLabel.setVisible(false);
        Label heading = new Label("أهلاً بيك تاني");
        heading.getStyleClass().add("login-heading");
        Label subtitle = new Label("سجّل دخولك عشان تفتح مساحة العمل الخاصة بيك");
        subtitle.getStyleClass().add("login-subtitle");
        FlowPane roleCards = createRoleCards();
        VBox username = labeledField("اسم المستخدم", "user", usernameField, "مثال: student01");
        HBox passwordRow = passwordInput();
        VBox password = new VBox(7, fieldLabel("كلمة المرور"), passwordRow);

        Button loginButton = IconButton.create("تسجيل الدخول", "user", "primary-button");
        loginButton.getStyleClass().add("login-submit");
        loginButton.setMaxWidth(Double.MAX_VALUE);
        loginButton.setOnAction(event -> login());
        usernameField.setOnAction(event -> passwordField.requestFocus());
        passwordField.setOnAction(event -> login());
        visiblePasswordField.setOnAction(event -> login());
        card.getChildren().addAll(heading, subtitle, fieldLabel("اختار نوع الحساب"),
                roleCards, username, password, errorLabel, loginButton, demoHint());

        VBox content = new VBox(card);
        content.setAlignment(Pos.CENTER);
        content.setPadding(new Insets(26));
        content.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        content.getStyleClass().add("login-content");
        HBox.setHgrow(content, Priority.ALWAYS);
        return content;
    }

    /** بيحمّل الأدوار ويعرض كل دور في كارت اختيار صغير. */
    private FlowPane createRoleCards() {
        FlowPane cards = new FlowPane(8, 8);
        cards.setPrefWrapLength(470);
        loadRoles();
        if (roles.isEmpty()) showInlineError("مفيش أدوار متاحة لتسجيل الدخول حاليًا");
        for (RoleOption role : roles) {
            ToggleButton card = new ToggleButton(role.label(), UiIcon.create(role.icon(), 17));
            card.setToggleGroup(roleGroup);
            card.setUserData(role);
            card.setMinWidth(145);
            card.setPrefHeight(44);
            card.getStyleClass().add("login-role-button");
            card.setOnAction(event -> {
                selectedRole = (RoleOption) card.getUserData();
                clearError();
            });
            cards.getChildren().add(card);
        }
        if (!roleGroup.getToggles().isEmpty()) roleGroup.selectToggle(roleGroup.getToggles().get(0));
        if (!roles.isEmpty()) selectedRole = roles.get(0);
        return cards;
    }

    /** بيجيب الأدوار المتاحة من قاعدة البيانات عشان الاختيار يفضل متزامن. */
    private void loadRoles() {
        String sql = "SELECT code, name_ar FROM roles ORDER BY rowid";
        try (Connection connection = database.getConnection();
             PreparedStatement query = connection.prepareStatement(sql);
             ResultSet result = query.executeQuery()) {
            while (result.next()) {
                String code = result.getString(1);
                roles.add(new RoleOption(code, result.getString(2), iconForRole(code)));
            }
        } catch (SQLException exception) {
            showInlineError("مش قادرين نقرأ الأدوار من قاعدة البيانات");
        }
    }

    /** بيرجع أيقونة مناسبة لكل دور معروف في النظام. */
    private String iconForRole(String role) {
        return switch (role) {
            case "ADMIN" -> "settings";
            case "COLLEGES", "DEPARTMENTS" -> "building";
            case "STUDENT_AFFAIRS", "STUDENT" -> "graduation";
            case "CONTROL" -> "grade";
            case "HR", "EMPLOYEE" -> "users";
            case "SECURITY" -> "shield";
            default -> "school";
        };
    }

    /** بيجهز خانة نصية مع الليبل وأيقونة النوع. */
    private VBox labeledField(String label, String icon, TextField input, String prompt) {
        input.setPromptText(prompt);
        input.setAlignment(Pos.CENTER_RIGHT);
        HBox row = new HBox(8, UiIcon.create(icon, 17), input);
        row.setAlignment(Pos.CENTER);
        row.getStyleClass().add("login-input-row");
        addFocusStyle(input, row);
        HBox.setHgrow(input, Priority.ALWAYS);
        return new VBox(7, fieldLabel(label), row);
    }

    /** بيجمع حقل كلمة المرور وزر إظهارها من غير ما يغير القيمة. */
    private HBox passwordInput() {
        passwordField.setPromptText("اكتب كلمة المرور");
        passwordField.setAlignment(Pos.CENTER_RIGHT);
        visiblePasswordField.setPromptText("اكتب كلمة المرور");
        visiblePasswordField.setAlignment(Pos.CENTER_RIGHT);
        visiblePasswordField.setManaged(false);
        visiblePasswordField.setVisible(false);
        HBox row = new HBox(8, UiIcon.create("lock", 17), passwordField, visiblePasswordField);
        row.setAlignment(Pos.CENTER);
        row.getStyleClass().add("login-input-row");
        addFocusStyle(passwordField, row);
        addFocusStyle(visiblePasswordField, row);
        HBox.setHgrow(passwordField, Priority.ALWAYS);
        HBox.setHgrow(visiblePasswordField, Priority.ALWAYS);

        ToggleButton reveal = new ToggleButton("", UiIcon.create("eye", 17));
        reveal.getStyleClass().add("reveal-button");
        reveal.setOnAction(event -> togglePasswordVisibility(reveal.isSelected()));
        row.getChildren().add(reveal);
        return row;
    }

    /** بيظهر إطار التركيز على الصف كله مع بقاء لون الحقول في CSS. */
    private void addFocusStyle(TextField field, HBox row) {
        field.focusedProperty().addListener((observable, oldValue, focused) -> {
            boolean rowFocused = false;
            for (Node child : row.getChildren()) {
                if (child instanceof TextField textField && textField.isFocused()) rowFocused = true;
            }
            if (rowFocused && !row.getStyleClass().contains("input-focused")) {
                row.getStyleClass().add("input-focused");
            } else if (!rowFocused) {
                row.getStyleClass().remove("input-focused");
            }
        });
    }

    /** بيبدّل بين الحقل المخفي والظاهر مع الحفاظ على النص المكتوب. */
    private void togglePasswordVisibility(boolean visible) {
        if (visible) visiblePasswordField.setText(passwordField.getText());
        else passwordField.setText(visiblePasswordField.getText());
        passwordField.setManaged(!visible);
        passwordField.setVisible(!visible);
        visiblePasswordField.setManaged(visible);
        visiblePasswordField.setVisible(visible);
        if (visible) visiblePasswordField.requestFocus();
        else passwordField.requestFocus();
    }

    /** بيرجع عنوان الحقل بتنسيق موحد. */
    private Label fieldLabel(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("login-field-label");
        return label;
    }

    /** بيعرض بيانات الدخول التجريبية في صندوق مرتب: عنوان، ثم بيانات الحساب في سطر مستقل. */
    private javafx.scene.layout.VBox demoHint() {
        Label caption = new Label("بيانات الدخول التجريبية");
        caption.getStyleClass().add("login-hint-caption");
        Label credentials = new Label("admin / admin123");
        credentials.setNodeOrientation(javafx.geometry.NodeOrientation.LEFT_TO_RIGHT);
        credentials.getStyleClass().add("login-hint-credentials");
        Label others = new Label("باقي الحسابات كلمة المرور: 1234");
        others.getStyleClass().add("login-hint");
        javafx.scene.layout.VBox box = new javafx.scene.layout.VBox(3, caption, credentials, others);
        box.getStyleClass().add("login-hint-box");
        return box;
    }

    /** بيشغل المصادقة بالدور المختار ويعرض الرفض أسفل النموذج. */
    private void login() {
        if (selectedRole == null) {
            showInlineError("اختار نوع الحساب الأول");
            return;
        }
        String password = visiblePasswordField.isVisible()
                ? visiblePasswordField.getText() : passwordField.getText();
        LoginResult result = authenticationService.authenticate(usernameField.getText(),
                password, selectedRole.code());
        if (result.success()) onLogin.accept(result.user());
        else showInlineError(result.message());
    }

    /** بيعرض سبب الرفض تحت الحقول بدل نافذة منبثقة تقطع المستخدم. */
    private void showInlineError(String message) {
        errorLabel.setText(message);
        errorLabel.setManaged(true);
        errorLabel.setVisible(true);
    }

    /** بيمسح رسالة الخطأ أول ما المستخدم يختار دورًا تانيًا. */
    private void clearError() {
        errorLabel.setText("");
        errorLabel.setManaged(false);
        errorLabel.setVisible(false);
    }

    /** بيرجع مساحة مرنة بين الشعار وعنوان الترحيب. */
    private Region spacer() {
        Region region = new Region();
        VBox.setVgrow(region, Priority.ALWAYS);
        return region;
    }

    /** بيانات الدور اللي بتظهر في كارت الاختيار. */
    private record RoleOption(String code, String label, String icon) {
    }
}
