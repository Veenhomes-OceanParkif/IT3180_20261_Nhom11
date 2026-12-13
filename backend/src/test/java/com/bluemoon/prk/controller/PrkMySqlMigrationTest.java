package com.bluemoon.prk.controller;

import com.bluemoon.BlueMoonApplication;
import com.bluemoon.aas.entity.*;
import com.bluemoon.aas.repository.UserAccountRepository;
import com.bluemoon.aas.security.JwtTokenProvider;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.dao.DataIntegrityViolationException;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Opt-in verification on an isolated, empty MySQL 8 database. */
@EnabledIfEnvironmentVariable(named = "PRK_MYSQL_VERIFY", matches = "true")
@SpringBootTest(classes = BlueMoonApplication.class, properties = {
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.database-platform=org.hibernate.dialect.MySQLDialect",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.MySQLDialect",
        "spring.flyway.enabled=true",
        "spring.flyway.locations=classpath:db/migration",
        "spring.flyway.baseline-on-migrate=false",
        "spring.flyway.validate-on-migrate=true",
        "spring.flyway.clean-disabled=true",
        "app.demo-seed.enabled=false",
        "app.hom.alert-cron=-"
})
@ActiveProfiles("prod")
@AutoConfigureMockMvc
class PrkMySqlMigrationTest {
    @DynamicPropertySource
    static void isolatedMySql(DynamicPropertyRegistry registry) {
        String url = System.getenv("PRK_MYSQL_URL");
        String user = System.getenv("PRK_MYSQL_USER");
        String password = System.getenv("PRK_MYSQL_PASSWORD");
        if (url == null || !url.matches("jdbc:mysql://(?:127[.]0[.]0[.]1|localhost):[0-9]{1,5}/prk_phase4_verify")
                || !"prk_verify".equals(user) || password == null || password.isBlank()) {
            throw new IllegalStateException("Use an empty localhost prk_phase4_verify database and prk_verify user");
        }
        String connectionUrl = url + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Ho_Chi_Minh&characterEncoding=UTF-8";
        // Fail before Spring/Flyway can modify an existing database.
        try (var connection = DriverManager.getConnection(connectionUrl, user, password);
             var statement = connection.createStatement()) {
            try (var rows = statement.executeQuery("SELECT VERSION()")) {
                if (!rows.next() || !rows.getString(1).startsWith("8.")) {
                    throw new IllegalStateException("MySQL 8 is required");
                }
            }
            try (var rows = statement.executeQuery("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE()")) {
                if (!rows.next() || rows.getLong(1) != 0)
                    throw new IllegalStateException("Verification requires a fresh empty database; do not reuse or clear existing data.");
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Cannot validate isolated MySQL connection", ex);
        }
        registry.add("spring.datasource.url", () -> connectionUrl);
        registry.add("spring.datasource.username", () -> user);
        registry.add("spring.datasource.password", () -> password);
        registry.add("spring.datasource.driver-class-name", () -> "com.mysql.cj.jdbc.Driver");
        registry.add("spring.flyway.url", () -> connectionUrl);
        registry.add("spring.flyway.user", () -> user);
        registry.add("spring.flyway.password", () -> password);
    }

    private static final String ROOT = "/api/v1/prk/vehicles";
    private static final String REG = "/api/v1/prk/registrations";
    private static final String CARD = "/api/v1/prk/cards";
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired UserAccountRepository users;
    @Autowired PasswordEncoder encoder;
    @Autowired JwtTokenProvider tokens;
    @Autowired JdbcTemplate jdbc;
    private String rm, accountant, admin;

    @BeforeEach
    void setup() {
        rm = token("prk_phase4_rm", UserRole.RESIDENT_MANAGER);
        accountant = token("prk_phase4_acc", UserRole.ACCOUNTANT);
        admin = token("prk_phase4_admin", UserRole.ADMIN);
    }

    private String token(String username, UserRole role) {
        UserAccount user = users.findByUsername(username).orElseGet(() ->
            users.save(UserAccount.builder().username(username).passwordHash(encoder.encode("Pass@1234"))
                    .fullName(username).role(role).status(UserStatus.ACTIVE)
                    .mustChangePassword(false).failedLoginCount(0).build()));
        return "Bearer " + tokens.generateToken(user.getId(), username, role.name(), false);
    }

    private JsonNode data(MvcResult result) throws Exception {
        return mapper.readTree(result.getResponse().getContentAsByteArray()).path("data");
    }

    private long unit(String code) throws Exception {
        return data(mvc.perform(post("/api/v1/hom/units").header("Authorization", rm)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("unitCode", code, "unitType", "APARTMENT",
                        "floorNumber", 9, "areaM2", 80.00))))
                .andExpect(status().isCreated()).andReturn()).path("id").asLong();
    }

    private String createBody(long unit, String plate, boolean confirm) throws Exception {
        return mapper.writeValueAsString(Map.of("unitId", unit, "vehicleTypeCode", "MOTORBIKE",
                "plateNumber", plate, "brand", "Honda", "color", "Đen",
                "confirmWithoutActiveHousehold", confirm));
    }

    private JsonNode create(long unit, String plate) throws Exception {
        return data(mvc.perform(post(ROOT).header("Authorization", rm).contentType(MediaType.APPLICATION_JSON)
                .content(createBody(unit, plate, true)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.status").value("INACTIVE"))
                .andReturn());
    }

    private String today() {
        return LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).toString();
    }

    private JsonNode register(long vehicleId) throws Exception {
        return data(mvc.perform(post(REG).header("Authorization", rm)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("vehicleId", vehicleId))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PENDING")).andReturn());
    }

    private String approvalBody(long version) throws Exception {
        return mapper.writeValueAsString(Map.of("version", version, "effectiveFrom", today()));
    }

    private JsonNode approve(long id, long version) throws Exception {
        return data(mvc.perform(post(REG + "/" + id + "/approve").header("Authorization", rm)
                .contentType(MediaType.APPLICATION_JSON).content(approvalBody(version)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("APPROVED"))
                .andReturn());
    }

    private JsonNode cancel(long id, long version) throws Exception {
        return data(mvc.perform(post(REG + "/" + id + "/cancel").header("Authorization", rm)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("version", version, "effectiveOn", today(),
                        "cancellationReason", "Không có nhu cầu"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andReturn());
    }

    private void assertVehicleStatus(long id, String expected) throws Exception {
        mvc.perform(get(ROOT + "/" + id).header("Authorization", rm))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value(expected));
    }

    private void assertRegistrationStatus(long id, String expected) throws Exception {
        mvc.perform(get(REG + "/" + id).header("Authorization", rm))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value(expected));
    }

    private JsonNode approvedRegistration(long unitId, String plate) throws Exception {
        long vehicle = create(unitId, plate).path("id").asLong();
        JsonNode pending = register(vehicle);
        return approve(pending.path("id").asLong(), pending.path("version").asLong());
    }

    private String issueBody(long registration, String number) throws Exception {
        return mapper.writeValueAsString(Map.of("registrationId", registration, "cardNumber", number));
    }

    private JsonNode issue(long registration, String number) throws Exception {
        return data(mvc.perform(post(CARD).header("Authorization", rm)
                .contentType(MediaType.APPLICATION_JSON).content(issueBody(registration, number)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.status").value("ISSUED")).andReturn());
    }

    private JsonNode card(long id) throws Exception {
        return data(mvc.perform(get(CARD + "/" + id).header("Authorization", rm))
                .andExpect(status().isOk()).andReturn());
    }

    private String replacement(long version, String number, String oldStatus) throws Exception {
        return mapper.writeValueAsString(Map.of("version", version, "newCardNumber", number,
                "oldCardStatus", oldStatus, "reason", "Thay thế"));
    }

    @Test
    void permissionsAndValidation() throws Exception {
        mvc.perform(get(CARD)).andExpect(status().isUnauthorized());
        mvc.perform(get(CARD).header("Authorization", admin)).andExpect(status().isForbidden());
        mvc.perform(get(CARD).header("Authorization", accountant)).andExpect(status().isForbidden());
        mvc.perform(post(CARD).header("Authorization", accountant).contentType(MediaType.APPLICATION_JSON)
                .content(issueBody(1, "CARD-X"))).andExpect(status().isForbidden());
        mvc.perform(post(CARD).header("Authorization", rm).contentType(MediaType.APPLICATION_JSON)
                .content("{}")).andExpect(status().isBadRequest());
        mvc.perform(get(CARD).header("Authorization", rm).param("size", "101")).andExpect(status().isBadRequest());
        mvc.perform(get(CARD).header("Authorization", rm).param("status", "BAD")).andExpect(status().isBadRequest());
        mvc.perform(get(CARD + "/" + Long.MAX_VALUE).header("Authorization", rm)).andExpect(status().isNotFound());
        mvc.perform(post(CARD).header("Authorization", rm).contentType(MediaType.APPLICATION_JSON)
                .content(issueBody(Long.MAX_VALUE, "CARD-X"))).andExpect(status().isNotFound());
    }

    @Test
    void eligibilityAndUniqueNumber() throws Exception {
        long unit = unit("Z9701");
        long vehicle = create(unit, "59C1-111.11").path("id").asLong();
        JsonNode pending = register(vehicle);
        long reg = pending.path("id").asLong();
        mvc.perform(post(CARD).header("Authorization", rm).contentType(MediaType.APPLICATION_JSON)
                .content(issueBody(reg, "CARD-P3-01"))).andExpect(status().isConflict());
        approve(reg, pending.path("version").asLong());
        mvc.perform(post(CARD).header("Authorization", rm).contentType(MediaType.APPLICATION_JSON)
                .content(issueBody(reg, "INVALID NUMBER"))).andExpect(status().isBadRequest());
        JsonNode first = issue(reg, "card-p3-01");
        assertThat(first.path("cardNumber").asText()).isEqualTo("CARD-P3-01");
        assertThat(first.path("issuedBy").asLong()).isPositive();
        mvc.perform(post(CARD).header("Authorization", rm).contentType(MediaType.APPLICATION_JSON)
                .content(issueBody(reg, "CARD-P3-02"))).andExpect(status().isConflict());
        long otherReg = approvedRegistration(unit, "59C1-111.12").path("id").asLong();
        mvc.perform(post(CARD).header("Authorization", rm).contentType(MediaType.APPLICATION_JSON)
                .content(issueBody(otherReg, "CARD-P3-01"))).andExpect(status().isConflict());
        mvc.perform(get(CARD).header("Authorization", rm).param("vehicleId", String.valueOf(vehicle))
                .param("registrationId", String.valueOf(reg)).param("cardNumber", "p3-01").param("status", "ISSUED"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.totalElements").value(1));
    }

    @Test
    void revokeAndStaleVersion() throws Exception {
        JsonNode reg = approvedRegistration(unit("Z9702"), "59C1-222.22");
        long regId = reg.path("id").asLong();
        JsonNode issued = issue(regId, "CARD-P3-03");
        long id = issued.path("id").asLong(), version = issued.path("version").asLong();
        String revoke = mapper.writeValueAsString(Map.of("version", version, "reason", "Thu hồi"));
        mvc.perform(post(CARD + "/" + id + "/revoke").header("Authorization", rm)
                .contentType(MediaType.APPLICATION_JSON).content(revoke))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("REVOKED"));
        mvc.perform(post(CARD + "/" + id + "/revoke").header("Authorization", rm)
                .contentType(MediaType.APPLICATION_JSON).content(revoke)).andExpect(status().isConflict());
        mvc.perform(post(CARD).header("Authorization", rm).contentType(MediaType.APPLICATION_JSON)
                .content(issueBody(regId, "CARD-P3-03"))).andExpect(status().isConflict());
        issue(regId, "CARD-P3-04");
        mvc.perform(get(CARD + "/" + id + "/status-history").header("Authorization", rm))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.content[0].newStatus").value("REVOKED"));
    }

    @Test
    void lossAndReplacementPreserveHistory() throws Exception {
        long reg = approvedRegistration(unit("Z9703"), "59C1-333.33").path("id").asLong();
        JsonNode old = issue(reg, "CARD-P3-05");
        long id = old.path("id").asLong(), version = old.path("version").asLong();
        mvc.perform(post(CARD + "/" + id + "/disable").header("Authorization", rm)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("version", version, "status", "REVOKED"))))
                .andExpect(status().isBadRequest());
        JsonNode lost = data(mvc.perform(post(CARD + "/" + id + "/disable").header("Authorization", rm)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("version", version, "status", "LOST", "reason", "Báo mất"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("LOST")).andReturn());
        long lostVersion = lost.path("version").asLong();
        JsonNode replacement = data(mvc.perform(post(CARD + "/" + id + "/replace").header("Authorization", rm)
                .contentType(MediaType.APPLICATION_JSON).content(replacement(lostVersion, "CARD-P3-06", "LOST")))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.status").value("ISSUED")).andReturn());
        assertThat(replacement.path("replacesCardId").asLong()).isEqualTo(id);
        assertThat(card(id).path("status").asText()).isEqualTo("LOST");
        mvc.perform(post(CARD + "/" + id + "/replace").header("Authorization", rm)
                .contentType(MediaType.APPLICATION_JSON).content(replacement(lostVersion, "CARD-P3-07", "LOST")))
                .andExpect(status().isConflict());
        mvc.perform(get(CARD + "/" + id + "/status-history").header("Authorization", rm))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.totalElements").value(2));
        Integer count = jdbc.queryForObject("select count(*) from audit_logs where target_type = 'PARKING_CARD' and target_id = ? and action_type in ('PARKING_CARD_ISSUED','PARKING_CARD_LOST')",
                Integer.class, String.valueOf(id));
        assertThat(count).isEqualTo(2);
    }

    @Test
    void directReplacementRejectsUsedNumberAndPreservesOldCard() throws Exception {
        long unit = unit("Z9704");
        long reg = approvedRegistration(unit, "59C1-444.44").path("id").asLong();
        long otherReg = approvedRegistration(unit, "59C1-444.45").path("id").asLong();
        JsonNode old = issue(reg, "CARD-P3-08");
        issue(otherReg, "CARD-P3-09");
        long id = old.path("id").asLong(), version = old.path("version").asLong();
        mvc.perform(post(CARD + "/" + id + "/replace").header("Authorization", rm)
                .contentType(MediaType.APPLICATION_JSON).content(replacement(version, "CARD-P3-09", "DISABLED")))
                .andExpect(status().isConflict());
        assertThat(card(id).path("status").asText()).isEqualTo("ISSUED");
        assertThat(card(id).path("version").asLong()).isEqualTo(version);
        mvc.perform(post(CARD + "/" + id + "/replace").header("Authorization", rm)
                .contentType(MediaType.APPLICATION_JSON).content(replacement(version, "CARD-P3-10", "DISABLED")))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.replacesCardId").value(id));
        assertThat(card(id).path("status").asText()).isEqualTo("DISABLED");
    }

    @Test
    void cancellationDisablesCardAndBlocksIssuance() throws Exception {
        JsonNode reg = approvedRegistration(unit("Z9705"), "59C1-555.55");
        long regId = reg.path("id").asLong(), vehicleId = reg.path("vehicleId").asLong();
        long cardId = issue(regId, "CARD-P3-11").path("id").asLong();
        cancel(regId, reg.path("version").asLong());
        assertVehicleStatus(vehicleId, "INACTIVE");
        assertThat(card(cardId).path("status").asText()).isEqualTo("DISABLED");
        mvc.perform(post(CARD).header("Authorization", rm).contentType(MediaType.APPLICATION_JSON)
                .content(issueBody(regId, "CARD-P3-12"))).andExpect(status().isConflict());
        mvc.perform(get(CARD + "/" + cardId + "/status-history").header("Authorization", rm))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.content[0].newStatus").value("DISABLED"));
    }

    @Test
    void vehicleDeactivationDisablesCard() throws Exception {
        JsonNode reg = approvedRegistration(unit("Z9706"), "59C1-666.66");
        long vehicle = reg.path("vehicleId").asLong();
        long cardId = issue(reg.path("id").asLong(), "CARD-P3-13").path("id").asLong();
        JsonNode v = data(mvc.perform(get(ROOT + "/" + vehicle).header("Authorization", rm))
                .andExpect(status().isOk()).andReturn());
        mvc.perform(patch(ROOT + "/" + vehicle + "/deactivate").header("Authorization", rm)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("version", v.path("version").asLong(),
                        "status", "INACTIVE", "effectiveOn", today(), "reason", "Ngừng hoạt động"))))
                .andExpect(status().isOk());
        assertThat(card(cardId).path("status").asText()).isEqualTo("DISABLED");
        mvc.perform(post(CARD).header("Authorization", rm).contentType(MediaType.APPLICATION_JSON)
                .content(issueBody(reg.path("id").asLong(), "CARD-P3-14"))).andExpect(status().isConflict());
    }

    @Test
    void flywayAppliedAllRequiredMigrationsAndPrkTables() {
        List<String> versions = jdbc.queryForList(
                "SELECT version FROM flyway_schema_history WHERE success = 1 AND version IS NOT NULL", String.class);
        assertThat(versions).contains("1", "2", "3", "4", "5", "6", "7", "8");
        List<String> tables = jdbc.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = DATABASE() AND engine = 'InnoDB'",
                String.class);
        assertThat(tables).contains("prk_vehicles", "prk_vehicle_details_histories", "prk_status_histories",
                "prk_vehicle_registrations", "prk_parking_cards");
    }

    @Test
    void mysqlRejectsDuplicateActivePlateCardNumberAndOrphanRegistration() throws Exception {
        JsonNode reg = approvedRegistration(unit("Z9707"), "59C1-777.77");
        long vehicleId = reg.path("vehicleId").asLong(), registrationId = reg.path("id").asLong();
        long cardId = issue(registrationId, "CARD-PRK-MYSQL").path("id").asLong();
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO prk_vehicles(unit_id,plate_number,vehicle_type_code,status,active_plate_key,version,created_at,updated_at)
                SELECT unit_id,plate_number,vehicle_type_code,status,active_plate_key,0,NOW(6),NOW(6)
                FROM prk_vehicles WHERE id=?
                """, vehicleId)).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO prk_parking_cards(card_number,vehicle_id,registration_id,status,issued_at,issued_by,version,created_at,updated_at)
                SELECT card_number,vehicle_id,registration_id,status,NOW(6),issued_by,0,NOW(6),NOW(6)
                FROM prk_parking_cards WHERE id=?
                """, cardId)).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO prk_vehicle_registrations(vehicle_id,unit_id,status,submitted_by,version,created_at,updated_at)
                SELECT -1,unit_id,'PENDING',submitted_by,0,NOW(6),NOW(6)
                FROM prk_vehicle_registrations WHERE id=?
                """, registrationId)).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("UPDATE prk_vehicles SET active_plate_key=NULL WHERE id=?", vehicleId))
                .hasRootCauseInstanceOf(SQLException.class)
                .satisfies(ex -> {
                    Throwable cause = ex;
                    while (cause.getCause() != null) cause = cause.getCause();
                    assertThat(((SQLException) cause).getErrorCode()).isEqualTo(3819);
                });
        assertThat(card(cardId).path("status").asText()).isEqualTo("ISSUED");
        assertVehicleStatus(vehicleId, "ACTIVE");
    }
}
