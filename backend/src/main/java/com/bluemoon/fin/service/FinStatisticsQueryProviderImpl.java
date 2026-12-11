package com.bluemoon.fin.service;

import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.common.integration.FinanceStatisticsQueryProvider;
import com.bluemoon.fin.entity.ChargeStatus;
import com.bluemoon.fin.entity.CollectionPeriod;
import com.bluemoon.fin.entity.FeeType;
import com.bluemoon.fin.entity.HouseholdCharge;
import com.bluemoon.fin.repository.CollectionPeriodRepository;
import com.bluemoon.fin.repository.FeeTypeRepository;
import com.bluemoon.fin.repository.HouseholdChargeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Triển khai thật của {@link FinanceStatisticsQueryProvider} tại module FIN phục vụ UC-REP-001 (BR-REP-001).
 */
@Service
@RequiredArgsConstructor
public class FinStatisticsQueryProviderImpl implements FinanceStatisticsQueryProvider {

    private final CollectionPeriodRepository collectionPeriodRepository;
    private final FeeTypeRepository feeTypeRepository;
    private final HouseholdChargeRepository householdChargeRepository;

    @Override
    @Transactional(readOnly = true)
    public StatisticsSnapshot queryChargesForStatistics(Long collectionPeriodId,
                                                        Long feeTypeId,
                                                        LocalDate fromDate,
                                                        LocalDate toDate) {
        PeriodInfo periodInfo = null;
        if (collectionPeriodId != null) {
            CollectionPeriod cp = collectionPeriodRepository.findById(collectionPeriodId)
                    .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy kỳ thu với ID: " + collectionPeriodId));
            FeeType ft = feeTypeRepository.findById(cp.getFeeTypeId()).orElse(null);
            periodInfo = new PeriodInfo(
                    cp.getId(), cp.getCode(), cp.getName(),
                    cp.getFeeTypeId(),
                    ft != null ? ft.getCode() : null,
                    ft != null ? ft.getName() : null,
                    ft != null && ft.isMandatory(),
                    cp.getStartDate(), cp.getEndDate(), cp.getDueDate()
            );
        }

        if (feeTypeId != null && !feeTypeRepository.existsById(feeTypeId)) {
            throw BlueMoonException.notFound("Không tìm thấy loại khoản thu với ID: " + feeTypeId);
        }

        List<HouseholdCharge> charges = householdChargeRepository
                .search(collectionPeriodId, feeTypeId, null, null, null, fromDate, toDate, null, Pageable.unpaged())
                .getContent()
                .stream()
                .filter(c -> c.getStatus() != ChargeStatus.CANCELLED)
                .toList();

        Map<Long, CollectionPeriod> periodMap = collectionPeriodRepository.findAll().stream()
                .collect(Collectors.toMap(CollectionPeriod::getId, p -> p));
        Map<Long, FeeType> feeTypeMap = feeTypeRepository.findAll().stream()
                .collect(Collectors.toMap(FeeType::getId, f -> f));

        List<ChargeStatRow> rows = charges.stream().map(c -> {
            CollectionPeriod cp = periodMap.get(c.getCollectionPeriodId());
            FeeType ft = feeTypeMap.get(c.getFeeTypeId());
            return new ChargeStatRow(
                    c.getId(),
                    c.getCollectionPeriodId(),
                    cp != null ? cp.getCode() : null,
                    c.getFeeTypeId(),
                    ft != null ? ft.getCode() : null,
                    ft != null ? ft.getName() : null,
                    ft != null && ft.isMandatory(),
                    c.getHouseholdId(),
                    c.getHouseholdCode(),
                    c.getUnitId(),
                    c.getUnitCode(),
                    c.getAmountDue(),
                    c.getAmountPaid(),
                    c.getRemainingAmount(),
                    c.getOverpaidAmount(),
                    c.getStatus().name()
            );
        }).toList();

        return new StatisticsSnapshot(periodInfo, rows);
    }
}
