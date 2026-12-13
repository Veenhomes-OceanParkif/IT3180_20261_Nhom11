package com.bluemoon.prk.service;

import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.common.integration.BillableVehicleProvider;
import com.bluemoon.common.integration.HouseholdQueryService;
import com.bluemoon.prk.entity.RegistrationStatus;
import com.bluemoon.prk.entity.Vehicle;
import com.bluemoon.prk.entity.VehicleRegistration;
import com.bluemoon.prk.entity.VehicleStatus;
import com.bluemoon.prk.repository.BillableVehicleQueryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

/** UC-PRK-004 – Cung cấp dữ liệu phương tiện tính phí cho FIN (Sprint 3, WBS 3.4.4). Chỉ đọc. */
@Service
@RequiredArgsConstructor
public class BillableVehicleService implements BillableVehicleProvider {

    private final BillableVehicleQueryRepository queryRepository;
    private final HouseholdQueryService householdQueryService;

    @Override
    @Transactional(readOnly = true)
    public List<BillableVehicle> findBillableVehicles(LocalDate cutoffDate) {
        requireCutoff(cutoffDate);
        List<BillableVehicle> all = toVehicles(queryRepository.findEligible(
                VehicleStatus.ACTIVE, RegistrationStatus.APPROVED, cutoffDate));
        Map<Long, Boolean> unitHasActiveHousehold = new HashMap<>();   // tránh gọi HOM lặp lại theo căn hộ
        List<BillableVehicle> out = new ArrayList<>();
        for (BillableVehicle v : all) {
            boolean ok = unitHasActiveHousehold.computeIfAbsent(v.unitId(),
                    u -> householdQueryService.findActiveHouseholdOfUnit(u, cutoffDate).isPresent());
            if (ok) out.add(v);
        }
        return out;
    }

    @Override
    @Transactional(readOnly = true)
    public List<BillableVehicle> findBillableVehiclesOfUnit(Long unitId, LocalDate cutoffDate) {
        requireCutoff(cutoffDate);
        if (unitId == null) return List.of();
        if (householdQueryService.findActiveHouseholdOfUnit(unitId, cutoffDate).isEmpty()) {
            return List.of();                                           // UC-PRK-004: Unit phải có Household ACTIVE
        }
        return toVehicles(queryRepository.findEligibleOfUnit(
                unitId, VehicleStatus.ACTIVE, RegistrationStatus.APPROVED, cutoffDate));
    }

    private static void requireCutoff(LocalDate cutoffDate) {
        if (cutoffDate == null) throw BlueMoonException.badRequest("Thiếu ngày chốt kỳ để lấy danh sách phương tiện");
    }

    /** Mỗi xe chỉ xuất hiện một lần dù có nhiều đăng ký APPROVED chồng thời gian. */
    private static List<BillableVehicle> toVehicles(List<Object[]> rows) {
        Map<Long, BillableVehicle> byVehicle = new LinkedHashMap<>();
        for (Object[] row : rows) {
            Vehicle v = (Vehicle) row[0];
            VehicleRegistration r = (VehicleRegistration) row[1];
            byVehicle.putIfAbsent(v.getId(),
                    new BillableVehicle(v.getId(), v.getUnitId(), v.getPlateNumber(), v.getVehicleTypeCode(), r.getId()));
        }
        return new ArrayList<>(byVehicle.values());
    }
}
