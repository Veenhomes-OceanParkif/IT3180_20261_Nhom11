package com.bluemoon.prk.service;

import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.common.integration.BillableVehicleProvider.BillableVehicle;
import com.bluemoon.common.integration.HouseholdQueryService;
import com.bluemoon.prk.entity.PrkHistoryTarget;
import com.bluemoon.prk.repository.BillableVehicleRepository;
import com.bluemoon.prk.repository.BillableVehicleRepository.BillableRow;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BillableVehicleServiceTest {
    static final LocalDate CUTOFF = LocalDate.of(2026, 11, 1);
    @Mock BillableVehicleRepository repository;
    @Mock HouseholdQueryService householdQueryService;
    @InjectMocks BillableVehicleService service;

    private record Row(Long getVehicleId, Long getUnitId, String getPlateNumber,
                       String getVehicleTypeCode, Long getRegistrationId) implements BillableRow {}
    private BillableRow row(long vehicle, long unit, String plate, long reg) {
        return new Row(vehicle, unit, plate, "MOTORBIKE", reg);
    }
    private HouseholdQueryService.ActiveHouseholdInfo hh(long unit) {
        return new HouseholdQueryService.ActiveHouseholdInfo(unit + 1000, "HH-" + unit,
                unit, "U" + unit, "APARTMENT", new BigDecimal("80"), CUTOFF.minusDays(10));
    }
    private void rows(BillableRow... rows) {
        when(repository.findEligibleAtCutoff(CUTOFF, PrkHistoryTarget.VEHICLE, PrkHistoryTarget.REGISTRATION))
                .thenReturn(List.of(rows));
    }
    @Test void filtersInactiveHouseholds() {
        when(householdQueryService.findAllActiveHouseholds(CUTOFF)).thenReturn(List.of(hh(501)));
        rows(row(1, 501, "59A12345", 77), row(2, 502, "59A23456", 78));
        assertThat(service.findBillableVehicles(CUTOFF)).extracting(BillableVehicle::plateNumber)
                .containsExactly("59A12345");
    }
    @Test void overlappingRegistrationsRejectInsteadOfDoubleCharging() {
        when(householdQueryService.findAllActiveHouseholds(CUTOFF)).thenReturn(List.of(hh(501)));
        rows(row(1, 501, "59A12345", 77), row(1, 501, "59A12345", 78));
        assertThatThrownBy(() -> service.findBillableVehicles(CUTOFF))
                .isInstanceOf(IllegalStateException.class);
    }
    @Test void noActiveHouseholdsSkipsQuery() {
        when(householdQueryService.findAllActiveHouseholds(CUTOFF)).thenReturn(List.of());
        assertThat(service.findBillableVehiclesOfUnit(501L, CUTOFF)).isEmpty();
        verifyNoInteractions(repository);
    }
    @Test void unitScopeUsesSameCutoffAndIsRepeatable() {
        when(householdQueryService.findAllActiveHouseholds(CUTOFF)).thenReturn(List.of(hh(501), hh(502)));
        rows(row(1, 501, "59A12345", 77), row(2, 502, "59A23456", 78));
        assertThat(service.findBillableVehiclesOfUnit(501L, CUTOFF)).extracting(BillableVehicle::vehicleId)
                .containsExactly(1L);
        assertThat(service.findBillableVehiclesOfUnit(501L, CUTOFF)).hasSize(1);
    }
    @Test void nullCutoffRejected() {
        assertThatThrownBy(() -> service.findBillableVehicles(null)).isInstanceOf(BlueMoonException.class);
    }
}
