package com.bluemoon.fin.dto;

import com.bluemoon.fin.entity.ChargeStatus;
import com.bluemoon.fin.entity.PaymentMethod;
import com.bluemoon.fin.entity.PaymentStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentTransactionResponse {
    private Long id;
    private Long householdChargeId;
    private String receiptCode;
    private BigDecimal amountReceived;
    private BigDecimal amountApplied;
    private BigDecimal overpaidAmount;
    private PaymentMethod paymentMethod;
    private Instant paidAt;
    private String payerName;
    private String referenceNo;
    private String note;
    private PaymentStatus status;
    private String voidReason;
    private String voidedBy;
    private Instant voidedAt;
    private String createdBy;
    private Instant createdAt;
    private BigDecimal chargeAmountDue;
    private BigDecimal chargeAmountPaid;
    private BigDecimal chargeRemainingAmount;
    private BigDecimal chargeOverpaidTotal;
    private ChargeStatus chargeStatus;
    private String notice;
}
