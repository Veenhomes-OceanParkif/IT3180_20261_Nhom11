package com.bluemoon.fin.service;

import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.common.integration.HouseholdQueryService;
import com.bluemoon.fin.dto.GenerateChargesPreviewResponse;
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

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Tests – HouseholdChargeService (UC-FIN-004)")
class HouseholdChargeServiceTest {

    @Mock HouseholdChargeRepository householdChargeRepository;
    @Mock CollectionPeriodRepository collectionPeriodRepository;
    @Mock FeeTypeRepository feeTypeRepository;
    @Mock FeePolicyRepository feePolicyRepository;
    @Mock HouseholdQueryService householdQueryService;
    @Mock AuditLogger auditLogger;

    @InjectMocks HouseholdChargeService householdChargeService;

    private CollectionPeriod openMgmtPeriod() {
        return CollectionPeriod.builder()
                .id(10L).feeTypeId(1L).code("MGMT-2026-11").name("Phí quản lý 11/2026")
                .startDate(LocalDate.of(2026, 11, 1))
                .endDate(LocalDate.of(2026, 11, 30))
                .dueDate(LocalDate.of(2026, 12, 10))
                .status(CollectionPeriodStatus.OPEN)
                .build();
    }

    private FeeType mgmtFeeType() {
        return FeeType.builder()
                .id(1L).code("MGMT").name("Phí quản lý").category(FeeCategory.MANAGEMENT)
                .mandatory(true).active(true).build();
    }

    private FeePolicy perAreaPolicy() {
        return FeePolicy.builder()
                .id(100L).feeTypeId(1L).calculationMethod(CalculationMethod.PER_AREA)
                .unitPrice(new BigDecimal("7000.00")).billingCycle(BillingCycle.MONTHLY)
                .effectiveFrom(LocalDate.of(2026, 1, 1)).build();
    }

    @Test
    @DisplayName("BR-FIN-002 & BR-FIN-005 & BR-FIN-006: Sinh nghĩa vụ PER_AREA kèm snapshot và idempotent bỏ qua hộ đã có")
    void generateForPeriod_perArea_andIdempotent() {
        when(collectionPeriodRepository.findById(10L)).thenReturn(Optional.of(openMgmtPeriod()));
        when(feeTypeRepository.findById(1L)).thenReturn(Optional.of(mgmtFeeType()));
        when(householdQueryService.findAllActiveHouseholds(LocalDate.of(2026, 11, 1))).thenReturn(List.of(
                new HouseholdQueryService.ActiveHouseholdInfo(101L, "HH-A1205", 501L, "A1205", "APARTMENT", new BigDecimal("85.50"), LocalDate.of(2025, 1, 1)),
                new HouseholdQueryService.ActiveHouseholdInfo(102L, "HH-A1206", 502L, "A1206", "APARTMENT", new BigDecimal("70.00"), LocalDate.of(2025, 1, 1))
        ));
        when(householdChargeRepository.existsByCollectionPeriodIdAndHouseholdIdAndFeeTypeIdAndStatusNot(10L, 101L, 1L, ChargeStatus.CANCELLED))
                .thenReturn(false);
        when(householdChargeRepository.existsByCollectionPeriodIdAndHouseholdIdAndFeeTypeIdAndStatusNot(10L, 102L, 1L, ChargeStatus.CANCELLED))
                .thenReturn(true);
        when(feePolicyRepository.findEffectivePolicy(1L, ApplicableUnitType.APARTMENT, LocalDate.of(2026, 11, 1)))
                .thenReturn(Optional.of(perAreaPolicy()));
        when(householdChargeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        GenerateChargesResponse res = householdChargeService.generateForPeriod(10L, 2L, "acc1", "ACCOUNTANT", "127.0.0.1");

        assertThat(res.getGeneratedCount()).isEqualTo(1);
        assertThat(res.getSkippedExistingCount()).isEqualTo(1);
        assertThat(res.getTotalAmountDue()).isEqualByComparingTo(new BigDecimal("598500.00"));

        ArgumentCaptor<HouseholdCharge> captor = ArgumentCaptor.forClass(HouseholdCharge.class);
        verify(householdChargeRepository).save(captor.capture());
        HouseholdCharge saved = captor.getValue();
        assertThat(saved.getUnitPriceSnapshot()).isEqualByComparingTo(new BigDecimal("7000.00"));
        assertThat(saved.getAreaM2Snapshot()).isEqualByComparingTo(new BigDecimal("85.50"));
        assertThat(saved.getAmountDue()).isEqualByComparingTo(new BigDecimal("598500.00"));
        assertThat(saved.getStatus()).isEqualTo(ChargeStatus.UNPAID);
        verify(auditLogger).log(any());
    }

    @Test
    @DisplayName("UC-FIN-004 bước 5: Xem trước nghĩa vụ thu không lưu vào DB")
    void previewForPeriod_doesNotPersist() {
        when(collectionPeriodRepository.findById(10L)).thenReturn(Optional.of(openMgmtPeriod()));
        when(feeTypeRepository.findById(1L)).thenReturn(Optional.of(mgmtFeeType()));
        when(householdQueryService.findAllActiveHouseholds(LocalDate.of(2026, 11, 1))).thenReturn(List.of(
                new HouseholdQueryService.ActiveHouseholdInfo(101L, "HH-A1205", 501L, "A1205", "APARTMENT", new BigDecimal("85.50"), LocalDate.of(2025, 1, 1))
        ));
        when(householdChargeRepository.existsByCollectionPeriodIdAndHouseholdIdAndFeeTypeIdAndStatusNot(10L, 101L, 1L, ChargeStatus.CANCELLED))
                .thenReturn(false);
        when(feePolicyRepository.findEffectivePolicy(1L, ApplicableUnitType.APARTMENT, LocalDate.of(2026, 11, 1)))
                .thenReturn(Optional.of(perAreaPolicy()));

        GenerateChargesPreviewResponse preview = householdChargeService.previewForPeriod(10L);

        assertThat(preview.getToGenerateCount()).isEqualTo(1);
        assertThat(preview.getTotalAmountDue()).isEqualByComparingTo(new BigDecimal("598500.00"));
        verify(householdChargeRepository, never()).save(any());
    }

    @Test
    @DisplayName("BR-FIN-018: Từ chối sinh nghĩa vụ khi kỳ thu ở trạng thái CLOSED")
    void generateForPeriod_closedPeriod_rejected() {
        CollectionPeriod closed = openMgmtPeriod();
        closed.setStatus(CollectionPeriodStatus.CLOSED);
        when(collectionPeriodRepository.findById(10L)).thenReturn(Optional.of(closed));

        assertThatThrownBy(() -> householdChargeService.generateForPeriod(10L, 2L, "acc1", "ACCOUNTANT", "127.0.0.1"))
                .isInstanceOf(BlueMoonException.class)
                .hasMessageContaining("OPEN");
    }

    @Test
    @DisplayName("UC-FIN-004 sub-flow: Từ chối hủy charge đã có thanh toán")
    void cancelCharge_withPayment_rejected() {
        HouseholdCharge paidCharge = HouseholdCharge.builder()
                .id(50L).collectionPeriodId(10L).feeTypeId(1L)
                .householdId(101L).householdCode("HH-A1205").unitId(501L).unitCode("A1205")
                .amountDue(new BigDecimal("598500.00"))
                .amountPaid(new BigDecimal("400000.00"))
                .overpaidAmount(BigDecimal.ZERO)
                .status(ChargeStatus.PARTIAL)
                .build();
        when(householdChargeRepository.findById(50L)).thenReturn(Optional.of(paidCharge));

        assertThatThrownBy(() -> householdChargeService.cancelCharge(50L, "sai số", 2L, "acc1", "ACCOUNTANT", "127.0.0.1"))
                .isInstanceOf(BlueMoonException.class)
                .hasMessageContaining("UC-FIN-006");
    }
}
