package com.unismart.ui;

import com.unismart.ui.components.UiIcon;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** شاشة بداية سريعة بتعرض هوية UniSmart أثناء تجهيز قاعدة البيانات. */
public class SplashView {
    /** بيرسم شعار التطبيق ورسالة انتظار بسيطة. */
    public Parent create() {
        VBox card = new VBox(14, logo(), title(), subtitle(), new ProgressIndicator());
        card.setAlignment(Pos.CENTER);
        card.setPadding(new Insets(36));
        card.getStyleClass().add("splash-card");

        StackPane root = new StackPane(card);
        root.getStyleClass().add("splash-root");
        root.setNodeOrientation(javafx.geometry.NodeOrientation.RIGHT_TO_LEFT);
        return root;
    }

    /** بيبني علامة الشعار داخل مساحة مناسبة للشاشة. */
    private StackPane logo() {
        StackPane mark = new StackPane(UiIcon.create("graduation", 42));
        mark.getStyleClass().add("brand-mark");
        mark.getStyleClass().add("splash-mark");
        return mark;
    }

    /** بيرجع اسم التطبيق بتنسيق الشاشة الرئيسية. */
    private Label title() {
        Label label = new Label("UniSmart");
        label.getStyleClass().add("brand-wordmark");
        return label;
    }

    /** بيعرض رسالة قصيرة إن التطبيق بيجهز بياناته. */
    private Label subtitle() {
        Label label = new Label("بنجهّز مساحة العمل بتاعتك…");
        label.getStyleClass().add("muted-text");
        return label;
    }
}
