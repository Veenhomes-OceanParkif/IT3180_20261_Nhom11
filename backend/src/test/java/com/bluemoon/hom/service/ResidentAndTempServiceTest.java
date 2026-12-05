package com.bluemoon.hom.service;

import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.crypto.NationalIdCrypto;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.hom.dto.ResidentLifecycleRequest;
import com.bluemoon.hom.dto.TemporaryAbsenceRequest;
import com.bluemoon.hom.dto.TemporaryResidenceRequest;
import com.bluemoon.hom.entity.*;
import com.bluemoon.hom.repository.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ResidentService & TemporaryRecordService Unit Tests – UC-HOM-005, UC-HOM-006")
class ResidentAndTempServiceTest {

    @Mock private ResidentRepository residentRepository;
    @Mock private HouseholdRepository householdRepository;
    @Mock private HouseholdMembershipRepository membershipRepository;
    @Mock private HouseholdHeadAssignmentRepository headAssignmentRepository;
    @Mock private UnitRepository unitRepository;
    @Mock private NationalIdCrypto nationalIdCrypto;
    @Mock private HouseholdService householdService;
    @Mock private TemporaryResidenceRepository tempResidenceRepository;
    @Mock private TemporaryAbsenceRepository tempAbsenceRepository;
    @Mock private ResidentHistoryService residentHistoryService;
    @Mock private AuditLogger auditLogger;

    @InjectMocks private ResidentService residentService;
    @InjectMocks private TemporaryRecordService temporaryRecordService;

    @Test
    @DisplayName("UC-HOM-005 – Cấm phục hồi nhân khẩu từ DECEASED về ACTIVE")
    void changeLifecycle_fromDeceasedToActive_forbidden() {
        Resident res = new Resident();
        res.setId(5L);
        res.setLifecycleStatus(ResidentLifecycleStatus.DECEASED);

        ResidentLifecycleRequest req = new ResidentLifecycleRequest();
        req.setTargetStatus(ResidentLifecycleStatus.ACTIVE);
        req.setEffectiveDate(LocalDate.now());

        when(residentRepository.findById(5L)).thenReturn(Optional.of(res));

        assertThatThrownBy(() -> residentService.changeLifecycle(5L, req, 1L, "quanly1", "RESIDENT_MANAGER", "127.0.0.1"))
                .isInstanceOf(BlueMoonException.class)
                .extracting("status").isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("BR-HOM-010 – Tạm trú dưới 30 ngày → từ chối 400 Bad Request")
    void addTemporaryResidence_under30Days_throwsBadRequest() {
        HouseholdMembership mem = new HouseholdMembership();
        mem.setId(20L);
        mem.setResidentId(5L);

        Resident res = new Resident();
        res.setId(5L);
        res.setLifecycleStatus(ResidentLifecycleStatus.ACTIVE);

        TemporaryResidenceRequest req = new TemporaryResidenceRequest();
        req.setStartDate(LocalDate.of(2026, 9, 1));
        req.setEndDate(LocalDate.of(2026, 9, 30)); // 29 ngày

        when(membershipRepository.findById(20L)).thenReturn(Optional.of(mem));
        when(residentRepository.findById(5L)).thenReturn(Optional.of(res));

        assertThatThrownBy(() -> temporaryRecordService.addTemporaryResidence(
                20L, req, 1L, "quanly1", "RESIDENT_MANAGER", "127.0.0.1"))
                .isInstanceOf(BlueMoonException.class)
                .extracting("status").isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("BR-HOM-011 – Tạm vắng đúng 3 tháng (chưa vượt 3 tháng) → từ chối 400 Bad Request")
    void addTemporaryAbsence_exact3Months_throwsBadRequest() {
        HouseholdMembership mem = new HouseholdMembership();
        mem.setId(20L);
        mem.setResidentId(5L);

        Resident res = new Resident();
        res.setId(5L);
        res.setLifecycleStatus(ResidentLifecycleStatus.ACTIVE);

        TemporaryAbsenceRequest req = new TemporaryAbsenceRequest();
        req.setReason("Công tác");
        req.setStartDate(LocalDate.of(2026, 9, 1));
        req.setExpectedEndDate(LocalDate.of(2026, 12, 1)); // đúng 3 tháng

        when(membershipRepository.findById(20L)).thenReturn(Optional.of(mem));
        when(residentRepository.findById(5L)).thenReturn(Optional.of(res));

        assertThatThrownBy(() -> temporaryRecordService.addTemporaryAbsence(
                20L, req, 1L, "quanly1", "RESIDENT_MANAGER", "127.0.0.1"))
                .isInstanceOf(BlueMoonException.class)
                .extracting("status").isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("UC-HOM-006 – Chồng lấn khoảng thời gian tạm trú/tạm vắng → 409 Conflict")
    void addTemporaryResidence_overlapping_throwsConflict() {
        HouseholdMembership mem = new HouseholdMembership();
        mem.setId(20L);
        mem.setResidentId(5L);

        Resident res = new Resident();
        res.setId(5L);
        res.setLifecycleStatus(ResidentLifecycleStatus.ACTIVE);

        TemporaryResidenceRequest req = new TemporaryResidenceRequest();
        req.setStartDate(LocalDate.of(2026, 9, 1));
        req.setEndDate(LocalDate.of(2026, 10, 15));

        when(membershipRepository.findById(20L)).thenReturn(Optional.of(mem));
        when(residentRepository.findById(5L)).thenReturn(Optional.of(res));
        when(membershipRepository.findByResidentId(5L)).thenReturn(List.of(mem));
        when(tempResidenceRepository.findOverlaps(any(), any(), any(), isNull()))
                .thenReturn(List.of(new TemporaryResidence()));

        assertThatThrownBy(() -> temporaryRecordService.addTemporaryResidence(
                20L, req, 1L, "quanly1", "RESIDENT_MANAGER", "127.0.0.1"))
                .isInstanceOf(BlueMoonException.class)
                .extracting("status").isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("UC-HOM-004 LC1 – Chủ hộ rời hộ chưa có người thay: chưa xác nhận → 409; đã xác nhận → lưu kèm cảnh báo thiếu chủ hộ")
    void changeLifecycle_headDepartsWithoutReplacement_requiresConfirmThenWarns() {
        Resident head = new Resident();
        head.setId(10L);
        head.setFullName("Trần Thị C");
        head.setLifecycleStatus(ResidentLifecycleStatus.ACTIVE);

        Household hh = new Household();
        hh.setId(100L);
        hh.setHouseholdCode("HH-A1205-02");
        hh.setStatus(HouseholdStatus.ACTIVE);

        HouseholdMembership headMem = new HouseholdMembership();
        headMem.setId(1L);
        headMem.setHouseholdId(100L);
        headMem.setResidentId(10L);
        headMem.setJoinedOn(LocalDate.of(2025, 3, 1));

        HouseholdMembership otherMem = new HouseholdMembership();
        otherMem.setId(2L);
        otherMem.setHouseholdId(100L);
        otherMem.setResidentId(11L);
        otherMem.setJoinedOn(LocalDate.of(2025, 3, 1));

        HouseholdHeadAssignment assignment = new HouseholdHeadAssignment();
        assignment.setId(1L);
        assignment.setHouseholdId(100L);
        assignment.setResidentId(10L);
        assignment.setFromDate(LocalDate.of(2025, 3, 1));

        ResidentLifecycleRequest unconfirmed = new ResidentLifecycleRequest();
        unconfirmed.setTargetStatus(ResidentLifecycleStatus.MOVED_OUT);
        unconfirmed.setEffectiveDate(LocalDate.of(2026, 11, 15));
        unconfirmed.setConfirmWithoutNewHead(false);

        when(residentRepository.findById(10L)).thenReturn(Optional.of(head));
        when(membershipRepository.findByResidentIdAndLeftOnIsNull(10L)).thenReturn(Optional.of(headMem));
        when(headAssignmentRepository.findByHouseholdIdAndToDateIsNull(100L)).thenReturn(Optional.of(assignment));
        when(membershipRepository.findByHouseholdIdAndLeftOnIsNull(100L)).thenReturn(List.of(headMem, otherMem));
        when(householdRepository.findById(100L)).thenReturn(Optional.of(hh));

        assertThatThrownBy(() -> residentService.changeLifecycle(10L, unconfirmed, 1L, "quanly1", "RESIDENT_MANAGER", "127.0.0.1"))
                .isInstanceOf(BlueMoonException.class)
                .extracting("status").isEqualTo(HttpStatus.CONFLICT);

        // Khi cán bộ xác nhận confirmWithoutNewHead = true → cho phép lưu kèm cảnh báo
        ResidentLifecycleRequest confirmed = new ResidentLifecycleRequest();
        confirmed.setTargetStatus(ResidentLifecycleStatus.MOVED_OUT);
        confirmed.setEffectiveDate(LocalDate.of(2026, 11, 15));
        confirmed.setConfirmWithoutNewHead(true);

        String expectedWarn = HouseholdService.missingHeadWarning("HH-A1205-02");
        when(householdService.vacateCurrentHead(eq(hh), eq(LocalDate.of(2026, 11, 15)), any(), eq(1L), eq("quanly1"), eq("RESIDENT_MANAGER"), eq("127.0.0.1")))
                .thenReturn(expectedWarn);
        when(residentRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(householdService.toMemberResponse(any(), any(), any(), any(), anyBoolean(), eq("RESIDENT_MANAGER"), eq(expectedWarn)))
                .thenReturn(com.bluemoon.hom.dto.ResidentResponse.builder()
                        .id(10L)
                        .lifecycleStatus(ResidentLifecycleStatus.MOVED_OUT)
                        .warning(expectedWarn)
                        .build());

        var res = residentService.changeLifecycle(10L, confirmed, 1L, "quanly1", "RESIDENT_MANAGER", "127.0.0.1");
        assertThat(res.getLifecycleStatus()).isEqualTo(ResidentLifecycleStatus.MOVED_OUT);
        assertThat(res.getWarning()).contains("thiếu chủ hộ");
    }
}
