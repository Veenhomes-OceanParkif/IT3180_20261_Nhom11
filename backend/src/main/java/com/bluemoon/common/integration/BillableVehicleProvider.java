package com.bluemoon.common.integration;

import java.time.LocalDate;
import java.util.List;

/**
 * UC-PRK-004 — read-only interface for FIN to request parking vehicles.
 * PRK owns vehicle data; FIN owns charges, prices and payments.
 */
public interface BillableVehicleProvider {

    record BillableVehicle(
            Long vehicleId,
            Long unitId,
            String plateNumber,
            String vehicleTypeCode,
            Long registrationId
    ) {}

    /**
     * Returns immutable results ordered by vehicle ID at the given cutoff.
     * Registration interval: [effectiveFrom, effectiveTo).
     * A null cutoff is invalid. No qualifying vehicles means an empty list.
     */
    List<BillableVehicle> findBillableVehicles(LocalDate cutoffDate);

    /** Same historical eligibility rules, scoped to one apartment. */
    default List<BillableVehicle> findBillableVehiclesOfUnit(Long unitId, LocalDate cutoffDate) {
        return findBillableVehicles(cutoffDate).stream()
                .filter(v -> java.util.Objects.equals(unitId, v.unitId())).toList();
    }
}
