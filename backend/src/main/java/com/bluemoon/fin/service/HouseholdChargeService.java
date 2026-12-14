package com.bluemoon.fin.service;

import com.bluemoon.common.audit.AuditActionType;
import com.bluemoon.common.audit.AuditLogRequest;
import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.audit.AuditTargetType;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.common.integration.HouseholdQueryService;
import com.bluemoon.common.integration.BillableVehicleProvider.BillableVehicle;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.transaction.annotation.Isolation;
import com.bluemoon.fin.dto.GenerateChargesPreviewResponse;
import com.bluemoon.fin.dto.GenerateChargesResponse;
import com.bluemoon.fin.dto.HouseholdChargeResponse;
import com.bluemoon.fin.entity.*;
import com.bluemoon.fin.repository.CollectionPeriodRepository;
import com.bluemoon.fin.repository.FeePolicyRepository;
import com.bluemoon.fin.repository.FeeTypeRepository;
import com.bluemoon.fin.repository.HouseholdChargeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Nghiệp vụ sinh nghĩa vụ thu của hộ kèm snapshot chính sách (HouseholdCharge) – UC-FIN-004 (WBS 3.2.4).
 * Hỗ trợ xem trước (preview), sinh hàng loạt idempotent, hủy và sinh lại khi chưa có thanh toán.
 */
@Service
@RequiredArgsConstructor
public class HouseholdChargeService {

    private final HouseholdChargeRepository householdChargeRepository;
    private final CollectionPeriodRepository collectionPeriodRepository;
    private final FeeTypeRepository feeTypeRepository;
    private final FeePolicyRepository feePolicyRepository;
    private final HouseholdQueryService householdQueryService;
    private final AuditLogger auditLogger;
    private final ParkingChargeCalculator parkingCalculator;
    private final ParkingChargeSupport parkingChargeSupport;
    private final EntityManager entityManager;

    @Transactional(readOnly = true)
    public GenerateChargesPreviewResponse previewForPeriod(Long collectionPeriodId) {
        CollectionPeriod period = findOpenPeriodOrThrow(collectionPeriodId);
        FeeType feeType = findFeeTypeOrThrow(period.getFeeTypeId());
        List<HouseholdQueryService.ActiveHouseholdInfo> activeHouseholds =
                householdQueryService.findAllActiveHouseholds(period.getStartDate());

        boolean parking = feeType.getCategory() == FeeCategory.PARKING;
        Map<Long, List<BillableVehicle>> vehicles = parking
                ? parkingCalculator.vehiclesByUnit(feeType, period.getStartDate()) : Map.of();
        Map<Long, HouseholdCharge> existingParking = parking
                ? householdChargeRepository.findByCollectionPeriodIdAndStatusNot(period.getId(), ChargeStatus.CANCELLED)
                    .stream().collect(Collectors.toMap(HouseholdCharge::getHouseholdId, c -> c))
                : Map.of();
        int noVehicle = 0;
        int toGenerate = 0;
        int skipped = 0;
        BigDecimal totalAmount = BigDecimal.ZERO;
        List<GenerateChargesPreviewResponse.PreviewItem> items = new ArrayList<>();

        for (HouseholdQueryService.ActiveHouseholdInfo hh : activeHouseholds) {
            HouseholdCharge existing = existingParking.get(hh.householdId());
            boolean exists = parking ? existing != null
                    : householdChargeRepository.existsByCollectionPeriodIdAndHouseholdIdAndFeeTypeIdAndStatusNot(
                    period.getId(), hh.householdId(), feeType.getId(), ChargeStatus.CANCELLED);
            List<BillableVehicle> unitVehicles = vehicles.getOrDefault(hh.unitId(), List.of());
            if (parking && !exists && unitVehicles.isEmpty()) {
                noVehicle++;
                continue;
            }
            HouseholdCharge draft = !parking ? buildChargeWithSnapshot(period, feeType, hh, "preview")
                    : exists ? existing : parkingCalculator.build(period, feeType, hh, "preview", unitVehicles);
            if (exists) {
                skipped++;
            } else {
                toGenerate++;
                totalAmount = totalAmount.add(draft.getAmountDue());
            }

            items.add(GenerateChargesPreviewResponse.PreviewItem.builder()
                    .householdId(hh.householdId())
                    .householdCode(hh.householdCode())
                    .unitId(hh.unitId())
                    .unitCode(hh.unitCode())
                    .unitType(hh.unitType())
                    .calculationMethod(draft.getCalculationMethod())
                    .unitPriceSnapshot(draft.getUnitPriceSnapshot())
                    .areaM2Snapshot(draft.getAreaM2Snapshot())
                    .quantitySnapshot(draft.getQuantitySnapshot())
                    .parkingItems(parking ? parkingChargeSupport.readItems(draft) : List.of())
                    .amountDue(draft.getAmountDue())
                    .alreadyExists(exists)
                    .build());
        }

        return GenerateChargesPreviewResponse.builder()
                .collectionPeriodId(period.getId())
                .collectionPeriodCode(period.getCode())
                .collectionPeriodName(period.getName())
                .feeTypeCode(feeType.getCode())
                .feeTypeName(feeType.getName())
                .totalActiveHouseholds(activeHouseholds.size())
                .toGenerateCount(toGenerate)
                .skippedExistingCount(skipped)
                .skippedNoVehicleCount(noVehicle)
                .totalAmountDue(totalAmount)
                .items(items)
                .build();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public GenerateChargesResponse generateForPeriod(Long collectionPeriodId,
                                                     Long actorId, String actorUsername, String actorRole, String clientIp) {
        CollectionPeriod period = findOpenPeriodOrThrow(collectionPeriodId);
        FeeType feeType = findFeeTypeOrThrow(period.getFeeTypeId());

        boolean parking = feeType.getCategory() == FeeCategory.PARKING;
        if (parking) lockParkingGeneration(period, feeType);
        Map<Long, List<BillableVehicle>> vehicles = parking
                ? parkingCalculator.vehiclesByUnit(feeType, period.getStartDate()) : Map.of();
        List<HouseholdQueryService.ActiveHouseholdInfo> activeHouseholds =
                householdQueryService.findAllActiveHouseholds(period.getStartDate());

        int noVehicle = 0;
        int generatedCount = 0;
        int skippedCount = 0;
        BigDecimal totalAmount = BigDecimal.ZERO;

        for (HouseholdQueryService.ActiveHouseholdInfo hh : activeHouseholds) {
            boolean alreadyExists = householdChargeRepository.existsByCollectionPeriodIdAndHouseholdIdAndFeeTypeIdAndStatusNot(
                    period.getId(), hh.householdId(), feeType.getId(), ChargeStatus.CANCELLED);
            if (alreadyExists) {
                skippedCount++;
                continue;
            }

            List<BillableVehicle> unitVehicles = vehicles.getOrDefault(hh.unitId(), List.of());
            if (parking && unitVehicles.isEmpty()) {
                noVehicle++;
                continue;
            }
            HouseholdCharge charge = parking
                    ? parkingCalculator.build(period, feeType, hh, actorUsername, unitVehicles)
                    : buildChargeWithSnapshot(period, feeType, hh, actorUsername);
            HouseholdCharge saved = householdChargeRepository.save(charge);
            if (parking) parkingChargeSupport.saveItems(saved.getId(), charge.getParkingItems());
            generatedCount++;
            totalAmount = totalAmount.add(charge.getAmountDue());
        }

        // Flush before the independently committed audit logger.
        if (parking) householdChargeRepository.flush();
        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.CHARGES_GENERATED)
                .targetType(AuditTargetType.COLLECTION_PERIOD)
                .targetId(String.valueOf(period.getId()))
                .details(String.format("Sinh nghĩa vụ thu kỳ %s (%s): %d hộ mới, %d đã có, %d không có xe đủ điều kiện, tổng phải thu=%s",
                        period.getCode(), feeType.getCode(), generatedCount, skippedCount, noVehicle, totalAmount.toPlainString()))
                .clientIp(clientIp)
                .build());

        return GenerateChargesResponse.builder()
                .collectionPeriodId(period.getId())
                .collectionPeriodCode(period.getCode())
                .totalActiveHouseholds(activeHouseholds.size())
                .generatedCount(generatedCount)
                .skippedExistingCount(skippedCount)
                .skippedNoVehicleCount(noVehicle)
                .totalAmountDue(totalAmount)
                .build();
    }

    @Transactional
    public HouseholdChargeResponse cancelCharge(Long chargeId, String reason,
                                                Long actorId, String actorUsername, String actorRole, String clientIp) {
        HouseholdCharge charge = findChargeOrThrow(chargeId);
        validateCancelable(charge);

        charge.setStatus(ChargeStatus.CANCELLED);
        if (reason != null && !reason.isBlank()) {
            charge.setNote(reason.trim());
        }
        HouseholdCharge saved = householdChargeRepository.save(charge);

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.CHARGE_CANCELLED)
                .targetType(AuditTargetType.HOUSEHOLD_CHARGE)
                .targetId(String.valueOf(saved.getId()))
                .details("Hủy nghĩa vụ thu hộ " + saved.getHouseholdCode() + " (" + saved.getUnitCode() + ")"
                        + (reason != null && !reason.isBlank() ? ": " + reason.trim() : ""))
                .clientIp(clientIp)
                .build());

        return toEnrichedResponse(saved);
    }

    /**
     * UC-FIN-004 LC3: Hủy và sinh lại nghĩa vụ thu của một hộ khi chưa có thanh toán nào.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public HouseholdChargeResponse regenerateCharge(Long chargeId, String reason,
                                                    Long actorId, String actorUsername, String actorRole, String clientIp) {
        HouseholdCharge oldCharge = findChargeOrThrow(chargeId);
        validateCancelable(oldCharge);

        CollectionPeriod period = findOpenPeriodOrThrow(oldCharge.getCollectionPeriodId());
        FeeType feeType = findFeeTypeOrThrow(period.getFeeTypeId());

        boolean parking = feeType.getCategory() == FeeCategory.PARKING;
        if (parking) {
            lockParkingGeneration(period, feeType);
            entityManager.refresh(oldCharge, LockModeType.PESSIMISTIC_WRITE);
            validateCancelable(oldCharge);
        }

        HouseholdQueryService.ActiveHouseholdInfo activeHousehold = householdQueryService
                .findActiveHouseholdOfUnit(oldCharge.getUnitId(), period.getStartDate())
                .filter(h -> h.householdId().equals(oldCharge.getHouseholdId()))
                .orElseThrow(() -> BlueMoonException.badRequest(
                        "Hộ '" + oldCharge.getHouseholdCode() + "' không còn cư trú ACTIVE tại căn hộ '"
                                + oldCharge.getUnitCode() + "' ở ngày chốt kỳ " + period.getStartDate()));

        // Compute the replacement first. If no eligible vehicle/policy exists,
        // the old charge is not cancelled by a failed regeneration.
        HouseholdCharge parkingReplacement = parking
                ? parkingCalculator.build(period, feeType, activeHousehold, actorUsername,
                    parkingCalculator.vehiclesByUnit(feeType, period.getStartDate())
                        .getOrDefault(activeHousehold.unitId(), List.of()))
                : null;

        oldCharge.setStatus(ChargeStatus.CANCELLED);
        oldCharge.setNote(reason != null && !reason.isBlank() ? "Hủy để sinh lại: " + reason.trim() : "Hủy để sinh lại");
        householdChargeRepository.save(oldCharge);

        HouseholdCharge regenerated = parking ? parkingReplacement
                : buildChargeWithSnapshot(period, feeType, activeHousehold, actorUsername);
        HouseholdCharge saved = householdChargeRepository.save(regenerated);
        if (parking) {
            parkingChargeSupport.saveItems(saved.getId(), regenerated.getParkingItems());
            householdChargeRepository.flush();
        }

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.CHARGE_REGENERATED)
                .targetType(AuditTargetType.HOUSEHOLD_CHARGE)
                .targetId(String.valueOf(saved.getId()))
                .details(String.format("Hủy charge #%d và sinh lại charge #%d cho hộ %s (%s), số tiền=%s",
                        oldCharge.getId(), saved.getId(), saved.getHouseholdCode(), saved.getUnitCode(),
                        saved.getAmountDue().toPlainString()))
                .clientIp(clientIp)
                .build());

        return toResponse(saved, period, feeType);
    }

    @Transactional(readOnly = true)
    public Page<HouseholdChargeResponse> searchCharges(Long collectionPeriodId,
                                                       Long feeTypeId,
                                                       Long householdId,
                                                       Long unitId,
                                                       ChargeStatus status,
                                                       LocalDate fromDate,
                                                       LocalDate toDate,
                                                       String keyword,
                                                       Pageable pageable) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw BlueMoonException.badRequest("Từ ngày không được sau Đến ngày");
        }
        String kw = (keyword != null && !keyword.isBlank()) ? keyword.trim() : null;
        Page<HouseholdCharge> page = householdChargeRepository.search(
                collectionPeriodId, feeTypeId, householdId, unitId, status, fromDate, toDate, kw, pageable);

        Map<Long, CollectionPeriod> periodMap = collectionPeriodRepository.findAll().stream()
                .collect(Collectors.toMap(CollectionPeriod::getId, cp -> cp));
        Map<Long, FeeType> feeTypeMap = feeTypeRepository.findAll().stream()
                .collect(Collectors.toMap(FeeType::getId, ft -> ft));

        return page.map(hc -> toResponse(hc, periodMap.get(hc.getCollectionPeriodId()), feeTypeMap.get(hc.getFeeTypeId())));
    }

    @Transactional(readOnly = true)
    public HouseholdChargeResponse getCharge(Long id) {
        return toEnrichedResponse(findChargeOrThrow(id));
    }

    private CollectionPeriod findOpenPeriodOrThrow(Long periodId) {
        CollectionPeriod period = collectionPeriodRepository.findById(periodId)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy kỳ thu với ID: " + periodId));
        if (period.getStatus() != CollectionPeriodStatus.OPEN) {
            throw BlueMoonException.badRequest(
                    "Chỉ có thể sinh nghĩa vụ thu khi kỳ thu ở trạng thái OPEN (hiện tại: " + period.getStatus() + ")");
        }
        return period;
    }

    /** Serialize PARKING generation/regeneration, refresh OPEN status after obtaining lock. */
    private void lockParkingGeneration(CollectionPeriod period, FeeType feeType) {
        entityManager.refresh(period, LockModeType.PESSIMISTIC_WRITE);
        if (period.getStatus() != CollectionPeriodStatus.OPEN) {
            throw BlueMoonException.badRequest("Kỳ thu phải ở trạng thái OPEN");
        }
        // Fee policy writes take the same fee-type lock, keeping pricing stable
        // across all households in this generation transaction.
        entityManager.refresh(feeType, LockModeType.PESSIMISTIC_WRITE);
    }

    private FeeType findFeeTypeOrThrow(Long feeTypeId) {
        return feeTypeRepository.findById(feeTypeId)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy loại khoản thu với ID: " + feeTypeId));
    }

    private HouseholdCharge findChargeOrThrow(Long chargeId) {
        return householdChargeRepository.findById(chargeId)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy nghĩa vụ thu với ID: " + chargeId));
    }

    private void validateCancelable(HouseholdCharge charge) {
        if (charge.getStatus() == ChargeStatus.CANCELLED) {
            throw BlueMoonException.badRequest("Nghĩa vụ thu đã ở trạng thái CANCELLED");
        }
        if (charge.getAmountPaid().compareTo(BigDecimal.ZERO) > 0
                || charge.getOverpaidAmount().compareTo(BigDecimal.ZERO) > 0) {
            throw BlueMoonException.badRequest(
                    "Nghĩa vụ thu đã có giao dịch thanh toán (" + charge.getAmountPaid().toPlainString()
                            + "). Vui lòng hủy giao dịch thanh toán (UC-FIN-006) trước khi hủy nghĩa vụ.");
        }
    }

    private HouseholdCharge buildChargeWithSnapshot(CollectionPeriod period,
                                                    FeeType feeType,
                                                    HouseholdQueryService.ActiveHouseholdInfo hh,
                                                    String actorUsername) {
        if (!feeType.isMandatory()) {
            BigDecimal defaultAmt = period.getDefaultAmount() != null
                    ? period.getDefaultAmount().setScale(2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            return HouseholdCharge.builder()
                    .collectionPeriodId(period.getId())
                    .feeTypeId(feeType.getId())
                    .householdId(hh.householdId())
                    .householdCode(hh.householdCode())
                    .unitId(hh.unitId())
                    .unitCode(hh.unitCode())
                    .unitType(hh.unitType())
                    .feePolicyId(null)
                    .calculationMethod(CalculationMethod.MANUAL_AMOUNT)
                    .unitPriceSnapshot(defaultAmt)
                    .areaM2Snapshot(hh.areaM2())
                    .quantitySnapshot(BigDecimal.ONE)
                    .amountDue(defaultAmt)
                    .amountPaid(BigDecimal.ZERO)
                    .overpaidAmount(BigDecimal.ZERO)
                    .status(ChargeStatus.UNPAID)
                    .createdBy(actorUsername)
                    .build();
        }

        ApplicableUnitType unitType = parseUnitType(hh.unitType());
        FeePolicy policy = feePolicyRepository.findEffectivePolicy(feeType.getId(), unitType, period.getStartDate())
                .orElseThrow(() -> BlueMoonException.badRequest(
                        "Không tìm thấy chính sách tính phí (FeePolicy) hiệu lực cho '" + feeType.getCode()
                                + "' (loại căn hộ " + hh.unitType() + ") tại ngày " + period.getStartDate()
                                + ". Vui lòng yêu cầu ADMIN cấu hình chính sách trước."));

        BigDecimal quantity = BigDecimal.ONE;
        BigDecimal amountDue;
        switch (policy.getCalculationMethod()) {
            case PER_AREA -> {
                BigDecimal area = hh.areaM2() != null ? hh.areaM2() : BigDecimal.ZERO;
                quantity = area;
                amountDue = policy.getUnitPrice().multiply(area).setScale(2, RoundingMode.HALF_UP);
            }
            case FIXED_PER_HOUSEHOLD -> amountDue = policy.getUnitPrice().setScale(2, RoundingMode.HALF_UP);
            case PER_VEHICLE -> throw BlueMoonException.badRequest("PER_VEHICLE chỉ áp dụng cho khoản thu PARKING");
            case MANUAL_AMOUNT -> amountDue = period.getDefaultAmount() != null
                    ? period.getDefaultAmount().setScale(2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            default -> amountDue = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }

        return HouseholdCharge.builder()
                .collectionPeriodId(period.getId())
                .feeTypeId(feeType.getId())
                .householdId(hh.householdId())
                .householdCode(hh.householdCode())
                .unitId(hh.unitId())
                .unitCode(hh.unitCode())
                .unitType(hh.unitType())
                .feePolicyId(policy.getId())
                .calculationMethod(policy.getCalculationMethod())
                .unitPriceSnapshot(policy.getUnitPrice())
                .areaM2Snapshot(hh.areaM2())
                .quantitySnapshot(quantity)
                .amountDue(amountDue)
                .amountPaid(BigDecimal.ZERO)
                .overpaidAmount(BigDecimal.ZERO)
                .status(ChargeStatus.UNPAID)
                .createdBy(actorUsername)
                .build();
    }

    private ApplicableUnitType parseUnitType(String unitType) {
        if (unitType == null || unitType.isBlank()) {
            return null;
        }
        try {
            return ApplicableUnitType.valueOf(unitType.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private HouseholdChargeResponse toEnrichedResponse(HouseholdCharge hc) {
        CollectionPeriod period = collectionPeriodRepository.findById(hc.getCollectionPeriodId()).orElse(null);
        FeeType feeType = feeTypeRepository.findById(hc.getFeeTypeId()).orElse(null);
        return toResponse(hc, period, feeType);
    }

    public HouseholdChargeResponse toResponse(HouseholdCharge hc, CollectionPeriod period, FeeType feeType) {
        return HouseholdChargeResponse.builder()
                .id(hc.getId())
                .collectionPeriodId(hc.getCollectionPeriodId())
                .collectionPeriodCode(period != null ? period.getCode() : null)
                .collectionPeriodName(period != null ? period.getName() : null)
                .feeTypeId(hc.getFeeTypeId())
                .feeTypeCode(feeType != null ? feeType.getCode() : null)
                .feeTypeName(feeType != null ? feeType.getName() : null)
                .mandatory(feeType != null && feeType.isMandatory())
                .dueDate(period != null ? period.getDueDate() : null)
                .householdId(hc.getHouseholdId())
                .householdCode(hc.getHouseholdCode())
                .unitId(hc.getUnitId())
                .unitCode(hc.getUnitCode())
                .unitType(hc.getUnitType())
                .feePolicyId(hc.getFeePolicyId())
                .calculationMethod(hc.getCalculationMethod())
                .unitPriceSnapshot(hc.getUnitPriceSnapshot())
                .areaM2Snapshot(hc.getAreaM2Snapshot())
                .quantitySnapshot(hc.getQuantitySnapshot())
                .parkingItems(hc.getCalculationMethod() == CalculationMethod.PER_VEHICLE
                        ? parkingChargeSupport.readItems(hc) : List.of())
                .amountDue(hc.getAmountDue())
                .amountPaid(hc.getAmountPaid())
                .overpaidAmount(hc.getOverpaidAmount())
                .remainingAmount(hc.getRemainingAmount())
                .status(hc.getStatus())
                .note(hc.getNote())
                .version(hc.getVersion())
                .createdBy(hc.getCreatedBy())
                .createdAt(hc.getCreatedAt())
                .updatedAt(hc.getUpdatedAt())
                .build();
    }
}
