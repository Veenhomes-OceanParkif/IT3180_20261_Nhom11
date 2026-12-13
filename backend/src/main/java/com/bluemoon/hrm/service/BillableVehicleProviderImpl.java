package com.bluemoon.prk.service;

import com.bluemoon.common.integration.BillableVehicleProvider;
import com.bluemoon.common.integration.HouseholdQueryService;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.prk.entity.PrkHistoryTarget;
import com.bluemoon.prk.repository.BillableVehicleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** UC-PRK-004: read vehicle data through PRK history and household data via HOM. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BillableVehicleProviderImpl implements BillableVehicleProvider {

    private final BillableVehicleRepository repository;
    private final HouseholdQueryService householdQueryService;

    @Override
    public List<BillableVehicle> findBillableVehicles(LocalDate cutoffDate) {
        if (cutoffDate == null) {
            throw BlueMoonException.badRequest("Thiếu ngày chốt tính phí gửi xe");
        }

        Set<Long> activeUnits = householdQueryService.findAllActiveHouseholds(cutoffDate)
                .stream()
                .map(HouseholdQueryService.ActiveHouseholdInfo::unitId)
                .collect(Collectors.toSet());

        if (activeUnits.isEmpty()) {
            return List.of();
        }

        List<BillableVehicle> result = new ArrayList<>();
        Set<Long> seenVehicles = new HashSet<>();

        for (var row : repository.findEligibleAtCutoff(cutoffDate,
                PrkHistoryTarget.VEHICLE, PrkHistoryTarget.REGISTRATION)) {
            if (!activeUnits.contains(row.getUnitId())) {
                continue;
            }

            // Fail the generation rather than double-charge a vehicle if
            // corrupted/overlapping registration intervals are discovered.
            if (!seenVehicles.add(row.getVehicleId())) {
                throw new IllegalStateException(
                        "Multiple billable registrations for vehicle " + row.getVehicleId()
                                + " at cutoff " + cutoffDate
                );
            }

            result.add(new BillableVehicle(row.getVehicleId(), row.getUnitId(),
                    row.getPlateNumber(), row.getVehicleTypeCode(), row.getRegistrationId()));
        }
        return List.copyOf(result);
    }
}
