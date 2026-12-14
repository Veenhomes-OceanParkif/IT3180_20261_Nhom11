package com.bluemoon.fin.service;

import com.bluemoon.common.audit.AuditActionType;
import com.bluemoon.common.audit.AuditLogRequest;
import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.audit.AuditTargetType;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.fin.dto.EndFeePolicyRequest;
import com.bluemoon.fin.dto.FeePolicyCreateRequest;
import com.bluemoon.fin.dto.FeePolicyResponse;
import com.bluemoon.fin.entity.*;
import com.bluemoon.fin.repository.FeePolicyRepository;
import com.bluemoon.fin.repository.FeeTypeRepository;
import lombok.RequiredArgsConstructor;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Nghiệp vụ quản lý Chính sách tính phí (Fee Policy) – UC-FIN-002 (WBS 3.2.2).
 * Chỉ ADMIN được phép tạo và kết thúc hiệu lực; ACCOUNTANT được phép tra cứu (BR-FIN-009).
 */
@Service
@RequiredArgsConstructor
public class FeePolicyService {

    private static final LocalDate MAX_DATE = LocalDate.of(9999, 12, 31);

    private final FeePolicyRepository feePolicyRepository;
    private final FeeTypeRepository feeTypeRepository;
    private final AuditLogger auditLogger;
    private final EntityManager entityManager;

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public FeePolicyResponse createPolicy(FeePolicyCreateRequest req,
                                          Long actorId, String actorUsername, String actorRole, String clientIp) {
        FeeType feeType = feeTypeRepository.findById(req.getFeeTypeId())
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy loại khoản thu với ID: " + req.getFeeTypeId()));
        if (!feeType.isActive()) {
            throw BlueMoonException.badRequest("Loại khoản thu '" + feeType.getCode() + "' đã ngừng sử dụng, không thể tạo chính sách mới");
        }

        validatePrice(req.getUnitPrice());
        validateDateRange(req.getEffectiveFrom(), req.getEffectiveTo());
        validateMethodCompatibility(feeType, req.getCalculationMethod());
        if (req.getVehicleTypeCode() != null && (feeType.getCategory() != FeeCategory.PARKING
                || req.getCalculationMethod() != CalculationMethod.PER_VEHICLE)) {
            throw BlueMoonException.badRequest("Loại phương tiện chỉ áp dụng cho chính sách PARKING/PER_VEHICLE");
        }
        if (feeType.getCategory() == FeeCategory.PARKING) {
            entityManager.refresh(feeType, LockModeType.PESSIMISTIC_WRITE);
            if (!feeType.isActive()) throw BlueMoonException.badRequest("Loại phí đã ngừng sử dụng");
        }
        checkNoConflict(feeType, req.getVehicleTypeCode(), req.getUnitType(), req.getEffectiveFrom(), req.getEffectiveTo(), null);

        FeePolicy policy = FeePolicy.builder()
                .feeTypeId(feeType.getId())
                .calculationMethod(req.getCalculationMethod())
                .unitPrice(req.getUnitPrice())
                .billingCycle(req.getBillingCycle())
                .unitType(req.getUnitType())
                .vehicleTypeCode(req.getVehicleTypeCode())
                .effectiveFrom(req.getEffectiveFrom())
                .effectiveTo(req.getEffectiveTo())
                .note(blankToNull(req.getNote()))
                .createdBy(actorUsername)
                .build();

        FeePolicy saved = feePolicyRepository.save(policy);

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.POLICY_CREATED)
                .targetType(AuditTargetType.FEE_POLICY)
                .targetId(String.valueOf(saved.getId()))
                .details(String.format("Tạo chính sách tính phí cho %s: method=%s, unitPrice=%s, cycle=%s, unitType=%s, vehicleType=%s, từ %s đến %s",
                        feeType.getCode(),
                        saved.getCalculationMethod(),
                        saved.getUnitPrice().toPlainString(),
                        saved.getBillingCycle(),
                        saved.getUnitType() != null ? saved.getUnitType() : "ALL",
                        saved.getVehicleTypeCode() != null ? saved.getVehicleTypeCode() : "ALL",
                        saved.getEffectiveFrom(),
                        saved.getEffectiveTo() != null ? saved.getEffectiveTo() : "vô thời hạn"))
                .clientIp(clientIp)
                .build());

        String notice = "Chính sách mới có hiệu lực từ ngày " + saved.getEffectiveFrom()
                + "; các nghĩa vụ thu đã sinh trước đó giữ nguyên snapshot (BR-FIN-005).";
        return toResponse(saved, feeType, notice);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public FeePolicyResponse endPolicy(Long policyId, EndFeePolicyRequest req,
                                       Long actorId, String actorUsername, String actorRole, String clientIp) {
        FeePolicy policy = feePolicyRepository.findById(policyId)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy chính sách tính phí với ID: " + policyId));
        FeeType feeType = feeTypeRepository.findById(policy.getFeeTypeId())
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy loại khoản thu gắn với chính sách"));

        if (feeType.getCategory() == FeeCategory.PARKING) {
            entityManager.refresh(feeType, LockModeType.PESSIMISTIC_WRITE);
            entityManager.refresh(policy);
        }
        validateDateRange(policy.getEffectiveFrom(), req.getEffectiveTo());
        checkNoConflict(feeType, policy.getVehicleTypeCode(), policy.getUnitType(), policy.getEffectiveFrom(), req.getEffectiveTo(), policy.getId());

        policy.setEffectiveTo(req.getEffectiveTo());
        if (req.getNote() != null && !req.getNote().isBlank()) {
            policy.setNote(req.getNote().trim());
        }
        FeePolicy saved = feePolicyRepository.save(policy);

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.POLICY_ENDED)
                .targetType(AuditTargetType.FEE_POLICY)
                .targetId(String.valueOf(saved.getId()))
                .details("Kết thúc hiệu lực chính sách #" + saved.getId() + " (" + feeType.getCode() + ") vào ngày " + saved.getEffectiveTo())
                .clientIp(clientIp)
                .build());

        return toResponse(saved, feeType, null);
    }

    @Transactional(readOnly = true)
    public FeePolicyResponse getPolicyDetail(Long id) {
        FeePolicy policy = feePolicyRepository.findById(id)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy chính sách tính phí với ID: " + id));
        FeeType feeType = feeTypeRepository.findById(policy.getFeeTypeId()).orElse(null);
        return toResponse(policy, feeType, null);
    }

    @Transactional(readOnly = true)
    public List<FeePolicyResponse> listPoliciesByFeeType(Long feeTypeId) {
        FeeType feeType = feeTypeRepository.findById(feeTypeId)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy loại khoản thu với ID: " + feeTypeId));
        return feePolicyRepository.findByFeeTypeIdOrderByEffectiveFromDescIdDesc(feeTypeId)
                .stream()
                .map(p -> toResponse(p, feeType, null))
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<FeePolicyResponse> searchPolicies(Long feeTypeId,
                                                  ApplicableUnitType unitType,
                                                  boolean activeOnly,
                                                  LocalDate effectiveOn,
                                                  Pageable pageable) {
        LocalDate filterDate = effectiveOn != null ? effectiveOn : (activeOnly ? LocalDate.now() : null);
        Map<Long, FeeType> feeTypes = feeTypeRepository.findAll().stream()
                .collect(Collectors.toMap(FeeType::getId, ft -> ft));

        return feePolicyRepository.search(feeTypeId, unitType, filterDate, pageable)
                .map(p -> toResponse(p, feeTypes.get(p.getFeeTypeId()), null));
    }

    /** Truy vấn chính sách hiệu lực tại một ngày cụ thể (phục vụ UC-FIN-003, UC-FIN-004). */
    @Transactional(readOnly = true)
    public Optional<FeePolicyResponse> findEffectivePolicy(Long feeTypeId, ApplicableUnitType unitType, LocalDate onDate) {
        FeeType feeType = feeTypeRepository.findById(feeTypeId).orElse(null);
        return feePolicyRepository.findEffectivePolicy(feeTypeId, unitType, onDate)
                .map(p -> toResponse(p, feeType, null));
    }

    private void validatePrice(BigDecimal unitPrice) {
        if (unitPrice == null || unitPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw BlueMoonException.badRequest("Đơn giá phải lớn hơn hoặc bằng 0");
        }
        if (unitPrice.scale() > 2) {
            throw BlueMoonException.badRequest("Đơn giá chỉ cho phép tối đa 2 chữ số thập phân");
        }
    }

    private void validateDateRange(LocalDate from, LocalDate to) {
        if (from == null) {
            throw BlueMoonException.badRequest("Ngày bắt đầu hiệu lực không được để trống");
        }
        if (to != null && to.isBefore(from)) {
            throw BlueMoonException.badRequest("Ngày kết thúc hiệu lực (" + to + ") không được trước ngày bắt đầu (" + from + ")");
        }
    }

    private void validateMethodCompatibility(FeeType feeType, CalculationMethod method) {
        FeeCategory category = feeType.getCategory();
        if (method == CalculationMethod.PER_VEHICLE && category != FeeCategory.PARKING) {
            throw BlueMoonException.badRequest(
                    "Phương thức tính PER_VEHICLE chỉ áp dụng cho loại khoản thu nhóm PARKING");
        }
        if (category == FeeCategory.PARKING && method != CalculationMethod.PER_VEHICLE) {
            throw BlueMoonException.badRequest(
                    "Khoản thu nhóm PARKING yêu cầu phương thức PER_VEHICLE");
        }
        if (category == FeeCategory.DONATION
                && (method == CalculationMethod.PER_AREA || method == CalculationMethod.PER_VEHICLE)) {
            throw BlueMoonException.badRequest(
                    "Khoản đóng góp tự nguyện (DONATION) không áp dụng phương thức " + method);
        }
    }

    private void checkNoConflict(FeeType feeType,
                                 ParkingVehicleType vehicleType,
                                 ApplicableUnitType unitType,
                                 LocalDate from,
                                 LocalDate to,
                                 Long excludeId) {
        LocalDate effectiveTo = to != null ? to : MAX_DATE;
        List<FeePolicy> conflicts = feePolicyRepository.findConflictingPolicies(
                feeType.getId(), unitType, from, effectiveTo, excludeId).stream()
                .filter(p -> vehicleType == null || p.getVehicleTypeCode() == null
                        || p.getVehicleTypeCode() == vehicleType)
                .toList();

        if (!conflicts.isEmpty()) {
            FeePolicy c = conflicts.get(0);
            String cUnit = c.getUnitType() != null ? c.getUnitType().name() : "Tất cả loại Unit";
            String cRange = c.getEffectiveFrom() + " -> " + (c.getEffectiveTo() != null ? c.getEffectiveTo() : "vô thời hạn");
            throw BlueMoonException.conflict(String.format(
                    "Hiệu lực chính sách bị chồng lấn với chính sách #%d (khoản thu %s, phạm vi %s, hiệu lực %s). Vui lòng kết thúc hiệu lực chính sách cũ trước.",
                    c.getId(), feeType.getCode(), cUnit, cRange));
        }
    }

    private FeePolicyResponse toResponse(FeePolicy p, FeeType ft, String notice) {
        LocalDate today = LocalDate.now();
        boolean active = !p.getEffectiveFrom().isAfter(today)
                && (p.getEffectiveTo() == null || !p.getEffectiveTo().isBefore(today));

        return FeePolicyResponse.builder()
                .id(p.getId())
                .feeTypeId(p.getFeeTypeId())
                .feeTypeCode(ft != null ? ft.getCode() : null)
                .feeTypeName(ft != null ? ft.getName() : null)
                .feeCategory(ft != null ? ft.getCategory() : null)
                .calculationMethod(p.getCalculationMethod())
                .unitPrice(p.getUnitPrice())
                .billingCycle(p.getBillingCycle())
                .unitType(p.getUnitType())
                .vehicleTypeCode(p.getVehicleTypeCode())
                .effectiveFrom(p.getEffectiveFrom())
                .effectiveTo(p.getEffectiveTo())
                .currentlyEffective(active)
                .note(p.getNote())
                .createdBy(p.getCreatedBy())
                .createdAt(p.getCreatedAt())
                .updatedAt(p.getUpdatedAt())
                .notice(notice)
                .build();
    }

    private static String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}
