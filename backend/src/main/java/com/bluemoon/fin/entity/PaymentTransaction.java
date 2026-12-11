package com.bluemoon.fin.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Giao dịch thanh toán cho một HouseholdCharge (UC-FIN-005, UC-FIN-006).
 * Tách riêng amountApplied và overpaidAmount theo BR-FIN-012; hủy bằng VOIDED theo BR-FIN-014.
 */
@Entity
@Table(name = "payment_transactions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "household_charge_id", nullable = false)
    private Long householdChargeId;

    @Column(name = "receipt_code", nullable = false, length = 50, unique = true)
    private String receiptCode;

    @Column(name = "amount_received", nullable = false, precision = 15, scale = 2)
    private BigDecimal amountReceived;

    @Column(name = "amount_applied", nullable = false, precision = 15, scale = 2)
    private BigDecimal amountApplied;

    @Column(name = "overpaid_amount", nullable = false, precision = 15, scale = 2)
    @Builder.Default
    private BigDecimal overpaidAmount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 20)
    private PaymentMethod paymentMethod;

    @Column(name = "paid_at", nullable = false)
    private Instant paidAt;

    @Column(name = "payer_name", length = 120)
    private String payerName;

    @Column(name = "reference_no", length = 80)
    private String referenceNo;

    @Column(name = "note", length = 300)
    private String note;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private PaymentStatus status = PaymentStatus.POSTED;

    @Column(name = "void_reason", length = 300)
    private String voidReason;

    @Column(name = "voided_by", length = 50)
    private String voidedBy;

    @Column(name = "voided_at")
    private Instant voidedAt;

    @Column(name = "created_by", nullable = false, length = 50)
    private String createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.paidAt == null) {
            this.paidAt = now;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }
}
