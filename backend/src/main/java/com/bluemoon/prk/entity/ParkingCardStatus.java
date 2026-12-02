package com.bluemoon.prk.entity;

/**
 * EN: Lifecycle status of a parking card.
 * VI: Trạng thái vòng đời của thẻ xe.
 */
public enum ParkingCardStatus {

    // EN: Issued and usable, subject to vehicle/registration checks.
    // VI: Đã cấp và có thể sử dụng nếu xe/đăng ký còn hợp lệ.
    ISSUED,

    // EN: Card has been withdrawn.
    // VI: Thẻ đã bị thu hồi.
    REVOKED,

    // EN: Card was reported lost and must not be used.
    // VI: Thẻ đã báo mất và không được tiếp tục sử dụng.
    LOST,

    // EN: Card has been disabled.
    // VI: Thẻ đã bị vô hiệu hóa.
    DISABLED
}