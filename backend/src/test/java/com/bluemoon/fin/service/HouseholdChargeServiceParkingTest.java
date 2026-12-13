package com.bluemoon.fin.service;

import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.integration.BillableVehicleProvider.BillableVehicle;
import com.bluemoon.common.integration.HouseholdQueryService;
import com.bluemoon.fin.dto.GenerateChargesResponse;
import com.bluemoon.fin.entity.*;
import com.bluemoon.fin.repository.CollectionPeriodRepository;
import com.bluemoon.fin.repository.FeePolicyRepository;
import com.bluemoon.fin.repository.FeeTypeRepository;
import com.bluemoon.fin.repository.HouseholdChargeRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Tests – HouseholdChargeService: phí gửi xe PER_VEHICLE (UC-FIN-004 LC1)")
class HouseholdChargeServiceParkingTest {

    static final LocalDate START = LocalDate.of(2026, 11, 1);

    @Mock HouseholdChargeRepository householdChargeRepository;
    @Mock CollectionPeriodRepository collectionPeriodRepository;
    @Mock FeeTypeRepository feeTypeRepository;
    @Mock FeePolicyRepository feePolicyRepository;
    @Mock HouseholdQueryService householdQueryService;
    @Mock ParkingChargeSupport parkingChargeSupport;
    @Mock AuditLogger auditLogger;
    @InjectMocks HouseholdChargeService service;

    @Test
    @DisplayName("Sinh nghĩa vụ PER_VEHICLE: số phải thu = số xe đủ điều kiện × đơn giá; lưu dòng chi tiết theo biển số")
    void generate_perVehicle() {
        CollectionPeriod period = CollectionPeriod.builder().id(10L).feeTypeId(5L).code("PRK-2026-11").name("Phí xe T11")
                .startDate(START).endDate(LocalDate.of(2026, 11, 30)).dueDate(LocalDate.of(2026, 12, 10))
                .status(CollectionPeriodStatus.OPEN).build();
        FeeType fee = FeeType.builder().id(5L).code("PRK_MOTORBIKE").name("Phí gửi xe máy")
                .category(FeeCategory.PARKING).mandatory(true).active(true).build();
        FeePolicy policy = FeePolicy.builder().id(200L).feeTypeId(5L).calculationMethod(CalculationMethod.PER_VEHICLE)
                .unitPrice(new BigDecimal("70000.00")).billingCycle(BillingCycle.MONTHLY)
                .effectiveFrom(LocalDate.of(2026, 1, 1)).build();

        when(collectionPeriodRepository.findById(10L)).thenReturn(Optional.of(period));
        when(feeTypeRepository.findById(5L)).thenReturn(Optional.of(fee));
        when(householdQueryService.findAllActiveHouseholds(START)).thenReturn(List.of(
                new HouseholdQueryService.ActiveHouseholdInfo(101L, "HH-A1205", 501L, "A1205", "APARTMENT",
                        new BigDecimal("85.50"), LocalDate.of(2025, 1, 1))));
        when(householdChargeRepository.existsByCollectionPeriodIdAndHouseholdIdAndFeeTypeIdAndStatusNot(
                10L, 101L, 5L, ChargeStatus.CANCELLED)).thenReturn(false);
        when(feePolicyRepository.findEffectivePolicy(5L, ApplicableUnitType.APARTMENT, START)).thenReturn(Optional.of(policy));
        when(parkingChargeSupport.vehiclesFor(eq(fee), eq(501L), eq(START))).thenReturn(List.of(
                new BillableVehicle(1L, 501L, "59A1-123.45", "MOTORBIKE", 77L),
                new BillableVehicle(3L, 501L, "59A1-222.22", "MOTORBIKE", 79L)));
        when(householdChargeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        GenerateChargesResponse res = service.generateForPeriod(10L, 2L, "ketoan01", "ACCOUNTANT", "127.0.0.1");

        assertThat(res.getGeneratedCount()).isEqualTo(1);
        assertThat(res.getTotalAmountDue()).isEqualByComparingTo("140000");
        ArgumentCaptor<HouseholdCharge> cap = ArgumentCaptor.forClass(HouseholdCharge.class);
        verify(householdChargeRepository).save(cap.capture());
        assertThat(cap.getValue().getQuantitySnapshot()).isEqualByComparingTo("2");
        assertThat(cap.getValue().getAmountDue()).isEqualByComparingTo("140000");
        verify(parkingChargeSupport).saveItems(eq(cap.getValue()), eq(fee), eq(START));
    }

    @Test
    @DisplayName("Hộ không có xe đủ điều kiện → charge phí xe mức 0, không có dòng chi tiết nào")
    void generate_perVehicle_noVehicles() {
        CollectionPeriod period = CollectionPeriod.builder().id(10L).feeTypeId(5L).code("PRK-2026-11").name("Phí xe T11")
                .startDate(START).endDate(LocalDate.of(2026, 11, 30)).dueDate(LocalDate.of(2026, 12, 10))
                .status(CollectionPeriodStatus.OPEN).build();
        FeeType fee = FeeType.builder().id(5L).code("PRK").name("Phí gửi xe").category(FeeCategory.PARKING)
                .mandatory(true).active(true).build();
        FeePolicy policy = FeePolicy.builder().id(200L).feeTypeId(5L).calculationMethod(CalculationMethod.PER_VEHICLE)
                .unitPrice(new BigDecimal("70000.00")).billingCycle(BillingCycle.MONTHLY)
                .effectiveFrom(LocalDate.of(2026, 1, 1)).build();
        when(collectionPeriodRepository.findById(10L)).thenReturn(Optional.of(period));
        when(feeTypeRepository.findById(5L)).thenReturn(Optional.of(fee));
        when(householdQueryService.findAllActiveHouseholds(START)).thenReturn(List.of(
                new HouseholdQueryService.ActiveHouseholdInfo(101L, "HH-A1205", 501L, "A1205", "APARTMENT",
                        new BigDecimal("85.50"), LocalDate.of(2025, 1, 1))));
        when(householdChargeRepository.existsByCollectionPeriodIdAndHouseholdIdAndFeeTypeIdAndStatusNot(
                anyLong(), anyLong(), anyLong(), any())).thenReturn(false);
        when(feePolicyRepository.findEffectivePolicy(5L, ApplicableUnitType.APARTMENT, START)).thenReturn(Optional.of(policy));
        when(parkingChargeSupport.vehiclesFor(any(), any(), any())).thenReturn(List.of());
        when(householdChargeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        GenerateChargesResponse res = service.generateForPeriod(10L, 2L, "ketoan01", "ACCOUNTANT", "127.0.0.1");

        assertThat(res.getTotalAmountDue()).isEqualByComparingTo("0");
    }
}
