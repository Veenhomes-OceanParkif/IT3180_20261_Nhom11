package com.bluemoon.fin.entity;

/**
 * Trạng thái nghĩa vụ thu của hộ (BR-FIN-011, UC-FIN-004, UC-FIN-005, UC-FIN-007).
 * UNPAID: chưa đóng (amountPaid = 0)
 * PARTIAL: đóng thiếu (0 < amountPaid < amountDue)
 * PAID: đã đóng đủ (amountPaid >= amountDue; phần vượt ghi nhận riêng ở overpaidAmount)
 * CANCELLED: đã hủy trước khi phát sinh thanh toán
 */
public enum ChargeStatus {
    UNPAID,
    PARTIAL,
    PAID,
    CANCELLED
}
