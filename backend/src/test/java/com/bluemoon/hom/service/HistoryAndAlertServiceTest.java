package com.bluemoon.hom.service;

import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.hom.dto.ResidentHistoryResponse;
import com.bluemoon.hom.dto.TemporaryExpiryAlertResponse;
import com.bluemoon.hom.entity.*;
import com.bluemoon.hom.repository.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Tests – ResidentHistoryService & TemporaryAlertService (UC-HOM-008, UC-HOM-009)")
class HistoryAndAlertServiceTest {

    @Mock private ResidentHistoryRepository residentHistoryRepository;
    @Mock private ResidentRepository residentRepository;
    @Mock private HouseholdRepository householdRepository;
    @Mock private TemporaryResidenceRepository tempResidenceRepository;
    @Mock private TemporaryAbsenceRepository tempAbsenceRepository;
    @Mock private HouseholdMembershipRepository membershipRepository;
    @Mock private UnitRepository unitRepository;

    private ResidentHistoryService historyService;
    private TemporaryAlertService alertService;

    @BeforeEach
    void setUp() {
        historyService = new ResidentHistoryService(
                residentHistoryRepository, residentRepository, householdRepository, new ObjectMapper());
        alertService = new TemporaryAlertService(
                tempResidenceRepository, tempAbsenceRepository,
                membershipRepository, householdRepository, unitRepository, residentRepository);
    }

    @Test
    @DisplayName("UC-HOM-008: Bắt buộc truyền residentId hoặc householdId và kiểm tra khoảng ngày hợp lệ")
    void searchHistories_validatesInputs() {
        PageRequest page = PageRequest.of(0, 10);

        assertThatThrownBy(() -> historyService.searchHistories(null, null, null, null, null, page))
                .isInstanceOf(BlueMoonException.class)
                .extracting("status").isEqualTo(HttpStatus.BAD_REQUEST);

        when(residentRepository.existsById(99L)).thenReturn(false);
        assertThatThrownBy(() -> historyService.searchHistories(99L, null, null, null, null, page))
                .isInstanceOf(BlueMoonException.class)
                .extracting("status").isEqualTo(HttpStatus.NOT_FOUND);

        when(householdRepository.existsById(10L)).thenReturn(true);
        assertThatThrownBy(() -> historyService.searchHistories(
                null, 10L, LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 1), null, page))
                .isInstanceOf(BlueMoonException.class)
                .extracting("status").isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("UC-HOM-008: Ghi lịch sử tuần tự hóa JSON và tra cứu trả đủ tên nhân khẩu + mã hộ")
    void recordAndSearchHistories_serializesJsonAndEnrichesNames() {
        historyService.record(5L, 10L, "HEAD_CHANGED",
                Map.of("headId", 1), Map.of("headId", 5), LocalDate.of(2026, 12, 1), "quanly1");

        ArgumentCaptor<ResidentHistory> captor = ArgumentCaptor.forClass(ResidentHistory.class);
        verify(residentHistoryRepository).save(captor.capture());
        assertThat(captor.getValue().getOldValue()).contains("\"headId\":1");
        assertThat(captor.getValue().getNewValue()).contains("\"headId\":5");

        ResidentHistory saved = captor.getValue();
        saved.setId(101L);

        Resident res = new Resident();
        res.setId(5L);
        res.setFullName("Nguyễn Văn A");
        Household hh = new Household();
        hh.setId(10L);
        hh.setHouseholdCode("HH-A1205");

        when(householdRepository.existsById(10L)).thenReturn(true);
        when(residentHistoryRepository.search(eq(null), eq(10L), eq(null), eq(null), eq("HEAD_CHANGED"), any()))
                .thenReturn(new PageImpl<>(List.of(saved)));
        when(residentRepository.findById(5L)).thenReturn(Optional.of(res));
        when(householdRepository.findById(10L)).thenReturn(Optional.of(hh));

        Page<ResidentHistoryResponse> page = historyService.searchHistories(
                null, 10L, null, null, "head_changed", PageRequest.of(0, 10));
        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent().get(0).getResidentName()).isEqualTo("Nguyễn Văn A");
        assertThat(page.getContent().get(0).getHouseholdCode()).isEqualTo("HH-A1205");
    }

    @Test
    @DisplayName("UC-HOM-009: Cấu hình ngưỡng ngày báo trước phải > 0 và sắp xếp bản ghi quá hạn lên trước")
    void temporaryAlerts_configValidationAndSorting() {
        assertThatThrownBy(() -> alertService.updateConfiguredDaysAhead(0))
                .isInstanceOf(BlueMoonException.class)
                .extracting("status").isEqualTo(HttpStatus.BAD_REQUEST);

        assertThat(alertService.updateConfiguredDaysAhead(10)).isEqualTo(10);
        assertThat(alertService.getConfiguredDaysAhead()).isEqualTo(10);

        LocalDate today = LocalDate.now();
        TemporaryResidence overdueTr = new TemporaryResidence();
        overdueTr.setId(1L);
        overdueTr.setMembershipId(11L);
        overdueTr.setStartDate(today.minusDays(40));
        overdueTr.setEndDate(today.minusDays(2));

        TemporaryAbsence upcomingTa = new TemporaryAbsence();
        upcomingTa.setId(2L);
        upcomingTa.setMembershipId(12L);
        upcomingTa.setStartDate(today.minusMonths(4));
        upcomingTa.setExpectedEndDate(today.plusDays(4));
        upcomingTa.setReason("Công tác dài hạn");

        HouseholdMembership m1 = new HouseholdMembership();
        m1.setId(11L); m1.setResidentId(101L); m1.setHouseholdId(201L);
        HouseholdMembership m2 = new HouseholdMembership();
        m2.setId(12L); m2.setResidentId(102L); m2.setHouseholdId(201L);

        Resident r1 = new Resident(); r1.setId(101L); r1.setFullName("Trần Quá Hạn");
        Resident r2 = new Resident(); r2.setId(102L); r2.setFullName("Lê Sắp Hạn");
        Household hh = new Household(); hh.setId(201L); hh.setHouseholdCode("HH-B1002"); hh.setUnitId(301L);
        Unit u = new Unit(); u.setId(301L); u.setUnitCode("B1002");

        when(tempResidenceRepository.findExpiringOrOverdue(today.plusDays(10))).thenReturn(List.of(overdueTr));
        when(tempAbsenceRepository.findExpiringOrOverdue(today.plusDays(10))).thenReturn(List.of(upcomingTa));
        when(membershipRepository.findById(11L)).thenReturn(Optional.of(m1));
        when(membershipRepository.findById(12L)).thenReturn(Optional.of(m2));
        when(residentRepository.findById(101L)).thenReturn(Optional.of(r1));
        when(residentRepository.findById(102L)).thenReturn(Optional.of(r2));
        when(householdRepository.findById(201L)).thenReturn(Optional.of(hh));
        when(unitRepository.findById(301L)).thenReturn(Optional.of(u));

        List<TemporaryExpiryAlertResponse> alerts = alertService.getAlerts(null);
        assertThat(alerts).hasSize(2);
        assertThat(alerts.get(0).getResidentName()).isEqualTo("Trần Quá Hạn");
        assertThat(alerts.get(0).isExpired()).isTrue();
        assertThat(alerts.get(0).getDaysRemaining()).isEqualTo(-2L);
        assertThat(alerts.get(1).getResidentName()).isEqualTo("Lê Sắp Hạn");
        assertThat(alerts.get(1).isExpired()).isFalse();
        assertThat(alerts.get(1).getDaysRemaining()).isEqualTo(4L);
    }

    @Test
    @DisplayName("UC-HOM-009: Tác vụ quét định kỳ runDailyExpiryScan không làm gián đoạn scheduler khi gặp lỗi DB")
    void runDailyExpiryScan_handlesRepositoryErrorGracefully() {
        when(tempResidenceRepository.findExpiringOrOverdue(any())).thenThrow(new RuntimeException("DB timeout"));
        assertThatCode(() -> alertService.runDailyExpiryScan()).doesNotThrowAnyException();
    }
}
