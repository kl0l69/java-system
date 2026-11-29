package com.unismart.model;

/** نتيجة محاولة الدخول ومعاها رسالة مفهومة أو المستخدم لو الدخول نجح. */
public record LoginResult(boolean success, AuthenticatedUser user, String message) {
}
