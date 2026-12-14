package com.bluemoon.prk.service;

import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.common.integration.BillableVehicleProvider.BillableVehicle;
import com.bluemoon.common.integration.HouseholdQueryService;
import com.bluemoon.prk.entity.RegistrationStatus;
import com.bluemoon.prk.entity.Vehicle;
import com.bluemoon.prk.entity.VehicleRegistration;
import com.bluemoon.prk.entity.VehicleStatus;
import com.bluemoon.prk.repository.BillableVehicleQueryRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Tests – BillableVehicleService (UC-PRK-004)")
class BillableVehicleServiceTest {

    static final LocalDate CUTOFF = LocalDate.of(2026, 11, 1);

    @Mock BillableVehicleQueryRepository queryRepository;
    @Mock HouseholdQueryService householdQueryService;
    @InjectMocks BillableVehicleService service;

    private Object[] row(long vehicleId, long unitId, String plate, String type, long regId) {
        Vehicle v = new Vehicle();
        v.setId(vehicleId);
        v.setUnitId(unitId);
        v.setPlateNumber(plate);
        v.setVehicleTypeCode(type);
        v.setStatus(VehicleStatus.ACTIVE);
        VehicleRegistration r = new VehicleRegistration();
        r.setId(regId);
        r.setVehicleId(vehicleId);
        r.setStatus(RegistrationStatus.APPROVED);
        return new Object[]{v, r};
    }

    private HouseholdQueryService.ActiveHouseholdInfo household(long unitId) {
        return new HouseholdQueryService.ActiveHouseholdInfo(unitId + 1000, "HH-" + unitId, unitId, "U" + unitId,
                "APARTMENT", new BigDecimal("80.00"), LocalDate.of(2025, 1, 1));
    }

    @Test
    @DisplayName("Chính: trả xe ACTIVE + đăng ký APPROVED của căn hộ có hộ ACTIVE; bỏ căn hộ không có hộ ACTIVE")
    void findBillableVehicles_filtersByActiveHousehold() {
        when(queryRepository.findEligible(VehicleStatus.ACTIVE, RegistrationStatus.APPROVED, CUTOFF)).thenReturn(List.of(
                row(1, 501, "59A1-123.45", "MOTORBIKE", 77),
                row(2, 501, "30H-999.99", "CAR", 78),
                row(3, 502, "29B1-555.55", "MOTORBIKE", 79)));
        when(householdQueryService.findActiveHouseholdOfUnit(501L, CUTOFF)).thenReturn(Optional.of(household(501)));
        when(householdQueryService.findActiveHouseholdOfUnit(502L, CUTOFF)).thenReturn(Optional.empty());

        List<BillableVehicle> res = service.findBillableVehicles(CUTOFF);

        assertThat(res).extracting(BillableVehicle::plateNumber).containsExactly("59A1-123.45", "30H-999.99");
        assertThat(res.get(0).registrationId()).isEqualTo(77L);
        verify(householdQueryService, times(1)).findActiveHouseholdOfUnit(501L, CUTOFF);   // không gọi HOM lặp theo căn hộ
    }

    @Test
    @DisplayName("Một xe có nhiều đăng ký APPROVED hiệu lực → chỉ tính một lần")
    void findBillableVehicles_dedupesVehicle() {
        when(queryRepository.findEligible(any(), any(), eq(CUTOFF))).thenReturn(List.of(
                row(1, 501, "59A1-123.45", "MOTORBIKE", 77), row(1, 501, "59A1-123.45", "MOTORBIKE", 80)));
        when(householdQueryService.findActiveHouseholdOfUnit(501L, CUTOFF)).thenReturn(Optional.of(household(501)));

        assertThat(service.findBillableVehicles(CUTOFF)).hasSize(1);
    }

    @Test
    @DisplayName("Theo căn hộ: không có hộ ACTIVE → danh sách rỗng, không truy vấn xe")
    void ofUnit_noActiveHousehold_empty() {
        when(householdQueryService.findActiveHouseholdOfUnit(501L, CUTOFF)).thenReturn(Optional.empty());

        assertThat(service.findBillableVehiclesOfUnit(501L, CUTOFF)).isEmpty();
        verifyNoInteractions(queryRepository);
    }

    @Test
    @DisplayName("Theo căn hộ: trả xe đủ điều kiện (idempotent theo ngày chốt)")
    void ofUnit_returnsVehicles() {
        when(householdQueryService.findActiveHouseholdOfUnit(501L, CUTOFF)).thenReturn(Optional.of(household(501)));
        when(queryRepository.findEligibleOfUnit(501L, VehicleStatus.ACTIVE, RegistrationStatus.APPROVED, CUTOFF))
                .thenReturn(List.<Object[]>of(row(1, 501, "59A1-123.45", "MOTORBIKE", 77)));

        assertThat(service.findBillableVehiclesOfUnit(501L, CUTOFF)).hasSize(1);
        assertThat(service.findBillableVehiclesOfUnit(501L, CUTOFF)).hasSize(1);
    }

    @Test
    @DisplayName("Thiếu ngày chốt → 400")
    void nullCutoff_rejected() {
        assertThatThrownBy(() -> service.findBillableVehicles(null)).isInstanceOf(BlueMoonException.class);
    }
}
