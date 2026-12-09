package com.bluemoon.hom.service;

import com.bluemoon.common.audit.AuditActionType;
import com.bluemoon.common.audit.AuditLogRequest;
import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.audit.AuditTargetType;
import com.bluemoon.common.crypto.NationalIdCrypto;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.hom.dto.*;
import com.bluemoon.hom.entity.*;
import com.bluemoon.hom.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Nghiệp vụ quản lý Nhân khẩu và Tra cứu nhân khẩu (UC-HOM-005, UC-HOM-007).
 */
@Service
@RequiredArgsConstructor
public class ResidentService {

    private final ResidentRepository residentRepository;
    private final HouseholdRepository householdRepository;
    private final HouseholdMembershipRepository membershipRepository;
    private final HouseholdHeadAssignmentRepository headAssignmentRepository;
    private final UnitRepository unitRepository;
    private final NationalIdCrypto nationalIdCrypto;
    private final HouseholdService householdService;
    private final TemporaryRecordService temporaryRecordService;
    private final ResidentHistoryService residentHistoryService;
    private final AuditLogger auditLogger;

    @Transactional
    public ResidentResponse addResident(Long householdId, ResidentCreateRequest req,
                                        Long actorId, String actorUsername, String actorRole, String clientIp) {
        Household hh = householdRepository.findById(householdId)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy hộ gia đình với ID: " + householdId));
        if (hh.getStatus() != HouseholdStatus.ACTIVE) {
            throw BlueMoonException.badRequest("Hộ gia đình đã kết thúc cư trú, không thể thêm nhân khẩu");
        }
        if (req.getResidenceType() == ResidenceType.TEMPORARY_RESIDENCE && req.getTemporaryResidence() == null) {
            throw BlueMoonException.badRequest("Với loại cư trú TEMPORARY_RESIDENCE, bắt buộc nhập thông tin tạm trú (startDate, endDate >= 30 ngày)");
        }
        if (req.getResidenceType() == ResidenceType.TEMPORARY_ABSENCE && req.getTemporaryAbsence() == null) {
            throw BlueMoonException.badRequest("Với loại cư trú TEMPORARY_ABSENCE, bắt buộc nhập thông tin tạm vắng (reason, startDate, expectedEndDate > 3 tháng)");
        }

        Resident resident = new Resident();
        resident.setFullName(req.getFullName().trim());
        resident.setDateOfBirth(req.getDateOfBirth());
        resident.setGender(req.getGender());
        resident.setHometown(blankToNull(req.getHometown()));
        resident.setOccupation(blankToNull(req.getOccupation()));
        resident.setPhone(blankToNull(req.getPhone()));
        resident.setEmail(blankToNull(req.getEmail()));
        resident.setLifecycleStatus(ResidentLifecycleStatus.ACTIVE);

        applyNationalId(resident, req.getNationalId(), null);
        Resident savedRes = residentRepository.save(resident);

        LocalDate joinedOn = req.getJoinedOn() != null ? req.getJoinedOn() : LocalDate.now();
        if (joinedOn.isBefore(hh.getStartedOn())) {
            throw BlueMoonException.badRequest("Ngày gia nhập hộ không được trước ngày bắt đầu của hộ (" + hh.getStartedOn() + ")");
        }

        HouseholdMembership membership = new HouseholdMembership();
        membership.setHouseholdId(hh.getId());
        membership.setResidentId(savedRes.getId());
        membership.setRelationshipToHead(req.getRelationshipToHead().trim());
        membership.setResidenceType(req.getResidenceType());
        membership.setJoinedOn(joinedOn);
        HouseholdMembership savedMem = membershipRepository.save(membership);

        if (req.getResidenceType() == ResidenceType.TEMPORARY_RESIDENCE) {
            temporaryRecordService.createTempResidenceForMembership(savedMem, req.getTemporaryResidence(), actorUsername);
        } else if (req.getResidenceType() == ResidenceType.TEMPORARY_ABSENCE) {
            temporaryRecordService.createTempAbsenceForMembership(savedMem, req.getTemporaryAbsence(), actorUsername);
        }

        residentHistoryService.record(
                savedRes.getId(),
                hh.getId(),
                "RESIDENT_ADDED",
                null,
                Map.of("householdCode", hh.getHouseholdCode(),
                        "relationshipToHead", savedMem.getRelationshipToHead(),
                        "residenceType", savedMem.getResidenceType().name()),
                joinedOn,
                actorUsername
        );

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.RESIDENT_CREATED)
                .targetType(AuditTargetType.RESIDENT)
                .targetId(String.valueOf(savedRes.getId()))
                .details("Thêm nhân khẩu '" + savedRes.getFullName() + "' vào hộ " + hh.getHouseholdCode())
                .clientIp(clientIp)
                .build());

        Unit unit = unitRepository.findById(hh.getUnitId()).orElse(null);
        return householdService.toMemberResponse(savedRes, savedMem, hh, unit, false, actorRole);
    }

    @Transactional
    public ResidentResponse updateResident(Long residentId, ResidentUpdateRequest req,
                                           Long actorId, String actorUsername, String actorRole, String clientIp) {
        Resident res = residentRepository.findById(residentId)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy nhân khẩu với ID: " + residentId));
        if (res.getLifecycleStatus() == ResidentLifecycleStatus.DECEASED) {
            throw BlueMoonException.badRequest("Nhân khẩu đã ở trạng thái DECEASED, không thể chỉnh sửa hồ sơ");
        }

        Optional<HouseholdMembership> activeMem = membershipRepository.findByResidentIdAndLeftOnIsNull(residentId);
        boolean isHead = activeMem.isPresent() && headAssignmentRepository
                .findByHouseholdIdAndToDateIsNull(activeMem.get().getHouseholdId())
                .map(a -> a.getResidentId().equals(residentId))
                .orElse(false);
        if (isHead && (req.getPhone() == null || req.getPhone().isBlank())) {
            throw BlueMoonException.badRequest("Số điện thoại của chủ hộ không được để trống (đúng 10 chữ số)");
        }

        String oldName = res.getFullName();
        res.setFullName(req.getFullName().trim());
        res.setDateOfBirth(req.getDateOfBirth());
        res.setGender(req.getGender());
        res.setHometown(blankToNull(req.getHometown()));
        res.setOccupation(blankToNull(req.getOccupation()));
        res.setPhone(blankToNull(req.getPhone()));
        res.setEmail(blankToNull(req.getEmail()));
        applyNationalId(res, req.getNationalId(), res.getId());
        Resident saved = residentRepository.save(res);

        if (activeMem.isPresent() && req.getRelationshipToHead() != null && !req.getRelationshipToHead().isBlank()) {
            HouseholdMembership mem = activeMem.get();
            if (!isHead) {
                mem.setRelationshipToHead(req.getRelationshipToHead().trim());
                membershipRepository.save(mem);
            }
        }

        residentHistoryService.record(
                saved.getId(),
                activeMem.map(HouseholdMembership::getHouseholdId).orElse(null),
                "RESIDENT_UPDATED",
                Map.of("fullName", oldName),
                Map.of("fullName", saved.getFullName()),
                LocalDate.now(),
                actorUsername
        );

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.RESIDENT_UPDATED)
                .targetType(AuditTargetType.RESIDENT)
                .targetId(String.valueOf(saved.getId()))
                .details("Cập nhật hồ sơ nhân khẩu '" + saved.getFullName() + "'")
                .clientIp(clientIp)
                .build());

        return toDetailResponse(saved, actorRole);
    }

    @Transactional
    public ResidentResponse changeLifecycle(Long residentId, ResidentLifecycleRequest req,
                                            Long actorId, String actorUsername, String actorRole, String clientIp) {
        Resident res = residentRepository.findById(residentId)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy nhân khẩu với ID: " + residentId));

        if (res.getLifecycleStatus() == ResidentLifecycleStatus.DECEASED) {
            throw BlueMoonException.badRequest("Không thể thay đổi trạng thái của nhân khẩu đã qua đời (cấm phục hồi từ DECEASED)");
        }
        if (req.getTargetStatus() == ResidentLifecycleStatus.ACTIVE) {
            throw BlueMoonException.badRequest("Chỉ được chuyển trạng thái sang MOVED_OUT hoặc DECEASED");
        }
        if (res.getLifecycleStatus() == req.getTargetStatus()) {
            throw BlueMoonException.badRequest("Nhân khẩu đã ở trạng thái " + req.getTargetStatus());
        }

        Optional<HouseholdMembership> memOpt = membershipRepository.findByResidentIdAndLeftOnIsNull(residentId);
        String headWarning = null;
        if (memOpt.isPresent()) {
            HouseholdMembership mem = memOpt.get();
            if (req.getEffectiveDate().isBefore(mem.getJoinedOn())) {
                throw BlueMoonException.badRequest("Ngày hiệu lực không được trước ngày vào hộ (" + mem.getJoinedOn() + ")");
            }
            headWarning = handleHeadDepartureIfNeeded(mem.getHouseholdId(), residentId, req.getEffectiveDate(),
                    req.getNewHeadResidentId(), req.isConfirmWithoutNewHead(), req.getReason(),
                    actorId, actorUsername, actorRole, clientIp);
            mem.setLeftOn(req.getEffectiveDate());
            membershipRepository.save(mem);
        }

        ResidentLifecycleStatus oldStatus = res.getLifecycleStatus();
        res.setLifecycleStatus(req.getTargetStatus());
        Resident saved = residentRepository.save(res);

        String eventType = req.getTargetStatus() == ResidentLifecycleStatus.DECEASED
                ? AuditActionType.RESIDENT_DECEASED
                : AuditActionType.RESIDENT_MOVED_OUT;

        residentHistoryService.record(
                saved.getId(),
                memOpt.map(HouseholdMembership::getHouseholdId).orElse(null),
                eventType,
                Map.of("lifecycleStatus", oldStatus.name()),
                Map.of("lifecycleStatus", saved.getLifecycleStatus().name(), "reason", req.getReason() != null ? req.getReason() : ""),
                req.getEffectiveDate(),
                actorUsername
        );

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(eventType)
                .targetType(AuditTargetType.RESIDENT)
                .targetId(String.valueOf(saved.getId()))
                .details("Chuyển trạng thái nhân khẩu '" + saved.getFullName() + "' sang " + saved.getLifecycleStatus())
                .clientIp(clientIp)
                .build());

        return toDetailResponse(saved, actorRole, headWarning);
    }

    @Transactional
    public ResidentResponse transferResident(Long residentId, ResidentTransferRequest req,
                                             Long actorId, String actorUsername, String actorRole, String clientIp) {
        Resident res = residentRepository.findById(residentId)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy nhân khẩu với ID: " + residentId));
        if (res.getLifecycleStatus() != ResidentLifecycleStatus.ACTIVE) {
            throw BlueMoonException.badRequest("Chỉ nhân khẩu ở trạng thái ACTIVE mới được chuyển hộ");
        }

        Household targetHh = householdRepository.findById(req.getTargetHouseholdId())
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy hộ gia đình đích với ID: " + req.getTargetHouseholdId()));
        if (targetHh.getStatus() != HouseholdStatus.ACTIVE) {
            throw BlueMoonException.badRequest("Hộ gia đình đích đã kết thúc cư trú");
        }

        Optional<HouseholdMembership> oldMemOpt = membershipRepository.findByResidentIdAndLeftOnIsNull(residentId);
        Long oldHouseholdId = null;
        String headWarning = null;
        if (oldMemOpt.isPresent()) {
            HouseholdMembership oldMem = oldMemOpt.get();
            oldHouseholdId = oldMem.getHouseholdId();
            if (oldHouseholdId.equals(targetHh.getId())) {
                throw BlueMoonException.badRequest("Nhân khẩu hiện đã thuộc hộ gia đình này");
            }
            if (req.getEffectiveDate().isBefore(oldMem.getJoinedOn())) {
                throw BlueMoonException.badRequest("Ngày chuyển hộ không được trước ngày vào hộ hiện tại (" + oldMem.getJoinedOn() + ")");
            }
            headWarning = handleHeadDepartureIfNeeded(oldHouseholdId, residentId, req.getEffectiveDate(),
                    req.getNewHeadResidentId(), req.isConfirmWithoutNewHead(), req.getReason(),
                    actorId, actorUsername, actorRole, clientIp);
            oldMem.setLeftOn(req.getEffectiveDate());
            membershipRepository.save(oldMem);
        }

        HouseholdMembership newMem = new HouseholdMembership();
        newMem.setHouseholdId(targetHh.getId());
        newMem.setResidentId(residentId);
        newMem.setRelationshipToHead(req.getRelationshipToHead().trim());
        newMem.setResidenceType(ResidenceType.PERMANENT_RESIDENCE);
        newMem.setJoinedOn(req.getEffectiveDate());
        membershipRepository.save(newMem);

        residentHistoryService.record(
                residentId,
                targetHh.getId(),
                AuditActionType.RESIDENT_TRANSFERRED,
                oldHouseholdId != null ? Map.of("householdId", oldHouseholdId) : null,
                Map.of("householdId", targetHh.getId(), "householdCode", targetHh.getHouseholdCode()),
                req.getEffectiveDate(),
                actorUsername
        );

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.RESIDENT_TRANSFERRED)
                .targetType(AuditTargetType.RESIDENT)
                .targetId(String.valueOf(residentId))
                .details("Chuyển nhân khẩu '" + res.getFullName() + "' sang hộ " + targetHh.getHouseholdCode())
                .clientIp(clientIp)
                .build());

        return toDetailResponse(res, actorRole, headWarning);
    }

    @Transactional(readOnly = true)
    public Page<ResidentResponse> searchResidents(String fullName,
                                                  String nationalId,
                                                  ResidentLifecycleStatus lifecycleStatus,
                                                  String unitCode,
                                                  Integer floorNumber,
                                                  ResidenceType residenceType,
                                                  String relationshipToHead,
                                                  Pageable pageable,
                                                  String actorRole) {
        String hash = null;
        String normalizedNid = nationalIdCrypto.normalize(nationalId);
        if (normalizedNid != null) {
            nationalIdCrypto.requireValid(normalizedNid);
            hash = nationalIdCrypto.hash(normalizedNid);
        }

        return residentRepository.search(
                        blankToLike(fullName),
                        hash,
                        lifecycleStatus,
                        blankToLike(unitCode),
                        floorNumber,
                        residenceType,
                        blankToLike(relationshipToHead),
                        pageable)
                .map(r -> toDetailResponse(r, actorRole));
    }

    @Transactional(readOnly = true)
    public ResidentResponse getResidentDetail(Long residentId, String actorRole) {
        Resident res = residentRepository.findById(residentId)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy nhân khẩu với ID: " + residentId));
        return toDetailResponse(res, actorRole);
    }

    @Transactional
    public byte[] exportResidentsExcel(String fullName,
                                       String nationalId,
                                       ResidentLifecycleStatus lifecycleStatus,
                                       String unitCode,
                                       Integer floorNumber,
                                       ResidenceType residenceType,
                                       String relationshipToHead,
                                       Long actorId, String actorUsername, String actorRole, String clientIp) {
        List<ResidentResponse> items = searchResidents(
                fullName, nationalId, lifecycleStatus, unitCode, floorNumber, residenceType, relationshipToHead,
                Pageable.unpaged(), actorRole).getContent();

        DateTimeFormatter dmy = DateTimeFormatter.ofPattern("dd/MM/yyyy");
        List<String> headers = List.of(
                "STT", "Họ tên", "Ngày sinh", "Giới tính", "CCCD/CMND", "Số điện thoại",
                "Quê quán", "Nghề nghiệp", "Căn hộ", "Hộ gia đình",
                "Quan hệ với chủ hộ", "Loại cư trú", "Trạng thái");
        List<List<String>> rows = new ArrayList<>();
        int stt = 1;
        for (ResidentResponse r : items) {
            rows.add(List.of(
                    String.valueOf(stt++),
                    safeText(r.getFullName()),
                    r.getDateOfBirth() != null ? r.getDateOfBirth().format(dmy) : "",
                    genderLabel(r.getGender()),
                    safeText(r.getNationalId()),
                    safeText(r.getPhone()),
                    safeText(r.getHometown()),
                    safeText(r.getOccupation()),
                    safeText(r.getUnitCode()),
                    safeText(r.getHouseholdCode()),
                    safeText(r.getRelationshipToHead()),
                    residenceLabel(r.getResidenceType()),
                    r.getLifecycleStatus() != null ? r.getLifecycleStatus().name() : ""
            ));
        }

        byte[] xlsx = SimpleXlsxExporter.exportSheet("Danh sach nhan khau", headers, rows);

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.HOM_EXPORTED)
                .targetType(AuditTargetType.RESIDENT)
                .details("Xuất danh sách " + items.size() + " nhân khẩu ra Excel")
                .clientIp(clientIp)
                .build());

        return xlsx;
    }

    private static String safeText(String val) {
        return val != null ? val : "";
    }

    private static String genderLabel(Gender gender) {
        if (gender == null) return "";
        return switch (gender) {
            case MALE -> "Nam";
            case FEMALE -> "Nữ";
            case OTHER -> "Khác";
        };
    }

    private static String residenceLabel(ResidenceType type) {
        if (type == null) return "";
        return switch (type) {
            case PERMANENT_RESIDENCE -> "Thường trú";
            case TEMPORARY_RESIDENCE -> "Tạm trú";
            case TEMPORARY_ABSENCE -> "Tạm vắng";
        };
    }

    private String handleHeadDepartureIfNeeded(Long householdId,
                                               Long departingResidentId,
                                               LocalDate effectiveDate,
                                               Long newHeadResidentId,
                                               boolean confirmWithoutNewHead,
                                               String reason,
                                               Long actorId, String actorUsername, String actorRole, String clientIp) {
        Optional<HouseholdHeadAssignment> headOpt = headAssignmentRepository.findByHouseholdIdAndToDateIsNull(householdId);
        if (headOpt.isEmpty() || !headOpt.get().getResidentId().equals(departingResidentId)) {
            return null;
        }
        List<HouseholdMembership> others = membershipRepository.findByHouseholdIdAndLeftOnIsNull(householdId)
                .stream()
                .filter(m -> !m.getResidentId().equals(departingResidentId))
                .toList();

        if (!others.isEmpty()) {
            Household hh = householdRepository.findById(householdId)
                    .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy hộ gia đình"));
            if (newHeadResidentId == null) {
                if (!confirmWithoutNewHead) {
                    throw BlueMoonException.conflict(
                            "Nhân khẩu đang là chủ hộ của hộ còn thành viên đang cư trú. Vui lòng chọn chủ hộ mới (newHeadResidentId) "
                                    + "hoặc xác nhận để hộ tạm ở trạng thái thiếu chủ hộ (confirmWithoutNewHead=true).");
                }
                return householdService.vacateCurrentHead(
                        hh, effectiveDate,
                        reason != null ? reason : "Chủ hộ rời hộ khi chưa có người thay",
                        actorId, actorUsername, actorRole, clientIp);
            }
            householdService.performHeadChange(hh, newHeadResidentId, effectiveDate,
                    reason != null ? reason : "Bàn giao chủ hộ khi chủ hộ cũ rời hộ",
                    null, actorId, actorUsername, actorRole, clientIp);
            return null;
        } else {
            // Thành viên cuối cùng rời hộ -> đóng bản ghi chủ hộ để tránh mồ côi
            HouseholdHeadAssignment currentHead = headOpt.get();
            currentHead.setToDate(effectiveDate);
            headAssignmentRepository.saveAndFlush(currentHead);
            return null;
        }
    }

    private void applyNationalId(Resident res, String rawNid, Long excludeId) {
        String nid = nationalIdCrypto.normalize(rawNid);
        if (nid == null) {
            res.setNationalIdEnc(null);
            res.setNationalIdHash(null);
            res.setNationalIdLast4(null);
            return;
        }
        NationalIdCrypto.Protected p = nationalIdCrypto.protect(nid);
        residentRepository.findByNationalIdHash(p.hash()).ifPresent(dup -> {
            if (excludeId == null || !dup.getId().equals(excludeId)) {
                throw BlueMoonException.conflict("CCCD/CMND đã thuộc nhân khẩu khác: " + dup.getFullName() + " (ID=" + dup.getId() + ")");
            }
        });
        res.setNationalIdEnc(p.cipher());
        res.setNationalIdHash(p.hash());
        res.setNationalIdLast4(p.last4());
    }

    private ResidentResponse toDetailResponse(Resident r, String actorRole) {
        return toDetailResponse(r, actorRole, null);
    }

    private ResidentResponse toDetailResponse(Resident r, String actorRole, String warning) {
        Optional<HouseholdMembership> memOpt = membershipRepository.findByResidentIdAndLeftOnIsNull(r.getId());
        HouseholdMembership mem = memOpt.orElse(null);
        Household hh = mem != null ? householdRepository.findById(mem.getHouseholdId()).orElse(null) : null;
        Unit unit = hh != null ? unitRepository.findById(hh.getUnitId()).orElse(null) : null;
        boolean isHead = hh != null && headAssignmentRepository.findByHouseholdIdAndToDateIsNull(hh.getId())
                .map(a -> a.getResidentId().equals(r.getId()))
                .orElse(false);
        return householdService.toMemberResponse(r, mem, hh, unit, isHead, actorRole, warning);
    }

    private String blankToLike(String s) {
        if (s == null || s.isBlank()) return null;
        return "%" + s.trim().toLowerCase() + "%";
    }

    private String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}
