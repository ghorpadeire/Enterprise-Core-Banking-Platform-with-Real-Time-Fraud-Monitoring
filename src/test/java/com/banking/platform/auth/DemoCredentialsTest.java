package com.banking.platform.auth;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class DemoCredentialsTest {

    @Test
    void seededUsersUseDocumentedDemoPassword() throws IOException {
        String migration;
        try (var input = getClass().getResourceAsStream("/db/migration/V1__create_users.sql")) {
            assertThat(input).isNotNull();
            migration = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }

        Matcher hashes = Pattern.compile("\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}").matcher(migration);
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        int count = 0;
        while (hashes.find()) {
            assertThat(encoder.matches("password", hashes.group())).isTrue();
            count++;
        }

        assertThat(count).isEqualTo(4);
    }
}
