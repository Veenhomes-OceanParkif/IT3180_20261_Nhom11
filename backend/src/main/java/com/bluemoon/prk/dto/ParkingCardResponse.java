package com.bluemoon.prk.dto;

import com.bluemoon.prk.entity.ParkingCardStatus;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * EN: Parking-card information returned to authorized staff.
 * VI: Thông tin thẻ xe trả về cho nhân viên có quyền.
 */
@Getter
@Builder
public class ParkingCardResponse {

    private Long id;
    private Long version;

    private String cardNumber;
    private Long vehicleId;
    private Long registrationId;

    private ParkingCardStatus status;

    private LocalDateTime issuedAt;
    private Long issuedBy;

    // EN: ID of the old card replaced by this card; null for first issuance.
    // VI: ID thẻ cũ được thay thế; null nếu cấp lần đầu.
    private Long replacesCardId;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}