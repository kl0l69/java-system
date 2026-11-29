package com.unismart.util;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** هنا بنعمل تشفير آمن لكلمات المرور ونتأكد منها وقت تسجيل الدخول. */
public final class PasswordUtil {
    private static final int ITERATIONS = 120000;
    private static final int SALT_LENGTH = 16;
    private static final int KEY_LENGTH = 256;
    private static final SecureRandom RANDOM = new SecureRandom();

    /** بنمنع إنشاء نسخة من كلاس الأدوات ده. */
    private PasswordUtil() {
    }

    /** بتحول كلمة المرور لهاش PBKDF2 ومعاها ملح عشوائي. */
    public static String hashPassword(String password) {
        byte[] salt = new byte[SALT_LENGTH];
        RANDOM.nextBytes(salt);
        char[] characters = password.toCharArray();
        try {
            byte[] hash = derive(characters, salt, ITERATIONS);
            return "pbkdf2$" + ITERATIONS + "$" + encode(salt) + "$" + encode(hash);
        } finally {
            Arrays.fill(characters, '\0');
        }
    }

    /** بتقارن كلمة المرور بالهاش المخزن من غير مقارنة نصية عادية. */
    public static boolean matches(String password, String savedHash) {
        String[] parts = savedHash.split("\\$");
        if (parts.length != 4 || !"pbkdf2".equals(parts[0])) {
            return false;
        }
        try {
            int iterations = Integer.parseInt(parts[1]);
            byte[] salt = Base64.getDecoder().decode(parts[2]);
            byte[] expected = Base64.getDecoder().decode(parts[3]);
            char[] characters = password.toCharArray();
            try {
                byte[] actual = derive(characters, salt, iterations);
                return MessageDigest.isEqual(expected, actual);
            } finally {
                Arrays.fill(characters, '\0');
            }
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    /** بتنفذ PBKDF2 من مكتبات Java القياسية من غير اعتماد خارجي. */
    private static byte[] derive(char[] password, byte[] salt, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, KEY_LENGTH);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            return factory.generateSecret(spec).getEncoded();
        } catch (NoSuchAlgorithmException | InvalidKeySpecException exception) {
            throw new IllegalStateException("تعذر تشفير كلمة المرور", exception);
        } finally {
            spec.clearPassword();
        }
    }

    /** بتحول بيانات الملح والهاش لصيغة نصية آمنة للتخزين. */
    private static String encode(byte[] value) {
        return Base64.getEncoder().encodeToString(value);
    }
}
