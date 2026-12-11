package com.bluemoon.fin.entity;

/**
 * Trạng thái giao dịch thanh toán (UC-FIN-005, UC-FIN-006, BR-FIN-014).
 * Giao dịch không bị xóa vật lý; khi hủy chuyển từ POSTED sang VOIDED.
 */
public enum PaymentStatus {
    POSTED,
    VOIDED
}
