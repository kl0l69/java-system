package com.unismart.app;

import com.unismart.db.Database;
import com.unismart.model.AuthenticatedUser;
import com.unismart.ui.LoginView;
import com.unismart.ui.ShellView;
import com.unismart.ui.SplashView;
import java.io.IOException;
import java.io.InputStream;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.text.Font;
import javafx.stage.Stage;
import javafx.concurrent.Task;

/** نقطة تشغيل UniSmart وبتنقل بين الدخول والتطبيق الرئيسي. */
public class UniSmartApplication extends Application {
    private static final Logger LOGGER = Logger.getLogger(UniSmartApplication.class.getName());
    private static final double WINDOW_WIDTH = 1280;
    private static final double WINDOW_HEIGHT = 800;
    private final Database database = new Database();

    /** بيحمّل الخط ويعرض شاشة البداية لحد ما قاعدة البيانات تجهز. */
    @Override
    public void start(Stage stage) {
        stage.setTitle("UniSmart");
        stage.setMinWidth(1000);
        stage.setMinHeight(650);
        loadArabicFont();
        setScene(stage, new SplashView().create());
        stage.show();
        initializeDatabase(stage);
    }

    /** بيجهز قاعدة البيانات بره خيط الواجهة عشان شاشة البداية تفضل سلسة. */
    private void initializeDatabase(Stage stage) {
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws IOException, SQLException {
                database.initialize();
                return null;
            }
        };
        task.setOnSucceeded(event -> showLogin(stage));
        task.setOnFailed(event -> showStartupError(stage, task.getException()));
        Thread worker = new Thread(task, "unismart-startup");
        worker.setDaemon(true);
        worker.start();
    }

    /** بيحمّل خط عربي مضمّن ويعتمد على Segoe UI لو الملف مش متاح. */
    private void loadArabicFont() {
        try (InputStream font = getClass().getResourceAsStream("/fonts/NotoSansArabic.ttf")) {
            if (font == null || Font.loadFont(font, 14) == null) {
                LOGGER.warning("تعذر تحميل الخط العربي المضمّن؛ هيتم استخدام خط النظام البديل");
            }
        } catch (IOException exception) {
            LOGGER.log(Level.WARNING, "تعذر قراءة الخط العربي المضمّن", exception);
        }
    }

    /** بيعرض سبب واضح لو تجهيز قاعدة البيانات فشل بدل ترك شاشة البداية معلقة. */
    private void showStartupError(Stage stage, Throwable exception) {
        String details = exception == null || exception.getMessage() == null
                ? "حصلت مشكلة غير متوقعة" : exception.getMessage();
        Alert alert = new Alert(Alert.AlertType.ERROR, "مش قادرين نجهز قاعدة البيانات: " + details);
        alert.setTitle("مشكلة في بدء التطبيق");
        alert.showAndWait();
        stage.close();
    }

    /** بيرسم شاشة الدخول ويربطها بفتح النظام بعد نجاح المصادقة. */
    private void showLogin(Stage stage) {
        LoginView loginView = new LoginView(database, user -> showHome(stage, user));
        setScene(stage, loginView.create());
    }

    /** بيفتح لوحة النظام بعد نجاح الدخول. */
    private void showHome(Stage stage, AuthenticatedUser user) {
        ShellView shell = new ShellView(stage, database, user, () -> showLogin(stage));
        setScene(stage, shell.create());
    }

    /** بيضيف ملف التنسيق الموحد لكل شاشة جديدة. */
    private void setScene(Stage stage, javafx.scene.Parent root) {
        Scene scene = new Scene(root, WINDOW_WIDTH, WINDOW_HEIGHT);
        var stylesheet = getClass().getResource("/css/app.css");
        if (stylesheet != null) scene.getStylesheets().add(stylesheet.toExternalForm());
        stage.setScene(scene);
    }

    /** دي بداية تشغيل JavaFX لما Maven ينفذ javafx:run. */
    public static void main(String[] args) {
        launch(args);
    }
}
