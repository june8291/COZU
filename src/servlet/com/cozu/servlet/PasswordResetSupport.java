package com.cozu.servlet;

import java.security.SecureRandom;
import java.util.Base64;

import org.mindrot.jbcrypt.BCrypt;

final class PasswordResetSupport {
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordResetSupport() {}

    static String newTemporaryPassword() {
        byte[] value = new byte[18];
        RANDOM.nextBytes(value);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }

    static String hash(String password) {
        return BCrypt.hashpw(password, BCrypt.gensalt(12));
    }
}
