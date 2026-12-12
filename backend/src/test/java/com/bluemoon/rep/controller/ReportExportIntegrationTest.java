package com.bluemoon.rep.controller;

import com.bluemoon.BlueMoonApplication;
import com.bluemoon.aas.entity.UserAccount;
import com.bluemoon.aas.entity.UserRole;
import com.bluemoon.aas.entity.UserStatus;
import com.bluemoon.aas.repository.UserAccountRepository;
import com.bluemoon.aas.security.JwtTokenProvider;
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

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Integration Test – UC-REP-004 Xuất dữ liệu báo cáo theo biểu mẫu. */
@SpringBootTest(classes = BlueMoonApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Integration Tests – REP Export (UC-REP-004)")
class ReportExportIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired UserAccountRepository userAccountRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JwtTokenProvider jwtTokenProvider;

    private String accountantToken;
    private String rmToken;

    @BeforeEach
    void setUp() {
        accountantToken = token("exp_acc", UserRole.ACCOUNTANT);
        rmToken = token("exp_rm", UserRole.RESIDENT_MANAGER);
    }

    private String token(String username, UserRole role) {
        UserAccount u = userAccountRepository.findByUsername(username).orElseGet(() ->
                userAccountRepository.save(UserAccount.builder()
                        .username(username).passwordHash(passwordEncoder.encode("Pass@1234"))
                        .fullName("User " + username).role(role).status(UserStatus.ACTIVE)
                        .mustChangePassword(false).failedLoginCount(0).build()));
        return jwtTokenProvider.generateToken(u.getId(), u.getUsername(), role.name(), false);
    }

    @Test
    @DisplayName("Catalog: kế toán thấy báo cáo thống kê thu phí kèm biểu mẫu, cán bộ cư dân không thấy")
    void catalogByRole() throws Exception {
        mockMvc.perform(get("/api/v1/rep/exports/catalog").header("Authorization", "Bearer " + accountantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.type=='FEE_STATISTICS')].templates[*].code").exists());
        mockMvc.perform(get("/api/v1/rep/exports/catalog").header("Authorization", "Bearer " + rmToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.type=='FEE_STATISTICS')]").isEmpty());
    }

    @Test
    @DisplayName("Xuất PDF và Excel thống kê thu phí (mẫu chung và mẫu FEE_DEBT)")
    void exportPdfAndExcel() throws Exception {
        MvcResult pdf = mockMvc.perform(get("/api/v1/rep/exports").header("Authorization", "Bearer " + accountantToken)
                        .param("reportType", "FEE_STATISTICS").param("templateCode", "FEE_DEBT").param("format", "PDF"))
                .andExpect(status().isOk()).andReturn();
        assertThat(pdf.getResponse().getContentType()).isEqualTo("application/pdf");
        assertThat(new String(pdf.getResponse().getContentAsByteArray(), 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        assertThat(pdf.getResponse().getHeader("X-Report-Notice")).isNull();

        MvcResult xlsx = mockMvc.perform(get("/api/v1/rep/exports").header("Authorization", "Bearer " + accountantToken)
                        .param("reportType", "FEE_STATISTICS").param("format", "EXCEL"))
                .andExpect(status().isOk()).andReturn();
        assertThat(xlsx.getResponse().getContentAsByteArray()[0]).isEqualTo((byte) 'P');
    }

    @Test
    @DisplayName("Biểu mẫu chưa cấu hình → vẫn xuất bằng mẫu chung kèm header thông báo")
    void unknownTemplateFallsBack() throws Exception {
        MvcResult r = mockMvc.perform(get("/api/v1/rep/exports").header("Authorization", "Bearer " + accountantToken)
                        .param("reportType", "FEE_STATISTICS").param("templateCode", "NOPE").param("format", "PDF"))
                .andExpect(status().isOk()).andReturn();
        assertThat(r.getResponse().getHeader("X-Report-Notice")).isNotBlank();
    }

    @Test
    @DisplayName("RBAC: cán bộ cư dân xuất báo cáo thu phí → 403; loại lạ → 400; chưa đăng nhập → 401")
    void rbacAndValidation() throws Exception {
        mockMvc.perform(get("/api/v1/rep/exports").header("Authorization", "Bearer " + rmToken)
                        .param("reportType", "FEE_STATISTICS").param("format", "PDF"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/rep/exports").header("Authorization", "Bearer " + accountantToken)
                        .param("reportType", "KHONG_CO").param("format", "PDF"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/rep/exports").param("reportType", "FEE_STATISTICS").param("format", "PDF"))
                .andExpect(status().isUnauthorized());
    }
}
