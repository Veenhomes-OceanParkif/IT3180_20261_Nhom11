package com.bluemoon.aas.security;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.context.EnvironmentAware;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/** Fail before initializing application beans if production security is misconfigured. */
@Component
@Profile("production")
public final class ProductionSecurityGuard implements BeanFactoryPostProcessor, EnvironmentAware {
    private Environment environment;

    @Override
    public void setEnvironment(Environment environment) {
        this.environment = environment;
    }

    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) {
        validate(environment);
    }

    static void validate(Environment env) {
        requireFlag(env, "server.ssl.enabled", true);
        requireFlag(env, "app.demo-seed.enabled", false);
        requireFlag(env, "app.security.allow-cross-origin", false);
        requireFlag(env, "spring.flyway.clean-disabled", true);
        if (!"VERIFY_IDENTITY".equals(property(env, "spring.datasource.hikari.data-source-properties.sslMode"))) {
            fail("spring.datasource.hikari.data-source-properties.sslMode");
        }
        if ("root".equalsIgnoreCase(property(env, "spring.datasource.username").trim())) {
            fail("spring.datasource.username");
        }

        Set<String> used = new HashSet<>();
        for (String key : List.of("spring.datasource.password", "app.jwt.secret",
                "app.bootstrap.admin.password", "app.crypto.national-id.aes-key",
                "app.crypto.national-id.hmac-key",
                "server.ssl.key-store-password",
                "spring.datasource.hikari.data-source-properties.trustCertificateKeyStorePassword")) {
            String value = property(env, key);
            int min = key.equals("app.jwt.secret") ? 64 :
                    key.startsWith("app.crypto.") ? 32 :
                    key.equals("app.bootstrap.admin.password") ? 12 : 16;
            String lower = value.toLowerCase(Locale.ROOT);
            if (value.length() < min || !value.equals(value.trim()) ||
                    value.contains("${") || lower.contains("change-me") ||
                    lower.contains("bluemoon_jwt_secret_key") || lower.contains("bluemoon-dev-") ||
                    !used.add(value)) {
                fail(key);
            }
        }
    }

    private static void requireFlag(Environment env, String name, boolean expected) {
        if (!Boolean.toString(expected).equalsIgnoreCase(property(env, name))) fail(name);
    }

    private static String property(Environment env, String name) {
        try {
            String value = env.getProperty(name);
            if (value != null && !value.isBlank()) return value;
        } catch (IllegalArgumentException ex) {
            // Do not include the original exception: it can reveal configuration values.
        }
        throw new IllegalStateException("Production security configuration missing or invalid: " + name);
    }

    private static void fail(String name) {
        throw new IllegalStateException("Production security configuration rejected: " + name);
    }
}
