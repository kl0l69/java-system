package com.unismart.model;

/** بيمثل أزرار وصلاحيات دور معين على وحدة واحدة. */
public record ModulePermission(boolean canView, boolean canAdd, boolean canEdit, boolean canDelete) {
}
