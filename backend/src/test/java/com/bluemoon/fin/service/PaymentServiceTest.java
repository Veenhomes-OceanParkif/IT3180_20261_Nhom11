package com.bluemoon.fin.service;

import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.fin.dto.PaymentRecordRequest;
import com.bluemoon.fin.dto.PaymentTransactionResponse;
import com.bluemoon.fin.dto.PaymentVoidRequest;
import com.bluemoon.fin.entity.*;
import com.bluemoon.fin.repository.CollectionPeriodRepository;
import com.bluemoon.fin.repository.FeeTypeRepository;
import com.bluemoon.fin.repository.HouseholdChargeRepository;
import com.bluemoon.fin.repository.PaymentTransactionRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Tests – PaymentService (UC-FIN-005 & UC-FIN-006)")
class PaymentServiceTest {

    @Mock PaymentTransactionRepository paymentTransactionRepository;
    @Mock HouseholdChargeRepository householdChargeRepository;
    @Mock CollectionPeriodRepository collectionPeriodRepository;
    @Mock FeeTypeRepository feeTypeRepository;
    @Mock AuditLogger auditLogger;

    @InjectMocks PaymentService paymentService;

    private HouseholdCharge unpaidCharge() {
        return HouseholdCharge.builder()
                .id(50L).collectionPeriodId(10L).feeTypeId(1L)
                .householdId(101L).householdCode("HH-A1205").unitId(501L).unitCode("A1205")
                .amountDue(new BigDecimal("598500.00"))
                .amountPaid(BigDecimal.ZERO)
                .overpaidAmount(BigDecimal.ZERO)
                .status(ChargeStatus.UNPAID)
                .build();
    }

    private FeeType mandatoryFeeType() {
        return FeeType.builder().id(1L).code("MGMT").mandatory(true).active(true).build();
    }

    @Test
    @DisplayName("UC-FIN-005 LC2: Thu từng phần chuyển trạng thái sang PARTIAL và tính đúng còn nợ")
    void recordPayment_partial_setsPartialStatus() {
        when(householdChargeRepository.findById(50L)).thenReturn(Optional.of(unpaidCharge()));
        when(feeTypeRepository.findById(1L)).thenReturn(Optional.of(mandatoryFeeType()));
        when(paymentTransactionRepository.save(any())).thenAnswer(inv -> {
            PaymentTransaction tx = inv.getArgument(0);
            tx.setId(1L);
            return tx;
        });
        when(householdChargeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PaymentRecordRequest req = PaymentRecordRequest.builder()
                .householdChargeId(50L)
                .amountReceived(new BigDecimal("400000"))
                .paymentMethod(PaymentMethod.CASH)
                .build();

        PaymentTransactionResponse res = paymentService.recordPayment(req, 2L, "acc1", "ACCOUNTANT", "127.0.0.1");

        assertThat(res.getStatus()).isEqualTo(PaymentStatus.POSTED);
        assertThat(res.getAmountApplied()).isEqualByComparingTo("400000.00");
        assertThat(res.getOverpaidAmount()).isEqualByComparingTo("0.00");
        assertThat(res.getChargeStatus()).isEqualTo(ChargeStatus.PARTIAL);
        assertThat(res.getChargeRemainingAmount()).isEqualByComparingTo("198500.00");
    }

    @Test
    @DisplayName("BR-FIN-012: Thanh toán vượt tách riêng amountApplied và overpaidAmount, trạng thái PAID")
    void recordPayment_overpayment_splitsAppliedAndOverpaid() {
        when(householdChargeRepository.findById(50L)).thenReturn(Optional.of(unpaidCharge()));
        when(feeTypeRepository.findById(1L)).thenReturn(Optional.of(mandatoryFeeType()));
        when(paymentTransactionRepository.existsByReferenceNoIgnoreCaseAndStatus("VCB-2026-001", PaymentStatus.POSTED))
                .thenReturn(false);
        when(paymentTransactionRepository.save(any())).thenAnswer(inv -> {
            PaymentTransaction tx = inv.getArgument(0);
            tx.setId(2L);
            return tx;
        });
        when(householdChargeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PaymentRecordRequest req = PaymentRecordRequest.builder()
                .householdChargeId(50L)
                .amountReceived(new BigDecimal("700000"))
                .paymentMethod(PaymentMethod.BANK_TRANSFER)
                .referenceNo("VCB-2026-001")
                .build();

        PaymentTransactionResponse res = paymentService.recordPayment(req, 2L, "acc1", "ACCOUNTANT", "127.0.0.1");

        assertThat(res.getAmountApplied()).isEqualByComparingTo("598500.00");
        assertThat(res.getOverpaidAmount()).isEqualByComparingTo("101500.00");
        assertThat(res.getChargeStatus()).isEqualTo(ChargeStatus.PAID);
        assertThat(res.getChargeRemainingAmount()).isEqualByComparingTo("0.00");
        assertThat(res.getNotice()).contains("101500.00");
    }

    @Test
    @DisplayName("UC-FIN-005 4.2 & FR-FIN-013: Chuyển khoản thiếu hoặc trùng số tham chiếu bị từ chối")
    void recordPayment_bankTransferMissingOrDuplicateRef_rejected() {
        when(householdChargeRepository.findById(50L)).thenReturn(Optional.of(unpaidCharge()));

        PaymentRecordRequest missingRef = PaymentRecordRequest.builder()
                .householdChargeId(50L)
                .amountReceived(new BigDecimal("100000"))
                .paymentMethod(PaymentMethod.BANK_TRANSFER)
                .build();

        assertThatThrownBy(() -> paymentService.recordPayment(missingRef, 2L, "acc1", "ACCOUNTANT", "127.0.0.1"))
                .isInstanceOf(BlueMoonException.class)
                .hasMessageContaining("Số tham chiếu");

        when(paymentTransactionRepository.existsByReferenceNoIgnoreCaseAndStatus("VCB-DUP", PaymentStatus.POSTED))
                .thenReturn(true);
        PaymentRecordRequest dupRef = PaymentRecordRequest.builder()
                .householdChargeId(50L)
                .amountReceived(new BigDecimal("100000"))
                .paymentMethod(PaymentMethod.BANK_TRANSFER)
                .referenceNo("VCB-DUP")
                .build();

        assertThatThrownBy(() -> paymentService.recordPayment(dupRef, 2L, "acc1", "ACCOUNTANT", "127.0.0.1"))
                .isInstanceOf(BlueMoonException.class)
                .hasMessageContaining("đã tồn tại");
    }

    @Test
    @DisplayName("UC-FIN-005 bước 4: Từ chối thời điểm thanh toán ở tương lai")
    void recordPayment_futurePaidAt_rejected() {
        when(householdChargeRepository.findById(50L)).thenReturn(Optional.of(unpaidCharge()));

        PaymentRecordRequest req = PaymentRecordRequest.builder()
                .householdChargeId(50L)
                .amountReceived(new BigDecimal("100000"))
                .paymentMethod(PaymentMethod.CASH)
                .paidAt(Instant.now().plus(1, ChronoUnit.DAYS))
                .build();

        assertThatThrownBy(() -> paymentService.recordPayment(req, 2L, "acc1", "ACCOUNTANT", "127.0.0.1"))
                .isInstanceOf(BlueMoonException.class)
                .hasMessageContaining("tương lai");
    }

    @Test
    @DisplayName("UC-FIN-006 & BR-FIN-014: Hủy giao dịch POSTED sang VOIDED và tính lại trạng thái charge về UNPAID")
    void voidPayment_recalculatesChargeToUnpaid() {
        PaymentTransaction postedTx = PaymentTransaction.builder()
                .id(1L).householdChargeId(50L).receiptCode("PT-2026-ABCDEF")
                .amountReceived(new BigDecimal("400000.00"))
                .amountApplied(new BigDecimal("400000.00"))
                .overpaidAmount(BigDecimal.ZERO)
                .paymentMethod(PaymentMethod.CASH)
                .status(PaymentStatus.POSTED)
                .build();
        HouseholdCharge partialCharge = unpaidCharge();
        partialCharge.setAmountPaid(new BigDecimal("400000.00"));
        partialCharge.setStatus(ChargeStatus.PARTIAL);

        CollectionPeriod openPeriod = CollectionPeriod.builder()
                .id(10L).code("MGMT-2026-11").status(CollectionPeriodStatus.OPEN).build();

        when(paymentTransactionRepository.findById(1L)).thenReturn(Optional.of(postedTx));
        when(householdChargeRepository.findById(50L)).thenReturn(Optional.of(partialCharge));
        when(collectionPeriodRepository.findById(10L)).thenReturn(Optional.of(openPeriod));
        when(paymentTransactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(paymentTransactionRepository.sumAppliedByChargeIdAndStatus(50L, PaymentStatus.POSTED))
                .thenReturn(BigDecimal.ZERO);
        when(paymentTransactionRepository.sumOverpaidByChargeIdAndStatus(50L, PaymentStatus.POSTED))
                .thenReturn(BigDecimal.ZERO);
        when(householdChargeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PaymentTransactionResponse res = paymentService.voidPayment(
                1L, new PaymentVoidRequest("Ghi nhầm số tiền"), 2L, "acc1", "ACCOUNTANT", "127.0.0.1");

        assertThat(res.getStatus()).isEqualTo(PaymentStatus.VOIDED);
        assertThat(res.getVoidReason()).isEqualTo("Ghi nhầm số tiền");
        assertThat(res.getChargeAmountPaid()).isEqualByComparingTo("0.00");
        assertThat(res.getChargeStatus()).isEqualTo(ChargeStatus.UNPAID);
        verify(auditLogger).log(any());
    }

    @Test
    @DisplayName("UC-FIN-006 bước 4: Chặn hủy giao dịch khi kỳ thu đã CLOSED")
    void voidPayment_closedPeriod_rejected() {
        PaymentTransaction postedTx = PaymentTransaction.builder()
                .id(1L).householdChargeId(50L).receiptCode("PT-2026-ABCDEF")
                .status(PaymentStatus.POSTED).build();
        CollectionPeriod closedPeriod = CollectionPeriod.builder()
                .id(10L).code("MGMT-2026-11").status(CollectionPeriodStatus.CLOSED).build();

        when(paymentTransactionRepository.findById(1L)).thenReturn(Optional.of(postedTx));
        when(householdChargeRepository.findById(50L)).thenReturn(Optional.of(unpaidCharge()));
        when(collectionPeriodRepository.findById(10L)).thenReturn(Optional.of(closedPeriod));

        assertThatThrownBy(() -> paymentService.voidPayment(
                1L, new PaymentVoidRequest("Hủy nhầm"), 2L, "acc1", "ACCOUNTANT", "127.0.0.1"))
                .isInstanceOf(BlueMoonException.class)
                .hasMessageContaining("CLOSED");
    }
}
