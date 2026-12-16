package com.bluemoon.aas.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import static org.junit.jupiter.api.Assertions.*;

class ProductionSecurityGuardTest {
    private MockEnvironment good() {
        return new MockEnvironment()
                .withProperty("server.ssl.enabled", "true")
                .withProperty("app.demo-seed.enabled", "false")
                .withProperty("app.security.allow-cross-origin", "false")
                .withProperty("spring.flyway.clean-disabled", "true")
                .withProperty("spring.datasource.hikari.data-source-properties.sslMode", "VERIFY_IDENTITY")
                .withProperty("spring.datasource.username", "bluemoon_user")
                .withProperty("spring.datasource.password", "d".repeat(64))
                .withProperty("app.jwt.secret", "j".repeat(128))
                .withProperty("app.bootstrap.admin.password", "Aa1!" + "p".repeat(24))
                .withProperty("app.crypto.national-id.aes-key", "a".repeat(64))
                .withProperty("app.crypto.national-id.hmac-key", "h".repeat(64))
                .withProperty("server.ssl.key-store-password", "k".repeat(64))
                .withProperty("spring.datasource.hikari.data-source-properties.trustCertificateKeyStorePassword", "t".repeat(64));
    }

    @Test void validProductionConfiguration() {
        assertDoesNotThrow(() -> ProductionSecurityGuard.validate(good()));
    }
    @Test void insecureTlsRejected() {
        assertThrows(IllegalStateException.class, () -> ProductionSecurityGuard.validate(good().withProperty("server.ssl.enabled", "false")));
        assertThrows(IllegalStateException.class, () -> ProductionSecurityGuard.validate(good().withProperty("spring.datasource.hikari.data-source-properties.sslMode", "REQUIRED")));
    }
    @Test void insecureSettingsRejected() {
        assertThrows(IllegalStateException.class, () -> ProductionSecurityGuard.validate(good().withProperty("app.demo-seed.enabled", "true")));
        assertThrows(IllegalStateException.class, () -> ProductionSecurityGuard.validate(good().withProperty("app.security.allow-cross-origin", "true")));
        assertThrows(IllegalStateException.class, () -> ProductionSecurityGuard.validate(good().withProperty("spring.datasource.username", "root")));
    }
    @Test void weakOrMissingSecretRejectedWithoutLeakingValue() {
        String weak = "weak-test-secret";
        var ex = assertThrows(IllegalStateException.class, () -> ProductionSecurityGuard.validate(good().withProperty("app.jwt.secret", weak)));
        assertTrue(ex.getMessage().contains("app.jwt.secret"));
        assertFalse(ex.getMessage().contains(weak));
        assertThrows(IllegalStateException.class, () -> ProductionSecurityGuard.validate(good().withProperty("app.jwt.secret", "${MISSING_TEST_SECRET}")));
    }
    @Test void reusedSecretsRejected() {
        assertThrows(IllegalStateException.class, () -> ProductionSecurityGuard.validate(good().withProperty("app.crypto.national-id.hmac-key", "a".repeat(64))));
    }
}
