package com.bluemoon.common.integration;

/**
 * Hook để HOM hỏi module FIN xem một hộ còn công nợ hay không (UC-HOM-003, BR-FIN-007).
 * Sprint 1: {@link DefaultFinanceDebtCheckProvider} luôn trả {@code false}.
 * Sprint 2: module FIN khai báo bean riêng implement interface này để override.
 */
public interface FinanceDebtCheckProvider {

    boolean hasUnpaidDebt(Long householdId);
}
