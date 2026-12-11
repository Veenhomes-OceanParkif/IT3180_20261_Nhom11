package com.bluemoon.fin.service;

import com.bluemoon.common.integration.FinanceDebtCheckProvider;
import com.bluemoon.fin.entity.ChargeStatus;
import com.bluemoon.fin.repository.HouseholdChargeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Triển khai thật của {@link FinanceDebtCheckProvider} (Sprint 2) phục vụ module HOM:
 * - Kiểm tra hộ còn công nợ chưa thanh toán khi kết thúc hộ (UC-HOM-003, BR-FIN-007)
 * - Kiểm tra căn hộ đã phát sinh nghĩa vụ thu khi ngừng sử dụng căn hộ (UC-HOM-001 LC2)
 */
@Service
@RequiredArgsConstructor
public class FinDebtCheckProviderImpl implements FinanceDebtCheckProvider {

    private final HouseholdChargeRepository householdChargeRepository;

    @Override
    @Transactional(readOnly = true)
    public boolean hasUnpaidDebt(Long householdId) {
        if (householdId == null) {
            return false;
        }
        return householdChargeRepository.hasOutstandingDebtByHouseholdId(householdId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasUnitCharges(Long unitId) {
        if (unitId == null) {
            return false;
        }
        return householdChargeRepository.existsByUnitIdAndStatusNot(unitId, ChargeStatus.CANCELLED);
    }
}
