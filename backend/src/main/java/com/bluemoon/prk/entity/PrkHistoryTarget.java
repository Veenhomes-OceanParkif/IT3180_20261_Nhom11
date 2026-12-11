package com.bluemoon.prk.entity;

/**
 * EN: Type of object referenced by a PRK history entry.
 * VI: Loại đối tượng được tham chiếu trong lịch sử PRK.
 */
public enum PrkHistoryTarget {

    // EN: Vehicle status history.
    // VI: Lịch sử trạng thái phương tiện.
    VEHICLE,

    // EN: Registration status history.
    // VI: Lịch sử trạng thái đăng ký.
    REGISTRATION,

    // EN: Parking card status history.
    // VI: Lịch sử trạng thái thẻ xe.
    PARKING_CARD
}