package com.bluemoon.prk.entity;

/**
 * EN: Processing status of a vehicle registration.
 * VI: Trạng thái xử lý đăng ký phương tiện.
 */
public enum RegistrationStatus {

    // EN: Waiting for a decision.
    // VI: Đang chờ xét duyệt.
    PENDING,

    // EN: Registration has been approved.
    // VI: Đăng ký đã được phê duyệt.
    APPROVED,

    // EN: Registration was rejected; a reason is required.
    // VI: Đăng ký bị từ chối; bắt buộc có lý do.
    REJECTED,

    // EN: Registration was cancelled; keep the record.
    // VI: Đăng ký đã bị hủy; vẫn giữ lại bản ghi.
    CANCELLED
}