package com.bluemoon.aas.controller;

import com.bluemoon.BlueMoonApplication;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration Test – Auth & Account APIs
 * WBS 2.3.3 – Full AC coverage for Sprint 1
 *
 * Sử dụng H2 in-memory với Flyway migration (test profile)
 */
@SpringBootTest(classes = BlueMoonApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("Integration Tests – AAS Sprint 1 (US-AAS-001, US-AAS-002)")
class AasIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    // Shared state across ordered tests
    static String adminToken;
    static String accountantToken;
    static Long accountantId;

    // ================================================================
    // US-AAS-001-AC01: Đăng nhập đúng → JWT
    // ================================================================

    @Test
    @Order(1)
    @DisplayName("AC01 – POST /auth/login với admin mặc định → JWT hợp lệ")
    void login_defaultAdmin_success() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                        "username", "admin",
                        "password", "Admin@12345"
                ))))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.user.role").value("ADMIN"))
                .andExpect(jsonPath("$.data.user.mustChangePassword").value(true))
                .andReturn();

        String body = result.getResponse().getContentAsString();
        adminToken = objectMapper.readTree(body).path("data").path("accessToken").asText();
        assertThat(adminToken).isNotBlank();
    }

    // ================================================================
    // US-AAS-001-AC04: Phải đổi mật khẩu trước khi dùng API khác
    // ================================================================

    @Test
    @Order(2)
    @DisplayName("AC04 – Admin mustChangePassword=true → GET /admin/accounts bị chặn 403")
    void mustChangePassword_blocksOtherApis() throws Exception {
        mockMvc.perform(get("/api/v1/admin/accounts")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("đổi mật khẩu")));
    }

    @Test
    @Order(3)
    @DisplayName("AC04 – Admin đổi mật khẩu → mustChangePassword=false, JWT mới")
    void changePassword_admin_success() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/me/change-password")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + adminToken)
                .content(objectMapper.writeValueAsString(Map.of(
                        "currentPassword", "Admin@12345",
                        "newPassword", "Admin@NewPass!1",
                        "confirmNewPassword", "Admin@NewPass!1"
                ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.user.mustChangePassword").value(false))
                .andReturn();

        String body = result.getResponse().getContentAsString();
        adminToken = objectMapper.readTree(body).path("data").path("accessToken").asText();
        assertThat(adminToken).isNotBlank();
    }

    // ================================================================
    // US-AAS-002-AC01: ADMIN tạo tài khoản
    // ================================================================

    @Test
    @Order(4)
    @DisplayName("AC01 – ADMIN tạo tài khoản ACCOUNTANT thành công")
    void createAccount_accountant_success() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/admin/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + adminToken)
                .content(objectMapper.writeValueAsString(Map.of(
                        "username", "accountant1",
                        "fullName", "Kế toán Nguyễn Văn A",
                        "role", "ACCOUNTANT",
                        "temporaryPassword", "Temp@12345"
                ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.username").value("accountant1"))
                .andExpect(jsonPath("$.data.mustChangePassword").value(true))
                .andReturn();

        String body = result.getResponse().getContentAsString();
        accountantId = objectMapper.readTree(body).path("data").path("id").asLong();
        assertThat(accountantId).isGreaterThan(0);
    }

    @Test
    @Order(5)
    @DisplayName("AC01 – Tạo tài khoản trùng username → 409 Conflict")
    void createAccount_duplicateUsername_conflict() throws Exception {
        mockMvc.perform(post("/api/v1/admin/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + adminToken)
                .content(objectMapper.writeValueAsString(Map.of(
                        "username", "accountant1",
                        "fullName", "Duplicate",
                        "role", "ACCOUNTANT",
                        "temporaryPassword", "Temp@12345"
                ))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("đã tồn tại")));
    }

    // ================================================================
    // US-AAS-002-AC02: RBAC – phân quyền chính xác
    // ================================================================

    @Test
    @Order(6)
    @DisplayName("AC02 – Accountant đăng nhập thành công")
    void login_accountant_success() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                        "username", "accountant1",
                        "password", "Temp@12345"
                ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.role").value("ACCOUNTANT"))
                .andReturn();

        // Đổi mật khẩu trước
        String body = result.getResponse().getContentAsString();
        accountantToken = objectMapper.readTree(body).path("data").path("accessToken").asText();

        MvcResult changePwdResult = mockMvc.perform(post("/api/v1/me/change-password")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + accountantToken)
                .content(objectMapper.writeValueAsString(Map.of(
                        "currentPassword", "Temp@12345",
                        "newPassword", "Accountant@New1",
                        "confirmNewPassword", "Accountant@New1"
                ))))
                .andExpect(status().isOk())
                .andReturn();

        String changePwdBody = changePwdResult.getResponse().getContentAsString();
        accountantToken = objectMapper.readTree(changePwdBody).path("data").path("accessToken").asText();
    }

    @Test
    @Order(7)
    @DisplayName("AC02 – ACCOUNTANT gọi /api/v1/admin/** → 403 Forbidden")
    void rbac_accountantCannotAccessAdmin() throws Exception {
        mockMvc.perform(get("/api/v1/admin/accounts")
                .header("Authorization", "Bearer " + accountantToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("không có quyền")));
    }

    @Test
    @Order(8)
    @DisplayName("AC02 – Không có token → 401 Unauthorized")
    void rbac_noToken_unauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("đăng nhập")));
    }

    // ================================================================
    // US-AAS-001-AC02: Khóa tài khoản sau 5 lần sai
    // ================================================================

    @Test
    @Order(9)
    @DisplayName("AC02 – Tạo tài khoản để test lockout")
    void createAccountForLockoutTest() throws Exception {
        mockMvc.perform(post("/api/v1/admin/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + adminToken)
                .content(objectMapper.writeValueAsString(Map.of(
                        "username", "locktest",
                        "fullName", "Lock Test User",
                        "role", "RESIDENT_MANAGER",
                        "temporaryPassword", "LockTest@123"
                ))))
                .andExpect(status().isCreated());
    }

    @Test
    @Order(10)
    @DisplayName("AC02 – Sai mật khẩu 5 lần liên tiếp → tài khoản LOCKED")
    void login_5WrongPasswords_accountLocked() throws Exception {
        for (int i = 1; i <= 4; i++) {
            mockMvc.perform(post("/api/v1/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(Map.of(
                            "username", "locktest",
                            "password", "WrongPassword"
                    ))))
                    .andExpect(status().isUnauthorized());
        }

        // Lần thứ 5 → khóa
        mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                        "username", "locktest",
                        "password", "WrongPassword"
                ))))
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("bị khóa")));
    }

    @Test
    @Order(11)
    @DisplayName("AC02 – ADMIN mở khóa tài khoản LOCKED")
    void unlockAccount_byAdmin_success() throws Exception {
        // Lấy ID của locktest
        MvcResult listResult = mockMvc.perform(get("/api/v1/admin/accounts")
                .param("keyword", "locktest")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();

        String body = listResult.getResponse().getContentAsString();
        Long locktestId = objectMapper.readTree(body)
                .path("data").path("content").get(0).path("id").asLong();

        mockMvc.perform(post("/api/v1/admin/accounts/" + locktestId + "/unlock")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
    }

    // ================================================================
    // US-AAS-002-AC03: ADMIN khóa, kích hoạt, reset mật khẩu
    // ================================================================

    @Test
    @Order(12)
    @DisplayName("AC03 – ADMIN kích hoạt lại tài khoản DISABLED → ACTIVE")
    void updateStatus_activate_success() throws Exception {
        // Trước tiên disable accountant1
        mockMvc.perform(patch("/api/v1/admin/accounts/" + accountantId + "/status")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + adminToken)
                .content(objectMapper.writeValueAsString(Map.of("status", "DISABLED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DISABLED"));

        // Rồi kích hoạt lại
        mockMvc.perform(patch("/api/v1/admin/accounts/" + accountantId + "/status")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + adminToken)
                .content(objectMapper.writeValueAsString(Map.of("status", "ACTIVE"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
    }

    @Test
    @Order(13)
    @DisplayName("AC03 – ADMIN reset mật khẩu tạm thời → mustChangePassword=true")
    void resetPassword_success() throws Exception {
        mockMvc.perform(post("/api/v1/admin/accounts/" + accountantId + "/reset-password")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + adminToken)
                .content(objectMapper.writeValueAsString(Map.of(
                        "temporaryPassword", "NewTemp@789"
                ))))
                .andExpect(status().isOk());

        // Xác nhận mustChangePassword=true
        mockMvc.perform(get("/api/v1/admin/accounts/" + accountantId)
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.mustChangePassword").value(true));
    }

    // ================================================================
    // US-AAS-001-AC03: Không có /register công khai
    // ================================================================

    @Test
    @Order(14)
    @DisplayName("AC01 – Không tồn tại endpoint /register công khai → 404")
    void noPublicRegisterEndpoint() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                        "username", "hacker",
                        "password", "Hack@123"
                ))))
                .andExpect(status().isNotFound());
    }

    // ================================================================
    // US-AAS-002-AC03: Chặn khóa ADMIN cuối
    // ================================================================

    @Test
    @Order(15)
    @DisplayName("AC03 – Chặn DISABLED ADMIN ACTIVE duy nhất (BR-AAS-007)")
    void disableLastAdmin_forbidden() throws Exception {
        // Lấy ID admin
        MvcResult listResult = mockMvc.perform(get("/api/v1/admin/accounts")
                .param("keyword", "admin")
                .param("role", "ADMIN")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();

        String body = listResult.getResponse().getContentAsString();
        // Giả sử admin là tài khoản đầu tiên
        Long adminId = objectMapper.readTree(body)
                .path("data").path("content").get(0).path("id").asLong();

        mockMvc.perform(patch("/api/v1/admin/accounts/" + adminId + "/status")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + adminToken)
                .content(objectMapper.writeValueAsString(Map.of("status", "DISABLED"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("ADMIN duy nhất")));
    }

    // ================================================================
    // GET/PUT /me
    // ================================================================

    @Test
    @Order(16)
    @DisplayName("AC04 – GET /me trả thông tin cá nhân đúng")
    void getProfile_success() throws Exception {
        mockMvc.perform(get("/api/v1/me")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("admin"))
                .andExpect(jsonPath("$.data.role").value("ADMIN"))
                .andExpect(jsonPath("$.data.mustChangePassword").value(false));
    }

    @Test
    @Order(17)
    @DisplayName("AC04 – PUT /me cập nhật thông tin cá nhân")
    void updateProfile_success() throws Exception {
        mockMvc.perform(put("/api/v1/me")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + adminToken)
                .content(objectMapper.writeValueAsString(Map.of(
                        "fullName", "Quản trị viên BlueMoon",
                        "phone", "0912345678",
                        "email", "admin@bluemoon.vn"
                ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Quản trị viên BlueMoon"))
                .andExpect(jsonPath("$.data.phone").value("0912345678"));
    }
}
