package io.github.kalpkj.chessinsights.web;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;

/** Turns on "only the owner writes" for a test, with a known password. */
public final class OwnerPassword {

    public static final String USERNAME = "owner";
    public static final String PASSWORD = "a-test-owner-password";

    private OwnerPassword() {
    }

    /** Call from a test's @DynamicPropertySource. */
    public static void set(DynamicPropertyRegistry registry) {
        registry.add("chess-insights.owner.username", () -> USERNAME);
        registry.add("chess-insights.owner.password-hash", () -> new BCryptPasswordEncoder().encode(PASSWORD));
    }
}
