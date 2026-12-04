package com.bluemoon.common.integration;

/**
 * Implementation mặc định Sprint 1: chưa có module FIN nên coi như hộ không có công nợ.
 * Được đăng ký ở {@link IntegrationDefaultsConfig} với @ConditionalOnMissingBean,
 * nên bean của FIN (Sprint 2) sẽ tự động thay thế.
 */
public class DefaultFinanceDebtCheckProvider implements FinanceDebtCheckProvider {

    @Override
    public boolean hasUnpaidDebt(Long householdId) {
        return false;
    }

    @Override
    public boolean hasUnitCharges(Long unitId) {
        return false;
    }
}
