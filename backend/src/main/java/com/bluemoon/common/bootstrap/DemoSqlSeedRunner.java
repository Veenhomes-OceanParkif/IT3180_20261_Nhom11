package com.bluemoon.common.bootstrap;

import com.bluemoon.common.crypto.NationalIdCrypto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.util.HexFormat;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Nạp dữ liệu mẫu từ tệp SQL (mặc định classpath:db/demo/demo-seed.sql) khi khởi động ở chế độ demo
 * (app.demo-seed.enabled=true, bật sẵn khi khởi chạy qua BlueMoon.exe).
 * Chạy sau AdminBootstrapRunner (@Order 10) và FinCatalogBootstrapRunner (@Order 20),
 * tự động bỏ qua nếu cơ sở dữ liệu đã có dữ liệu căn hộ để tránh trùng lặp.
 */
@Component
@Order(100)
@ConditionalOnProperty(name = "app.demo-seed.enabled", havingValue = "true")
@RequiredArgsConstructor
@Slf4j
public class DemoSqlSeedRunner implements ApplicationRunner {

    private static final Pattern BCRYPT_TOKEN = Pattern.compile("\\{\\{BCRYPT:([^}]+)\\}\\}");
    private static final Pattern NID_ENC_TOKEN = Pattern.compile("\\{\\{NID_ENC:([^}]+)\\}\\}");
    private static final Pattern NID_HASH_TOKEN = Pattern.compile("\\{\\{NID_HASH:([^}]+)\\}\\}");

    private final DataSource dataSource;
    private final JdbcTemplate jdbcTemplate;
    private final ResourceLoader resourceLoader;
    private final PasswordEncoder passwordEncoder;
    private final NationalIdCrypto nationalIdCrypto;

    @Value("${app.demo-seed.script:classpath:db/demo/demo-seed.sql}")
    private String scriptLocation;

    @Override
    public void run(ApplicationArguments args) throws Exception {
        Integer existingUnits = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM units", Integer.class);
        if (existingUnits != null && existingUnits > 0) {
            log.info("[DemoSeed] Cơ sở dữ liệu đã có {} căn hộ. Bỏ qua nạp {}", existingUnits, scriptLocation);
            return;
        }

        Resource resource = resourceLoader.getResource(scriptLocation);
        if (!resource.exists()) {
            log.warn("[DemoSeed] Không tìm thấy tệp SQL mẫu: {}", scriptLocation);
            return;
        }

        String rawSql = readResourceUtf8(resource);
        String resolvedSql = resolvePlaceholders(rawSql);

        try (Connection conn = dataSource.getConnection()) {
            ScriptUtils.executeSqlScript(conn, new ByteArrayResource(resolvedSql.getBytes(StandardCharsets.UTF_8)));
        }
        log.info("[DemoSeed] Đã nạp dữ liệu mẫu thành công từ {} (tài khoản: admin/Admin@12345, quanly/Demo@12345, ketoan/Demo@12345)",
                scriptLocation);
    }

    private String readResourceUtf8(Resource resource) throws IOException {
        try (var in = resource.getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private String resolvePlaceholders(String sql) {
        String s = replaceTokens(sql, BCRYPT_TOKEN, passwordEncoder::encode);
        s = replaceTokens(s, NID_ENC_TOKEN, nid -> "X'" + HexFormat.of().formatHex(nationalIdCrypto.encrypt(nid)) + "'");
        s = replaceTokens(s, NID_HASH_TOKEN, nationalIdCrypto::hash);
        return s;
    }

    private static String replaceTokens(String input, Pattern pattern, java.util.function.Function<String, String> mapper) {
        Matcher m = pattern.matcher(input);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String replacement = mapper.apply(m.group(1));
            m.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        m.appendTail(sb);
        return sb.toString();
    }
}
