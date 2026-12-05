package com.bluemoon.hom.service;

import com.bluemoon.common.audit.AuditActionType;
import com.bluemoon.common.audit.AuditLogRequest;
import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.audit.AuditTargetType;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.hom.dto.*;
import com.bluemoon.hom.entity.*;
import com.bluemoon.hom.repository.HouseholdMembershipRepository;
import com.bluemoon.hom.repository.ResidentRepository;
import com.bluemoon.hom.repository.TemporaryAbsenceRepository;
import com.bluemoon.hom.repository.TemporaryResidenceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

/**
 * Nghiệp vụ quản lý Tạm trú / Tạm vắng (UC-HOM-006, BR-HOM-009, BR-HOM-010, BR-HOM-011).
 */
@Service
@RequiredArgsConstructor
public class TemporaryRecordService {

    private final HouseholdMembershipRepository membershipRepository;
    private final ResidentRepository residentRepository;
    private final TemporaryResidenceRepository tempResidenceRepository;
    private final TemporaryAbsenceRepository tempAbsenceRepository;
    private final ResidentHistoryService residentHistoryService;
    private final AuditLogger auditLogger;

    @Transactional(readOnly = true)
    public TemporaryRecordsResponse getRecords(Long membershipId) {
        HouseholdMembership mem = membershipRepository.findById(membershipId)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy thông tin thành viên hộ với ID: " + membershipId));
        Resident res = residentRepository.findById(mem.getResidentId())
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy nhân khẩu"));

        List<TemporaryRecordsResponse.TemporaryResidenceItem> residences = tempResidenceRepository
                .findByMembershipIdOrderByStartDateDesc(membershipId).stream()
                .map(tr -> TemporaryRecordsResponse.TemporaryResidenceItem.builder()
                        .id(tr.getId())
                        .membershipId(tr.getMembershipId())
                        .startDate(tr.getStartDate())
                        .endDate(tr.getEndDate())
                        .note(tr.getNote())
                        .build())
                .toList();

        List<TemporaryRecordsResponse.TemporaryAbsenceItem> absences = tempAbsenceRepository
                .findByMembershipIdOrderByStartDateDesc(membershipId).stream()
                .map(ta -> TemporaryRecordsResponse.TemporaryAbsenceItem.builder()
                        .id(ta.getId())
                        .membershipId(ta.getMembershipId())
                        .reason(ta.getReason())
                        .startDate(ta.getStartDate())
                        .expectedEndDate(ta.getExpectedEndDate())
                        .actualEndDate(ta.getActualEndDate())
                        .build())
                .toList();

        return TemporaryRecordsResponse.builder()
                .membershipId(mem.getId())
                .residentId(res.getId())
                .residentName(res.getFullName())
                .currentResidenceType(mem.getResidenceType().name())
                .temporaryResidences(residences)
                .temporaryAbsences(absences)
                .build();
    }

    @Transactional
    public TemporaryRecordsResponse.TemporaryResidenceItem addTemporaryResidence(
            Long membershipId, TemporaryResidenceRequest req,
            Long actorId, String actorUsername, String actorRole, String clientIp) {

        HouseholdMembership mem = requireActiveMembership(membershipId);
        Resident res = residentRepository.findById(mem.getResidentId())
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy nhân khẩu"));

        TemporaryResidence saved = createTempResidenceForMembership(mem, req, actorUsername);
        mem.setResidenceType(ResidenceType.TEMPORARY_RESIDENCE);
        membershipRepository.save(mem);

        residentHistoryService.record(
                res.getId(),
                mem.getHouseholdId(),
                AuditActionType.TEMP_RESIDENCE_RECORDED,
                null,
                Map.of("startDate", saved.getStartDate().toString(), "endDate", saved.getEndDate().toString()),
                saved.getStartDate(),
                actorUsername
        );

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.TEMP_RESIDENCE_RECORDED)
                .targetType(AuditTargetType.RESIDENT)
                .targetId(String.valueOf(res.getId()))
                .details("Ghi nhận tạm trú cho '" + res.getFullName() + "' từ " + saved.getStartDate() + " đến " + saved.getEndDate())
                .clientIp(clientIp)
                .build());

        return TemporaryRecordsResponse.TemporaryResidenceItem.builder()
                .id(saved.getId())
                .membershipId(saved.getMembershipId())
                .startDate(saved.getStartDate())
                .endDate(saved.getEndDate())
                .note(saved.getNote())
                .build();
    }

    @Transactional
    public TemporaryRecordsResponse.TemporaryResidenceItem updateTemporaryResidence(
            Long id, TemporaryResidenceUpdateRequest req,
            Long actorId, String actorUsername, String actorRole, String clientIp) {

        TemporaryResidence tr = tempResidenceRepository.findById(id)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy bản ghi tạm trú với ID: " + id));
        HouseholdMembership mem = requireActiveMembership(tr.getMembershipId());

        if (req.getEndDate().isBefore(req.getStartDate())) {
            throw BlueMoonException.badRequest("Ngày kết thúc không được trước ngày bắt đầu");
        }
        if (!req.isEndEarly()) {
            validateTempResidenceDuration(req.getStartDate(), req.getEndDate());
        }
        checkNoOverlap(mem.getResidentId(), req.getStartDate(), req.getEndDate(), tr.getId(), null);

        tr.setStartDate(req.getStartDate());
        tr.setEndDate(req.getEndDate());
        tr.setNote(req.getNote());
        TemporaryResidence saved = tempResidenceRepository.save(tr);

        if (req.isEndEarly()) {
            mem.setResidenceType(ResidenceType.PERMANENT_RESIDENCE);
            membershipRepository.save(mem);
            residentHistoryService.record(
                    mem.getResidentId(), mem.getHouseholdId(),
                    "TEMP_RESIDENCE_ENDED",
                    Map.of("residenceType", ResidenceType.TEMPORARY_RESIDENCE.name()),
                    Map.of("residenceType", ResidenceType.PERMANENT_RESIDENCE.name(), "endDate", saved.getEndDate().toString()),
                    saved.getEndDate(), actorUsername);
        } else {
            residentHistoryService.record(
                    mem.getResidentId(), mem.getHouseholdId(),
                    "TEMP_RESIDENCE_EXTENDED",
                    null,
                    Map.of("startDate", saved.getStartDate().toString(), "endDate", saved.getEndDate().toString()),
                    LocalDate.now(), actorUsername);
        }

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.TEMP_RESIDENCE_RECORDED)
                .targetType(AuditTargetType.RESIDENT)
                .targetId(String.valueOf(mem.getResidentId()))
                .details((req.isEndEarly() ? "Kết thúc sớm tạm trú" : "Cập nhật/gia hạn tạm trú")
                        + " đến " + saved.getEndDate())
                .clientIp(clientIp)
                .build());

        return TemporaryRecordsResponse.TemporaryResidenceItem.builder()
                .id(saved.getId())
                .membershipId(saved.getMembershipId())
                .startDate(saved.getStartDate())
                .endDate(saved.getEndDate())
                .note(saved.getNote())
                .build();
    }

    @Transactional
    public TemporaryRecordsResponse.TemporaryAbsenceItem addTemporaryAbsence(
            Long membershipId, TemporaryAbsenceRequest req,
            Long actorId, String actorUsername, String actorRole, String clientIp) {

        HouseholdMembership mem = requireActiveMembership(membershipId);
        Resident res = residentRepository.findById(mem.getResidentId())
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy nhân khẩu"));

        TemporaryAbsence saved = createTempAbsenceForMembership(mem, req, actorUsername);
        mem.setResidenceType(ResidenceType.TEMPORARY_ABSENCE);
        membershipRepository.save(mem);

        residentHistoryService.record(
                res.getId(),
                mem.getHouseholdId(),
                AuditActionType.TEMP_ABSENCE_RECORDED,
                null,
                Map.of("startDate", saved.getStartDate().toString(),
                        "expectedEndDate", saved.getExpectedEndDate().toString(),
                        "reason", saved.getReason()),
                saved.getStartDate(),
                actorUsername
        );

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.TEMP_ABSENCE_RECORDED)
                .targetType(AuditTargetType.RESIDENT)
                .targetId(String.valueOf(res.getId()))
                .details("Ghi nhận tạm vắng cho '" + res.getFullName() + "' từ " + saved.getStartDate()
                        + ", dự kiến về " + saved.getExpectedEndDate())
                .clientIp(clientIp)
                .build());

        return TemporaryRecordsResponse.TemporaryAbsenceItem.builder()
                .id(saved.getId())
                .membershipId(saved.getMembershipId())
                .reason(saved.getReason())
                .startDate(saved.getStartDate())
                .expectedEndDate(saved.getExpectedEndDate())
                .actualEndDate(saved.getActualEndDate())
                .build();
    }

    @Transactional
    public TemporaryRecordsResponse.TemporaryAbsenceItem updateTemporaryAbsence(
            Long id, TemporaryAbsenceUpdateRequest req,
            Long actorId, String actorUsername, String actorRole, String clientIp) {

        TemporaryAbsence ta = tempAbsenceRepository.findById(id)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy bản ghi tạm vắng với ID: " + id));
        HouseholdMembership mem = requireActiveMembership(ta.getMembershipId());

        if (req.getReason() != null && !req.getReason().isBlank()) {
            ta.setReason(req.getReason().trim());
        }
        if (req.getExpectedEndDate() != null) {
            validateTempAbsenceDuration(ta.getStartDate(), req.getExpectedEndDate());
            ta.setExpectedEndDate(req.getExpectedEndDate());
        }
        if (req.getActualEndDate() != null) {
            if (req.getActualEndDate().isBefore(ta.getStartDate())) {
                throw BlueMoonException.badRequest("Ngày về thực tế không được trước ngày đi (" + ta.getStartDate() + ")");
            }
            checkNoOverlap(mem.getResidentId(), ta.getStartDate(), req.getActualEndDate(), null, ta.getId());
            ta.setActualEndDate(req.getActualEndDate());
            mem.setResidenceType(ResidenceType.PERMANENT_RESIDENCE);
            membershipRepository.save(mem);
            residentHistoryService.record(
                    mem.getResidentId(), mem.getHouseholdId(),
                    "TEMP_ABSENCE_RETURNED",
                    Map.of("residenceType", ResidenceType.TEMPORARY_ABSENCE.name()),
                    Map.of("residenceType", ResidenceType.PERMANENT_RESIDENCE.name(), "actualEndDate", req.getActualEndDate().toString()),
                    req.getActualEndDate(), actorUsername);
        } else {
            LocalDate effectiveEnd = ta.getActualEndDate() != null ? ta.getActualEndDate() : ta.getExpectedEndDate();
            checkNoOverlap(mem.getResidentId(), ta.getStartDate(), effectiveEnd, null, ta.getId());
        }

        TemporaryAbsence saved = tempAbsenceRepository.save(ta);

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.TEMP_ABSENCE_RECORDED)
                .targetType(AuditTargetType.RESIDENT)
                .targetId(String.valueOf(mem.getResidentId()))
                .details(req.getActualEndDate() != null
                        ? "Ghi nhận ngày về thực tế tạm vắng: " + req.getActualEndDate()
                        : "Cập nhật/gia hạn tạm vắng đến " + saved.getExpectedEndDate())
                .clientIp(clientIp)
                .build());

        return TemporaryRecordsResponse.TemporaryAbsenceItem.builder()
                .id(saved.getId())
                .membershipId(saved.getMembershipId())
                .reason(saved.getReason())
                .startDate(saved.getStartDate())
                .expectedEndDate(saved.getExpectedEndDate())
                .actualEndDate(saved.getActualEndDate())
                .build();
    }

    /** Dùng khi tạo mới nhân khẩu kèm thông tin tạm trú ở UC-HOM-005. */
    public TemporaryResidence createTempResidenceForMembership(HouseholdMembership mem, TemporaryResidenceRequest req, String actorUsername) {
        if (req.getEndDate().isBefore(req.getStartDate())) {
            throw BlueMoonException.badRequest("Ngày kết thúc tạm trú không được trước ngày bắt đầu");
        }
        validateTempResidenceDuration(req.getStartDate(), req.getEndDate());
        checkNoOverlap(mem.getResidentId(), req.getStartDate(), req.getEndDate(), null, null);

        TemporaryResidence tr = new TemporaryResidence();
        tr.setMembershipId(mem.getId());
        tr.setStartDate(req.getStartDate());
        tr.setEndDate(req.getEndDate());
        tr.setNote(req.getNote());
        return tempResidenceRepository.save(tr);
    }

    /** Dùng khi tạo mới nhân khẩu kèm thông tin tạm vắng ở UC-HOM-005. */
    public TemporaryAbsence createTempAbsenceForMembership(HouseholdMembership mem, TemporaryAbsenceRequest req, String actorUsername) {
        if (req.getReason() == null || req.getReason().isBlank()) {
            throw BlueMoonException.badRequest("Lý do tạm vắng không được để trống");
        }
        if (req.getExpectedEndDate().isBefore(req.getStartDate())) {
            throw BlueMoonException.badRequest("Ngày về dự kiến không được trước ngày đi");
        }
        validateTempAbsenceDuration(req.getStartDate(), req.getExpectedEndDate());
        checkNoOverlap(mem.getResidentId(), req.getStartDate(), req.getExpectedEndDate(), null, null);

        TemporaryAbsence ta = new TemporaryAbsence();
        ta.setMembershipId(mem.getId());
        ta.setReason(req.getReason().trim());
        ta.setStartDate(req.getStartDate());
        ta.setExpectedEndDate(req.getExpectedEndDate());
        return tempAbsenceRepository.save(ta);
    }

    private HouseholdMembership requireActiveMembership(Long membershipId) {
        HouseholdMembership mem = membershipRepository.findById(membershipId)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy thông tin thành viên hộ với ID: " + membershipId));
        if (mem.getLeftOn() != null) {
            throw BlueMoonException.badRequest("Thành viên đã rời hộ, không thể cập nhật tạm trú / tạm vắng");
        }
        Resident res = residentRepository.findById(mem.getResidentId())
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy nhân khẩu"));
        if (res.getLifecycleStatus() != ResidentLifecycleStatus.ACTIVE) {
            throw BlueMoonException.badRequest("Nhân khẩu không ở trạng thái ACTIVE");
        }
        return mem;
    }

    private void validateTempResidenceDuration(LocalDate start, LocalDate end) {
        if (ChronoUnit.DAYS.between(start, end) < 30) {
            throw BlueMoonException.badRequest("Theo quy định dự án (BR-HOM-010), tạm trú phải có thời hạn từ 30 ngày trở lên");
        }
    }

    private void validateTempAbsenceDuration(LocalDate start, LocalDate expectedEnd) {
        if (!expectedEnd.isAfter(start.plusMonths(3))) {
            throw BlueMoonException.badRequest("Theo quy định dự án (BR-HOM-011), tạm vắng phải có thời hạn trên 3 tháng");
        }
    }

    private void checkNoOverlap(Long residentId, LocalDate start, LocalDate end, Long excludeTrId, Long excludeTaId) {
        List<Long> membershipIds = membershipRepository.findByResidentId(residentId)
                .stream().map(HouseholdMembership::getId).toList();
        if (membershipIds.isEmpty()) return;

        if (!tempResidenceRepository.findOverlaps(membershipIds, start, end, excludeTrId).isEmpty()
                || !tempAbsenceRepository.findOverlaps(membershipIds, start, end, excludeTaId).isEmpty()) {
            throw BlueMoonException.conflict("Thời gian tạm trú / tạm vắng bị chồng lấn với bản ghi hiệu lực khác của nhân khẩu");
        }
    }
}
