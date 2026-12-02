package com.bluemoon.prk.entity;

/**
 * EN: Operational status of a vehicle.
 * VI: Trạng thái hoạt động của phương tiện.
 */
public enum VehicleStatus {

    // EN: Vehicle is active under an approved registration.
    // VI: Xe đang hoạt động theo đăng ký đã được phê duyệt.
    ACTIVE,

    // EN: Vehicle is not active, including before initial approval.
    // VI: Xe chưa hoạt động hoặc đã ngừng hoạt động.
    INACTIVE
}