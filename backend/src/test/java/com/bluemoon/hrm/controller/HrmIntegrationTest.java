package com.bluemoon.hrm.controller;

import com.bluemoon.BlueMoonApplication;
import com.bluemoon.aas.entity.UserAccount;
import com.bluemoon.aas.entity.UserRole;
import com.bluemoon.aas.entity.UserStatus;
import com.bluemoon.aas.repository.UserAccountRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration Tests – HRM Sprint 1 (UC-HRM-001): API + phân quyền (NFR-SEC-001, BR-HRM-002).
 * ADMIN được phép; RESIDENT_MANAGER / ACCOUNTANT bị 403; chưa đăng nhập bị 401.
 *
 * CÁCH TẠO TÀI KHOẢN: giống HomIntegrationTest (hom_rm, hom_acc) - tạo tài khoản test riêng bằng repository với
 * mustChangePassword=false, rồi đăng nhập qua /api/v1/auth/login. Không đụng tới tài khoản mẫu của AasIntegrationTest
 * và không bị MustChangePasswordFilter chặn.
 *
 * Cấu hình @SpringBootTest/@ActiveProfiles giống HomIntegrationTest để dùng chung context đã cache,
 * không khởi động context thứ hai (context thứ hai tự drop/create lại schema H2 dùng chung).
 */
@SpringBootTest(classes = BlueMoonApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("Integration Tests – HRM Sprint 1 (UC-HRM-001)")
class HrmIntegrationTest {

    /** Luôn đúng 8 chữ số (String.valueOf bỏ số 0 đầu sẽ làm CCCD chỉ còn 11 chữ số). */
    private static final String RUN = String.format("%08d", System.currentTimeMillis() % 100_000_000L);
    private static final String PASSWORD = "Hrm@Test12345";

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper mapper;
    @Autowired UserAccountRepository userAccountRepository;
    @Autowired PasswordEncoder passwordEncoder;

    private String adminToken;
    private String rmToken;
    private String accToken;

    private Long departmentId;
    private Long jobPositionId;
    private Long employeeId;

    // ======================================================================================== chuẩn bị
    @BeforeAll
    void createAccounts() throws Exception {
        adminToken = createAccountAndLogin("hrm_admin_" + RUN, UserRole.ADMIN);
        rmToken = createAccountAndLogin("hrm_rm_" + RUN, UserRole.RESIDENT_MANAGER);
        accToken = createAccountAndLogin("hrm_acc_" + RUN, UserRole.ACCOUNTANT);
    }

    /**
     * !!! Phần DUY NHẤT dựa vào API entity AAS mà mình chưa thấy (UserAccount: setter + UserRole/UserStatus).
     * Nếu không compile, copy đúng cách HomIntegrationTest tạo hom_rm trong @BeforeAll và thay vào đây.
     */
    private String createAccountAndLogin(String username, UserRole role) throws Exception {
        UserAccount u = new UserAccount();
        u.setUsername(username);
        u.setPasswordHash(passwordEncoder.encode(PASSWORD));
        u.setFullName("HRM Test " + role);
        u.setRole(role);
        u.setStatus(UserStatus.ACTIVE);
        u.setMustChangePassword(false);
        userAccountRepository.save(u);

        MvcResult r = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", username, "password", PASSWORD))))
                .andExpect(status().isOk()).andReturn();
        JsonNode data = body(r).path("data");
        assertFalse(data.path("user").path("mustChangePassword").asBoolean(true),
                "Tài khoản test không được ở trạng thái bắt buộc đổi mật khẩu");
        return "Bearer " + data.path("accessToken").asText();
    }

    // ======================================================================================== tiện ích
    private String json(Object o) throws Exception {
        return mapper.writeValueAsString(o);
    }

    private JsonNode body(MvcResult r) throws Exception {
        return mapper.readTree(r.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private Map<String, Object> employee(String code, String nationalId) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("employeeCode", code);
        m.put("fullName", "Phạm Văn Cường");
        m.put("dateOfBirth", "1990-03-12");
        m.put("nationalId", nationalId);
        m.put("phone", "0987654321");
        m.put("email", "cuong@bluemoon.vn");
        m.put("departmentId", departmentId);
        m.put("jobPositionId", jobPositionId);
        return m;
    }

    private MvcResult postEmployee(Map<String, Object> payload, org.springframework.test.web.servlet.ResultMatcher expected)
            throws Exception {
        return mockMvc.perform(post("/api/v1/hrm/employees")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(payload)))
                .andExpect(expected).andReturn();
    }

    // ======================================================================================== ADMIN: danh mục
    @Test
    @Order(1)
    @DisplayName("ADMIN tạo bộ phận và chức danh")
    void adminCreatesCatalog() throws Exception {
        MvcResult d = mockMvc.perform(post("/api/v1/hrm/departments")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("code", "KT" + RUN, "name", "Kỹ thuật"))))
                .andExpect(status().isCreated()).andReturn();
        departmentId = body(d).path("data").path("id").asLong();
        assertTrue(departmentId > 0);

        MvcResult p = mockMvc.perform(post("/api/v1/hrm/job-positions")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("code", "NVKT" + RUN, "name", "Nhân viên kỹ thuật"))))
                .andExpect(status().isCreated()).andReturn();
        jobPositionId = body(p).path("data").path("id").asLong();
        assertTrue(jobPositionId > 0);
    }

    @Test
    @Order(2)
    @DisplayName("Mã bộ phận trùng -> 409")
    void duplicateDepartmentCodeIsConflict() throws Exception {
        mockMvc.perform(post("/api/v1/hrm/departments")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("code", "KT" + RUN, "name", "Kỹ thuật 2"))))
                .andExpect(status().isConflict());
    }

    // ======================================================================================== ADMIN: hồ sơ nhân sự
    @Test
    @Order(3)
    @DisplayName("ADMIN tạo hồ sơ; CCCD không lộ trong phản hồi")
    void adminCreatesEmployeeAndCccdIsMasked() throws Exception {
        String nid = "0010" + RUN;
        MvcResult r = postEmployee(employee("NV" + RUN, nid), status().isCreated());
        JsonNode data = body(r).path("data");
        employeeId = data.path("id").asLong();

        assertEquals("NV" + RUN, data.path("employeeCode").asText());
        assertEquals("****" + nid.substring(nid.length() - 4), data.path("nationalId").asText());
        assertEquals("Kỹ thuật", data.path("departmentName").asText());
        assertEquals("WORKING", data.path("status").asText());
        assertFalse(r.getResponse().getContentAsString(StandardCharsets.UTF_8).contains(nid), "CCCD đầy đủ không được xuất hiện trong phản hồi");
    }

    @Test
    @Order(4)
    @DisplayName("Mã nhân viên trùng -> 409")
    void duplicateEmployeeCodeIsConflict() throws Exception {
        postEmployee(employee("NV" + RUN, "0011" + RUN), status().isConflict());
    }

    @Test
    @Order(5)
    @DisplayName("CCCD trùng -> 409")
    void duplicateNationalIdIsConflict() throws Exception {
        postEmployee(employee("NX" + RUN, "0010" + RUN), status().isConflict());
    }

    @Test
    @Order(6)
    @DisplayName("SĐT không đủ 10 chữ số -> 400")
    void invalidPhoneIsBadRequest() throws Exception {
        Map<String, Object> bad = employee("NY" + RUN, "0012" + RUN);
        bad.put("phone", "123");
        postEmployee(bad, status().isBadRequest());
    }

    @Test
    @Order(7)
    @DisplayName("CCCD không phải 9 hoặc 12 chữ số -> 400")
    void invalidNationalIdFormatIsBadRequest() throws Exception {
        for (String bad : new String[]{"12345678901", "1234567890123", "00109001234a"}) {
            Map<String, Object> m = employee("NB" + RUN, bad);
            postEmployee(m, status().isBadRequest());
        }
    }

    @Test
    @Order(8)
    @DisplayName("Ngày sinh ở tương lai -> 400")
    void futureBirthDateIsBadRequest() throws Exception {
        Map<String, Object> bad = employee("NF" + RUN, "0014" + RUN);
        bad.put("dateOfBirth", LocalDate.now().plusDays(1).toString());
        postEmployee(bad, status().isBadRequest());
    }

    @Test
    @Order(9)
    @DisplayName("Thiếu trường bắt buộc -> 400")
    void missingRequiredFieldsIsBadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/hrm/employees")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @Order(10)
    @DisplayName("Bộ phận không tồn tại -> 400")
    void unknownDepartmentIsBadRequest() throws Exception {
        Map<String, Object> bad = employee("NZ" + RUN, "0013" + RUN);
        bad.put("departmentId", 999999);
        postEmployee(bad, status().isBadRequest());
    }

    @Test
    @Order(11)
    @DisplayName("Tra cứu theo CCCD khớp chính xác")
    void searchByNationalIdFindsEmployee() throws Exception {
        MvcResult r = mockMvc.perform(get("/api/v1/hrm/employees")
                        .header("Authorization", adminToken)
                        .param("nationalId", "0010" + RUN))
                .andExpect(status().isOk()).andReturn();
        JsonNode content = body(r).path("data").path("content");
        assertEquals(1, content.size());
        assertEquals(employeeId, content.get(0).path("id").asLong());
    }

    @Test
    @Order(12)
    @DisplayName("Tra cứu CCCD sai định dạng -> 400")
    void searchWithMalformedNationalIdIsBadRequest() throws Exception {
        mockMvc.perform(get("/api/v1/hrm/employees")
                        .header("Authorization", adminToken)
                        .param("nationalId", "123"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @Order(13)
    @DisplayName("Cập nhật trạng thái làm việc")
    void updateChangesStatus() throws Exception {
        MvcResult r = mockMvc.perform(put("/api/v1/hrm/employees/" + employeeId)
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ON_LEAVE\"}"))
                .andExpect(status().isOk()).andReturn();
        assertEquals("ON_LEAVE", body(r).path("data").path("status").asText());
    }

    @Test
    @Order(14)
    @DisplayName("Sửa bộ phận / chức danh (PUT) và xem lại qua danh sách (GET)")
    void adminUpdatesAndListsCatalog() throws Exception {
        MvcResult u = mockMvc.perform(put("/api/v1/hrm/departments/" + departmentId)
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("code", "KT" + RUN, "name", "Kỹ thuật & Vận hành"))))
                .andExpect(status().isOk()).andReturn();
        assertEquals("Kỹ thuật & Vận hành", body(u).path("data").path("name").asText());

        MvcResult l = mockMvc.perform(get("/api/v1/hrm/departments").header("Authorization", adminToken))
                .andExpect(status().isOk()).andReturn();
        boolean found = false;
        for (JsonNode n : body(l).path("data")) {
            if (n.path("id").asLong() == departmentId) found = true;
        }
        assertTrue(found, "Bộ phận vừa sửa phải có trong danh sách");

        mockMvc.perform(put("/api/v1/hrm/job-positions/" + jobPositionId)
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("code", "NVKT" + RUN, "name", "Nhân viên kỹ thuật cao cấp"))))
                .andExpect(status().isOk());
    }

    @Test
    @Order(15)
    @DisplayName("Xóa mềm: hồ sơ chuyển RESIGNED, vẫn xem được")
    void softDeleteSetsResigned() throws Exception {
        mockMvc.perform(delete("/api/v1/hrm/employees/" + employeeId)
                        .header("Authorization", adminToken))
                .andExpect(status().isOk());
        MvcResult r = mockMvc.perform(get("/api/v1/hrm/employees/" + employeeId)
                        .header("Authorization", adminToken))
                .andExpect(status().isOk()).andReturn();
        assertEquals("RESIGNED", body(r).path("data").path("status").asText());
    }

    // ======================================================================================== phân quyền
    @Test
    @Order(16)
    @DisplayName("Chưa đăng nhập -> 401")
    void unauthenticatedIsRejected() throws Exception {
        mockMvc.perform(get("/api/v1/hrm/employees")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/hrm/departments")).andExpect(status().isUnauthorized());
    }

    @Test
    @Order(17)
    @DisplayName("RESIDENT_MANAGER -> 403 trên mọi API HRM")
    void residentManagerIsForbidden() throws Exception {
        forbiddenFor(rmToken);
    }

    @Test
    @Order(18)
    @DisplayName("ACCOUNTANT -> 403 trên mọi API HRM")
    void accountantIsForbidden() throws Exception {
        forbiddenFor(accToken);
    }

    private void forbiddenFor(String token) throws Exception {
        mockMvc.perform(get("/api/v1/hrm/employees").header("Authorization", token))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/hrm/employees/" + employeeId).header("Authorization", token))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/hrm/employees").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(employee("NQ" + RUN, "0015" + RUN))))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/hrm/employees/" + employeeId).header("Authorization", token))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/hrm/departments").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("code", "X" + RUN, "name", "X"))))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/hrm/job-positions").header("Authorization", token))
                .andExpect(status().isForbidden());
    }
}