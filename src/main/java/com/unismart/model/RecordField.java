package com.unismart.model;

/** بيوصف خانة واحدة في جدول الوحدة وطريقة التحقق منها. */
public record RecordField(String key, String label, String type, boolean required) {
}
