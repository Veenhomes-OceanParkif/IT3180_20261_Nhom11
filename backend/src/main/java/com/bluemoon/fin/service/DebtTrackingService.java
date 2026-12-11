package com.bluemoon.fin.service;

import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.fin.dto.ChargeDetailWithHistoryResponse;
import com.bluemoon.fin.dto.DebtSummaryResponse;
import com.bluemoon.fin.dto.HouseholdChargeResponse;
import com.bluemoon.fin.dto.PaymentTransactionResponse;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Nghiệp vụ theo dõi, tra cứu công nợ và lịch sử thu – UC-FIN-007 (WBS 3.2.7).
 */
@Service
@RequiredArgsConstructor
public class DebtTrackingService {

    private final HouseholdChargeRepository householdChargeRepository;
    private final CollectionPeriodRepository collectionPeriodRepository;
    private final FeeTypeRepository feeTypeRepository;
    private final HouseholdChargeService householdChargeService;
    private final PaymentService paymentService;

    @Transactional(readOnly = true)
    public DebtSummaryResponse getDebtSummary(Long collectionPeriodId,
                                              Long feeTypeId,
                                              Long householdId,
                                              Long unitId,
                                              ChargeStatus status,
                                              LocalDate fromDate,
                                              LocalDate toDate,
                                              String keyword) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw BlueMoonException.badRequest("Khoảng thời gian không hợp lệ: Từ ngày không được sau Đến ngày");
        }

        String kw = (keyword != null && !keyword.isBlank()) ? keyword.trim() : null;
        List<HouseholdCharge> raw = householdChargeRepository
                .search(collectionPeriodId, feeTypeId, householdId, unitId, status, fromDate, toDate, kw, Pageable.unpaged())
                .getContent();

        List<HouseholdCharge> charges = status == ChargeStatus.CANCELLED
                ? raw
                : raw.stream().filter(c -> c.getStatus() != ChargeStatus.CANCELLED).toList();

        Map<Long, CollectionPeriod> periodMap = collectionPeriodRepository.findAll().stream()
                .collect(Collectors.toMap(CollectionPeriod::getId, cp -> cp));
        Map<Long, FeeType> feeTypeMap = feeTypeRepository.findAll().stream()
                .collect(Collectors.toMap(FeeType::getId, ft -> ft));

        int unpaid = 0;
        int partial = 0;
        int paid = 0;
        BigDecimal totalDue = BigDecimal.ZERO;
        BigDecimal totalPaid = BigDecimal.ZERO;
        BigDecimal totalRemaining = BigDecimal.ZERO;
        BigDecimal totalOverpaid = BigDecimal.ZERO;

        for (HouseholdCharge c : charges) {
            totalDue = totalDue.add(c.getAmountDue());
            totalPaid = totalPaid.add(c.getAmountPaid());
            totalRemaining = totalRemaining.add(c.getRemainingAmount());
            totalOverpaid = totalOverpaid.add(c.getOverpaidAmount());
            switch (c.getStatus()) {
                case UNPAID -> unpaid++;
                case PARTIAL -> partial++;
                case PAID -> paid++;
                case CANCELLED -> { }
            }
        }

        List<HouseholdChargeResponse> items = charges.stream()
                .map(c -> householdChargeService.toResponse(
                        c, periodMap.get(c.getCollectionPeriodId()), feeTypeMap.get(c.getFeeTypeId())))
                .toList();

        return DebtSummaryResponse.builder()
                .totalCharges(charges.size())
                .unpaidCount(unpaid)
                .partialCount(partial)
                .paidCount(paid)
                .totalAmountDue(totalDue)
                .totalAmountPaid(totalPaid)
                .totalRemainingAmount(totalRemaining)
                .totalOverpaidAmount(totalOverpaid)
                .items(items)
                .build();
    }

    @Transactional(readOnly = true)
    public ChargeDetailWithHistoryResponse getChargeHistory(Long chargeId) {
        HouseholdChargeResponse charge = householdChargeService.getCharge(chargeId);
        List<PaymentTransactionResponse> history = paymentService.getPaymentsByCharge(chargeId);
        return ChargeDetailWithHistoryResponse.builder()
                .charge(charge)
                .transactions(history)
                .build();
    }
}
