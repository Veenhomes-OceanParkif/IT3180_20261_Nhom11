package com.bluemoon.common.bootstrap;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "app.demo-seed.enabled=true",
        "spring.datasource.url=jdbc:h2:mem:demo_seed_test_db;DB_CLOSE_DELAY=-1;MODE=MySQL"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@DisplayName("Kiểm thử nạp dữ liệu mẫu demo-seed.sql và khả năng nhập thêm dữ liệu không trùng khóa")
class DemoSqlSeedIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("Nạp demo-seed.sql thành công, đăng nhập 3 vai trò, tra cứu CCCD mã hóa và nhập thêm dữ liệu mới không lỗi")
    void demoSeedLoadsCleanlyAndAllowsCreatingNewRecords() throws Exception {
        // 1. Đăng nhập ngay cả 3 tài khoản mẫu (mustChangePassword = false)
        String adminToken = login("admin", "Admin@12345");
        String rmToken = login("quanly", "Demo@12345");
        String accToken = login("ketoan", "Demo@12345");

        // 2. Tra cứu tổng hợp theo CCCD đã mã hóa trong demo-seed.sql -> khớp căn A1201 + dữ liệu FIN thật
        mockMvc.perform(get("/api/v1/rep/unified-search")
                        .param("query", "001085001201")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.found").value(true))
                .andExpect(jsonPath("$.data.residency.unitCode").value("A1201"))
                .andExpect(jsonPath("$.data.residency.matchedResident.nationalId").value("001085001201"))
                .andExpect(jsonPath("$.data.finance.dataAvailable").value(true));

        // 3. Nhập thêm căn hộ mới -> không trùng AUTO_INCREMENT / UNIQUE
        MvcResult unitRes = mockMvc.perform(post("/api/v1/hom/units")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "unitCode": "C2001",
                                  "unitType": "APARTMENT",
                                  "floorNumber": 20,
                                  "areaM2": 92.5
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.unitCode").value("C2001"))
                .andReturn();
        long newUnitId = objectMapper.readTree(unitRes.getResponse().getContentAsString()).path("data").path("id").asLong();
        assertThat(newUnitId).isGreaterThan(5L);

        // 4. Tạo thêm hộ gia đình mới cho căn hộ mới tạo -> không trùng khóa chính
        mockMvc.perform(post("/api/v1/hom/households")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "unitId": %d,
                                  "householdCode": "HH-C2001",
                                  "startedOn": "2026-12-12",
                                  "head": {
                                    "fullName": "Vũ Thanh Tùng",
                                    "dateOfBirth": "1990-06-15",
                                    "gender": "MALE",
                                    "nationalId": "001090002001",
                                    "phone": "0912002001"
                                  }
                                }
                                """.formatted(newUnitId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.householdCode").value("HH-C2001"));

        // 5. Tạo thêm tài khoản mới -> không trùng khóa chính
        mockMvc.perform(post("/api/v1/admin/accounts")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "ketoan2",
                                  "fullName": "Kế toán bổ sung",
                                  "role": "ACCOUNTANT",
                                  "temporaryPassword": "Temp@12345"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.username").value("ketoan2"));

        // 6. Kế toán tra cứu công nợ và thống kê từ dữ liệu mẫu
        mockMvc.perform(get("/api/v1/fin/debts/summary")
                        .header("Authorization", "Bearer " + accToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalRemainingAmount").value(1716000.00));
    }

    private String login(String username, String password) throws Exception {
        MvcResult r = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.mustChangePassword").value(false))
                .andReturn();
        JsonNode root = objectMapper.readTree(r.getResponse().getContentAsString());
        return root.path("data").path("accessToken").asText();
    }
}
