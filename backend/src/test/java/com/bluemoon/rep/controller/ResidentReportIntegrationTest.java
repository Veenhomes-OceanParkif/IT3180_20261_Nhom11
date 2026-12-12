package com.bluemoon.rep.controller;

import com.bluemoon.BlueMoonApplication;
import com.bluemoon.aas.entity.UserAccount;
import com.bluemoon.aas.entity.UserRole;
import com.bluemoon.aas.entity.UserStatus;
import com.bluemoon.aas.repository.UserAccountRepository;
import com.bluemoon.aas.security.JwtTokenProvider;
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

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration Test – UC-REP-003 & UC-REP-004 (WBS 3.5.2):
 * Báo cáo tổng hợp nhân khẩu và biến động theo tháng + Xuất biểu mẫu Excel / PDF kèm Audit Log.
 */
@SpringBootTest(classes = BlueMoonApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Integration Tests – REP Resident Monthly Report & Export (UC-REP-003, UC-REP-004)")
class ResidentReportIntegrationTest {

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
        UserAccount admin = ensureUser("rep03_admin", UserRole.ADMIN);
        UserAccount rm = ensureUser("rep03_rm", UserRole.RESIDENT_MANAGER);
        UserAccount acc = ensureUser("rep03_acc", UserRole.ACCOUNTANT);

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
    @DisplayName("RBAC: RESIDENT_MANAGER và ADMIN được xem/xuất báo cáo; ACCOUNTANT bị chặn 403; chưa đăng nhập 401")
    void rbacEnforcement_onResidentReports() throws Exception {
        String currentPeriod = String.format("%02d/%04d",
                YearMonth.now().getMonthValue(), YearMonth.now().getYear());

        mockMvc.perform(get("/api/v1/rep/resident-reports").param("period", currentPeriod))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/rep/resident-reports")
                        .param("period", currentPeriod)
                        .header("Authorization", "Bearer " + accountantToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/rep/resident-reports/export")
                        .param("period", currentPeriod)
                        .header("Authorization", "Bearer " + accountantToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/rep/resident-reports")
                        .param("period", currentPeriod)
                        .header("Authorization", "Bearer " + rmToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(get("/api/v1/rep/resident-reports")
                        .param("period", currentPeriod)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @DisplayName("Luồng đầu-cuối: Tạo hộ, trẻ em, người tạm trú & chuyển đi trong tháng -> Báo cáo tổng hợp & Xuất Excel/PDF ghi Audit")
    void endToEnd_monthlyReportAndTemplateExportWithAuditLog() throws Exception {
        LocalDate today = LocalDate.now();
        LocalDate startOfMonth = today.withDayOfMonth(1);
        String currentPeriod = String.format("%02d/%04d", today.getMonthValue(), today.getYear());

        // 1. Tạo căn hộ D1805
        MvcResult unitRes = mockMvc.perform(post("/api/v1/hom/units")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "unitCode", "D1805",
                                "unitType", "APARTMENT",
                                "floorNumber", 18,
                                "areaM2", 88.00))))
                .andExpect(status().isCreated())
                .andReturn();
        long unitId = objectMapper.readTree(unitRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        // 2. Tạo hộ gia đình HH-D1805 với chủ hộ Nam 35 tuổi
        MvcResult hhRes = mockMvc.perform(post("/api/v1/hom/households")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "unitId", unitId,
                                "householdCode", "HH-D1805",
                                "startedOn", startOfMonth.toString(),
                                "head", Map.of(
                                        "fullName", "Vũ Quốc Khánh",
                                        "dateOfBirth", today.minusYears(35).toString(),
                                        "gender", "MALE",
                                        "nationalId", "001091008501",
                                        "phone", "0918050001",
                                        "email", "khanh.vq@bluemoon.vn",
                                        "hometown", "Hà Nội",
                                        "occupation", "Bác sĩ")))))
                .andExpect(status().isCreated())
                .andReturn();
        long householdId = objectMapper.readTree(hhRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        // 3. Thêm 1 trẻ em 8 tuổi (không CCCD - BR-HOM-007)
        mockMvc.perform(post("/api/v1/hom/households/" + householdId + "/residents")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Vũ Bảo Ngọc",
                                "dateOfBirth", today.minusYears(8).toString(),
                                "gender", "FEMALE",
                                "relationshipToHead", "Con gái",
                                "residenceType", "PERMANENT_RESIDENCE",
                                "joinedOn", startOfMonth.toString()))))
                .andExpect(status().isCreated());

        // 4. Thêm 1 người cao tuổi 66 tuổi đăng ký Tạm trú (>= 30 ngày - BR-HOM-010)
        mockMvc.perform(post("/api/v1/hom/households/" + householdId + "/residents")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Nguyễn Thị Xuân",
                                "dateOfBirth", today.minusYears(66).toString(),
                                "gender", "FEMALE",
                                "nationalId", "001160008502",
                                "relationshipToHead", "Mẹ",
                                "residenceType", "TEMPORARY_RESIDENCE",
                                "joinedOn", startOfMonth.toString(),
                                "temporaryResidence", Map.of(
                                        "startDate", startOfMonth.toString(),
                                        "endDate", today.plusDays(35).toString(),
                                        "note", "Thăm con cháu")))))
                .andExpect(status().isCreated());

        // 5. Thêm 1 nhân khẩu rồi ghi nhận chuyển đi (MOVED_OUT) ngay trong tháng
        MvcResult tempMemberRes = mockMvc.perform(post("/api/v1/hom/households/" + householdId + "/residents")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Vũ Minh Tuấn",
                                "dateOfBirth", today.minusYears(28).toString(),
                                "gender", "MALE",
                                "nationalId", "001098008503",
                                "relationshipToHead", "Em trai",
                                "residenceType", "PERMANENT_RESIDENCE",
                                "joinedOn", startOfMonth.toString()))))
                .andExpect(status().isCreated())
                .andReturn();
        long movingResidentId = objectMapper.readTree(tempMemberRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/hom/residents/" + movingResidentId + "/lifecycle")
                        .header("Authorization", "Bearer " + rmToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "targetStatus", "MOVED_OUT",
                                "effectiveDate", today.toString(),
                                "reason", "Chuyển công tác"))))
                .andExpect(status().isOk());

        // 6. Gọi báo cáo tổng hợp tháng hiện tại -> kiểm tra các chỉ số tích lũy >= dữ liệu vừa tạo
        MvcResult repRes = mockMvc.perform(get("/api/v1/rep/resident-reports")
                        .param("period", currentPeriod)
                        .param("reportType", "FULL_SUMMARY")
                        .header("Authorization", "Bearer " + rmToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.periodDisplay").value(currentPeriod))
                .andExpect(jsonPath("$.data.dataAvailable").value(true))
                .andReturn();

        JsonNode data = objectMapper.readTree(repRes.getResponse().getContentAsString()).path("data");
        assertThat(data.path("totalActiveHouseholds").asInt()).isGreaterThanOrEqualTo(1);
        assertThat(data.path("totalResidents").asInt()).isGreaterThanOrEqualTo(3);
        assertThat(data.path("maleCount").asInt()).isGreaterThanOrEqualTo(1);
        assertThat(data.path("femaleCount").asInt()).isGreaterThanOrEqualTo(2);
        assertThat(data.path("childrenCount").asInt()).isGreaterThanOrEqualTo(1);
        assertThat(data.path("workingAgeCount").asInt()).isGreaterThanOrEqualTo(1);
        assertThat(data.path("seniorCount").asInt()).isGreaterThanOrEqualTo(1);
        assertThat(data.path("temporaryResidenceCount").asInt()).isGreaterThanOrEqualTo(1);
        assertThat(data.path("changeSummary").path("movedInCount").asInt()).isGreaterThanOrEqualTo(4);
        assertThat(data.path("changeSummary").path("movedOutCount").asInt()).isGreaterThanOrEqualTo(1);

        // 7. Xuất Excel với biểu mẫu chưa cấu hình -> fallback về GENERAL kèm header thông báo
        MvcResult xlsxExport = mockMvc.perform(get("/api/v1/rep/resident-reports/export")
                        .param("period", currentPeriod)
                        .param("template", "UNCONFIGURED_FORM")
                        .param("format", "XLSX")
                        .header("Authorization", "Bearer " + rmToken))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Report-Template-Applied", "GENERAL"))
                .andExpect(header().string("X-Report-Template-Fallback", "true"))
                .andReturn();
        byte[] xlsxBytes = xlsxExport.getResponse().getContentAsByteArray();
        assertThat(xlsxBytes.length).isGreaterThan(200);
        assertThat(xlsxBytes[0]).isEqualTo((byte) 'P');
        assertThat(xlsxBytes[1]).isEqualTo((byte) 'K');

        // 8. Xuất PDF theo biểu mẫu cơ quan chức năng (AUTHORITY)
        MvcResult pdfExport = mockMvc.perform(get("/api/v1/rep/resident-reports/export")
                        .param("period", currentPeriod)
                        .param("template", "AUTHORITY")
                        .param("format", "PDF")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Report-Template-Applied", "AUTHORITY"))
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn();
        String pdfHeader = new String(pdfExport.getResponse().getContentAsByteArray(), 0, 5, StandardCharsets.US_ASCII);
        assertThat(pdfHeader).isEqualTo("%PDF-");

        // 9. Đối chiếu Nhật ký thao tác: sự kiện REP_RESIDENT_REPORT_EXPORTED được lưu vào audit_logs (BR-REP-002)
        mockMvc.perform(get("/api/v1/admin/audit-logs")
                        .param("actionType", "REP_RESIDENT_REPORT_EXPORTED")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(org.hamcrest.Matchers.greaterThanOrEqualTo(2)));
    }

    @Test
    @DisplayName("Tích hợp UC-REP-004: Catalog & xuất RESIDENT_MONTHLY / RESIDENT_CHANGES qua /api/v1/rep/exports")
    void unifiedExportFramework_supportsResidentMonthlyAndChangesProviders() throws Exception {
        String currentPeriod = String.format("%02d/%04d",
                YearMonth.now().getMonthValue(), YearMonth.now().getYear());

        // RESIDENT_MANAGER thấy cả RESIDENT_MONTHLY và RESIDENT_CHANGES trong catalog
        mockMvc.perform(get("/api/v1/rep/exports/catalog")
                        .header("Authorization", "Bearer " + rmToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.type=='RESIDENT_MONTHLY')]").isNotEmpty())
                .andExpect(jsonPath("$.data[?(@.type=='RESIDENT_CHANGES')]").isNotEmpty());

        // ACCOUNTANT không thấy RESIDENT_MONTHLY trong catalog và bị chặn 403 khi xuất
        mockMvc.perform(get("/api/v1/rep/exports/catalog")
                        .header("Authorization", "Bearer " + accountantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.type=='RESIDENT_MONTHLY')]").isEmpty());

        mockMvc.perform(get("/api/v1/rep/exports")
                        .header("Authorization", "Bearer " + accountantToken)
                        .param("reportType", "RESIDENT_MONTHLY")
                        .param("format", "PDF"))
                .andExpect(status().isForbidden());

        // RESIDENT_MANAGER xuất thành công PDF mẫu cơ quan chức năng & Excel biến động tháng qua UC-REP-004
        MvcResult pdf = mockMvc.perform(get("/api/v1/rep/exports")
                        .header("Authorization", "Bearer " + rmToken)
                        .param("reportType", "RESIDENT_MONTHLY")
                        .param("templateCode", "RESIDENT_AUTHORITY")
                        .param("period", currentPeriod)
                        .param("format", "PDF"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn();
        assertThat(new String(pdf.getResponse().getContentAsByteArray(), 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");

        MvcResult xlsx = mockMvc.perform(get("/api/v1/rep/exports")
                        .header("Authorization", "Bearer " + rmToken)
                        .param("reportType", "RESIDENT_CHANGES")
                        .param("period", currentPeriod)
                        .param("format", "EXCEL"))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(xlsx.getResponse().getContentAsByteArray()[0]).isEqualTo((byte) 'P');
    }
}
