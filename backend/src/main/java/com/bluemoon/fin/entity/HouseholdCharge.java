package com.bluemoon.fin.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Nghĩa vụ thu của một hộ gia đình trong kỳ thu kèm snapshot chính sách (UC-FIN-004, WBS 3.2.4).
 * Hỗ trợ khóa lạc quan (@Version) để cập nhật thanh toán nguyên tử (BR-FIN-013).
 */
@Entity
@Table(name = "household_charges")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HouseholdCharge {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "collection_period_id", nullable = false)
    private Long collectionPeriodId;

    @Column(name = "fee_type_id", nullable = false)
    private Long feeTypeId;

    @Column(name = "household_id", nullable = false)
    private Long householdId;

    @Column(name = "household_code", nullable = false, length = 50)
    private String householdCode;

    @Column(name = "unit_id", nullable = false)
    private Long unitId;

    @Column(name = "unit_code", nullable = false, length = 30)
    private String unitCode;

    @Column(name = "unit_type", length = 20)
    private String unitType;

    @Column(name = "fee_policy_id")
    private Long feePolicyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "calculation_method", nullable = false, length = 30)
    private CalculationMethod calculationMethod;

    @Column(name = "unit_price_snapshot", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitPriceSnapshot;

    @Column(name = "area_m2_snapshot", precision = 10, scale = 2)
    private BigDecimal areaM2Snapshot;

    @Column(name = "quantity_snapshot", precision = 10, scale = 2)
    private BigDecimal quantitySnapshot;

    /** FIN-owned immutable-at-business-level vehicle price snapshots. */
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "parking_charge_items", joinColumns = @JoinColumn(name = "charge_id"))
    @OrderBy("vehicleId ASC")
    @Builder.Default
    private List<ParkingChargeItem> parkingItems = new ArrayList<>();

    @Column(name = "amount_due", nullable = false, precision = 15, scale = 2)
    private BigDecimal amountDue;

    @Column(name = "amount_paid", nullable = false, precision = 15, scale = 2)
    @Builder.Default
    private BigDecimal amountPaid = BigDecimal.ZERO;

    @Column(name = "overpaid_amount", nullable = false, precision = 15, scale = 2)
    @Builder.Default
    private BigDecimal overpaidAmount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private ChargeStatus status = ChargeStatus.UNPAID;

    @Column(name = "note", length = 300)
    private String note;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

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
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public BigDecimal getRemainingAmount() {
        BigDecimal diff = amountDue.subtract(amountPaid);
        return diff.compareTo(BigDecimal.ZERO) > 0 ? diff : BigDecimal.ZERO;
    }
}
