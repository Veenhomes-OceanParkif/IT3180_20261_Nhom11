package com.bluemoon.fin.service;

import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.common.integration.BillableVehicleProvider;
import com.bluemoon.common.integration.BillableVehicleProvider.BillableVehicle;
import com.bluemoon.common.integration.HouseholdQueryService.ActiveHouseholdInfo;
import com.bluemoon.fin.entity.*;
import com.bluemoon.fin.repository.FeePolicyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/** FIN consumes PRK's public read-only provider; no PRK repository access. */
@Service
@RequiredArgsConstructor
public class ParkingChargeCalculator {
    private final BillableVehicleProvider provider;
    private final FeePolicyRepository policies;

    public Map<Long, List<BillableVehicle>> vehiclesByUnit(FeeType feeType, LocalDate cutoff) {
        List<BillableVehicle> rows = provider.findBillableVehicles(cutoff);
        Set<Long> seen = new HashSet<>();
        for (var v : rows) {
            if (!seen.add(v.vehicleId())) throw new IllegalStateException("Duplicate billable vehicle " + v.vehicleId());
        }
        String type = ParkingChargeSupport.vehicleTypeOf(feeType.getCode());
        return rows.stream().filter(v -> type == null || type.equalsIgnoreCase(v.vehicleTypeCode()))
                .collect(Collectors.groupingBy(BillableVehicle::unitId));
    }

    public HouseholdCharge build(CollectionPeriod period, FeeType type, ActiveHouseholdInfo hh,
                                 String actor, List<BillableVehicle> vehicles) {
        if (vehicles.isEmpty()) throw BlueMoonException.badRequest("Hộ không có xe đủ điều kiện tính phí");
        ApplicableUnitType unitType;
        try {
            unitType = ApplicableUnitType.valueOf(hh.unitType());
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw BlueMoonException.badRequest("Loại căn hộ không hợp lệ: " + hh.unitType());
        }
        List<FeePolicy> effective = policies.findEffectivePolicies(type.getId(), unitType, period.getStartDate());
        List<ParkingChargeItem> lines = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        for (var vehicle : vehicles) {
            ParkingVehicleType vehicleType;
            try {
                vehicleType = ParkingVehicleType.valueOf(vehicle.vehicleTypeCode());
            } catch (IllegalArgumentException | NullPointerException ex) {
                throw BlueMoonException.badRequest("Loại xe không hỗ trợ: " + vehicle.vehicleTypeCode());
            }
            List<FeePolicy> matching = effective.stream()
                    .filter(p -> p.getCalculationMethod() == CalculationMethod.PER_VEHICLE)
                    .filter(p -> p.getVehicleTypeCode() == null || p.getVehicleTypeCode() == vehicleType)
                    .toList();
            if (matching.size() != 1) {
                throw BlueMoonException.badRequest("Cần đúng một FeePolicy PER_VEHICLE hiệu lực cho "
                        + vehicleType + " / " + unitType + " tại " + period.getStartDate());
            }
            FeePolicy policy = matching.getFirst();
            BigDecimal amount = policy.getUnitPrice().setScale(2, RoundingMode.UNNECESSARY);
            if (amount.signum() < 0) throw BlueMoonException.badRequest("Đơn giá gửi xe không hợp lệ");
            lines.add(new ParkingChargeItem(vehicle.vehicleId(), vehicle.registrationId(), vehicle.plateNumber(),
                    vehicle.vehicleTypeCode(), policy.getId(), amount, amount));
            total = total.add(amount);
        }
        if (total.precision() > 15) throw BlueMoonException.badRequest("Tổng phí gửi xe vượt giới hạn lưu trữ");
        lines.sort(Comparator.comparing(ParkingChargeItem::getVehicleId));
        ParkingChargeItem first = lines.getFirst();
        boolean uniformPrice = lines.stream().allMatch(i -> i.getUnitPriceSnapshot().compareTo(first.getUnitPriceSnapshot()) == 0);
        boolean uniformPolicy = lines.stream().allMatch(i -> i.getFeePolicyId().equals(first.getFeePolicyId()));
        return HouseholdCharge.builder()
                .collectionPeriodId(period.getId()).feeTypeId(type.getId())
                .householdId(hh.householdId()).householdCode(hh.householdCode())
                .unitId(hh.unitId()).unitCode(hh.unitCode()).unitType(hh.unitType())
                .calculationMethod(CalculationMethod.PER_VEHICLE)
                .feePolicyId(uniformPolicy ? first.getFeePolicyId() : null)
                // Mixed tariffs have no single unit price; parkingItems is authoritative.
                .unitPriceSnapshot(uniformPrice ? first.getUnitPriceSnapshot() : BigDecimal.ZERO.setScale(2))
                .areaM2Snapshot(hh.areaM2()).quantitySnapshot(BigDecimal.valueOf(lines.size()))
                .parkingItems(lines).amountDue(total).amountPaid(BigDecimal.ZERO)
                .overpaidAmount(BigDecimal.ZERO).status(ChargeStatus.UNPAID).createdBy(actor).build();
    }
}
