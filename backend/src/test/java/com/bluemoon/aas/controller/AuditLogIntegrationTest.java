package com.bluemoon.aas.controller;

import com.bluemoon.BlueMoonApplication;
import com.bluemoon.aas.entity.UserAccount;
import com.bluemoon.aas.entity.UserRole;
import com.bluemoon.aas.entity.UserStatus;
import com.bluemoon.aas.repository.UserAccountRepository;
import com.bluemoon.aas.security.JwtTokenProvider;
import com.bluemoon.common.audit.AuditActionType;
import com.bluemoon.common.audit.AuditLogRequest;
import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.audit.AuditTargetType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration Test – UC-AAS-004: Tra cứu, lọc & xuất Excel Nhật ký thao tác (WBS 3.1.1).
 */
@SpringBootTest(classes = BlueMoonApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Integration Tests – UC-AAS-004 Audit Log Search & Export")
class AuditLogIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired UserAccountRepository userAccountRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JwtTokenProvider jwtTokenProvider;
    @Autowired AuditLogger auditLogger;

    private String adminToken;
    private String accountantToken;

    @BeforeEach
    void setUp() {
        UserAccount admin = ensureUser("audit_admin", UserRole.ADMIN);
        UserAccount accountant = ensureUser("audit_acc", UserRole.ACCOUNTANT);
        adminToken = jwtTokenProvider.generateToken(admin.getId(), admin.getUsername(), admin.getRole().name(), false);
        accountantToken = jwtTokenProvider.generateToken(accountant.getId(), accountant.getUsername(), accountant.getRole().name(), false);

        auditLogger.log(AuditLogRequest.builder()
                .actorId(admin.getId())
                .actorUsername(admin.getUsername())
                .actorRole("ADMIN")
                .actionType(AuditActionType.LOGIN)
                .targetType(AuditTargetType.SYSTEM)
                .details("Kiểm thử tra cứu audit log")
                .clientIp("127.0.0.1")
                .build());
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
    @DisplayName("ADMIN lọc nhật ký theo actorUsername, actionType, khoảng thời gian và xem chi tiết")
    void searchAndDetail_asAdmin_success() throws Exception {
        String today = LocalDate.now().toString();
        MvcResult res = mockMvc.perform(get("/api/v1/admin/audit-logs")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("fromDate", today)
                        .param("toDate", today)
                        .param("actorUsername", "audit_admin")
                        .param("actionType", "LOGIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isNotEmpty())
                .andReturn();

        long firstId = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(res.getResponse().getContentAsString())
                .path("data").path("content").get(0).path("id").asLong();

        mockMvc.perform(get("/api/v1/admin/audit-logs/" + firstId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(firstId))
                .andExpect(jsonPath("$.data.actorUsername").value("audit_admin"));
    }

    @Test
    @DisplayName("Từ ngày sau Đến ngày → trả 400 Bad Request (UC-AAS-004 bước 3.1)")
    void search_invalidDateRange_badRequest() throws Exception {
        mockMvc.perform(get("/api/v1/admin/audit-logs")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("fromDate", "2026-12-31")
                        .param("toDate", "2026-01-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("Không phải ADMIN gọi tra cứu Audit Log → 403 Forbidden và ghi ACCESS_DENIED")
    void search_nonAdmin_forbidden() throws Exception {
        mockMvc.perform(get("/api/v1/admin/audit-logs")
                        .header("Authorization", "Bearer " + accountantToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/admin/audit-logs")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("actorUsername", "audit_acc")
                        .param("actionType", "ACCESS_DENIED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").isNotEmpty());
    }

    @Test
    @DisplayName("Xuất Excel Audit Log → trả tệp .xlsx hợp lệ và tự ghi nhận AUDIT_LOG_EXPORTED")
    void exportExcel_asAdmin_recordsExportAudit() throws Exception {
        MvcResult exp = mockMvc.perform(get("/api/v1/admin/audit-logs/export")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("actorUsername", "audit_admin"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"audit-logs.xlsx\""))
                .andReturn();

        byte[] bytes = exp.getResponse().getContentAsByteArray();
        assertThat(bytes.length).isGreaterThan(100);
        // Header ZIP/OOXML PK\x03\x04
        assertThat(bytes[0]).isEqualTo((byte) 'P');
        assertThat(bytes[1]).isEqualTo((byte) 'K');

        mockMvc.perform(get("/api/v1/admin/audit-logs")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("actionType", AuditActionType.AUDIT_LOG_EXPORTED))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").isNotEmpty());
    }

    @Test
    @DisplayName("Audit Log bất biến: không hỗ trợ DELETE / PUT (BR-AAS-006)")
    void auditLog_isImmutable() throws Exception {
        mockMvc.perform(delete("/api/v1/admin/audit-logs/1")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isMethodNotAllowed());
    }
}
