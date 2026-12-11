package com.bluemoon.fin.service;

import com.bluemoon.common.integration.FinanceSummaryQueryProvider;
import com.bluemoon.fin.entity.ChargeStatus;
import com.bluemoon.fin.entity.CollectionPeriod;
import com.bluemoon.fin.entity.FeeType;
import com.bluemoon.fin.entity.HouseholdCharge;
import com.bluemoon.fin.repository.CollectionPeriodRepository;
import com.bluemoon.fin.repository.FeeTypeRepository;
import com.bluemoon.fin.repository.HouseholdChargeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Triển khai thật của {@link FinanceSummaryQueryProvider} (Sprint 2) phục vụ Tra cứu tổng hợp REP (UC-REP-002).
 */
@Service
@RequiredArgsConstructor
public class FinSummaryQueryProviderImpl implements FinanceSummaryQueryProvider {

    private final HouseholdChargeRepository householdChargeRepository;
    private final CollectionPeriodRepository collectionPeriodRepository;
    private final FeeTypeRepository feeTypeRepository;

    @Override
    @Transactional(readOnly = true)
    public FinanceDebtSummary getDebtSummary(Long unitId, Long householdId) {
        List<HouseholdCharge> charges;
        if (householdId != null) {
            charges = householdChargeRepository.findByHouseholdIdAndStatusNotOrderByIdDesc(
                    householdId, ChargeStatus.CANCELLED);
        } else if (unitId != null) {
            charges = householdChargeRepository.findByUnitIdAndStatusNotOrderByIdDesc(
                    unitId, ChargeStatus.CANCELLED);
        } else {
            charges = List.of();
        }

        Map<Long, CollectionPeriod> periodMap = collectionPeriodRepository.findAll().stream()
                .collect(Collectors.toMap(CollectionPeriod::getId, cp -> cp));
        Map<Long, FeeType> feeTypeMap = feeTypeRepository.findAll().stream()
                .collect(Collectors.toMap(FeeType::getId, ft -> ft));

        BigDecimal totalDue = BigDecimal.ZERO;
        BigDecimal totalPaid = BigDecimal.ZERO;
        BigDecimal totalDebt = BigDecimal.ZERO;

        List<DebtLineItem> items = charges.stream().map(c -> {
            CollectionPeriod cp = periodMap.get(c.getCollectionPeriodId());
            FeeType ft = feeTypeMap.get(c.getFeeTypeId());
            return new DebtLineItem(
                    c.getId(),
                    cp != null ? cp.getCode() : null,
                    ft != null ? ft.getCode() : null,
                    ft != null ? ft.getName() : null,
                    c.getAmountDue(),
                    c.getAmountPaid(),
                    c.getRemainingAmount(),
                    c.getStatus().name()
            );
        }).toList();

        for (HouseholdCharge c : charges) {
            totalDue = totalDue.add(c.getAmountDue());
            totalPaid = totalPaid.add(c.getAmountPaid());
            totalDebt = totalDebt.add(c.getRemainingAmount());
        }

        return new FinanceDebtSummary(true, totalDue, totalPaid, totalDebt, items, null);
    }
}
