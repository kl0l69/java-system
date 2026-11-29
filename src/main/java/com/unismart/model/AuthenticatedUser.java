package com.unismart.model;

/** بيانات المستخدم اللي سجل دخوله وهنستخدمها لتحديد شاشاته وصلاحياته. */
public record AuthenticatedUser(
        long id,
        String username,
        String displayName,
        String roleCode,
        String linkedType,
        Long linkedId) {
}
