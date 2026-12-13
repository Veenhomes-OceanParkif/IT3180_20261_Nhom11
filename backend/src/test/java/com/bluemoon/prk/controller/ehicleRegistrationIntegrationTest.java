package com.bluemoon.prk.controller;

import com.bluemoon.BlueMoonApplication;
import com.bluemoon.aas.entity.*;
import com.bluemoon.aas.repository.UserAccountRepository;
import com.bluemoon.aas.security.JwtTokenProvider;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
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

@SpringBootTest(classes = BlueMoonApplication.class, properties = {
        "spring.datasource.url=jdbc:h2:mem:prk_phase2;DB_CLOSE_DELAY=-1;MODE=MySQL",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "app.demo-seed.enabled=false"
})
@ActiveProfiles("dev")
@AutoConfigureMockMvc
class VehicleRegistrationIntegrationTest {
    private static final String ROOT = "/api/v1/prk/vehicles";
    private static final String REG = "/api/v1/prk/registrations";
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired UserAccountRepository users;
    @Autowired PasswordEncoder encoder;
    @Autowired JwtTokenProvider tokens;
    @Autowired JdbcTemplate jdbc;
    private String rm, accountant, admin;

    @BeforeEach
    void setup() {
        rm = token("prk_phase2_rm", UserRole.RESIDENT_MANAGER);
        accountant = token("prk_phase2_acc", UserRole.ACCOUNTANT);
        admin = token("prk_phase2_admin", UserRole.ADMIN);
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

    @Test
    void permissionsAndValidation() throws Exception {
        mvc.perform(get(REG)).andExpect(status().isUnauthorized());
        mvc.perform(get(REG).header("Authorization", admin)).andExpect(status().isForbidden());
        mvc.perform(get(REG).header("Authorization", accountant)).andExpect(status().isForbidden());
        mvc.perform(post(REG).header("Authorization", accountant)
                .contentType(MediaType.APPLICATION_JSON).content("{\"vehicleId\":1}"))
                .andExpect(status().isForbidden());
        mvc.perform(post(REG + "/1/approve").header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content(approvalBody(0)))
                .andExpect(status().isForbidden());
        mvc.perform(post(REG).header("Authorization", rm)
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post(REG).header("Authorization", rm).contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("vehicleId", Long.MAX_VALUE))))
                .andExpect(status().isNotFound());
        mvc.perform(get(REG + "/" + Long.MAX_VALUE).header("Authorization", rm))
                .andExpect(status().isNotFound());
        mvc.perform(get(REG).header("Authorization", rm).param("status", "INVALID"))
                .andExpect(status().isBadRequest());
        mvc.perform(get(REG).header("Authorization", rm).param("size", "101"))
                .andExpect(status().isBadRequest());
        mvc.perform(get(REG).header("Authorization", rm).param("sortBy", "bad"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void approvalCancellationHistoryAndAudit() throws Exception {
        long unit = unit("Z9801");
        long vehicle = create(unit, "59B1-111.11").path("id").asLong();
        JsonNode pending = register(vehicle);
        long id = pending.path("id").asLong();
        long version = pending.path("version").asLong();
        assertVehicleStatus(vehicle, "INACTIVE");
        assertThat(pending.path("unitId").asLong()).isEqualTo(unit);
        assertThat(pending.path("submittedBy").asLong()).isPositive();

        mvc.perform(post(REG).header("Authorization", rm).contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("vehicleId", vehicle))))
                .andExpect(status().isConflict());
        mvc.perform(get(REG).header("Authorization", rm)
                .param("vehicleId", String.valueOf(vehicle)).param("unitId", String.valueOf(unit))
                .param("status", "PENDING"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].id").value(id));

        JsonNode approved = approve(id, version);
        assertThat(approved.path("reviewedBy").asLong()).isPositive();
        assertThat(approved.path("reviewedAt").asText()).isNotBlank();
        assertThat(approved.path("effectiveFrom").asText()).isEqualTo(today());
        assertVehicleStatus(vehicle, "ACTIVE");
        long approvedVersion = approved.path("version").asLong();
        assertThat(approvedVersion).isGreaterThan(version);
        mvc.perform(post(REG + "/" + id + "/approve").header("Authorization", rm)
                .contentType(MediaType.APPLICATION_JSON).content(approvalBody(approvedVersion)))
                .andExpect(status().isConflict());

        mvc.perform(post(REG + "/" + id + "/cancel").header("Authorization", rm)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("version", version, "effectiveOn", today()))))
                .andExpect(status().isConflict());
        assertVehicleStatus(vehicle, "ACTIVE");

        JsonNode cancelled = cancel(id, approvedVersion);
        assertVehicleStatus(vehicle, "INACTIVE");
        assertThat(cancelled.path("effectiveTo").asText()).isEqualTo(today());
        assertThat(cancelled.path("effectiveFrom").asText()).isEqualTo(today());
        assertThat(cancelled.path("cancelledBy").asLong()).isPositive();
        assertThat(cancelled.path("reviewedBy").asLong()).isEqualTo(approved.path("reviewedBy").asLong());
        mvc.perform(post(REG + "/" + id + "/cancel").header("Authorization", rm)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("version", cancelled.path("version").asLong(),
                        "effectiveOn", today())))).andExpect(status().isConflict());
        mvc.perform(get(REG + "/" + id + "/status-history").header("Authorization", rm))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.totalElements").value(3))
                .andExpect(jsonPath("$.data.content[0].newStatus").value("CANCELLED"))
                .andExpect(jsonPath("$.data.content[1].newStatus").value("APPROVED"))
                .andExpect(jsonPath("$.data.content[2].newStatus").value("PENDING"));
        mvc.perform(get(ROOT + "/" + vehicle + "/status-history").header("Authorization", rm))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.totalElements").value(3))
                .andExpect(jsonPath("$.data.content[0].newStatus").value("INACTIVE"))
                .andExpect(jsonPath("$.data.content[1].newStatus").value("ACTIVE"));
        Integer count = jdbc.queryForObject(
                "select count(*) from audit_logs where target_type = 'VEHICLE_REGISTRATION' and target_id = ? and action_type in ('REGISTRATION_CREATED','REGISTRATION_APPROVED','REGISTRATION_CANCELLED')",
                Integer.class, String.valueOf(id));
        assertThat(count).isEqualTo(3);
        // A new lifecycle creates a new registration, preserving the cancelled one.
        assertThat(register(vehicle).path("id").asLong()).isNotEqualTo(id);
        assertRegistrationStatus(id, "CANCELLED");
    }

    @Test
    void rejectionRequiresReasonAndCannotBeProcessedAgain() throws Exception {
        long vehicle = create(unit("Z9802"), "59B1-222.22").path("id").asLong();
        JsonNode pending = register(vehicle);
        long id = pending.path("id").asLong(), version = pending.path("version").asLong();
        mvc.perform(post(REG + "/" + id + "/reject").header("Authorization", rm)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("version", version, "rejectionReason", "  "))))
                .andExpect(status().isBadRequest());
        assertRegistrationStatus(id, "PENDING");

        JsonNode rejected = data(mvc.perform(post(REG + "/" + id + "/reject").header("Authorization", rm)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("version", version, "rejectionReason", "Thiếu hồ sơ"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("REJECTED")).andReturn());
        assertThat(rejected.path("rejectionReason").asText()).isEqualTo("Thiếu hồ sơ");
        assertThat(rejected.path("reviewedBy").asLong()).isPositive();
        assertVehicleStatus(vehicle, "INACTIVE");
        mvc.perform(post(REG + "/" + id + "/approve").header("Authorization", rm)
                .contentType(MediaType.APPLICATION_JSON).content(approvalBody(rejected.path("version").asLong())))
                .andExpect(status().isConflict());
        mvc.perform(get(REG + "/" + id + "/status-history").header("Authorization", rm))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.content[0].newStatus").value("REJECTED"));
        assertThat(register(vehicle).path("id").asLong()).isNotEqualTo(id);
    }

    @Test
    void pendingCancellationAndInvalidEffectiveDate() throws Exception {
        long vehicle = create(unit("Z9803"), "59B1-333.33").path("id").asLong();
        JsonNode pending = register(vehicle);
        long id = pending.path("id").asLong(), version = pending.path("version").asLong();
        mvc.perform(post(REG + "/" + id + "/approve").header("Authorization", rm)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("version", version, "effectiveFrom",
                        LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(1).toString()))))
                .andExpect(status().isBadRequest());
        assertRegistrationStatus(id, "PENDING");
        assertVehicleStatus(vehicle, "INACTIVE");
        JsonNode cancelled = cancel(id, version);
        assertThat(cancelled.path("effectiveFrom").isMissingNode() || cancelled.path("effectiveFrom").isNull()).isTrue();
        assertVehicleStatus(vehicle, "INACTIVE");
        mvc.perform(get(ROOT + "/" + vehicle + "/status-history").header("Authorization", rm))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.totalElements").value(1));
    }

    @Test
    void duplicatePlateApprovalLeavesSecondRequestPending() throws Exception {
        long unit = unit("Z9804");
        long first = create(unit, "59B1-444.44").path("id").asLong();
        long second = create(unit, "59b1-444.44").path("id").asLong();
        JsonNode a = register(first), b = register(second);
        long bId = b.path("id").asLong();
        approve(a.path("id").asLong(), a.path("version").asLong());
        mvc.perform(post(REG + "/" + bId + "/approve").header("Authorization", rm)
                .contentType(MediaType.APPLICATION_JSON).content(approvalBody(b.path("version").asLong())))
                .andExpect(status().isConflict());
        assertRegistrationStatus(bId, "PENDING");
        assertVehicleStatus(second, "INACTIVE");
        assertVehicleStatus(first, "ACTIVE");
        mvc.perform(get(REG + "/" + bId + "/status-history").header("Authorization", rm))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.totalElements").value(1));
        Integer count = jdbc.queryForObject(
                "select count(*) from audit_logs where target_type = 'VEHICLE_REGISTRATION' and target_id = ? and action_type = 'REGISTRATION_APPROVED'",
                Integer.class, String.valueOf(bId));
        assertThat(count).isZero();
    }
}
