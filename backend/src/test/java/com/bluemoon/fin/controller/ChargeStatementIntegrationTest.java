package com.bluemoon.fin.controller;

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
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration Test – UC-FIN-008 Lập bảng kê / thông báo thu phí (xem trước, xuất PDF/Excel, RBAC, kỳ chưa sinh nghĩa vụ).
 */
@SpringBootTest(classes = BlueMoonApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Integration Tests – FIN Statement (UC-FIN-008)")
class ChargeStatementIntegrationTest {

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
        adminToken = token("stmt_admin", UserRole.ADMIN);
        accountantToken = token("stmt_acc", UserRole.ACCOUNTANT);
        rmToken = token("stmt_rm", UserRole.RESIDENT_MANAGER);
    }

    private String token(String username, UserRole role) {
        UserAccount u = userAccountRepository.findByUsername(username).orElseGet(() ->
                userAccountRepository.save(UserAccount.builder()
                        .username(username).passwordHash(passwordEncoder.encode("Pass@1234"))
                        .fullName("User " + username).role(role).status(UserStatus.ACTIVE)
                        .mustChangePassword(false).failedLoginCount(0).build()));
        return jwtTokenProvider.generateToken(u.getId(), u.getUsername(), role.name(), false);
    }

    private long postId(String url, String tok, Map<String, ?> body) throws Exception {
        MvcResult r = mockMvc.perform(post(url).header("Authorization", "Bearer " + tok)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)))
                .andExpect(status().is2xxSuccessful()).andReturn();
        return objectMapper.readTree(r.getResponse().getContentAsString()).path("data").path("id").asLong();
    }

    @Test
    @DisplayName("Luồng: sinh nghĩa vụ -> xem trước bảng kê -> xuất PDF/Excel; RM bị 403; kỳ chưa sinh bị 400")
    void statementLifecycle() throws Exception {
        long unitId = postId("/api/v1/hom/units", rmToken, Map.of(
                "unitCode", "C2001", "unitType", "APARTMENT", "floorNumber", 20, "areaM2", 80.00));
        long householdId = postId("/api/v1/hom/households", rmToken, Map.of(
                "unitId", unitId, "householdCode", "HH-C2001", "startedOn", "2026-01-01",
                "head", Map.of("fullName", "Trần Thị Cúc", "dateOfBirth", "1988-05-12", "gender", "FEMALE",
                        "nationalId", "001088445566", "phone", "0912445566")));

        long feeTypeId = postId("/api/v1/fin/fee-types", accountantToken, Map.of(
                "code", "MGMT_STMT", "name", "Phí quản lý (bảng kê)", "category", "MANAGEMENT", "mandatory", true));
        postId("/api/v1/fin/fee-policies", adminToken, Map.of(
                "feeTypeId", feeTypeId, "calculationMethod", "PER_AREA", "unitPrice", new BigDecimal("7000.00"),
                "billingCycle", "MONTHLY", "effectiveFrom", "2026-01-01"));
        long periodId = postId("/api/v1/fin/collection-periods", accountantToken, Map.of(
                "feeTypeId", feeTypeId, "code", "STMT-2026-11", "name", "Phí quản lý T11/2026",
                "startDate", "2026-11-01", "endDate", "2026-11-30", "dueDate", "2026-12-10", "openImmediately", true));

        // 2.1 – kỳ chưa sinh nghĩa vụ → 400
        mockMvc.perform(get("/api/v1/fin/statements/preview").header("Authorization", "Bearer " + accountantToken)
                        .param("collectionPeriodId", String.valueOf(periodId)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/fin/collection-periods/" + periodId + "/charges/generate")
                        .header("Authorization", "Bearer " + accountantToken))
                .andExpect(status().isOk());

        // Xem trước: hộ HH-C2001 có công thức 80,00 m² × 7.000 = 560.000
        mockMvc.perform(get("/api/v1/fin/statements/preview").header("Authorization", "Bearer " + accountantToken)
                        .param("collectionPeriodId", String.valueOf(periodId))
                        .param("householdIds", String.valueOf(householdId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.householdCount").value(1))
                .andExpect(jsonPath("$.data.statements[0].unitCode").value("C2001"))
                .andExpect(jsonPath("$.data.statements[0].lines[0].formula").value("80,00 m² × 7.000 = 560.000"))
                .andExpect(jsonPath("$.data.totalRemaining").value(560000.0));

        // Xuất PDF thông báo
        MvcResult pdf = mockMvc.perform(get("/api/v1/fin/statements/export").header("Authorization", "Bearer " + accountantToken)
                        .param("collectionPeriodId", String.valueOf(periodId))
                        .param("householdIds", String.valueOf(householdId))
                        .param("format", "PDF").param("mode", "NOTICE"))
                .andExpect(status().isOk()).andReturn();
        assertThat(new String(pdf.getResponse().getContentAsByteArray(), 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        assertThat(pdf.getResponse().getContentType()).isEqualTo("application/pdf");

        // Xuất Excel tổng hợp toàn kỳ
        MvcResult xlsx = mockMvc.perform(get("/api/v1/fin/statements/export").header("Authorization", "Bearer " + accountantToken)
                        .param("collectionPeriodId", String.valueOf(periodId))
                        .param("format", "EXCEL").param("mode", "SUMMARY"))
                .andExpect(status().isOk()).andReturn();
        byte[] x = xlsx.getResponse().getContentAsByteArray();
        assertThat(x[0]).isEqualTo((byte) 'P');
        assertThat(x[1]).isEqualTo((byte) 'K');

        // RBAC: RESIDENT_MANAGER → 403
        mockMvc.perform(get("/api/v1/fin/statements/preview").header("Authorization", "Bearer " + rmToken)
                        .param("collectionPeriodId", String.valueOf(periodId)))
                .andExpect(status().isForbidden());
        // Chưa đăng nhập → 401
        mockMvc.perform(get("/api/v1/fin/statements/preview").param("collectionPeriodId", String.valueOf(periodId)))
                .andExpect(status().isUnauthorized());
    }
}
