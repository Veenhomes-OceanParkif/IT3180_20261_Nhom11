package com.bluemoon.hom.controller;

import com.bluemoon.BlueMoonApplication;
import com.bluemoon.aas.entity.UserAccount;
import com.bluemoon.aas.entity.UserRole;
import com.bluemoon.aas.entity.UserStatus;
import com.bluemoon.aas.repository.UserAccountRepository;
import com.bluemoon.aas.security.JwtTokenProvider;
import com.bluemoon.common.integration.HouseholdQueryService;
import com.bluemoon.hom.entity.Resident;
import com.bluemoon.hom.repository.ResidentHistoryRepository;
import com.bluemoon.hom.repository.ResidentRepository;
import com.bluemoon.hom.service.TemporaryAlertService;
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

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration Tests toàn diện cho Module HOM – Sprint 1 (UC-HOM-001 .. UC-HOM-007).
 * Dùng tài khoản test riêng (hom_rm, hom_acc) để không ảnh hưởng tới tài khoản mẫu của AasIntegrationTest.
 */
@SpringBootTest(classes = BlueMoonApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("Integration Tests – HOM Sprint 1 (UC-HOM-001..007)")
class HomIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserAccountRepository userAccountRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JwtTokenProvider jwtTokenProvider;
    @Autowired ResidentRepository residentRepository;
    @Autowired ResidentHistoryRepository residentHistoryRepository;
    @Autowired HouseholdQueryService householdQueryService;
    @Autowired TemporaryAlertService temporaryAlertService;
    @Autowired JdbcTemplate jdbcTemplate;

    static String rmToken;
    static String accToken;
    static Long unitA1205Id;
    static Long unitA1206Id;
    static Long ownerPartyId;
    static Long household1Id;
    static Long household2Id;
    static Long headResidentId;
    static Long spouseResidentId;
    static Long spouseMembershipId;
    static Long childResidentId;
    static Long tempResId;
    static Long tempAbsId;

    @BeforeEach
    void ensureTokens() {
        if (rmToken == null) {
            UserAccount rm = userAccountRepository.findByUsername("hom_rm").orElseGet(() ->
                    userAccountRepository.save(UserAccount.builder()
                            .username("hom_rm")
                            .passwordHash(passwordEncoder.encode("RmPass@123"))
                            .fullName("Cán bộ dân cư HOM")
                            .role(UserRole.RESIDENT_MANAGER)
                            .status(UserStatus.ACTIVE)
                            .mustChangePassword(false)
                            .build()));
            rmToken = jwtTokenProvider.generateToken(rm.getId(), rm.getUsername(), rm.getRole().name(), false);

            UserAccount acc = userAccountRepository.findByUsername("hom_acc").orElseGet(() ->
                    userAccountRepository.save(UserAccount.builder()
                            .username("hom_acc")
                            .passwordHash(passwordEncoder.encode("AccPass@123"))
                            .fullName("Kế toán HOM")
                            .role(UserRole.ACCOUNTANT)
                            .status(UserStatus.ACTIVE)
                            .mustChangePassword(false)
                            .build()));
            accToken = jwtTokenProvider.generateToken(acc.getId(), acc.getUsername(), acc.getRole().name(), false);
        }
    }

    @Test
    @Order(1)
    @DisplayName("Security – Chưa đăng nhập → 401; cả ACCOUNTANT và ADMIN gọi API ghi HOM đều bị chặn 403; ADMIN được xem")
    void security_unauthenticatedAndRbac() throws Exception {
        mockMvc.perform(get("/api/v1/hom/units"))
                .andExpect(status().isUnauthorized());

        // ACCOUNTANT gọi POST bị chặn 403
        mockMvc.perform(post("/api/v1/hom/units")
                        .header("Authorization", "Bearer " + accToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "unitCode", "B0101",
                                "unitType", "APARTMENT",
                                "floorNumber", 1,
                                "areaM2", 65.00))))
                .andExpect(status().isForbidden());

        // Tạo tạm ADMIN riêng để kiểm thử RBAC rồi dọn ngay trong finally để không ảnh hưởng BR-AAS-007 của AasIntegrationTest
        UserAccount adm = userAccountRepository.save(UserAccount.builder()
                .username("hom_admin_rbac")
                .passwordHash(passwordEncoder.encode("AdmPass@123"))
                .fullName("Quản trị viên HOM Test")
                .role(UserRole.ADMIN)
                .status(UserStatus.ACTIVE)
                .mustChangePassword(false)
                .build());
        String adminToken = jwtTokenProvider.generateToken(adm.getId(), adm.getUsername(), adm.getRole().name(), false);
        try {
            // ADMIN chỉ được xem/xuất (UC-HOM-001 LC4), gọi các API ghi phải bị chặn 403
            mockMvc.perform(get("/api/v1/hom/units")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());

            mockMvc.perform(post("/api/v1/hom/units")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "unitCode", "B0101",
                                    "unitType", "APARTMENT",
                                    "floorNumber", 1,
                                    "areaM2", 65.00))))
                    .andExpect(status().isForbidden());

            mockMvc.perform(post("/api/v1/hom/units/1/parties")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "partyRole", "OWNER",
                                    "fullName", "Admin Test",
                                    "validFrom", "2025-01-01"))))
                    .andExpect(status().isForbidden());

            mockMvc.perform(post("/api/v1/hom/households")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "unitId", 1,
                                    "householdCode", "HH-ADM",
                                    "startedOn", "2025-01-01",
                                    "head", Map.of(
                                            "fullName", "Admin",
                                            "dateOfBirth", "1990-01-01",
                                            "gender", "MALE",
                                            "nationalId", "001090001111",
                                            "phone", "0911222333")))))
                    .andExpect(status().isForbidden());

            mockMvc.perform(post("/api/v1/hom/households/1/change-head")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "newHeadResidentId", 2,
                                    "effectiveDate", "2026-01-01"))))
                    .andExpect(status().isForbidden());

            mockMvc.perform(post("/api/v1/hom/households/1/residents")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "fullName", "Test",
                                    "dateOfBirth", "2000-01-01",
                                    "gender", "MALE",
                                    "relationshipToHead", "Con",
                                    "residenceType", "PERMANENT_RESIDENCE"))))
                    .andExpect(status().isForbidden());

            mockMvc.perform(post("/api/v1/hom/memberships/1/temporary-residences")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "startDate", "2026-09-01",
                                    "endDate", "2026-10-15"))))
                    .andExpect(status().isForbidden());
        } finally {
            userAccountRepository.deleteById(adm.getId());
        }
    }

    @Test
    @Order(2)
    @DisplayName("UC-HOM-001 – Tạo Unit A1205, A1206; trùng mã → 409; sai format → 400; xóa mềm Unit trống")
    void unit_crudAndSoftDelete() throws Exception {
        MvcResult r1 = mockMvc.perform(post("/api/v1/hom/units")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "unitCode", "A1205",
                                "unitType", "APARTMENT",
                                "floorNumber", 12,
                                "areaM2", 85.50))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.unitCode").value("A1205"))
                .andExpect(jsonPath("$.data.occupancyStatus").value("Trống"))
                .andReturn();
        unitA1205Id = objectMapper.readTree(r1.getResponse().getContentAsString()).path("data").path("id").asLong();

        // Trùng mã → 409
        mockMvc.perform(post("/api/v1/hom/units")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "unitCode", "A1205",
                                "unitType", "APARTMENT",
                                "floorNumber", 12,
                                "areaM2", 85.50))))
                .andExpect(status().isConflict());

        // Sai format → 400
        mockMvc.perform(post("/api/v1/hom/units")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "unitCode", "12-05",
                                "unitType", "APARTMENT",
                                "floorNumber", 12,
                                "areaM2", 85.50))))
                .andExpect(status().isBadRequest());

        // Tạo A1206 để test xóa mềm Unit trống và tạo A1207 cho transfer
        MvcResult r2 = mockMvc.perform(post("/api/v1/hom/units")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "unitCode", "A1206",
                                "unitType", "APARTMENT",
                                "floorNumber", 12,
                                "areaM2", 72.00))))
                .andExpect(status().isCreated())
                .andReturn();
        unitA1206Id = objectMapper.readTree(r2.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(patch("/api/v1/hom/units/" + unitA1206Id + "/deactivate")
                        .header("Authorization", "Bearer " + rmToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(false));
    }

    @Test
    @Order(3)
    @DisplayName("UC-HOM-002 – Quản lý chủ sở hữu / người đại diện thuê, chặn chồng lấn hiệu lực")
    void unitParty_lifecycleAndOverlap() throws Exception {
        MvcResult r1 = mockMvc.perform(post("/api/v1/hom/units/" + unitA1205Id + "/parties")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "partyRole", "OWNER",
                                "fullName", "Nguyễn Văn B",
                                "nationalId", "001085001234",
                                "phone", "0901234567",
                                "email", "b.nv@mail.com",
                                "validFrom", "2024-01-10"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.partyRole").value("OWNER"))
                .andReturn();
        ownerPartyId = objectMapper.readTree(r1.getResponse().getContentAsString()).path("data").path("id").asLong();

        // Chồng lấn cùng vai trò OWNER → 409
        mockMvc.perform(post("/api/v1/hom/units/" + unitA1205Id + "/parties")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "partyRole", "OWNER",
                                "fullName", "Người Khác",
                                "validFrom", "2025-01-01"))))
                .andExpect(status().isConflict());

        // TENANT_REPRESENTATIVE khác vai trò trên cùng Unit → 201
        mockMvc.perform(post("/api/v1/hom/units/" + unitA1205Id + "/parties")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "partyRole", "TENANT_REPRESENTATIVE",
                                "fullName", "Trần Thị C",
                                "phone", "0912345678",
                                "validFrom", "2025-03-01"))))
                .andExpect(status().isCreated());

        // Kết thúc OWNER cũ và thêm OWNER mới sau ngày kết thúc
        mockMvc.perform(patch("/api/v1/hom/unit-parties/" + ownerPartyId + "/end")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("validTo", "2025-12-31"))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/hom/units/" + unitA1205Id + "/parties")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "partyRole", "OWNER",
                                "fullName", "Nguyễn Văn B2",
                                "validFrom", "2026-01-01"))))
                .andExpect(status().isCreated());
    }

    @Test
    @Order(4)
    @DisplayName("UC-HOM-003 & NFR-SEC-004 – Tạo hộ gia đình (bắt buộc SĐT chủ hộ 10 số, hỗ trợ email); mã hóa CCCD; chặn tạo hộ ACTIVE thứ 2")
    void household_createAndConstraints() throws Exception {
        // Thiếu SĐT chủ hộ → 400 Bad Request
        mockMvc.perform(post("/api/v1/hom/households")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "unitId", unitA1205Id,
                                "householdCode", "HH-A1205-ERR",
                                "startedOn", "2025-03-01",
                                "head", Map.of(
                                        "fullName", "Trần Thị C",
                                        "dateOfBirth", "1988-05-12",
                                        "gender", "FEMALE",
                                        "nationalId", "001088001234",
                                        "phone", "")))))
                .andExpect(status().isBadRequest());

        // Email chủ hộ sai định dạng → 400 Bad Request
        mockMvc.perform(post("/api/v1/hom/households")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "unitId", unitA1205Id,
                                "householdCode", "HH-A1205-ERR",
                                "startedOn", "2025-03-01",
                                "head", Map.of(
                                        "fullName", "Trần Thị C",
                                        "dateOfBirth", "1988-05-12",
                                        "gender", "FEMALE",
                                        "nationalId", "001088001234",
                                        "phone", "0912345678",
                                        "email", "not-an-email")))))
                .andExpect(status().isBadRequest());

        Map<String, Object> body = Map.of(
                "unitId", unitA1205Id,
                "householdCode", "HH-A1205-02",
                "startedOn", "2025-03-01",
                "head", Map.of(
                        "fullName", "Trần Thị C",
                        "dateOfBirth", "1988-05-12",
                        "gender", "FEMALE",
                        "nationalId", "001088001234",
                        "phone", "0912345678",
                        "email", "c.tt@mail.com",
                        "hometown", "Hà Nội",
                        "occupation", "Kỹ sư"
                ));

        MvcResult res = mockMvc.perform(post("/api/v1/hom/households")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.householdCode").value("HH-A1205-02"))
                .andExpect(jsonPath("$.data.currentHeadName").value("Trần Thị C"))
                .andExpect(jsonPath("$.data.currentHeadPhone").value("0912345678"))
                .andExpect(jsonPath("$.data.currentHeadEmail").value("c.tt@mail.com"))
                .andReturn();

        JsonNode data = objectMapper.readTree(res.getResponse().getContentAsString()).path("data");
        household1Id = data.path("id").asLong();
        headResidentId = data.path("currentHeadResidentId").asLong();

        // NFR-SEC-004: DB không lưu CCCD plaintext; lưu email chủ hộ
        Resident headEntity = residentRepository.findById(headResidentId).orElseThrow();
        assertThat(headEntity.getNationalIdLast4()).isEqualTo("1234");
        assertThat(headEntity.getEmail()).isEqualTo("c.tt@mail.com");
        assertThat(new String(headEntity.getNationalIdEnc(), StandardCharsets.UTF_8)).doesNotContain("001088001234");

        // BR-HOM-003: Không cho tạo thêm Household ACTIVE trên cùng Unit
        mockMvc.perform(post("/api/v1/hom/households")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "unitId", unitA1205Id,
                                "householdCode", "HH-A1205-03",
                                "startedOn", "2026-01-01",
                                "head", Map.of(
                                        "fullName", "Người Thứ Hai",
                                        "dateOfBirth", "1990-01-01",
                                        "gender", "MALE",
                                        "nationalId", "001090009999",
                                        "phone", "0909999999")))))
                .andExpect(status().isConflict());

        // Unit đã có hộ → không cho deactivate
        mockMvc.perform(patch("/api/v1/hom/units/" + unitA1205Id + "/deactivate")
                        .header("Authorization", "Bearer " + rmToken))
                .andExpect(status().isConflict());
    }

    @Test
    @Order(5)
    @DisplayName("UC-HOM-005 & UC-HOM-004 – Thêm nhân khẩu (cả trẻ em không CCCD), trùng CCCD 409, đổi chủ hộ")
    void residents_addDuplicateAndChangeHead() throws Exception {
        // Thêm chồng (có CCCD)
        MvcResult rSpouse = mockMvc.perform(post("/api/v1/hom/households/" + household1Id + "/residents")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Lê Văn D",
                                "dateOfBirth", "1986-09-30",
                                "gender", "MALE",
                                "nationalId", "001086005678",
                                "phone", "0988777666",
                                "email", "d.lv@mail.com",
                                "relationshipToHead", "Chồng",
                                "residenceType", "PERMANENT_RESIDENCE",
                                "joinedOn", "2025-03-01"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.residenceType").value("PERMANENT_RESIDENCE"))
                .andExpect(jsonPath("$.data.email").value("d.lv@mail.com"))
                .andReturn();
        JsonNode spouseData = objectMapper.readTree(rSpouse.getResponse().getContentAsString()).path("data");
        spouseResidentId = spouseData.path("id").asLong();
        spouseMembershipId = spouseData.path("membershipId").asLong();

        // Thêm trẻ em (không CCCD) → 201
        MvcResult rChild = mockMvc.perform(post("/api/v1/hom/households/" + household1Id + "/residents")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Lê Minh E",
                                "dateOfBirth", "2018-02-02",
                                "gender", "MALE",
                                "relationshipToHead", "Con",
                                "residenceType", "PERMANENT_RESIDENCE",
                                "joinedOn", "2025-03-01"))))
                .andExpect(status().isCreated())
                .andReturn();
        childResidentId = objectMapper.readTree(rChild.getResponse().getContentAsString()).path("data").path("id").asLong();

        // Trùng CCCD → 409
        mockMvc.perform(post("/api/v1/hom/households/" + household1Id + "/residents")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Trùng Giấy Tờ",
                                "dateOfBirth", "1992-01-01",
                                "gender", "MALE",
                                "nationalId", "001086005678",
                                "relationshipToHead", "Khác",
                                "residenceType", "PERMANENT_RESIDENCE"))))
                .andExpect(status().isConflict());

        // UC-HOM-004: Đổi chủ hộ từ Trần Thị C sang Lê Văn D
        mockMvc.perform(post("/api/v1/hom/households/" + household1Id + "/change-head")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "newHeadResidentId", spouseResidentId,
                                "effectiveDate", "2026-06-01",
                                "reason", "Thỏa thuận gia đình",
                                "memberRelationships", Map.of(headResidentId, "Vợ")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentHeadResidentId").value(spouseResidentId))
                .andExpect(jsonPath("$.data.headHistory.length()").value(2));
    }

    @Test
    @Order(6)
    @DisplayName("UC-HOM-006 – Tạm trú >= 30 ngày, Tạm vắng > 3 tháng, chặn chồng lấn & ghi nhận ngày về thực tế")
    void temporaryRecords_validationsAndReturn() throws Exception {
        // Tạm trú 29 ngày → 400
        mockMvc.perform(post("/api/v1/hom/memberships/" + spouseMembershipId + "/temporary-residences")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "startDate", "2026-09-01",
                                "endDate", "2026-09-30"))))
                .andExpect(status().isBadRequest());

        // Tạm trú 30 ngày → 201
        MvcResult trRes = mockMvc.perform(post("/api/v1/hom/memberships/" + spouseMembershipId + "/temporary-residences")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "startDate", "2026-09-01",
                                "endDate", "2026-10-01",
                                "note", "Tạm trú đợt 1"))))
                .andExpect(status().isCreated())
                .andReturn();
        tempResId = objectMapper.readTree(trRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        // Tạm vắng chồng lấn thời gian tạm trú → 409
        mockMvc.perform(post("/api/v1/hom/memberships/" + spouseMembershipId + "/temporary-absences")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "reason", "Đi công tác",
                                "startDate", "2026-09-15",
                                "expectedEndDate", "2027-01-15"))))
                .andExpect(status().isConflict());

        // Tạm vắng đúng 3 tháng → 400
        mockMvc.perform(post("/api/v1/hom/memberships/" + spouseMembershipId + "/temporary-absences")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "reason", "Đi công tác",
                                "startDate", "2026-11-01",
                                "expectedEndDate", "2027-02-01"))))
                .andExpect(status().isBadRequest());

        // Tạm vắng > 3 tháng không chồng lấn → 201
        MvcResult taRes = mockMvc.perform(post("/api/v1/hom/memberships/" + spouseMembershipId + "/temporary-absences")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "reason", "Đi công tác dài ngày",
                                "startDate", "2026-11-01",
                                "expectedEndDate", "2027-03-01"))))
                .andExpect(status().isCreated())
                .andReturn();
        tempAbsId = objectMapper.readTree(taRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        // Ghi nhận ngày về thực tế → trả residenceType về PERMANENT_RESIDENCE
        mockMvc.perform(put("/api/v1/hom/temporary-absences/" + tempAbsId)
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("actualEndDate", "2027-02-15"))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/hom/memberships/" + spouseMembershipId + "/temporary-records")
                        .header("Authorization", "Bearer " + rmToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentResidenceType").value("PERMANENT_RESIDENCE"));

        // Kết thúc sớm tạm trú → trả residenceType về PERMANENT_RESIDENCE
        mockMvc.perform(put("/api/v1/hom/temporary-residences/" + tempResId)
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "startDate", "2026-09-01",
                                "endDate", "2026-09-10",
                                "endEarly", true))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/hom/memberships/" + spouseMembershipId + "/temporary-records")
                        .header("Authorization", "Bearer " + rmToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentResidenceType").value("PERMANENT_RESIDENCE"));
    }

    @Test
    @Order(7)
    @DisplayName("UC-HOM-007 – Tra cứu chính xác CCCD, che CCCD với ACCOUNTANT (****1234), xuất Excel .xlsx")
    void search_maskingForAccountantAndExcelExport() throws Exception {
        // RESIDENT_MANAGER tìm theo CCCD đầy đủ → thấy CCCD đầy đủ
        mockMvc.perform(get("/api/v1/hom/residents")
                        .header("Authorization", "Bearer " + rmToken)
                        .param("nationalId", "001088001234"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].fullName").value("Trần Thị C"))
                .andExpect(jsonPath("$.data.content[0].nationalId").value("001088001234"));

        // ACCOUNTANT tra cứu → CCCD bị che còn ****1234
        mockMvc.perform(get("/api/v1/hom/residents/" + headResidentId)
                        .header("Authorization", "Bearer " + accToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.nationalId").value("****1234"));

        // CCCD sai định dạng khi tra cứu → 400
        mockMvc.perform(get("/api/v1/hom/residents")
                        .header("Authorization", "Bearer " + accToken)
                        .param("nationalId", "12345"))
                .andExpect(status().isBadRequest());

        // ACCOUNTANT xuất danh sách căn hộ Excel → 200, file .xlsx (PK header)
        MvcResult exportRes = mockMvc.perform(get("/api/v1/hom/units/export")
                        .header("Authorization", "Bearer " + accToken))
                .andExpect(status().isOk())
                .andReturn();
        byte[] xlsx = exportRes.getResponse().getContentAsByteArray();
        assertThat(xlsx.length).isGreaterThan(100);
        assertThat(xlsx[0]).isEqualTo((byte) 'P');
        assertThat(xlsx[1]).isEqualTo((byte) 'K');

        // RESIDENT_MANAGER xuất danh sách nhân khẩu Excel (FR-HOM-012) → 200, file .xlsx
        MvcResult exportResidentsRes = mockMvc.perform(get("/api/v1/hom/residents/export")
                        .header("Authorization", "Bearer " + rmToken))
                .andExpect(status().isOk())
                .andReturn();
        byte[] residentsXlsx = exportResidentsRes.getResponse().getContentAsByteArray();
        assertThat(residentsXlsx.length).isGreaterThan(100);
        assertThat(residentsXlsx[0]).isEqualTo((byte) 'P');
        assertThat(residentsXlsx[1]).isEqualTo((byte) 'K');

        // HouseholdQueryService hoạt động đúng
        assertThat(householdQueryService.findAllActiveHouseholds(LocalDate.of(2026, 11, 15)))
                .anySatisfy(h -> assertThat(h.unitCode()).isEqualTo("A1205"));
    }

    @Test
    @Order(8)
    @DisplayName("UC-HOM-005 & UC-HOM-003 – Chuyển hộ, chuyển đi/qua đời, cấm phục hồi DECEASED, kết thúc hộ")
    void transfer_lifecycleAndEndHousehold() throws Exception {
        // Tạo Unit B0501 + hộ HH-B0501-01 để test chuyển hộ
        MvcResult u2 = mockMvc.perform(post("/api/v1/hom/units")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "unitCode", "B0501",
                                "unitType", "PENTHOUSE",
                                "floorNumber", 5,
                                "areaM2", 150.00))))
                .andExpect(status().isCreated())
                .andReturn();
        long unitB0501Id = objectMapper.readTree(u2.getResponse().getContentAsString()).path("data").path("id").asLong();

        MvcResult hh2 = mockMvc.perform(post("/api/v1/hom/households")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "unitId", unitB0501Id,
                                "householdCode", "HH-B0501-01",
                                "startedOn", "2026-01-01",
                                "head", Map.of(
                                        "fullName", "Phạm Văn X",
                                        "dateOfBirth", "1980-01-01",
                                        "gender", "MALE",
                                        "nationalId", "001080007777",
                                        "phone", "0908888888")))))
                .andExpect(status().isCreated())
                .andReturn();
        household2Id = objectMapper.readTree(hh2.getResponse().getContentAsString()).path("data").path("id").asLong();

        // Chuyển Trần Thị C sang hộ HH-B0501-01
        mockMvc.perform(post("/api/v1/hom/residents/" + headResidentId + "/transfer")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "targetHouseholdId", household2Id,
                                "effectiveDate", "2026-11-01",
                                "relationshipToHead", "Vợ"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.householdCode").value("HH-B0501-01"));

        // Thử kết thúc hộ HH-A1205-02 khi vẫn còn Lê Văn D và Lê Minh E → 409
        mockMvc.perform(post("/api/v1/hom/households/" + household1Id + "/end")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("endedOn", "2026-11-20"))))
                .andExpect(status().isConflict());

        // UC-HOM-004 LC1: Lê Văn D (đang là chủ hộ) chuyển đi khi còn con mà CHƯA xác nhận → 409
        mockMvc.perform(post("/api/v1/hom/residents/" + spouseResidentId + "/lifecycle")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "targetStatus", "MOVED_OUT",
                                "effectiveDate", "2026-11-15"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("thiếu chủ hộ")));

        // UC-HOM-004 LC1: Cán bộ xác nhận confirmWithoutNewHead = true → cho phép lưu, hộ tạm ở trạng thái thiếu chủ hộ kèm cảnh báo
        mockMvc.perform(post("/api/v1/hom/residents/" + spouseResidentId + "/lifecycle")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "targetStatus", "MOVED_OUT",
                                "effectiveDate", "2026-11-15",
                                "confirmWithoutNewHead", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.lifecycleStatus").value("MOVED_OUT"))
                .andExpect(jsonPath("$.data.warning").value(containsString("thiếu chủ hộ")));

        // Kiểm tra chi tiết hộ HH-A1205-02 hiển thị missingHead = true kèm cảnh báo
        mockMvc.perform(get("/api/v1/hom/households/" + household1Id)
                        .header("Authorization", "Bearer " + rmToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.missingHead").value(true))
                .andExpect(jsonPath("$.data.warning").value(containsString("thiếu chủ hộ")));

        // Bổ sung chủ hộ mới cho hộ đang thiếu chủ hộ → missingHead = false
        mockMvc.perform(post("/api/v1/hom/households/" + household1Id + "/change-head")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "newHeadResidentId", childResidentId,
                                "effectiveDate", "2026-11-16",
                                "reason", "Chỉ định chủ hộ mới sau khi chủ hộ cũ rời hộ"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.missingHead").value(false))
                .andExpect(jsonPath("$.data.currentHeadResidentId").value(childResidentId));

        mockMvc.perform(post("/api/v1/hom/residents/" + childResidentId + "/lifecycle")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "targetStatus", "DECEASED",
                                "effectiveDate", "2026-11-18"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.lifecycleStatus").value("DECEASED"));

        // Cấm phục hồi từ DECEASED về ACTIVE → 400
        mockMvc.perform(post("/api/v1/hom/residents/" + childResidentId + "/lifecycle")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "targetStatus", "ACTIVE",
                                "effectiveDate", "2026-11-19"))))
                .andExpect(status().isBadRequest());

        // Kết thúc hộ HH-A1205-02 khi không còn thành viên ACTIVE → 200 & Unit A1205 trở về "Trống"
        mockMvc.perform(post("/api/v1/hom/households/" + household1Id + "/end")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("endedOn", "2026-11-20"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ENDED"));

        mockMvc.perform(get("/api/v1/hom/units/" + unitA1205Id)
                        .header("Authorization", "Bearer " + rmToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.occupied").value(false))
                .andExpect(jsonPath("$.data.occupancyStatus").value("Trống"));

        // Xác nhận resident_histories & audit_logs đã được ghi từ Sprint 1
        assertThat(residentHistoryRepository.count()).isGreaterThanOrEqualTo(6);
        Integer homAuditCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_logs WHERE action_type LIKE 'UNIT%' OR action_type LIKE 'HOUSEHOLD%' OR action_type LIKE 'RESIDENT%' OR action_type = 'HOM_EXPORTED'",
                Integer.class);
        assertThat(homAuditCount).isNotNull().isGreaterThanOrEqualTo(10);
    }

    @Test
    @Order(9)
    @DisplayName("UC-HOM-008 & UC-HOM-009 – Xem lịch sử biến động nhân khẩu và cảnh báo hết hạn tạm trú / tạm vắng")
    void historyAndExpiryAlerts() throws Exception {
        // UC-HOM-008: RESIDENT_MANAGER xem lịch sử biến động của hộ 1
        mockMvc.perform(get("/api/v1/hom/households/" + household1Id + "/histories")
                        .header("Authorization", "Bearer " + rmToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").isNumber());

        // Từ ngày sau đến ngày → 400
        mockMvc.perform(get("/api/v1/hom/households/" + household1Id + "/histories")
                        .header("Authorization", "Bearer " + rmToken)
                        .param("fromDate", "2026-12-31")
                        .param("toDate", "2026-01-01"))
                .andExpect(status().isBadRequest());

        // ACCOUNTANT bị chặn 403 khi gọi UC-HOM-008
        mockMvc.perform(get("/api/v1/hom/households/" + household1Id + "/histories")
                        .header("Authorization", "Bearer " + accToken))
                .andExpect(status().isForbidden());

        // UC-HOM-009: Thêm nhân khẩu tạm trú vào hộ 2 có ngày kết thúc sau 5 ngày kể từ hôm nay
        LocalDate today = LocalDate.now();
        LocalDate start = today.minusDays(30);
        LocalDate end = today.plusDays(5);

        mockMvc.perform(post("/api/v1/hom/households/" + household2Id + "/residents")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Nguyễn Tạm Trú",
                                "dateOfBirth", "1995-07-10",
                                "gender", "FEMALE",
                                "relationshipToHead", "Em",
                                "residenceType", "TEMPORARY_RESIDENCE",
                                "joinedOn", start.toString(),
                                "temporaryResidence", Map.of(
                                        "startDate", start.toString(),
                                        "endDate", end.toString(),
                                        "note", "Sắp hết hạn sau 5 ngày")))))
                .andExpect(status().isCreated());

        // Với ngưỡng mặc định 7 ngày → xuất hiện trong danh sách cảnh báo, daysRemaining = 5
        mockMvc.perform(get("/api/v1/hom/temporary-records/alerts/config")
                        .header("Authorization", "Bearer " + rmToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.daysAhead").value(7));

        mockMvc.perform(get("/api/v1/hom/temporary-records/alerts")
                        .header("Authorization", "Bearer " + rmToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].residentName").value("Nguyễn Tạm Trú"))
                .andExpect(jsonPath("$.data[0].daysRemaining").value(5))
                .andExpect(jsonPath("$.data[0].expired").value(false));

        // LC1: cập nhật ngưỡng báo trước xuống 3 ngày → không còn cảnh báo cho bản ghi còn 5 ngày
        mockMvc.perform(put("/api/v1/hom/temporary-records/alerts/config")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("daysAhead", 3))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.daysAhead").value(3));

        mockMvc.perform(get("/api/v1/hom/temporary-records/alerts")
                        .header("Authorization", "Bearer " + rmToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));

        // Đặt lại 7 ngày và kiểm tra tác vụ định kỳ quét không lỗi, không tự đổi trạng thái cư trú
        mockMvc.perform(put("/api/v1/hom/temporary-records/alerts/config")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("daysAhead", 7))))
                .andExpect(status().isOk());

        temporaryAlertService.runDailyExpiryScan();

        // UC-HOM-003 LC1: Cập nhật thông tin hộ và chủ hộ (SĐT 10 số + email)
        mockMvc.perform(put("/api/v1/hom/households/" + household2Id)
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "householdCode", "HH-B0501-01",
                                "startedOn", "2026-01-01",
                                "head", Map.of(
                                        "fullName", "Phạm Văn X",
                                        "dateOfBirth", "1980-01-01",
                                        "gender", "MALE",
                                        "nationalId", "001080007777",
                                        "phone", "0907776666",
                                        "email", "x.pv@bluemoon.vn")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentHeadPhone").value("0907776666"))
                .andExpect(jsonPath("$.data.currentHeadEmail").value("x.pv@bluemoon.vn"));
    }
}
