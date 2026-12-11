package com.bluemoon.prk.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * EN: Parking card issuance and lifecycle — UC-PRK-003.
 * VI: Cấp phát và quản lý vòng đời thẻ xe — UC-PRK-003.
 *
 * EN: A replacement creates a new record; retain the old card.
 * VI: Cấp lại thẻ tạo bản ghi mới; giữ lại thông tin thẻ cũ.
 */
@Entity
@Table(
        name = "prk_parking_cards",
        indexes = {
                @Index(
                        name = "idx_prk_card_vehicle",
                        columnList = "vehicle_id"
                ),
                @Index(
                        name = "idx_prk_card_registration",
                        columnList = "registration_id"
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
public class ParkingCard extends PrkBaseEntity {

    // EN: Unique card identifier; do not reuse an old card number.
    // VI: Mã thẻ duy nhất; không dùng lại mã thẻ cũ.
    @Column(
            name = "card_number",
            nullable = false,
            unique = true,
            updatable = false,
            length = 50
    )
    private String cardNumber;

    // EN: Vehicle receiving this card.
    // VI: Phương tiện được cấp thẻ.
    @Column(name = "vehicle_id", nullable = false, updatable = false)
    private Long vehicleId;

    // EN: Approved registration authorizing this issuance.
    // VI: Đăng ký đã phê duyệt làm căn cứ cấp thẻ.
    @Column(name = "registration_id", nullable = false, updatable = false)
    private Long registrationId;

    // EN: Create the record only when issuance checks succeed.
    // VI: Chỉ tạo bản ghi khi đáp ứng đầy đủ điều kiện cấp thẻ.
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ParkingCardStatus status = ParkingCardStatus.ISSUED;

    // EN: Actual issuance time, supplied by the service.
    // VI: Thời điểm cấp thẻ thực tế, do service cung cấp.
    @Column(name = "issued_at", nullable = false, updatable = false)
    private LocalDateTime issuedAt;

    // EN: Account that issued the card.
    // VI: Tài khoản thực hiện cấp thẻ.
    @Column(name = "issued_by", nullable = false, updatable = false)
    private Long issuedBy;

    // EN: Old card replaced by this card; null for first issuance.
    // VI: Thẻ cũ được thay thế; null nếu đây là lần cấp đầu.
    @Column(name = "replaces_card_id", updatable = false)
    private Long replacesCardId;
}