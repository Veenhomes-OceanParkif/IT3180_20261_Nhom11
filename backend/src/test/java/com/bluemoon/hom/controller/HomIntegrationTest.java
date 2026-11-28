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
    @DisplayName("Security – Chưa đăng nhập gọi API HOM → 401; ACCOUNTANT gọi POST bị chặn 403")
    void security_unauthenticatedAndRbac() throws Exception {
        mockMvc.perform(get("/api/v1/hom/units"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/hom/units")
                        .header("Authorization", "Bearer " + accToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "unitCode", "B0101",
                                "unitType", "APARTMENT",
                                "floorNumber", 1,
                                "areaM2", 65.00))))
                .andExpect(status().isForbidden());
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
    @DisplayName("UC-HOM-003 & NFR-SEC-004 – Tạo hộ gia đình kèm chủ hộ; mã hóa CCCD; chặn tạo hộ ACTIVE thứ 2 và chặn xóa Unit")
    void household_createAndConstraints() throws Exception {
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
                .andReturn();

        JsonNode data = objectMapper.readTree(res.getResponse().getContentAsString()).path("data");
        household1Id = data.path("id").asLong();
        headResidentId = data.path("currentHeadResidentId").asLong();

        // NFR-SEC-004: DB không lưu CCCD plaintext
        Resident headEntity = residentRepository.findById(headResidentId).orElseThrow();
        assertThat(headEntity.getNationalIdLast4()).isEqualTo("1234");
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
                                        "nationalId", "001090009999")))))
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
                                "relationshipToHead", "Chồng",
                                "residenceType", "PERMANENT",
                                "joinedOn", "2025-03-01"))))
                .andExpect(status().isCreated())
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
                                "residenceType", "PERMANENT",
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
                                "residenceType", "PERMANENT"))))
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

        // Ghi nhận ngày về thực tế → trả residenceType về PERMANENT
        mockMvc.perform(put("/api/v1/hom/temporary-absences/" + tempAbsId)
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("actualEndDate", "2027-02-15"))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/hom/memberships/" + spouseMembershipId + "/temporary-records")
                        .header("Authorization", "Bearer " + rmToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentResidenceType").value("PERMANENT"));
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
                                        "nationalId", "001080007777")))))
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

        // Lê Văn D (đang là chủ hộ) chuyển đi mà không truyền newHeadResidentId khi còn con → 409
        mockMvc.perform(post("/api/v1/hom/residents/" + spouseResidentId + "/lifecycle")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "targetStatus", "MOVED_OUT",
                                "effectiveDate", "2026-11-15"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("chủ hộ")));

        // Chuyển đi kèm bàn giao chủ hộ cho con, sau đó con chuyển đi
        mockMvc.perform(post("/api/v1/hom/residents/" + spouseResidentId + "/lifecycle")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "targetStatus", "MOVED_OUT",
                                "effectiveDate", "2026-11-15",
                                "newHeadResidentId", childResidentId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.lifecycleStatus").value("MOVED_OUT"));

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
}
