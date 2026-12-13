package com.bluemoon.prk.controller;

import com.bluemoon.BlueMoonApplication;
import com.bluemoon.aas.entity.*;
import com.bluemoon.aas.repository.UserAccountRepository;
import com.bluemoon.aas.security.JwtTokenProvider;
import com.bluemoon.prk.entity.*;
import com.bluemoon.prk.repository.VehicleRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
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
        "spring.datasource.url=jdbc:h2:mem:prk_phase1;DB_CLOSE_DELAY=-1;MODE=MySQL",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "app.demo-seed.enabled=false"
})
@ActiveProfiles("dev")
@AutoConfigureMockMvc
class VehicleIntegrationTest {
    private static final String ROOT = "/api/v1/prk/vehicles";
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired UserAccountRepository users;
    @Autowired PasswordEncoder encoder;
    @Autowired JwtTokenProvider tokens;
    @Autowired VehicleRepository vehicles;
    @Autowired JdbcTemplate jdbc;
    private String rm, accountant, admin;

    @BeforeEach
    void setup() {
        rm = token("prk_phase1_rm", UserRole.RESIDENT_MANAGER);
        accountant = token("prk_phase1_acc", UserRole.ACCOUNTANT);
        admin = token("prk_phase1_admin", UserRole.ADMIN);
    }

    private String token(String username, UserRole role) {
        UserAccount user = users.findByUsername(username).orElseGet(() ->
            users.save(UserAccount.builder().username(username).passwordHash(encoder.encode("Pass@1234"))
                    .fullName(username).role(role).status(UserStatus.ACTIVE)
                    .mustChangePassword(false).failedLoginCount(0).build()));
        return "Bearer " + tokens.generateToken(user.getId(), username, role.name(), false);
    }

    private JsonNode data(MvcResult result) throws Exception {
        return mapper.readTree(result.getResponse().getContentAsString()).path("data");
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

    @Test
    void permissionsAndInvalidFilters() throws Exception {
        mvc.perform(get(ROOT)).andExpect(status().isUnauthorized());
        mvc.perform(get(ROOT).header("Authorization", accountant)).andExpect(status().isForbidden());
        mvc.perform(get(ROOT).header("Authorization", admin)).andExpect(status().isForbidden());
        mvc.perform(get(ROOT + "/types").header("Authorization", rm))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].code").value("MOTORBIKE"));
        mvc.perform(get(ROOT).header("Authorization", rm).param("size", "101")).andExpect(status().isBadRequest());
        mvc.perform(get(ROOT).header("Authorization", rm).param("status", "BAD")).andExpect(status().isBadRequest());
        mvc.perform(get(ROOT).header("Authorization", rm).param("sortBy", "bad")).andExpect(status().isBadRequest());
    }

    @Test
    void createSearchEditHistoryAndDeactivate() throws Exception {
        long unit = unit("Z9901");
        long other = unit("Z9902");
        mvc.perform(post(ROOT).header("Authorization", rm).contentType(MediaType.APPLICATION_JSON)
                .content(createBody(unit, "59A1-123.45", false))).andExpect(status().isConflict());
        mvc.perform(post(ROOT).header("Authorization", rm).contentType(MediaType.APPLICATION_JSON)
                .content(createBody(Long.MAX_VALUE, "59A1-123.45", true))).andExpect(status().isNotFound());
        JsonNode vehicle = create(unit, "59A1-123.45");
        long id = vehicle.path("id").asLong();
        long version = vehicle.path("version").asLong();
        assertThat(vehicle.path("plateNumber").asText()).isEqualTo("59A112345");
        assertThat(vehicle.path("warning").asText()).contains("ACTIVE");
        create(other, "59A1-123.46");

        mvc.perform(get(ROOT).header("Authorization", rm).param("unitId", String.valueOf(unit))
                .param("status", "INACTIVE").param("plate", "59a1-123"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].id").value(id));

        String edit = mapper.writeValueAsString(Map.of("version", version, "plateNumber", "59A1-222.22",
                "vehicleTypeCode", "MOTORBIKE", "brand", "Yamaha", "color", "Trắng", "effectiveOn", today()));
        mvc.perform(put(ROOT + "/" + id).header("Authorization", rm).contentType(MediaType.APPLICATION_JSON)
                .content(edit)).andExpect(status().isOk()).andExpect(jsonPath("$.data.brand").value("Yamaha"));
        mvc.perform(put(ROOT + "/" + id).header("Authorization", rm).contentType(MediaType.APPLICATION_JSON)
                .content(edit)).andExpect(status().isConflict());

        mvc.perform(get(ROOT + "/" + id + "/details-history").header("Authorization", rm))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.content[0].plateNumber").value("59A122222"))
                .andExpect(jsonPath("$.data.content[1].plateNumber").value("59A112345"));

        // Fixture only: Phase 2 will activate vehicles through approved registration.
        Vehicle active = vehicles.findById(id).orElseThrow();
        active.setStatus(VehicleStatus.ACTIVE);
        active = vehicles.saveAndFlush(active);
        mvc.perform(post(ROOT).header("Authorization", rm).contentType(MediaType.APPLICATION_JSON)
                .content(createBody(other, "59a1-222.22", true))).andExpect(status().isConflict());

        long activeVersion = active.getVersion();
        String deactivate = mapper.writeValueAsString(Map.of("version", activeVersion, "status", "INACTIVE",
                "effectiveOn", today(), "reason", "Không sử dụng"));
        mvc.perform(patch(ROOT + "/" + id + "/deactivate").header("Authorization", rm)
                .contentType(MediaType.APPLICATION_JSON).content(deactivate))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("INACTIVE"));
        mvc.perform(get(ROOT + "/" + id + "/status-history").header("Authorization", rm))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.content[0].newStatus").value("INACTIVE"));
        mvc.perform(get(ROOT + "/" + id).header("Authorization", rm)).andExpect(status().isOk());
        create(other, "59A1-222.22");
        Integer count = jdbc.queryForObject(
                "select count(*) from audit_logs where target_type = 'VEHICLE' and target_id = ? and action_type in ('VEHICLE_CREATED','VEHICLE_UPDATED','VEHICLE_DEACTIVATED')",
                Integer.class, String.valueOf(id));
        assertThat(count).isEqualTo(3);
    }

    @Test
    void databaseProtectsActivePlateUniqueness() throws Exception {
        long unit = unit("Z9903");
        long firstId = create(unit, "30B1-444.44").path("id").asLong();
        long secondId = create(unit, "30B1-444.44").path("id").asLong();
        Vehicle first = vehicles.findById(firstId).orElseThrow();
        first.setStatus(VehicleStatus.ACTIVE);
        vehicles.saveAndFlush(first);
        Vehicle second = vehicles.findById(secondId).orElseThrow();
        second.setStatus(VehicleStatus.ACTIVE);
        assertThatThrownBy(() -> vehicles.saveAndFlush(second)).isInstanceOf(DataIntegrityViolationException.class);
        assertThat(vehicles.findById(secondId).orElseThrow().getStatus()).isEqualTo(VehicleStatus.INACTIVE);
    }
}
