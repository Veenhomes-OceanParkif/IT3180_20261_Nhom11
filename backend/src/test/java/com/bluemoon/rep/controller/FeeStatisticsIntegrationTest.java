package com.bluemoon.rep.controller;

import com.bluemoon.BlueMoonApplication;
import com.bluemoon.aas.entity.UserAccount;
import com.bluemoon.aas.entity.UserRole;
import com.bluemoon.aas.entity.UserStatus;
import com.bluemoon.aas.repository.UserAccountRepository;
import com.bluemoon.aas.security.JwtTokenProvider;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration Test – UC-REP-001: Thống kê thu phí cơ bản (Sprint 2).
 */
@SpringBootTest(classes = BlueMoonApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Integration Tests – REP Fee Statistics (UC-REP-001)")
class FeeStatisticsIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserAccountRepository userAccountRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JwtTokenProvider jwtTokenProvider;

    private String adminToken;
    private String accountantToken;
    private String rmToken;

    @BeforeEach
    void setUp() {
        UserAccount admin = ensureUser("rep01_admin", UserRole.ADMIN);
        UserAccount acc = ensureUser("rep01_acc", UserRole.ACCOUNTANT);
        UserAccount rm = ensureUser("rep01_rm", UserRole.RESIDENT_MANAGER);

        adminToken = jwtTokenProvider.generateToken(admin.getId(), admin.getUsername(), "ADMIN", false);
        accountantToken = jwtTokenProvider.generateToken(acc.getId(), acc.getUsername(), "ACCOUNTANT", false);
        rmToken = jwtTokenProvider.generateToken(rm.getId(), rm.getUsername(), "RESIDENT_MANAGER", false);
    }

    private UserAccount ensureUser(String username, UserRole role) {
        return userAccountRepository.findByUsername(username).orElseGet(() ->
                userAccountRepository.save(UserAccount.builder()
                        .username(username)
                        .passwordHash(passwordEncoder.encode("Pass@1234"))
                        .fullName("User " + username)
                        .role(role)
                        .status(UserStatus.ACTIVE)
                        .mustChangePassword(false)
                        .failedLoginCount(0)
                        .build()));
    }

    @Test
    @DisplayName("UC-REP-001: Thống kê thu phí, lọc theo trạng thái, xuất CSV (ghi Audit) và phân quyền RBAC")
    void feeStatistics_endToEnd() throws Exception {
        // 1. Tạo căn hộ R2001 và hộ HH-R2001
        MvcResult unitRes = mockMvc.perform(post("/api/v1/hom/units")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "unitCode", "R2001",
                                "unitType", "APARTMENT",
                                "floorNumber", 20,
                                "areaM2", 100.00))))
                .andExpect(status().isCreated())
                .andReturn();
        long unitId = objectMapper.readTree(unitRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        MvcResult hhRes = mockMvc.perform(post("/api/v1/hom/households")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "unitId", unitId,
                                "householdCode", "HH-R2001",
                                "startedOn", "2026-01-01",
                                "head", Map.of(
                                        "fullName", "Trần Thị Minh",
                                        "dateOfBirth", "1992-03-15",
                                        "gender", "FEMALE",
                                        "nationalId", "001092445566",
                                        "phone", "0912334455")))))
                .andExpect(status().isCreated())
                .andReturn();
        long householdId = objectMapper.readTree(hhRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        // 2. Tạo loại phí, chính sách và kỳ thu OPEN, sinh nghĩa vụ, thu 50%
        MvcResult ftRes = mockMvc.perform(post("/api/v1/fin/fee-types")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "code", "SVC_REP01",
                                "name", "Phí dịch vụ REP01",
                                "category", "SERVICE",
                                "mandatory", true))))
                .andExpect(status().isCreated())
                .andReturn();
        long feeTypeId = objectMapper.readTree(ftRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/fin/fee-policies")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "feeTypeId", feeTypeId,
                                "calculationMethod", "FIXED_PER_HOUSEHOLD",
                                "unitPrice", new BigDecimal("500000.00"),
                                "billingCycle", "MONTHLY",
                                "effectiveFrom", "2026-01-01"))))
                .andExpect(status().isCreated());

        MvcResult periodRes = mockMvc.perform(post("/api/v1/fin/collection-periods")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "feeTypeId", feeTypeId,
                                "code", "SVC-REP01-2026-11",
                                "name", "Phí dịch vụ T11/2026",
                                "startDate", "2026-11-01",
                                "endDate", "2026-11-30",
                                "dueDate", "2026-12-10",
                                "openImmediately", true))))
                .andExpect(status().isCreated())
                .andReturn();
        long periodId = objectMapper.readTree(periodRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/fin/collection-periods/" + periodId + "/charges/generate")
                        .header("Authorization", "Bearer " + accountantToken))
                .andExpect(status().isOk());

        MvcResult chargeRes = mockMvc.perform(get("/api/v1/fin/charges")
                        .header("Authorization", "Bearer " + accountantToken)
                        .param("collectionPeriodId", String.valueOf(periodId))
                        .param("householdId", String.valueOf(householdId)))
                .andExpect(status().isOk())
                .andReturn();
        long chargeId = objectMapper.readTree(chargeRes.getResponse().getContentAsString())
                .path("data").path("content").get(0).path("id").asLong();

        mockMvc.perform(post("/api/v1/fin/payments")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "householdChargeId", chargeId,
                                "amountReceived", 250000,
                                "paymentMethod", "CASH"))))
                .andExpect(status().isCreated());

        // 3. RESIDENT_MANAGER bị từ chối 403
        mockMvc.perform(get("/api/v1/rep/fee-statistics")
                        .header("Authorization", "Bearer " + rmToken)
                        .param("collectionPeriodId", String.valueOf(periodId)))
                .andExpect(status().isForbidden());

        // 4. ACCOUNTANT & ADMIN xem thống kê thu phí
        mockMvc.perform(get("/api/v1/rep/fee-statistics")
                        .header("Authorization", "Bearer " + accountantToken)
                        .param("collectionPeriodId", String.valueOf(periodId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.collectionPeriodCode").value("SVC-REP01-2026-11"))
                .andExpect(jsonPath("$.data.partialHouseholds").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.totalAmountPaid").value(250000.0))
                .andExpect(jsonPath("$.data.byFeeType[0].feeTypeCode").value("SVC_REP01"));

        // Lọc nhóm PARTIAL
        mockMvc.perform(get("/api/v1/rep/fee-statistics")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("collectionPeriodId", String.valueOf(periodId))
                        .param("status", "PARTIAL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.households[0].householdCode").value("HH-R2001"));

        // 5. Xuất CSV (UC-REP-001 LC1 & BR-REP-002)
        MvcResult exportRes = mockMvc.perform(get("/api/v1/rep/fee-statistics/export")
                        .header("Authorization", "Bearer " + accountantToken)
                        .param("collectionPeriodId", String.valueOf(periodId)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("thong-ke-thu-phi-" + periodId + ".csv")))
                .andReturn();
        assertThat(exportRes.getResponse().getContentAsString()).contains("HH-R2001");
    }
}
