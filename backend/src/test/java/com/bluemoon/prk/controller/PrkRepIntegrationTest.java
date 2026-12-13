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
        "spring.datasource.url=jdbc:h2:mem:prk_phase9;DB_CLOSE_DELAY=-1;MODE=MySQL",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "app.demo-seed.enabled=false"
})
@ActiveProfiles("dev")
@AutoConfigureMockMvc
class PrkRepIntegrationTest {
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
        rm = token("prk_phase9_rm", UserRole.RESIDENT_MANAGER);
        accountant = token("prk_phase9_acc", UserRole.ACCOUNTANT);
        admin = token("prk_phase9_admin", UserRole.ADMIN);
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

    private String replacement(long version, String number, String oldStatus) throws Exception {
        return mapper.writeValueAsString(Map.of("version", version, "newCardNumber", number,
                "oldCardStatus", oldStatus, "reason", "Thay thế"));
    }


    private JsonNode search(String query, String token) throws Exception {
        return data(mvc.perform(get("/api/v1/rep/unified-search")
                .header("Authorization", token).param("query", query))
                .andExpect(status().isOk()).andReturn());
    }

    private JsonNode parking(String code, int count) throws Exception {
        JsonNode result = search(code, rm);
        assertThat(result.path("found").asBoolean()).isTrue();
        JsonNode p = result.path("parking");
        assertThat(p.path("dataAvailable").asBoolean()).isTrue();
        assertThat(p.path("activeVehicleCount").asInt(-1)).isEqualTo(count);
        assertThat(p.path("vehicles").isArray()).isTrue();
        assertThat(p.path("vehicles").size()).isEqualTo(count);
        return p.path("vehicles");
    }

    private void household(long unitId) throws Exception {
        mvc.perform(post("/api/v1/hom/households").header("Authorization", rm)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of(
                        "unitId", unitId, "householdCode", "HH-Z9801",
                        "startedOn", LocalDate.now().minusDays(2).toString(),
                        "head", Map.of("fullName", "Nguyen Van Test",
                                "dateOfBirth", "1987-08-20", "gender", "MALE",
                                "nationalId", "001087998899", "phone", "0918887799")))))
                .andExpect(status().isCreated());
    }

    @Test
    void actualParkingDataAndRoleScopedSearchByUnitAndNationalId() throws Exception {
        long unitId = unit("Z9801");
        household(unitId);
        JsonNode first = approvedRegistration(unitId, "59C1-981.01");
        issue(first.path("id").asLong(), "CARD-P9-01");
        approvedRegistration(unitId, "59C1-981.02");
        approvedRegistration(unit("Z9802"), "59C1-981.03");

        JsonNode rows = parking("z9801", 2);
        assertThat(rows.get(0).path("vehicleId").asLong()).isEqualTo(first.path("vehicleId").asLong());
        assertThat(rows.get(0).path("plateNumber").asText()).isEqualTo("59C198101");
        assertThat(rows.get(0).path("vehicleType").asText()).isEqualTo("MOTORBIKE");
        assertThat(rows.get(0).path("brand").asText()).isEqualTo("Honda");
        assertThat(rows.get(0).path("color").asText()).isEqualTo("Đen");
        assertThat(rows.get(0).path("registrationStatus").asText()).isEqualTo("APPROVED");
        assertThat(rows.get(0).path("cardNumber").asText()).isEqualTo("CARD-P9-01");
        assertThat(rows.get(1).path("cardNumber").asText("")).isEmpty();

        JsonNode manager = search("001087998899", rm);
        assertThat(manager.path("parking").path("vehicles")).isEqualTo(rows);
        assertThat(manager.hasNonNull("finance")).isFalse();

        JsonNode administrator = search("Z9801", admin);
        assertThat(administrator.path("parking").path("vehicles")).isEqualTo(rows);
        assertThat(administrator.hasNonNull("finance")).isTrue();

        JsonNode acc = search("001087998899", accountant);
        assertThat(acc.hasNonNull("parking")).isFalse();
        assertThat(acc.hasNonNull("finance")).isTrue();
        assertThat(acc.path("query").asText()).isEqualTo("****8899");
        assertThat(acc.path("residency").path("matchedResident").path("nationalId").asText())
                .isEqualTo("****8899");
        // REP access must not grant ADMIN or ACCOUNTANT direct PRK management access.
        mvc.perform(get(ROOT).header("Authorization", admin)).andExpect(status().isForbidden());
        mvc.perform(get(ROOT).header("Authorization", accountant)).andExpect(status().isForbidden());
    }

    @Test
    void replacementDisplaysOnlyCurrentlyIssuedCard() throws Exception {
        JsonNode reg = approvedRegistration(unit("Z9803"), "59C1-983.01");
        JsonNode old = issue(reg.path("id").asLong(), "CARD-P9-OLD");
        long id = old.path("id").asLong();
        assertThat(parking("Z9803", 1).get(0).path("cardNumber").asText()).isEqualTo("CARD-P9-OLD");

        JsonNode lost = data(mvc.perform(post(CARD + "/" + id + "/disable").header("Authorization", rm)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("version", old.path("version").asLong(),
                        "status", "LOST", "reason", "Báo mất"))))
                .andExpect(status().isOk()).andReturn());
        assertThat(parking("Z9803", 1).get(0).path("cardNumber").asText("")).isEmpty();

        mvc.perform(post(CARD + "/" + id + "/replace").header("Authorization", rm)
                .contentType(MediaType.APPLICATION_JSON)
                .content(replacement(lost.path("version").asLong(), "CARD-P9-NEW", "LOST")))
                .andExpect(status().isCreated());
        assertThat(parking("Z9803", 1).get(0).path("cardNumber").asText()).isEqualTo("CARD-P9-NEW");
    }

    @Test
    void inactivePendingRejectedAndCancelledVehiclesAreNotCounted() throws Exception {
        long unitId = unit("Z9804");
        create(unitId, "59C1-984.01");
        register(create(unitId, "59C1-984.02").path("id").asLong());
        JsonNode pending = register(create(unitId, "59C1-984.03").path("id").asLong());
        mvc.perform(post(REG + "/" + pending.path("id").asLong() + "/reject")
                .header("Authorization", rm).contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(Map.of("version", pending.path("version").asLong(),
                        "rejectionReason", "Thiếu hồ sơ"))))
                .andExpect(status().isOk());

        JsonNode reg = approvedRegistration(unitId, "59C1-984.04");
        issue(reg.path("id").asLong(), "CARD-P9-CANCEL");
        parking("Z9804", 1);
        cancel(reg.path("id").asLong(), reg.path("version").asLong());
        parking("Z9804", 0);
    }

    @Test
    void currentRegistrationDateBoundariesAreEnforced() throws Exception {
        JsonNode reg = approvedRegistration(unit("Z9805"), "59C1-985.01");
        long id = reg.path("id").asLong();
        parking("Z9805", 1);
        // Test-only data fixture: services normally enforce approval on today's date.
        LocalDate date = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        jdbc.update("update prk_vehicle_registrations set effective_from=? where id=?", date.plusDays(1), id);
        parking("Z9805", 0);
        jdbc.update("update prk_vehicle_registrations set effective_from=?, effective_to=? where id=?",
                date.minusDays(1), date, id);
        parking("Z9805", 0);
        jdbc.update("update prk_vehicle_registrations set effective_to=? where id=?", date.plusDays(1), id);
        parking("Z9805", 1);
    }

    @Test
    void emptyUnitNotFoundInvalidQueryAndUnauthenticated() throws Exception {
        unit("Z9806");
        parking("Z9806", 0);
        assertThat(search("Z9806", rm).path("parking").path("warning").asText("")).isEmpty();
        assertThat(search("Z9998", rm).path("found").asBoolean(true)).isFalse();
        mvc.perform(get("/api/v1/rep/unified-search").header("Authorization", rm)
                .param("query", "12345")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/rep/unified-search").param("query", "Z9806"))
                .andExpect(status().isUnauthorized());
    }
}
