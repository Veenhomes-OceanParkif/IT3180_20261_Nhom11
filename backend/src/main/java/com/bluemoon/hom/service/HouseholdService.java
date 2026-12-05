package com.bluemoon.hom.service;

import com.bluemoon.common.audit.AuditActionType;
import com.bluemoon.common.audit.AuditLogRequest;
import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.audit.AuditTargetType;
import com.bluemoon.common.crypto.NationalIdCrypto;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.common.integration.FinanceDebtCheckProvider;
import com.bluemoon.hom.dto.*;
import com.bluemoon.hom.entity.*;
import com.bluemoon.hom.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Nghiệp vụ quản lý Hộ gia đình và Chủ hộ (UC-HOM-003, UC-HOM-004, UC-HOM-007).
 */
@Service
@RequiredArgsConstructor
public class HouseholdService {

    public static final String HEAD_RELATIONSHIP = "Chủ hộ";

    private final HouseholdRepository householdRepository;
    private final UnitRepository unitRepository;
    private final ResidentRepository residentRepository;
    private final HouseholdMembershipRepository membershipRepository;
    private final HouseholdHeadAssignmentRepository headAssignmentRepository;
    private final NationalIdCrypto nationalIdCrypto;
    private final ResidentHistoryService residentHistoryService;
    private final FinanceDebtCheckProvider financeDebtCheckProvider;
    private final AuditLogger auditLogger;

    @Transactional
    public HouseholdResponse createHousehold(HouseholdCreateRequest req,
                                             Long actorId, String actorUsername, String actorRole, String clientIp) {
        // Khóa bi quan trên Unit để ngăn tạo 2 hộ ACTIVE đồng thời (BR-HOM-003)
        Unit unit = unitRepository.findByIdForUpdate(req.getUnitId())
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy căn hộ với ID: " + req.getUnitId()));
        if (!unit.isActive()) {
            throw BlueMoonException.badRequest("Căn hộ đã ngừng sử dụng, không thể tạo hộ gia đình");
        }

        Optional<Household> existingActive = householdRepository.findByUnitIdAndStatus(unit.getId(), HouseholdStatus.ACTIVE);
        if (existingActive.isPresent()) {
            throw BlueMoonException.conflict("Căn hộ " + unit.getUnitCode()
                    + " đã có hộ gia đình đang cư trú (" + existingActive.get().getHouseholdCode() + ")");
        }

        String code = req.getHouseholdCode().trim().toUpperCase();
        if (householdRepository.existsByHouseholdCode(code)) {
            throw BlueMoonException.conflict("Mã hộ gia đình '" + code + "' đã tồn tại");
        }

        Resident headResident = resolveOrCreateHeadResident(req);

        Household household = new Household();
        household.setHouseholdCode(code);
        household.setUnitId(unit.getId());
        household.setStatus(HouseholdStatus.ACTIVE);
        household.setStartedOn(req.getStartedOn());
        Household savedHh = householdRepository.save(household);

        HouseholdMembership membership = new HouseholdMembership();
        membership.setHouseholdId(savedHh.getId());
        membership.setResidentId(headResident.getId());
        membership.setRelationshipToHead(HEAD_RELATIONSHIP);
        membership.setResidenceType(ResidenceType.PERMANENT_RESIDENCE);
        membership.setJoinedOn(req.getStartedOn());
        membershipRepository.save(membership);

        HouseholdHeadAssignment assignment = new HouseholdHeadAssignment();
        assignment.setHouseholdId(savedHh.getId());
        assignment.setResidentId(headResident.getId());
        assignment.setFromDate(req.getStartedOn());
        assignment.setChangedBy(actorUsername);
        assignment.setReason("Tạo hộ gia đình");
        headAssignmentRepository.save(assignment);

        residentHistoryService.record(
                headResident.getId(),
                savedHh.getId(),
                "HOUSEHOLD_CREATED",
                null,
                Map.of("householdCode", savedHh.getHouseholdCode(), "unitCode", unit.getUnitCode(), "role", HEAD_RELATIONSHIP),
                req.getStartedOn(),
                actorUsername
        );

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.HOUSEHOLD_CREATED)
                .targetType(AuditTargetType.HOUSEHOLD)
                .targetId(String.valueOf(savedHh.getId()))
                .details("Tạo hộ " + savedHh.getHouseholdCode() + " tại căn hộ " + unit.getUnitCode() + ", chủ hộ: " + headResident.getFullName())
                .clientIp(clientIp)
                .build());

        return toSummaryResponse(savedHh, unit, headResident, 1, null);
    }

    @Transactional
    public HouseholdResponse updateHousehold(Long id, HouseholdUpdateRequest req,
                                             Long actorId, String actorUsername, String actorRole, String clientIp) {
        Household hh = householdRepository.findById(id)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy hộ gia đình với ID: " + id));
        String newCode = req.getHouseholdCode().trim().toUpperCase();
        if (!hh.getHouseholdCode().equals(newCode) && householdRepository.existsByHouseholdCode(newCode)) {
            throw BlueMoonException.conflict("Mã hộ gia đình '" + newCode + "' đã tồn tại");
        }
        if (hh.getEndedOn() != null && req.getStartedOn().isAfter(hh.getEndedOn())) {
            throw BlueMoonException.badRequest("Ngày bắt đầu cư trú không được sau ngày kết thúc (" + hh.getEndedOn() + ")");
        }

        hh.setHouseholdCode(newCode);
        hh.setStartedOn(req.getStartedOn());
        Household saved = householdRepository.save(hh);

        if (req.getHead() != null) {
            updateCurrentHeadProfile(saved, req.getHead(), actorUsername);
        }

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.HOUSEHOLD_UPDATED)
                .targetType(AuditTargetType.HOUSEHOLD)
                .targetId(String.valueOf(saved.getId()))
                .details("Cập nhật hộ " + saved.getHouseholdCode())
                .clientIp(clientIp)
                .build());

        return buildSummary(saved, null);
    }

    @Transactional
    public HouseholdResponse changeHead(Long householdId, ChangeHeadRequest req,
                                        Long actorId, String actorUsername, String actorRole, String clientIp) {
        Household hh = householdRepository.findById(householdId)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy hộ gia đình với ID: " + householdId));
        if (hh.getStatus() != HouseholdStatus.ACTIVE) {
            throw BlueMoonException.badRequest("Hộ gia đình đã kết thúc cư trú, không thể thay đổi chủ hộ");
        }

        if (req.getNewHeadResidentId() == null) {
            if (!req.isConfirmWithoutNewHead()) {
                throw BlueMoonException.badRequest("Chủ hộ mới không được để trống (hoặc đặt confirmWithoutNewHead=true để xác nhận hộ tạm thiếu chủ hộ)");
            }
            vacateCurrentHead(hh, req.getEffectiveDate(), req.getReason(),
                    actorId, actorUsername, actorRole, clientIp);
            return getHouseholdDetail(householdId, actorRole);
        }

        performHeadChange(hh, req.getNewHeadResidentId(), req.getEffectiveDate(), req.getReason(),
                req.getMemberRelationships(), actorId, actorUsername, actorRole, clientIp);

        return getHouseholdDetail(householdId, actorRole);
    }

    /**
     * UC-HOM-004 LC1: Kết thúc vai trò chủ hộ khi chưa có người thay sau khi cán bộ xác nhận;
     * hộ chuyển sang trạng thái tạm 'thiếu chủ hộ' kèm cảnh báo.
     */
    public String vacateCurrentHead(Household hh,
                                    LocalDate effectiveDate,
                                    String reason,
                                    Long actorId, String actorUsername, String actorRole, String clientIp) {
        HouseholdHeadAssignment currentHead = headAssignmentRepository.findByHouseholdIdAndToDateIsNull(hh.getId())
                .orElseThrow(() -> BlueMoonException.conflict("Hộ gia đình hiện không có chủ hộ hiệu lực"));
        if (effectiveDate.isBefore(currentHead.getFromDate())) {
            throw BlueMoonException.badRequest("Ngày hiệu lực không được trước ngày bắt đầu của chủ hộ hiện tại ("
                    + currentHead.getFromDate() + ")");
        }

        Resident oldHead = residentRepository.findById(currentHead.getResidentId()).orElse(null);
        String oldName = oldHead != null ? oldHead.getFullName() : String.valueOf(currentHead.getResidentId());

        currentHead.setToDate(effectiveDate);
        headAssignmentRepository.saveAndFlush(currentHead);

        membershipRepository.findByHouseholdIdAndResidentIdAndLeftOnIsNull(hh.getId(), currentHead.getResidentId())
                .ifPresent(mem -> {
                    if (HEAD_RELATIONSHIP.equals(mem.getRelationshipToHead())) {
                        mem.setRelationshipToHead("Thành viên");
                        membershipRepository.save(mem);
                    }
                });

        residentHistoryService.record(
                currentHead.getResidentId(),
                hh.getId(),
                "HEAD_VACATED",
                Map.of("headResidentId", currentHead.getResidentId(), "headName", oldName),
                Map.of("missingHead", true, "reason", reason != null ? reason : ""),
                effectiveDate,
                actorUsername
        );

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.HOUSEHOLD_HEAD_CHANGED)
                .targetType(AuditTargetType.HOUSEHOLD)
                .targetId(String.valueOf(hh.getId()))
                .details("Kết thúc vai trò chủ hộ của '" + oldName + "'; hộ " + hh.getHouseholdCode()
                        + " tạm thời ở trạng thái thiếu chủ hộ (đã xác nhận)")
                .clientIp(clientIp)
                .build());

        return missingHeadWarning(hh.getHouseholdCode());
    }

    /** Thực hiện đổi chủ hộ nguyên tử (dùng chung cho UC-HOM-004 và sub-flow chuyển đi/qua đời ở UC-HOM-005). */
    public void performHeadChange(Household hh,
                                  Long newHeadResidentId,
                                  LocalDate effectiveDate,
                                  String reason,
                                  Map<Long, String> memberRelationships,
                                  Long actorId, String actorUsername, String actorRole, String clientIp) {
        Optional<HouseholdHeadAssignment> currentHeadOpt = headAssignmentRepository.findByHouseholdIdAndToDateIsNull(hh.getId());

        if (currentHeadOpt.isPresent()) {
            HouseholdHeadAssignment currentHead = currentHeadOpt.get();
            if (currentHead.getResidentId().equals(newHeadResidentId)) {
                throw BlueMoonException.badRequest("Nhân khẩu được chọn đã là chủ hộ hiện tại");
            }
            if (effectiveDate.isBefore(currentHead.getFromDate())) {
                throw BlueMoonException.badRequest("Ngày hiệu lực không được trước ngày bắt đầu của chủ hộ hiện tại ("
                        + currentHead.getFromDate() + ")");
            }
        } else {
            if (hh.getStartedOn() != null && effectiveDate.isBefore(hh.getStartedOn())) {
                throw BlueMoonException.badRequest("Ngày hiệu lực không được trước ngày bắt đầu cư trú của hộ ("
                        + hh.getStartedOn() + ")");
            }
            List<HouseholdHeadAssignment> history = headAssignmentRepository.findByHouseholdIdOrderByFromDateAscIdAsc(hh.getId());
            if (!history.isEmpty()) {
                LocalDate lastEnded = history.get(history.size() - 1).getToDate();
                if (lastEnded != null && effectiveDate.isBefore(lastEnded)) {
                    throw BlueMoonException.badRequest("Ngày hiệu lực không được trước ngày kết thúc của chủ hộ trước đó ("
                            + lastEnded + ")");
                }
            }
        }

        HouseholdMembership newHeadMembership = membershipRepository
                .findByHouseholdIdAndResidentIdAndLeftOnIsNull(hh.getId(), newHeadResidentId)
                .orElseThrow(() -> {
                    if (currentHeadOpt.isPresent()) {
                        Long curId = currentHeadOpt.get().getResidentId();
                        boolean hasOtherActive = membershipRepository.findByHouseholdIdAndLeftOnIsNull(hh.getId())
                                .stream().anyMatch(m -> !m.getResidentId().equals(curId));
                        if (!hasOtherActive) {
                            return BlueMoonException.badRequest("Hộ gia đình không có thành viên đang cư trú nào khác để đổi chủ hộ; vui lòng thêm thành viên hoặc kết thúc hộ");
                        }
                    }
                    return BlueMoonException.badRequest("Nhân khẩu được chọn không thuộc hộ gia đình đang cư trú này");
                });

        Resident newHead = residentRepository.findById(newHeadResidentId)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy nhân khẩu với ID: " + newHeadResidentId));
        if (newHead.getLifecycleStatus() != ResidentLifecycleStatus.ACTIVE) {
            throw BlueMoonException.badRequest("Chỉ được chọn nhân khẩu có trạng thái ACTIVE làm chủ hộ mới");
        }

        Resident oldHead = null;
        if (currentHeadOpt.isPresent()) {
            HouseholdHeadAssignment currentHead = currentHeadOpt.get();
            oldHead = residentRepository.findById(currentHead.getResidentId()).orElse(null);
            // Đóng bản ghi chủ hộ cũ và flush trước để tránh xung đột UNIQUE active_household_id trên MySQL
            currentHead.setToDate(effectiveDate);
            headAssignmentRepository.saveAndFlush(currentHead);
        }

        // Mở bản ghi chủ hộ mới
        HouseholdHeadAssignment nextHead = new HouseholdHeadAssignment();
        nextHead.setHouseholdId(hh.getId());
        nextHead.setResidentId(newHeadResidentId);
        nextHead.setFromDate(effectiveDate);
        nextHead.setChangedBy(actorUsername);
        nextHead.setReason(reason);
        headAssignmentRepository.save(nextHead);

        Long oldHeadResId = currentHeadOpt.map(HouseholdHeadAssignment::getResidentId).orElse(null);

        // Cập nhật quan hệ với chủ hộ của các thành viên trong hộ
        List<HouseholdMembership> activeMembers = membershipRepository.findByHouseholdIdAndLeftOnIsNull(hh.getId());
        for (HouseholdMembership m : activeMembers) {
            if (m.getId().equals(newHeadMembership.getId())) {
                m.setRelationshipToHead(HEAD_RELATIONSHIP);
            } else if (memberRelationships != null && memberRelationships.containsKey(m.getResidentId())) {
                String rel = memberRelationships.get(m.getResidentId());
                if (rel != null && !rel.isBlank()) {
                    m.setRelationshipToHead(rel.trim());
                }
            } else if (oldHeadResId != null && m.getResidentId().equals(oldHeadResId)
                    && HEAD_RELATIONSHIP.equals(m.getRelationshipToHead())) {
                m.setRelationshipToHead("Thành viên");
            }
        }
        membershipRepository.saveAll(activeMembers);

        String oldName = oldHead != null
                ? oldHead.getFullName()
                : (oldHeadResId != null ? String.valueOf(oldHeadResId) : "Thiếu chủ hộ");
        Object oldVal = oldHeadResId != null
                ? Map.of("headResidentId", oldHeadResId, "headName", oldName)
                : Map.of("missingHead", true);

        residentHistoryService.record(
                newHeadResidentId,
                hh.getId(),
                "HEAD_CHANGED",
                oldVal,
                Map.of("headResidentId", newHead.getId(), "headName", newHead.getFullName()),
                effectiveDate,
                actorUsername
        );

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.HOUSEHOLD_HEAD_CHANGED)
                .targetType(AuditTargetType.HOUSEHOLD)
                .targetId(String.valueOf(hh.getId()))
                .details("Đổi chủ hộ " + hh.getHouseholdCode() + " từ '" + oldName + "' sang '" + newHead.getFullName() + "'")
                .clientIp(clientIp)
                .build());
    }

    @Transactional
    public HouseholdResponse endHousehold(Long householdId, EndHouseholdRequest req,
                                          Long actorId, String actorUsername, String actorRole, String clientIp) {
        Household hh = householdRepository.findById(householdId)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy hộ gia đình với ID: " + householdId));
        if (hh.getStatus() != HouseholdStatus.ACTIVE) {
            throw BlueMoonException.badRequest("Hộ gia đình đã ở trạng thái ENDED");
        }
        if (req.getEndedOn().isBefore(hh.getStartedOn())) {
            throw BlueMoonException.badRequest("Ngày kết thúc không được trước ngày bắt đầu cư trú (" + hh.getStartedOn() + ")");
        }

        // BR-HOM-013: chặn nếu còn thành viên ACTIVE chưa chuyển đi/chuyển hộ
        List<HouseholdMembership> remaining = membershipRepository.findByHouseholdIdAndLeftOnIsNull(householdId);
        if (!remaining.isEmpty()) {
            List<String> names = remaining.stream()
                    .map(m -> residentRepository.findById(m.getResidentId()).map(Resident::getFullName).orElse("#" + m.getResidentId()))
                    .toList();
            throw BlueMoonException.conflict("Không thể kết thúc hộ khi vẫn còn " + remaining.size()
                    + " thành viên đang cư trú chưa xử lý: " + String.join(", ", names));
        }

        // BR-FIN-007: kiểm tra công nợ qua hook; vẫn cho kết thúc nhưng cảnh báo rõ
        boolean hasDebt = financeDebtCheckProvider.hasUnpaidDebt(householdId);
        String warning = hasDebt
                ? "Cảnh báo: Hộ gia đình vẫn còn công nợ chưa thanh toán. Công nợ được giữ nguyên gắn với hộ cũ."
                : null;

        hh.setStatus(HouseholdStatus.ENDED);
        hh.setEndedOn(req.getEndedOn());
        Household saved = householdRepository.save(hh);

        headAssignmentRepository.findByHouseholdIdAndToDateIsNull(householdId).ifPresent(ha -> {
            ha.setToDate(req.getEndedOn());
            headAssignmentRepository.save(ha);
        });

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.HOUSEHOLD_ENDED)
                .targetType(AuditTargetType.HOUSEHOLD)
                .targetId(String.valueOf(saved.getId()))
                .details("Kết thúc cư trú hộ " + saved.getHouseholdCode() + " ngày " + saved.getEndedOn()
                        + (hasDebt ? " [Cảnh báo: còn công nợ ở hộ cũ]" : ""))
                .clientIp(clientIp)
                .build());

        return buildSummary(saved, warning);
    }

    @Transactional(readOnly = true)
    public Page<HouseholdResponse> searchHouseholds(HouseholdStatus status, String unitCode, String keyword, Pageable pageable) {
        String uc = blankToLike(unitCode);
        String kw = blankToLike(keyword);
        return householdRepository.search(status, uc, kw, pageable)
                .map(hh -> buildSummary(hh, null));
    }

    @Transactional(readOnly = true)
    public HouseholdResponse getHouseholdDetail(Long id, String actorRole) {
        Household hh = householdRepository.findById(id)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy hộ gia đình với ID: " + id));
        Unit unit = unitRepository.findById(hh.getUnitId()).orElse(null);

        Optional<HouseholdHeadAssignment> activeHead = headAssignmentRepository.findByHouseholdIdAndToDateIsNull(hh.getId());
        Long headResId = activeHead.map(HouseholdHeadAssignment::getResidentId).orElse(null);
        Resident headRes = headResId != null ? residentRepository.findById(headResId).orElse(null) : null;

        List<HouseholdMembership> memberships = membershipRepository.findByHouseholdIdOrderByJoinedOnAscIdAsc(hh.getId());
        List<ResidentResponse> memberDtos = memberships.stream()
                .map(m -> {
                    Resident r = residentRepository.findById(m.getResidentId()).orElse(null);
                    if (r == null) return null;
                    boolean isHead = m.getLeftOn() == null && headResId != null && headResId.equals(r.getId());
                    return toMemberResponse(r, m, hh, unit, isHead, actorRole);
                })
                .filter(java.util.Objects::nonNull)
                .toList();

        List<HeadAssignmentResponse> headHistory = headAssignmentRepository.findByHouseholdIdOrderByFromDateAscIdAsc(hh.getId())
                .stream()
                .map(a -> HeadAssignmentResponse.builder()
                        .id(a.getId())
                        .residentId(a.getResidentId())
                        .residentName(residentRepository.findById(a.getResidentId()).map(Resident::getFullName).orElse(null))
                        .fromDate(a.getFromDate())
                        .toDate(a.getToDate())
                        .changedBy(a.getChangedBy())
                        .reason(a.getReason())
                        .build())
                .toList();

        int activeCount = (int) memberships.stream().filter(m -> m.getLeftOn() == null).count();
        boolean missingHead = hh.getStatus() == HouseholdStatus.ACTIVE && headResId == null;

        return HouseholdResponse.builder()
                .id(hh.getId())
                .householdCode(hh.getHouseholdCode())
                .unitId(hh.getUnitId())
                .unitCode(unit != null ? unit.getUnitCode() : null)
                .floorNumber(unit != null ? unit.getFloorNumber() : null)
                .areaM2(unit != null ? unit.getAreaM2() : null)
                .status(hh.getStatus())
                .startedOn(hh.getStartedOn())
                .endedOn(hh.getEndedOn())
                .currentHeadResidentId(headResId)
                .currentHeadName(headRes != null ? headRes.getFullName() : null)
                .currentHeadPhone(headRes != null ? headRes.getPhone() : null)
                .currentHeadEmail(headRes != null ? headRes.getEmail() : null)
                .missingHead(missingHead)
                .activeMemberCount(activeCount)
                .warning(missingHead ? missingHeadWarning(hh.getHouseholdCode()) : null)
                .members(memberDtos)
                .headHistory(headHistory)
                .build();
    }

    private void updateCurrentHeadProfile(Household hh, HouseholdCreateRequest.HeadResidentRequest h, String actorUsername) {
        HouseholdHeadAssignment currentHead = headAssignmentRepository.findByHouseholdIdAndToDateIsNull(hh.getId())
                .orElseThrow(() -> BlueMoonException.badRequest("Hộ gia đình hiện không có chủ hộ hiệu lực để cập nhật thông tin"));
        Resident headRes = residentRepository.findById(currentHead.getResidentId())
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy nhân khẩu chủ hộ"));

        String nid = nationalIdCrypto.normalize(h.getNationalId());
        NationalIdCrypto.Protected p = nationalIdCrypto.protect(nid);
        residentRepository.findByNationalIdHash(p.hash()).ifPresent(dup -> {
            if (!dup.getId().equals(headRes.getId())) {
                throw BlueMoonException.conflict("CCCD/CMND đã thuộc nhân khẩu khác: " + dup.getFullName() + " (ID=" + dup.getId() + ")");
            }
        });

        String oldName = headRes.getFullName();
        headRes.setFullName(h.getFullName().trim());
        headRes.setDateOfBirth(h.getDateOfBirth());
        headRes.setGender(h.getGender());
        headRes.setNationalIdEnc(p.cipher());
        headRes.setNationalIdHash(p.hash());
        headRes.setNationalIdLast4(p.last4());
        headRes.setPhone(h.getPhone().trim());
        headRes.setEmail(blankToNull(h.getEmail()));
        headRes.setHometown(blankToNull(h.getHometown()));
        headRes.setOccupation(blankToNull(h.getOccupation()));
        residentRepository.save(headRes);

        residentHistoryService.record(
                headRes.getId(),
                hh.getId(),
                "RESIDENT_UPDATED",
                Map.of("fullName", oldName),
                Map.of("fullName", headRes.getFullName(), "phone", headRes.getPhone()),
                LocalDate.now(),
                actorUsername
        );
    }

    private Resident resolveOrCreateHeadResident(HouseholdCreateRequest req) {
        if (req.getExistingHeadResidentId() != null) {
            Resident existing = residentRepository.findById(req.getExistingHeadResidentId())
                    .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy nhân khẩu với ID: " + req.getExistingHeadResidentId()));
            if (existing.getLifecycleStatus() != ResidentLifecycleStatus.ACTIVE) {
                throw BlueMoonException.badRequest("Nhân khẩu được chọn không ở trạng thái ACTIVE");
            }
            if (existing.getPhone() == null || !existing.getPhone().matches("^\\d{10}$")) {
                throw BlueMoonException.badRequest("Nhân khẩu được chọn làm chủ hộ phải có số điện thoại hợp lệ (10 chữ số)");
            }
            membershipRepository.findByResidentIdAndLeftOnIsNull(existing.getId()).ifPresent(m -> {
                throw BlueMoonException.conflict("Nhân khẩu '" + existing.getFullName() + "' đang cư trú tại một hộ khác");
            });
            return existing;
        }
        if (req.getHead() == null) {
            throw BlueMoonException.badRequest("Phải cung cấp thông tin chủ hộ hoặc existingHeadResidentId");
        }
        HouseholdCreateRequest.HeadResidentRequest h = req.getHead();
        String nid = nationalIdCrypto.normalize(h.getNationalId());
        NationalIdCrypto.Protected p = nationalIdCrypto.protect(nid);
        residentRepository.findByNationalIdHash(p.hash()).ifPresent(dup -> {
            throw BlueMoonException.conflict("CCCD/CMND đã thuộc nhân khẩu khác: " + dup.getFullName() + " (ID=" + dup.getId() + ")");
        });

        Resident res = new Resident();
        res.setFullName(h.getFullName().trim());
        res.setDateOfBirth(h.getDateOfBirth());
        res.setGender(h.getGender());
        res.setNationalIdEnc(p.cipher());
        res.setNationalIdHash(p.hash());
        res.setNationalIdLast4(p.last4());
        res.setPhone(h.getPhone().trim());
        res.setEmail(blankToNull(h.getEmail()));
        res.setHometown(blankToNull(h.getHometown()));
        res.setOccupation(blankToNull(h.getOccupation()));
        res.setLifecycleStatus(ResidentLifecycleStatus.ACTIVE);
        return residentRepository.save(res);
    }

    HouseholdResponse buildSummary(Household hh, String warning) {
        Unit unit = unitRepository.findById(hh.getUnitId()).orElse(null);
        Resident head = headAssignmentRepository.findByHouseholdIdAndToDateIsNull(hh.getId())
                .flatMap(a -> residentRepository.findById(a.getResidentId()))
                .orElse(null);
        int activeCount = membershipRepository.findByHouseholdIdAndLeftOnIsNull(hh.getId()).size();
        return toSummaryResponse(hh, unit, head, activeCount, warning);
    }

    private HouseholdResponse toSummaryResponse(Household hh, Unit unit, Resident head, int activeCount, String warning) {
        boolean missingHead = hh.getStatus() == HouseholdStatus.ACTIVE && head == null;
        String effectiveWarning = warning != null
                ? warning
                : (missingHead ? missingHeadWarning(hh.getHouseholdCode()) : null);
        return HouseholdResponse.builder()
                .id(hh.getId())
                .householdCode(hh.getHouseholdCode())
                .unitId(hh.getUnitId())
                .unitCode(unit != null ? unit.getUnitCode() : null)
                .floorNumber(unit != null ? unit.getFloorNumber() : null)
                .areaM2(unit != null ? unit.getAreaM2() : null)
                .status(hh.getStatus())
                .startedOn(hh.getStartedOn())
                .endedOn(hh.getEndedOn())
                .currentHeadResidentId(head != null ? head.getId() : null)
                .currentHeadName(head != null ? head.getFullName() : null)
                .currentHeadPhone(head != null ? head.getPhone() : null)
                .currentHeadEmail(head != null ? head.getEmail() : null)
                .missingHead(missingHead)
                .activeMemberCount(activeCount)
                .warning(effectiveWarning)
                .build();
    }

    public static String missingHeadWarning(String householdCode) {
        return "Cảnh báo: Hộ gia đình " + householdCode + " hiện đang ở trạng thái thiếu chủ hộ. Vui lòng chỉ định chủ hộ mới.";
    }

    ResidentResponse toMemberResponse(Resident r, HouseholdMembership m, Household hh, Unit unit, boolean isHead, String actorRole) {
        return toMemberResponse(r, m, hh, unit, isHead, actorRole, null);
    }

    ResidentResponse toMemberResponse(Resident r, HouseholdMembership m, Household hh, Unit unit, boolean isHead, String actorRole, String warning) {
        String nid = null;
        if (r.getNationalIdEnc() != null || r.getNationalIdLast4() != null) {
            nid = "ACCOUNTANT".equals(actorRole)
                    ? NationalIdCrypto.mask(r.getNationalIdLast4())
                    : (pOrDecrypt(r));
        }
        return ResidentResponse.builder()
                .id(r.getId())
                .fullName(r.getFullName())
                .dateOfBirth(r.getDateOfBirth())
                .gender(r.getGender())
                .nationalId(nid)
                .hometown(r.getHometown())
                .occupation(r.getOccupation())
                .phone(r.getPhone())
                .email(r.getEmail())
                .lifecycleStatus(r.getLifecycleStatus())
                .membershipId(m != null ? m.getId() : null)
                .householdId(hh != null ? hh.getId() : null)
                .householdCode(hh != null ? hh.getHouseholdCode() : null)
                .unitId(unit != null ? unit.getId() : null)
                .unitCode(unit != null ? unit.getUnitCode() : null)
                .floorNumber(unit != null ? unit.getFloorNumber() : null)
                .relationshipToHead(m != null ? m.getRelationshipToHead() : null)
                .residenceType(m != null ? m.getResidenceType() : null)
                .joinedOn(m != null ? m.getJoinedOn() : null)
                .leftOn(m != null ? m.getLeftOn() : null)
                .head(isHead)
                .warning(warning)
                .build();
    }

    private String pOrDecrypt(Resident r) {
        return r.getNationalIdEnc() != null
                ? nationalIdCrypto.decrypt(r.getNationalIdEnc())
                : NationalIdCrypto.mask(r.getNationalIdLast4());
    }

    private String blankToLike(String s) {
        if (s == null || s.isBlank()) return null;
        return "%" + s.trim().toLowerCase() + "%";
    }

    private String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}
