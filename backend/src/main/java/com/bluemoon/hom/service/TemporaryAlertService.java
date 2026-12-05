package com.bluemoon.hom.service;

import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.hom.dto.TemporaryExpiryAlertResponse;
import com.bluemoon.hom.entity.*;
import com.bluemoon.hom.repository.*;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Cảnh báo tự động tạm trú / tạm vắng sắp hết hạn hoặc quá hạn (UC-HOM-009, FR-HOM-013).
 * Chỉ đánh dấu / liệt kê cảnh báo, tuyệt đối không tự ý đổi trạng thái cư trú.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TemporaryAlertService {

    private final TemporaryResidenceRepository tempResidenceRepository;
    private final TemporaryAbsenceRepository tempAbsenceRepository;
    private final HouseholdMembershipRepository membershipRepository;
    private final HouseholdRepository householdRepository;
    private final UnitRepository unitRepository;
    private final ResidentRepository residentRepository;

    @Value("${app.hom.alert-days-ahead:7}")
    private int defaultDaysAhead;

    private final AtomicInteger configuredDaysAhead = new AtomicInteger(7);

    @PostConstruct
    void init() {
        configuredDaysAhead.set(defaultDaysAhead > 0 ? defaultDaysAhead : 7);
    }

    public int getConfiguredDaysAhead() {
        return configuredDaysAhead.get();
    }

    public int updateConfiguredDaysAhead(int daysAhead) {
        if (daysAhead <= 0) {
            throw BlueMoonException.badRequest("Số ngày báo trước phải là số nguyên dương");
        }
        configuredDaysAhead.set(daysAhead);
        return daysAhead;
    }

    /** Tác vụ định kỳ chạy lúc bắt đầu ngày làm việc (UC-HOM-009 bước 1-3, 2.1). */
    @Scheduled(cron = "${app.hom.alert-cron:0 0 7 * * *}")
    public void runDailyExpiryScan() {
        try {
            List<TemporaryExpiryAlertResponse> alerts = getAlerts(null);
            long overdueCount = alerts.stream().filter(TemporaryExpiryAlertResponse::isExpired).count();
            log.info("[HOM-Alert] Quét định kỳ tạm trú/tạm vắng (ngưỡng {} ngày): {} cảnh báo ({} quá hạn)",
                    configuredDaysAhead.get(), alerts.size(), overdueCount);
        } catch (Exception e) {
            log.error("[HOM-Alert] Lỗi tác vụ quét cảnh báo hết hạn tạm trú/tạm vắng, sẽ xử lý bù ở lần chạy kế tiếp: {}",
                    e.getMessage(), e);
        }
    }

    @Transactional(readOnly = true)
    public List<TemporaryExpiryAlertResponse> getAlerts(Integer daysAheadOverride) {
        int days = daysAheadOverride != null ? daysAheadOverride : configuredDaysAhead.get();
        if (days <= 0) {
            throw BlueMoonException.badRequest("Số ngày báo trước phải là số nguyên dương");
        }

        LocalDate today = LocalDate.now();
        LocalDate threshold = today.plusDays(days);
        List<TemporaryExpiryAlertResponse> alerts = new ArrayList<>();

        for (TemporaryResidence tr : tempResidenceRepository.findExpiringOrOverdue(threshold)) {
            buildAlert(tr.getId(), tr.getMembershipId(), ResidenceType.TEMPORARY_RESIDENCE.name(), "Tạm trú",
                    tr.getStartDate(), tr.getEndDate(), today)
                    .ifPresent(alerts::add);
        }

        for (TemporaryAbsence ta : tempAbsenceRepository.findExpiringOrOverdue(threshold)) {
            buildAlert(ta.getId(), ta.getMembershipId(), ResidenceType.TEMPORARY_ABSENCE.name(), "Tạm vắng",
                    ta.getStartDate(), ta.getExpectedEndDate(), today)
                    .ifPresent(alerts::add);
        }

        alerts.sort(Comparator.comparingLong(TemporaryExpiryAlertResponse::getDaysRemaining)
                .thenComparing(TemporaryExpiryAlertResponse::getExpiryDate));
        return alerts;
    }

    private java.util.Optional<TemporaryExpiryAlertResponse> buildAlert(Long recordId,
                                                                        Long membershipId,
                                                                        String recordType,
                                                                        String label,
                                                                        LocalDate startDate,
                                                                        LocalDate expiryDate,
                                                                        LocalDate today) {
        HouseholdMembership mem = membershipRepository.findById(membershipId).orElse(null);
        if (mem == null) return java.util.Optional.empty();
        Resident res = residentRepository.findById(mem.getResidentId()).orElse(null);
        Household hh = householdRepository.findById(mem.getHouseholdId()).orElse(null);
        Unit unit = hh != null ? unitRepository.findById(hh.getUnitId()).orElse(null) : null;
        if (res == null || hh == null) return java.util.Optional.empty();

        long remaining = ChronoUnit.DAYS.between(today, expiryDate);
        return java.util.Optional.of(TemporaryExpiryAlertResponse.builder()
                .recordId(recordId)
                .membershipId(membershipId)
                .residentId(res.getId())
                .residentName(res.getFullName())
                .householdId(hh.getId())
                .householdCode(hh.getHouseholdCode())
                .unitId(unit != null ? unit.getId() : null)
                .unitCode(unit != null ? unit.getUnitCode() : null)
                .recordType(recordType)
                .recordTypeLabel(label)
                .startDate(startDate)
                .expiryDate(expiryDate)
                .daysRemaining(remaining)
                .expired(remaining < 0)
                .build());
    }
}
