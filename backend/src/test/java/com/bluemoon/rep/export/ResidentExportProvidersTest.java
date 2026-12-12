package com.bluemoon.rep.export;

import com.bluemoon.rep.dto.ResidentMonthlyReportResponse;
import com.bluemoon.rep.dto.ResidentMonthlyReportResponse.ChangeSummary;
import com.bluemoon.rep.dto.ResidentMonthlyReportResponse.MonthlyChangeItem;
import com.bluemoon.rep.dto.ResidentMonthlyReportResponse.ResidentReportItem;
import com.bluemoon.rep.service.ResidentReportService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Tests – ResidentMonthlyReportProvider & ResidentChangesReportProvider (UC-REP-003/004)")
class ResidentExportProvidersTest {

    @Mock
    private ResidentReportService residentReportService;

    @Test
    @DisplayName("ResidentMonthlyReportProvider: ẩn cột nhạy cảm trên Mẫu chung (LC1) và giữ đủ trên RESIDENT_AUTHORITY")
    void residentMonthlyProvider_projectsSensitiveColumnsByTemplate() {
        ResidentMonthlyReportProvider provider = new ResidentMonthlyReportProvider(residentReportService);
        assertThat(provider.type()).isEqualTo("RESIDENT_MONTHLY");
        assertThat(provider.allowedRoles()).containsExactlyInAnyOrder("ADMIN", "RESIDENT_MANAGER");
        assertThat(provider.paramKeys()).containsExactly("period");

        ResidentMonthlyReportResponse mockRep = ResidentMonthlyReportResponse.builder()
                .period("2026-11")
                .periodDisplay("11/2026")
                .periodStart(LocalDate.of(2026, 11, 1))
                .periodEnd(LocalDate.of(2026, 11, 30))
                .totalActiveUnits(10).occupiedUnits(8).vacantUnits(2)
                .totalActiveHouseholds(8).newHouseholdsInMonth(1).endedHouseholdsInMonth(0)
                .totalResidents(1).maleCount(1).femaleCount(0).otherGenderCount(0)
                .childrenCount(0).workingAgeCount(1).seniorCount(0)
                .permanentResidenceCount(1).temporaryResidenceCount(0).temporaryAbsenceCount(0)
                .changeSummary(ChangeSummary.builder().totalEvents(1).summaryText("1 chuyển đến, 0 chuyển đi").build())
                .residents(List.of(ResidentReportItem.builder()
                        .unitCode("A1205").householdCode("HH-A1205").fullName("Trần Văn Minh")
                        .dateOfBirth(LocalDate.of(1991, 5, 10)).age(35).ageGroup("Lao động (16–60)")
                        .genderLabel("Nam").nationalId("001091009876")
                        .relationshipToHead("Chủ hộ").residenceTypeLabel("Thường trú")
                        .build()))
                .monthlyChanges(List.of())
                .build();

        when(residentReportService.generateReport(
                eq("11/2026"), isNull(), isNull(), eq(ResidentReportService.TYPE_FULL_SUMMARY),
                isNull(), isNull(), isNull()))
                .thenReturn(mockRep);

        ReportTable table = provider.build(Map.of("period", "11/2026"), "RESIDENT_MANAGER");
        assertThat(table.rows()).hasSize(1);

        // Mẫu chung: tự động ẩn dateOfBirth và nationalId
        ReportTable generalProjected = table.project(ReportTemplate.general());
        assertThat(generalProjected.columns().stream().map(ReportColumn::key))
                .doesNotContain("dateOfBirth", "nationalId");

        // Mẫu cơ quan chức năng: giữ đầy đủ dateOfBirth và nationalId
        ReportTemplateRegistry registry = new ReportTemplateRegistry((ReportTemplateProperties) null);
        ReportTemplate authorityTpl = registry.resolve("RESIDENT_AUTHORITY", "RESIDENT_MONTHLY").template();
        ReportTable authorityProjected = table.project(authorityTpl);
        assertThat(authorityProjected.columns().stream().map(ReportColumn::key))
                .contains("dateOfBirth", "nationalId");
        assertThat(authorityProjected.rows().get(0).get("nationalId")).isEqualTo("001091009876");
    }

    @Test
    @DisplayName("ResidentChangesReportProvider: cung cấp đúng danh sách biến động tháng & che CCCD ở Mẫu chung")
    void residentChangesProvider_buildsChangesTableAndMasksGeneral() {
        ResidentChangesReportProvider provider = new ResidentChangesReportProvider(residentReportService);
        assertThat(provider.type()).isEqualTo("RESIDENT_CHANGES");
        assertThat(provider.allowedRoles()).containsExactlyInAnyOrder("ADMIN", "RESIDENT_MANAGER");

        ResidentMonthlyReportResponse mockRep = ResidentMonthlyReportResponse.builder()
                .period("2026-11")
                .periodDisplay("11/2026")
                .periodStart(LocalDate.of(2026, 11, 1))
                .periodEnd(LocalDate.of(2026, 11, 30))
                .newHouseholdsInMonth(1).endedHouseholdsInMonth(0)
                .changeSummary(ChangeSummary.builder().totalEvents(1).summaryText("1 chuyển đến, 0 chuyển đi").build())
                .residents(List.of())
                .monthlyChanges(List.of(MonthlyChangeItem.builder()
                        .occurredOn(LocalDate.of(2026, 11, 12))
                        .eventType("RESIDENT_ADDED").eventTypeLabel("Thêm nhân khẩu (chuyển đến)")
                        .residentName("Lê Thu Hương").nationalId("001195004321")
                        .unitCode("B0901").householdCode("HH-B0901").recordedBy("quanly1")
                        .build()))
                .build();

        when(residentReportService.generateReport(
                eq("11/2026"), isNull(), isNull(), eq(ResidentReportService.TYPE_CHANGES_ONLY),
                isNull(), isNull(), isNull()))
                .thenReturn(mockRep);

        ReportTable table = provider.build(Map.of("period", "11/2026"), "ADMIN");
        assertThat(table.rows()).hasSize(1);
        assertThat(table.footerLines().get(0)).contains("1 chuyển đến");

        ReportTable general = table.project(ReportTemplate.general());
        assertThat(general.columns().stream().map(ReportColumn::key)).doesNotContain("nationalId");
    }
}
