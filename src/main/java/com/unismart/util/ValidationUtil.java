package com.unismart.util;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;

/** بيتأكد من المدخلات الأساسية قبل ما توصل لقاعدة البيانات. */
public final class ValidationUtil {
    private static final Pattern NATIONAL_ID = Pattern.compile("[0-9]{14}");
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    /** بنمنع إنشاء نسخة من كلاس التحقق. */
    private ValidationUtil() {
    }

    /** بيتأكد إن الرقم القومي مكوّن من 14 رقم بالظبط. */
    public static boolean isNationalId(String value) {
        return value != null && NATIONAL_ID.matcher(value.trim()).matches();
    }

    /** بيتأكد إن البريد الإلكتروني مكتوب بصيغة معقولة. */
    public static boolean isEmail(String value) {
        return value == null || value.isBlank() || EMAIL.matcher(value.trim()).matches();
    }

    /** بيتأكد إن التاريخ موجود وصيغته سنة-شهر-يوم. */
    public static boolean isDate(String value) {
        try {
            LocalDate.parse(value);
            return true;
        } catch (DateTimeParseException | NullPointerException exception) {
            return false;
        }
    }
}
