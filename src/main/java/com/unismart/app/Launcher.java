package com.unismart.app;

/**
 * نقطة تشغيل مستقلة عن صنف JavaFX.
 *
 * <p>عند تشغيل التطبيق من ملف JAR واحد تكون مكتبات JavaFX على مسار الصنف بدل
 * أن تكون وحدات مستقلة، ولا تسمح JavaFX بتشغيل صنف يرث {@code Application}
 * مباشرة في هذه الحالة. لذلك يستدعي هذا الصنف نقطة التشغيل الحقيقية، فيعمل
 * التطبيق من الـ JAR ومن حزمة التشغيل على أنظمة التشغيل المختلفة.</p>
 */
public final class Launcher {
    private Launcher() {
    }

    /** بيشغّل واجهة UniSmart من ملف JAR أو من حزمة تشغيل. */
    public static void main(String[] args) {
        UniSmartApplication.main(args);
    }
}
