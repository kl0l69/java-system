package com.unismart.ui.components;

import javafx.scene.control.Button;
import javafx.scene.Cursor;

/** زر موحد بيجمع أيقونة ونص وبيسيب ألوانه للستايل. */
public final class IconButton {
    /** بنمنع إنشاء نسخة لأن الأزرار بتتعمل بدالة ثابتة. */
    private IconButton() {
    }

    /** بينشئ زر بأيقونة من غير ألوان inline أو اعتماد خارجي. */
    public static Button create(String text, String icon, String styleClass) {
        Button button = new Button(text, UiIcon.create(icon, 18));
        button.getStyleClass().add(styleClass);
        button.setCursor(Cursor.HAND);
        return button;
    }
}
