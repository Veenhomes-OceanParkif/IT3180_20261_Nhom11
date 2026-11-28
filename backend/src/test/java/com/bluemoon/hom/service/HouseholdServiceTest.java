package com.bluemoon.hom.service;

import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.crypto.NationalIdCrypto;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.common.integration.FinanceDebtCheckProvider;
import com.bluemoon.hom.dto.ChangeHeadRequest;
import com.bluemoon.hom.dto.EndHouseholdRequest;
import com.bluemoon.hom.dto.HouseholdCreateRequest;
import com.bluemoon.hom.dto.HouseholdResponse;
import com.bluemoon.hom.entity.*;
import com.bluemoon.hom.repository.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("HouseholdService Unit Tests – UC-HOM-003, UC-HOM-004")
class HouseholdServiceTest {

    @Mock private HouseholdRepository householdRepository;
    @Mock private UnitRepository unitRepository;
    @Mock private ResidentRepository residentRepository;
    @Mock private HouseholdMembershipRepository membershipRepository;
    @Mock private HouseholdHeadAssignmentRepository headAssignmentRepository;
    @Mock private NationalIdCrypto nationalIdCrypto;
    @Mock private ResidentHistoryService residentHistoryService;
    @Mock private FinanceDebtCheckProvider financeDebtCheckProvider;
    @Mock private AuditLogger auditLogger;

    @InjectMocks
    private HouseholdService householdService;

    @Test
    @DisplayName("BR-HOM-003 – Unit đã có Household ACTIVE → từ chối 409 Conflict")
    void createHousehold_unitAlreadyOccupied_throwsConflict() {
        Unit unit = new Unit();
        unit.setId(1L);
        unit.setUnitCode("A1205");
        unit.setActive(true);

        Household active = new Household();
        active.setId(10L);
        active.setHouseholdCode("HH-A1205-01");
        active.setStatus(HouseholdStatus.ACTIVE);

        HouseholdCreateRequest req = new HouseholdCreateRequest();
        req.setUnitId(1L);
        req.setHouseholdCode("HH-A1205-02");
        req.setStartedOn(LocalDate.of(2026, 1, 1));

        when(unitRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(unit));
        when(householdRepository.findByUnitIdAndStatus(1L, HouseholdStatus.ACTIVE)).thenReturn(Optional.of(active));

        assertThatThrownBy(() -> householdService.createHousehold(req, 1L, "quanly1", "RESIDENT_MANAGER", "127.0.0.1"))
                .isInstanceOf(BlueMoonException.class)
                .extracting("status").isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("UC-HOM-004 – Ngày hiệu lực đổi chủ hộ trước fromDate chủ hộ hiện tại → 400 Bad Request")
    void changeHead_effectiveDateBeforeCurrentHead_throwsBadRequest() {
        Household hh = new Household();
        hh.setId(10L);
        hh.setStatus(HouseholdStatus.ACTIVE);

        HouseholdHeadAssignment current = new HouseholdHeadAssignment();
        current.setId(1L);
        current.setHouseholdId(10L);
        current.setResidentId(100L);
        current.setFromDate(LocalDate.of(2026, 3, 1));

        ChangeHeadRequest req = new ChangeHeadRequest();
        req.setNewHeadResidentId(101L);
        req.setEffectiveDate(LocalDate.of(2026, 2, 1));

        when(householdRepository.findById(10L)).thenReturn(Optional.of(hh));
        when(headAssignmentRepository.findByHouseholdIdAndToDateIsNull(10L)).thenReturn(Optional.of(current));

        assertThatThrownBy(() -> householdService.changeHead(10L, req, 1L, "quanly1", "RESIDENT_MANAGER", "127.0.0.1"))
                .isInstanceOf(BlueMoonException.class)
                .extracting("status").isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("BR-HOM-013 – Chặn kết thúc hộ khi vẫn còn thành viên đang cư trú")
    void endHousehold_withActiveMembers_throwsConflict() {
        Household hh = new Household();
        hh.setId(10L);
        hh.setStatus(HouseholdStatus.ACTIVE);
        hh.setStartedOn(LocalDate.of(2025, 1, 1));

        HouseholdMembership activeMem = new HouseholdMembership();
        activeMem.setResidentId(100L);

        Resident res = new Resident();
        res.setId(100L);
        res.setFullName("Trần Thị C");

        EndHouseholdRequest req = new EndHouseholdRequest();
        req.setEndedOn(LocalDate.of(2026, 11, 20));

        when(householdRepository.findById(10L)).thenReturn(Optional.of(hh));
        when(membershipRepository.findByHouseholdIdAndLeftOnIsNull(10L)).thenReturn(List.of(activeMem));
        when(residentRepository.findById(100L)).thenReturn(Optional.of(res));

        assertThatThrownBy(() -> householdService.endHousehold(10L, req, 1L, "quanly1", "RESIDENT_MANAGER", "127.0.0.1"))
                .isInstanceOf(BlueMoonException.class)
                .extracting("status").isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("BR-FIN-007 – Kết thúc hộ khi không còn thành viên nhưng còn nợ → vẫn cho kết thúc kèm cảnh báo")
    void endHousehold_withDebtWarning_succeedsWithWarning() {
        Unit unit = new Unit();
        unit.setId(1L);
        unit.setUnitCode("A1205");
        unit.setFloorNumber(12);
        unit.setAreaM2(new BigDecimal("85.50"));

        Household hh = new Household();
        hh.setId(10L);
        hh.setHouseholdCode("HH-A1205-01");
        hh.setUnitId(1L);
        hh.setStatus(HouseholdStatus.ACTIVE);
        hh.setStartedOn(LocalDate.of(2025, 1, 1));

        EndHouseholdRequest req = new EndHouseholdRequest();
        req.setEndedOn(LocalDate.of(2026, 11, 20));

        when(householdRepository.findById(10L)).thenReturn(Optional.of(hh));
        when(membershipRepository.findByHouseholdIdAndLeftOnIsNull(10L)).thenReturn(List.of());
        when(financeDebtCheckProvider.hasUnpaidDebt(10L)).thenReturn(true);
        when(householdRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(headAssignmentRepository.findByHouseholdIdAndToDateIsNull(10L)).thenReturn(Optional.empty());
        when(unitRepository.findById(1L)).thenReturn(Optional.of(unit));

        HouseholdResponse res = householdService.endHousehold(10L, req, 1L, "quanly1", "RESIDENT_MANAGER", "127.0.0.1");

        assertThat(res.getStatus()).isEqualTo(HouseholdStatus.ENDED);
        assertThat(res.getWarning()).contains("công nợ");
    }
}
