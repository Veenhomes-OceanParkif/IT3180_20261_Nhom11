package com.bluemoon.prk.service;

import com.bluemoon.common.integration.ParkingSummaryQueryProvider;
import com.bluemoon.prk.entity.ParkingCardStatus;
import com.bluemoon.prk.entity.RegistrationStatus;
import com.bluemoon.prk.entity.VehicleStatus;
import com.bluemoon.prk.repository.ParkingSummaryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Real PRK query provider for REP; does not change FIN historical snapshots. */
@Service
@Primary
@RequiredArgsConstructor
public class ParkingSummaryQueryProviderImpl implements ParkingSummaryQueryProvider {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private final ParkingSummaryRepository repository;

    // Isolate PRK failures so REP can still return HOM and FIN data.
    @Override
    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW)
    public ParkingVehicleSummary getVehicleSummary(Long unitId) {
        if (unitId == null) {
            return new ParkingVehicleSummary(true, 0, List.of(), null);
        }

        List<VehicleItem> items = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (var row : repository.findCurrentVehicles(unitId, LocalDate.now(BUSINESS_ZONE),
                VehicleStatus.ACTIVE, RegistrationStatus.APPROVED, ParkingCardStatus.ISSUED)) {
            if (!seen.add(row.getVehicleId())) {
                // Do not silently select an arbitrary registration/card.
                throw new IllegalStateException("Multiple current PRK rows for vehicle " + row.getVehicleId());
            }
            items.add(new VehicleItem(row.getVehicleId(), row.getPlateNumber(),
                    row.getVehicleTypeCode(), row.getBrand(), row.getColor(),
                    row.getRegistrationStatus().name(), row.getCardNumber()));
        }

        return new ParkingVehicleSummary(true, items.size(), List.copyOf(items), null);
    }
}
