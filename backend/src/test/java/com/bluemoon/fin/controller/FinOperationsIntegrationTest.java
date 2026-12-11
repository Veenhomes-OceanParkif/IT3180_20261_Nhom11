package com.bluemoon.fin.controller;

import com.bluemoon.BlueMoonApplication;
import com.bluemoon.aas.entity.UserAccount;
import com.bluemoon.aas.entity.UserRole;
import com.bluemoon.aas.entity.UserStatus;
import com.bluemoon.aas.repository.UserAccountRepository;
import com.bluemoon.aas.security.JwtTokenProvider;
import com.bluemoon.common.integration.FinanceDebtCheckProvider;
import com.fasterxml.jackson.databind.JsonNode;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration Test – Luồng nghiệp vụ đầu-cuối UC-FIN-001..007 & tích hợp HOM/REP.
 */
@SpringBootTest(classes = BlueMoonApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Integration Tests – FIN Operations (UC-FIN-003..007 & HOM/REP Hooks)")
class FinOperationsIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserAccountRepository userAccountRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JwtTokenProvider jwtTokenProvider;
    @Autowired FinanceDebtCheckProvider financeDebtCheckProvider;

    private String adminToken;
    private String accountantToken;
    private String rmToken;

    @BeforeEach
    void setUp() {
        UserAccount admin = ensureUser("fin_ops_admin", UserRole.ADMIN);
        UserAccount acc = ensureUser("fin_ops_acc", UserRole.ACCOUNTANT);
        UserAccount rm = ensureUser("fin_ops_rm", UserRole.RESIDENT_MANAGER);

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
    @DisplayName("Luồng đầu-cuối UC-FIN-001..007: Loại phí -> Policy -> Kỳ thu -> Sinh nghĩa vụ -> Thanh toán/Vượt/Hủy VOIDED -> Công nợ & HOM/REP")
    void fullFinSprint2Lifecycle() throws Exception {
        // 1. Tạo căn hộ B1001 (80.00 m2) và hộ HH-B1001 (HOM)
        MvcResult unitRes = mockMvc.perform(post("/api/v1/hom/units")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "unitCode", "B1001",
                                "unitType", "APARTMENT",
                                "floorNumber", 10,
                                "areaM2", 80.00))))
                .andExpect(status().isCreated())
                .andReturn();
        long unitId = objectMapper.readTree(unitRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        MvcResult hhRes = mockMvc.perform(post("/api/v1/hom/households")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "unitId", unitId,
                                "householdCode", "HH-B1001",
                                "startedOn", "2026-01-01",
                                "head", Map.of(
                                        "fullName", "Nguyễn Văn Bình",
                                        "dateOfBirth", "1990-05-10",
                                        "gender", "MALE",
                                        "nationalId", "001090112233",
                                        "phone", "0909112233")))))
                .andExpect(status().isCreated())
                .andReturn();
        long householdId = objectMapper.readTree(hhRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        // 2. ACCOUNTANT tạo loại khoản thu (UC-FIN-001) & ADMIN cấu hình FeePolicy 7000 đ/m2 (UC-FIN-002)
        MvcResult ftRes = mockMvc.perform(post("/api/v1/fin/fee-types")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "code", "MGMT_S2",
                                "name", "Phí quản lý Sprint 2",
                                "category", "MANAGEMENT",
                                "mandatory", true))))
                .andExpect(status().isCreated())
                .andReturn();
        long feeTypeId = objectMapper.readTree(ftRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/fin/fee-policies")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "feeTypeId", feeTypeId,
                                "calculationMethod", "PER_AREA",
                                "unitPrice", new BigDecimal("7000.00"),
                                "billingCycle", "MONTHLY",
                                "effectiveFrom", "2026-01-01"))))
                .andExpect(status().isCreated());

        // 3. RBAC: ADMIN không được tạo kỳ thu (403)
        mockMvc.perform(post("/api/v1/fin/collection-periods")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "feeTypeId", feeTypeId,
                                "code", "MGMT-S2-2026-11",
                                "name", "Phí quản lý T11/2026",
                                "startDate", "2026-11-01",
                                "endDate", "2026-11-30",
                                "dueDate", "2026-12-10",
                                "openImmediately", true))))
                .andExpect(status().isForbidden());

        // ACCOUNTANT tạo kỳ thu OPEN (UC-FIN-003)
        MvcResult periodRes = mockMvc.perform(post("/api/v1/fin/collection-periods")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "feeTypeId", feeTypeId,
                                "code", "MGMT-S2-2026-11",
                                "name", "Phí quản lý T11/2026",
                                "startDate", "2026-11-01",
                                "endDate", "2026-11-30",
                                "dueDate", "2026-12-10",
                                "openImmediately", true))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("OPEN"))
                .andReturn();
        long periodId = objectMapper.readTree(periodRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        // 4. Xem trước & Sinh nghĩa vụ thu (UC-FIN-004): 80 * 7000 = 560,000
        mockMvc.perform(get("/api/v1/fin/collection-periods/" + periodId + "/charges/preview")
                        .header("Authorization", "Bearer " + accountantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.toGenerateCount").isNumber());

        mockMvc.perform(post("/api/v1/fin/collection-periods/" + periodId + "/charges/generate")
                        .header("Authorization", "Bearer " + accountantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.generatedCount").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)));

        // Gọi lại lần 2 -> idempotent, generatedCount = 0
        mockMvc.perform(post("/api/v1/fin/collection-periods/" + periodId + "/charges/generate")
                        .header("Authorization", "Bearer " + accountantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.generatedCount").value(0));

        // Lấy charge của hộ HH-B1001
        MvcResult chargesRes = mockMvc.perform(get("/api/v1/fin/charges")
                        .header("Authorization", "Bearer " + accountantToken)
                        .param("collectionPeriodId", String.valueOf(periodId))
                        .param("householdId", String.valueOf(householdId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].amountDue").value(560000.0))
                .andExpect(jsonPath("$.data.content[0].status").value("UNPAID"))
                .andReturn();
        long chargeId = objectMapper.readTree(chargesRes.getResponse().getContentAsString())
                .path("data").path("content").get(0).path("id").asLong();

        // Kiểm tra hook HOM: hộ đang có nợ, căn hộ đã phát sinh charge
        assertThat(financeDebtCheckProvider.hasUnpaidDebt(householdId)).isTrue();
        assertThat(financeDebtCheckProvider.hasUnitCharges(unitId)).isTrue();

        // 5. UC-FIN-005: Thanh toán lần 1 (tiền mặt 300,000 -> PARTIAL)
        mockMvc.perform(post("/api/v1/fin/payments")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "householdChargeId", chargeId,
                                "amountReceived", 300000,
                                "paymentMethod", "CASH",
                                "payerName", "Nguyễn Văn Bình"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("POSTED"))
                .andExpect(jsonPath("$.data.amountApplied").value(300000.0))
                .andExpect(jsonPath("$.data.chargeStatus").value("PARTIAL"))
                .andExpect(jsonPath("$.data.chargeRemainingAmount").value(260000.0));

        // Thanh toán lần 2 (chuyển khoản vượt 300,000 -> áp dụng 260,000, vượt 40,000, PAID)
        MvcResult pay2Res = mockMvc.perform(post("/api/v1/fin/payments")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "householdChargeId", chargeId,
                                "amountReceived", 300000,
                                "paymentMethod", "BANK_TRANSFER",
                                "referenceNo", "FT-S2-20261115-001",
                                "payerName", "Nguyễn Văn Bình"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.amountApplied").value(260000.0))
                .andExpect(jsonPath("$.data.overpaidAmount").value(40000.0))
                .andExpect(jsonPath("$.data.chargeStatus").value("PAID"))
                .andReturn();
        long payment2Id = objectMapper.readTree(pay2Res.getResponse().getContentAsString()).path("data").path("id").asLong();

        // Trùng số tham chiếu ngân hàng -> 409 Conflict
        mockMvc.perform(post("/api/v1/fin/payments")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "householdChargeId", chargeId,
                                "amountReceived", 50000,
                                "paymentMethod", "BANK_TRANSFER",
                                "referenceNo", "FT-S2-20261115-001",
                                "confirmOverpayment", true))))
                .andExpect(status().isConflict());

        assertThat(financeDebtCheckProvider.hasUnpaidDebt(householdId)).isFalse();

        // 6. UC-FIN-006: Hủy giao dịch lần 2 (VOIDED) -> quay về PARTIAL, còn nợ 260,000
        mockMvc.perform(post("/api/v1/fin/payments/" + payment2Id + "/void")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", "Ghi nhầm giao dịch ngân hàng"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("VOIDED"))
                .andExpect(jsonPath("$.data.chargeStatus").value("PARTIAL"))
                .andExpect(jsonPath("$.data.chargeAmountPaid").value(300000.0))
                .andExpect(jsonPath("$.data.chargeRemainingAmount").value(260000.0));

        // 7. UC-FIN-007: Tra cứu tổng hợp công nợ & lịch sử giao dịch (gồm cả VOIDED) + REP Unified Search
        mockMvc.perform(get("/api/v1/fin/debts/summary")
                        .header("Authorization", "Bearer " + accountantToken)
                        .param("householdId", String.valueOf(householdId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalAmountDue").value(560000.0))
                .andExpect(jsonPath("$.data.totalAmountPaid").value(300000.0))
                .andExpect(jsonPath("$.data.totalRemainingAmount").value(260000.0));

        MvcResult histRes = mockMvc.perform(get("/api/v1/fin/debts/charges/" + chargeId + "/history")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode txList = objectMapper.readTree(histRes.getResponse().getContentAsString()).path("data").path("transactions");
        assertThat(txList).hasSize(2);

        // Kiểm tra tích hợp REP Unified Search lấy đúng công nợ thật từ FIN
        mockMvc.perform(get("/api/v1/rep/unified-search")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("query", "B1001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.finance.dataAvailable").value(true))
                .andExpect(jsonPath("$.data.finance.totalOutstandingDebt").value(260000.0));

        // Đóng kỳ thu (CLOSED)
        mockMvc.perform(post("/api/v1/fin/collection-periods/" + periodId + "/close")
                        .header("Authorization", "Bearer " + accountantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CLOSED"));
    }
}
