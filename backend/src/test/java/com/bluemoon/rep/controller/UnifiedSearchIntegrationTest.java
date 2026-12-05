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

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration Test – UC-REP-002: Tra cứu tổng hợp nhiều module (WBS 3.5.1).
 */
@SpringBootTest(classes = BlueMoonApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Integration Tests – REP Unified Search (UC-REP-002)")
class UnifiedSearchIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserAccountRepository userAccountRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JwtTokenProvider jwtTokenProvider;

    private String adminToken;
    private String rmToken;
    private String accountantToken;

    @BeforeEach
    void setUp() {
        UserAccount admin = ensureUser("rep_admin", UserRole.ADMIN);
        UserAccount rm = ensureUser("rep_rm", UserRole.RESIDENT_MANAGER);
        UserAccount acc = ensureUser("rep_acc", UserRole.ACCOUNTANT);

        adminToken = jwtTokenProvider.generateToken(admin.getId(), admin.getUsername(), "ADMIN", false);
        rmToken = jwtTokenProvider.generateToken(rm.getId(), rm.getUsername(), "RESIDENT_MANAGER", false);
        accountantToken = jwtTokenProvider.generateToken(acc.getId(), acc.getUsername(), "ACCOUNTANT", false);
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
    @DisplayName("Tra cứu tổng hợp theo mã căn hộ và số CCCD trên cả 3 vai trò ADMIN, RESIDENT_MANAGER, ACCOUNTANT")
    void unifiedSearch_byUnitCodeAndNationalId_acrossAllRoles() throws Exception {
        // Tạo căn hộ C1502 và hộ gia đình HH-C1502 bằng quyền RESIDENT_MANAGER
        MvcResult unitRes = mockMvc.perform(post("/api/v1/hom/units")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "unitCode", "C1502",
                                "unitType", "APARTMENT",
                                "floorNumber", 15,
                                "areaM2", 92.50))))
                .andExpect(status().isCreated())
                .andReturn();

        long unitId = objectMapper.readTree(unitRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/hom/households")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "unitId", unitId,
                                "householdCode", "HH-C1502",
                                "startedOn", "2026-01-15",
                                "head", Map.of(
                                        "fullName", "Hoàng Minh Khôi",
                                        "dateOfBirth", "1987-08-20",
                                        "gender", "MALE",
                                        "nationalId", "001087998877",
                                        "phone", "0918887766")))))
                .andExpect(status().isCreated());

        // 1. ADMIN tra cứu theo mã căn hộ C1502 -> thấy đủ 3 khối RESIDENCY, FINANCE, PARKING
        mockMvc.perform(get("/api/v1/rep/unified-search")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("query", "c1502"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.found").value(true))
                .andExpect(jsonPath("$.data.residency.unitCode").value("C1502"))
                .andExpect(jsonPath("$.data.residency.householdCode").value("HH-C1502"))
                .andExpect(jsonPath("$.data.residency.headFullName").value("Hoàng Minh Khôi"))
                .andExpect(jsonPath("$.data.finance").exists())
                .andExpect(jsonPath("$.data.parking").exists());

        // 2. RESIDENT_MANAGER tra cứu theo CCCD -> CCCD đầy đủ, có PARKING, ẩn FINANCE
        mockMvc.perform(get("/api/v1/rep/unified-search")
                        .header("Authorization", "Bearer " + rmToken)
                        .param("query", "001087998877"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.found").value(true))
                .andExpect(jsonPath("$.data.residency.matchedResident.nationalId").value("001087998877"))
                .andExpect(jsonPath("$.data.parking").exists())
                .andExpect(jsonPath("$.data.finance").doesNotExist());

        // 3. ACCOUNTANT tra cứu theo CCCD -> CCCD che ****8877, có FINANCE, ẩn PARKING
        mockMvc.perform(get("/api/v1/rep/unified-search")
                        .header("Authorization", "Bearer " + accountantToken)
                        .param("query", "001087998877"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.found").value(true))
                .andExpect(jsonPath("$.data.query").value("****8877"))
                .andExpect(jsonPath("$.data.residency.matchedResident.nationalId").value("****8877"))
                .andExpect(jsonPath("$.data.residency.members[0].nationalId").value("****8877"))
                .andExpect(jsonPath("$.data.finance").exists())
                .andExpect(jsonPath("$.data.parking").doesNotExist());

        // 4. Mã căn hộ đúng định dạng nhưng chưa tồn tại -> 200 OK với found = false
        mockMvc.perform(get("/api/v1/rep/unified-search")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("query", "Z9999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.found").value(false));

        // 5. Định dạng sai -> 400 Bad Request
        mockMvc.perform(get("/api/v1/rep/unified-search")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("query", "12345"))
                .andExpect(status().isBadRequest());
    }
}
