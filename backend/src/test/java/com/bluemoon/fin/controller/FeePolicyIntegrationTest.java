package com.bluemoon.fin.controller;

import com.bluemoon.BlueMoonApplication;
import com.bluemoon.aas.entity.UserAccount;
import com.bluemoon.aas.entity.UserRole;
import com.bluemoon.aas.entity.UserStatus;
import com.bluemoon.aas.repository.UserAccountRepository;
import com.bluemoon.aas.security.JwtTokenProvider;
import com.bluemoon.fin.entity.FeeType;
import com.bluemoon.fin.repository.FeeTypeRepository;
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

import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration Test – UC-FIN-002 (FeePolicy) & UC-FIN-001 (FeeType).
 */
@SpringBootTest(classes = BlueMoonApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Integration Tests – FIN FeePolicy & FeeType (WBS 3.2.2)")
class FeePolicyIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserAccountRepository userAccountRepository;
    @Autowired FeeTypeRepository feeTypeRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JwtTokenProvider jwtTokenProvider;

    private String adminToken;
    private String accountantToken;
    private String rmToken;
    private Long mgmtFeeTypeId;

    @BeforeEach
    void setUp() {
        UserAccount admin = ensureUser("fin_admin", UserRole.ADMIN);
        UserAccount acc = ensureUser("fin_acc", UserRole.ACCOUNTANT);
        UserAccount rm = ensureUser("fin_rm", UserRole.RESIDENT_MANAGER);

        adminToken = jwtTokenProvider.generateToken(admin.getId(), admin.getUsername(), "ADMIN", false);
        accountantToken = jwtTokenProvider.generateToken(acc.getId(), acc.getUsername(), "ACCOUNTANT", false);
        rmToken = jwtTokenProvider.generateToken(rm.getId(), rm.getUsername(), "RESIDENT_MANAGER", false);

        FeeType mgmt = feeTypeRepository.findByCode("MGMT").orElseThrow();
        mgmtFeeTypeId = mgmt.getId();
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
    @DisplayName("Luồng đầy đủ UC-FIN-002: tạo chính sách theo UnitType, chống chồng lấn, kết thúc bản cũ và tạo bản mới")
    void fullLifecycle_feePolicyVersioningAndRbac() throws Exception {
        // 1. ACCOUNTANT không được tạo FeePolicy (403); RESIDENT_MANAGER không được xem (403)
        mockMvc.perform(post("/api/v1/fin/fee-policies")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "feeTypeId", mgmtFeeTypeId,
                                "calculationMethod", "PER_AREA",
                                "unitPrice", 7000,
                                "billingCycle", "MONTHLY",
                                "effectiveFrom", "2026-01-01"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/fin/fee-policies")
                        .header("Authorization", "Bearer " + rmToken))
                .andExpect(status().isForbidden());

        // 2. ADMIN tạo chính sách v1 cho APARTMENT (7.000đ/m2, từ 2026-01-01)
        MvcResult v1Res = mockMvc.perform(post("/api/v1/fin/fee-policies")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "feeTypeId", mgmtFeeTypeId,
                                "calculationMethod", "PER_AREA",
                                "unitPrice", 7000.00,
                                "billingCycle", "MONTHLY",
                                "unitType", "APARTMENT",
                                "effectiveFrom", "2026-01-01"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.unitPrice").value(7000.00))
                .andReturn();

        long v1Id = objectMapper.readTree(v1Res.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // 3. ADMIN tạo chính sách song song cho KIOSK (khác UnitType → hợp lệ 201)
        mockMvc.perform(post("/api/v1/fin/fee-policies")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "feeTypeId", mgmtFeeTypeId,
                                "calculationMethod", "PER_AREA",
                                "unitPrice", 15000.00,
                                "billingCycle", "MONTHLY",
                                "unitType", "KIOSK",
                                "effectiveFrom", "2026-01-01"))))
                .andExpect(status().isCreated());

        // 4. Tạo chính sách chồng lấn cho APARTMENT khi v1 chưa kết thúc → 409 Conflict
        mockMvc.perform(post("/api/v1/fin/fee-policies")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "feeTypeId", mgmtFeeTypeId,
                                "calculationMethod", "PER_AREA",
                                "unitPrice", 8000.00,
                                "billingCycle", "MONTHLY",
                                "unitType", "APARTMENT",
                                "effectiveFrom", "2026-07-01"))))
                .andExpect(status().isConflict());

        // 5. Kết thúc hiệu lực v1 vào 2026-06-30 rồi tạo v2 từ 2026-07-01 → 201 Created, giữ cả 2 phiên bản
        mockMvc.perform(patch("/api/v1/fin/fee-policies/" + v1Id + "/end")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "effectiveTo", "2026-06-30",
                                "note", "Chốt đơn giá giai đoạn 1"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.effectiveTo").value("2026-06-30"));

        mockMvc.perform(post("/api/v1/fin/fee-policies")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "feeTypeId", mgmtFeeTypeId,
                                "calculationMethod", "PER_AREA",
                                "unitPrice", 8000.00,
                                "billingCycle", "MONTHLY",
                                "unitType", "APARTMENT",
                                "effectiveFrom", "2026-07-01"))))
                .andExpect(status().isCreated());

        // 6. ACCOUNTANT xem lịch sử chính sách của MGMT → có đủ 3 bản ghi (v1, v2 APARTMENT + KIOSK)
        mockMvc.perform(get("/api/v1/fin/fee-types/" + mgmtFeeTypeId + "/policies")
                        .header("Authorization", "Bearer " + accountantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(3)));
    }

    @Test
    @DisplayName("UC-FIN-001: ACCOUNTANT tạo loại khoản thu mới; ADMIN gọi POST bị từ chối 403")
    void feeType_rbacAndCreation() throws Exception {
        mockMvc.perform(post("/api/v1/fin/fee-types")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "code", "CLEAN",
                                "name", "Phí vệ sinh",
                                "category", "SERVICE",
                                "mandatory", true))))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/fin/fee-types")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "code", "CLEAN",
                                "name", "Phí vệ sinh chuyên đề",
                                "category", "SERVICE",
                                "mandatory", true))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.code").value("CLEAN"))
                .andExpect(jsonPath("$.data.notice").isNotEmpty());
    }
}
