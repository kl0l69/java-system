package com.unismart.model;

import java.util.LinkedHashMap;
import java.util.Map;

/** بيمثل صف واحد في أي جدول من جداول النظام. */
public record TableRecord(long id, Map<String, String> values) {
    /** بيرجع قيمة الخانة أو نص فاضي لو قاعدة البيانات رجعت قيمة فارغة. */
    public String value(String key) {
        return values.getOrDefault(key, "");
    }

    /** بيرجع نسخة مرتبة من بيانات الصف وقت تجهيز شاشة التعديل. */
    public Map<String, String> copyValues() {
        return new LinkedHashMap<>(values);
    }
}
