package com.unismart.ui.components;

import java.util.Map;
import javafx.scene.shape.SVGPath;

/** مصنع أيقونات SVG بسيطة عشان نفضل من غير اعتماد إضافي. */
public final class UiIcon {
    private static final Map<String, String> PATHS = Map.ofEntries(
            Map.entry("graduation", "M12 3 1 9l11 6 9-4.91V17h2V9L12 3zm-7 9.18V17l7 4 7-4v-4.82l-7 3.82-7-3.82z"),
            Map.entry("user", "M12 12a5 5 0 1 0 0-10 5 5 0 0 0 0 10zm0 2c-4.42 0-8 2.24-8 5v3h16v-3c0-2.76-3.58-5-8-5z"),
            Map.entry("users", "M16 11a4 4 0 1 0-3.99-4A4 4 0 0 0 16 11zM8 11a4 4 0 1 0-.01-8A4 4 0 0 0 8 11zm0 2c-3 0-6 1.5-6 4v3h11v-3c0-1.6.84-2.9 2.25-3.8A12 12 0 0 0 8 13zm8 0c-.48 0-.98.04-1.48.12A5.3 5.3 0 0 1 17 17v3h5v-3c0-2.5-3-4-6-4z"),
            Map.entry("home", "M12 3 2 11h2v10h6v-6h4v6h6V11h2L12 3z"),
            Map.entry("school", "M12 3 1 9l11 6 9-4.91V17h2V9L12 3zM5 12.18V17l7 4 7-4v-4.82l-7 3.82-7-3.82z"),
            Map.entry("book", "M4 3h14a2 2 0 0 1 2 2v16H6a3 3 0 0 1-3-3V5a2 2 0 0 1 1-2zm2 2v13a3 3 0 0 1 2-.75h10V5H6zm2 3h8v2H8V8z"),
            Map.entry("grade", "M12 2 9.5 8H3l5 4-2 7 6-4 6 4-2-7 5-4h-6.5L12 2z"),
            Map.entry("request", "M6 2h9l5 5v15H6a3 3 0 0 1-3-3V5a3 3 0 0 1 3-3zm8 2v4h4l-4-4zM7 12h9v2H7v-2zm0 4h9v2H7v-2z"),
            Map.entry("shield", "M12 2 4 5v6c0 5.25 3.4 9.74 8 11 4.6-1.26 8-5.75 8-11V5l-8-3zm-1 14-4-4 1.4-1.4 2.6 2.59 5.6-5.59L18 9l-7 7z"),
            Map.entry("building", "M4 2h12v5h4v15H4V2zm2 2v2h2V4H6zm4 0v2h2V4h-2zm4 0v2h-2V4h2zM6 8v2h2V8H6zm4 0v2h2V8h-2zm4 0v2h-2V8h2zm2 2v10h2V9h-2zM6 12v2h2v-2H6zm4 0v2h2v-2h-2zm-4 4v2h2v-2H6zm4 0v2h2v-2h-2z"),
            Map.entry("bell", "M12 22a2.5 2.5 0 0 0 2.45-2h-4.9A2.5 2.5 0 0 0 12 22zm7-6v-5a7 7 0 0 0-5.5-6.84V3a1.5 1.5 0 0 0-3 0v1.16A7 7 0 0 0 5 11v5l-2 2v1h18v-1l-2-2z"),
            Map.entry("assistant", "M12 2a2 2 0 0 0-2 2v1.18a7 7 0 0 0-5 6.7V16l-2 2v1h18v-1l-2-2v-4.12a7 7 0 0 0-5-6.7V4a2 2 0 0 0-2-2zm-3 9h2v2H9v-2zm4 0h2v2h-2v-2zm-3 10h4a2 2 0 0 1-4 0z"),
            Map.entry("settings", "M19.4 13a7.8 7.8 0 0 0 0-2l2-1.55-2-3.46-2.36.95a8 8 0 0 0-1.73-1L15 3h-4l-.36 2.94a8 8 0 0 0-1.73 1l-2.36-.95-2 3.46 2 1.55a7.8 7.8 0 0 0 0 2l-2 1.55 2 3.46 2.36-.95a8 8 0 0 0 1.73 1L11 21h4l.36-2.94a8 8 0 0 0 1.73-1l2.36.95 2-3.46-2.05-1.55zM13 15a3 3 0 1 1 0-6 3 3 0 0 1 0 6z"),
            Map.entry("logout", "M10 17v-3H3v-4h7V7l5 5-5 5zm9 4h-7v-2h7V5h-7V3h7a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2z"),
            Map.entry("moon", "M9.37 5.51A8 8 0 0 0 18.5 16.9 8.5 8.5 0 1 1 9.37 5.5z"),
            Map.entry("sun", "M12 4V2h-2v2h2zm0 18v-2h-2v2h2zm8-9v-2h-2v2h2zM6 13v-2H4v2h2zm11.66-6.24 1.42-1.42-1.42-1.42-1.42 1.42 1.42 1.42zM6.34 18.66l1.42-1.42-1.42-1.42-1.42 1.42 1.42 1.42zm11.32 0 1.42-1.42-1.42-1.42-1.42 1.42 1.42 1.42zM6.34 6.76l1.42-1.42-1.42-1.42-1.42 1.42 1.42 1.42zM11 7a5 5 0 1 0 0 10 5 5 0 0 0 0-10z"),
            Map.entry("plus", "M19 13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z"),
            Map.entry("edit", "M3 17.25V21h3.75L17.8 9.94l-3.75-3.75L3 17.25zM20.7 7.04a1 1 0 0 0 0-1.41l-2.34-2.34a1 1 0 0 0-1.41 0l-1.83 1.83 3.75 3.75 1.83-1.83z"),
            Map.entry("trash", "M6 7h12l-1 14H7L6 7zm3-4h6l1 2h4v2H4V5h4l1-2zm0 6v9h2V9H9zm4 0v9h2V9h-2z"),
            Map.entry("search", "M15.5 14h-.79l-.28-.27A6.5 6.5 0 1 0 14 15.5l.27.28v.79L20 22l2-2-6.5-6zm-5 0A4.5 4.5 0 1 1 10.5 5a4.5 4.5 0 0 1 0 9z"),
            Map.entry("export", "M5 20h14v-2H5v2zM13 3v8h4l-5 5-5-5h4V3h2z"),
            Map.entry("refresh", "M17.65 6.35A7.95 7.95 0 0 0 12 4a8 8 0 1 0 7.93 9h-2.02A6 6 0 1 1 12 6c1.66 0 3.14.69 4.22 1.78L13 11h7V4l-2.35 2.35z"),
            Map.entry("eye", "M12 5c-5 0-9.27 3.11-11 7 1.73 3.89 6 7 11 7s9.27-3.11 11-7c-1.73-3.89-6-7-11-7zm0 11a4 4 0 1 1 0-8 4 4 0 0 1 0 8zm0-2a2 2 0 1 0 0-4 2 2 0 0 0 0 4z"),
            Map.entry("lock", "M18 8h-1V6a5 5 0 0 0-10 0v2H6a2 2 0 0 0-2 2v10a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V10a2 2 0 0 0-2-2zM9 6a3 3 0 0 1 6 0v2H9V6zm3 11a2 2 0 1 1 0-4 2 2 0 0 1 0 4z"),
            Map.entry("mail", "M20 4H4a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2V6a2 2 0 0 0-2-2zm0 4-8 5-8-5V6l8 5 8-5v2z"),
            Map.entry("menu", "M3 6h18v2H3V6zm0 5h18v2H3v-2zm0 5h18v2H3v-2z"),
            Map.entry("calendar", "M19 4h-1V2h-2v2H8V2H6v2H5a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2V6a2 2 0 0 0-2-2zm0 16H5V9h14v11zM7 11h4v4H7v-4z"),
            Map.entry("clock", "M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20zm1 11h5v-2h-4V6h-2v7h1z"),
            Map.entry("wallet", "M21 7V5a2 2 0 0 0-2-2H5a3 3 0 0 0-3 3v12a3 3 0 0 0 3 3h14a2 2 0 0 0 2-2v-2h-7a4 4 0 0 1 0-8h7zm-7 2a2 2 0 0 0 0 4h7V9h-7zm1 1h2v2h-2v-2z"),
            Map.entry("file", "M6 2h9l5 5v15H6a3 3 0 0 1-3-3V5a3 3 0 0 1 3-3zm8 2v4h4l-4-4zM7 12h10v2H7v-2zm0 4h10v2H7v-2z"),
            Map.entry("chart", "M5 9H3v12h18V3h-2v16H5V9zm4 8h2V7H9v10zm4 0h2V4h-2v13zm4 0h2v-6h-2v6z"),
            Map.entry("close", "M19 6.4 17.6 5 12 10.6 6.4 5 5 6.4 10.6 12 5 17.6 6.4 19 12 13.4l5.6 5.6 1.4-1.4-5.6-5.6L19 6.4z"));

    /** بنمنع إنشاء نسخة لأن الأيقونات بتتعمل بدالة ثابتة. */
    private UiIcon() {
    }

    /** بيرجع SVGPath بالحجم المطلوب والألوان بتتحدد من CSS. */
    public static SVGPath create(String name, double size) {
        SVGPath icon = new SVGPath();
        icon.setContent(PATHS.getOrDefault(name, PATHS.get("school")));
        icon.setScaleX(size / 24);
        icon.setScaleY(size / 24);
        icon.getStyleClass().add("ui-icon");
        icon.setMouseTransparent(true);
        return icon;
    }
}
