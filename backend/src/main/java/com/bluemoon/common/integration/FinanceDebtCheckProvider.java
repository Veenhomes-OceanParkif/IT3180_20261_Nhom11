package com.bluemoon.common.integration;

/**
 * Hook để HOM hỏi module FIN về công nợ của hộ và nghĩa vụ thu (charge) của căn hộ
 * (UC-HOM-001, UC-HOM-003, BR-FIN-005, BR-FIN-007).
 * Sprint 1: {@link DefaultFinanceDebtCheckProvider} luôn trả {@code false}.
 * Sprint 2: module FIN khai báo bean riêng implement interface này để override.
 */
public interface FinanceDebtCheckProvider {

    /** Kiểm tra hộ gia đình còn công nợ chưa thanh toán hay không (UC-HOM-003, BR-FIN-007). */
    boolean hasUnpaidDebt(Long householdId);

    /** Kiểm tra căn hộ đã từng phát sinh nghĩa vụ thu (Household Charge) hay chưa (UC-HOM-001 LC2). */
    default boolean hasUnitCharges(Long unitId) {
        return false;
    }
}
