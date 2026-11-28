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
}
