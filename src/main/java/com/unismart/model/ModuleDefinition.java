package com.unismart.model;

import java.util.List;

/** بيجمع إعدادات الجدول وحقوله عشان شاشة واحدة تخدم وحدات كتير. */
public record ModuleDefinition(
        String code,
        String title,
        String tableName,
        List<RecordField> displayFields,
        List<RecordField> editableFields,
        boolean readOnly) {
}
