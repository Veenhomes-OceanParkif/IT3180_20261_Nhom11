package com.bluemoon.hom.integration;

import com.bluemoon.common.crypto.NationalIdCrypto;
import com.bluemoon.common.integration.ResidentReportQueryProvider;
import com.bluemoon.hom.entity.*;
import com.bluemoon.hom.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Cài đặt truy vấn tổng hợp nhân khẩu và biến động theo tháng từ phân hệ HOM
 * phục vụ UC-REP-003 & UC-REP-004 (WBS 3.5.2, BR-REP-001).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class HomResidentReportQueryProvider implements ResidentReportQueryProvider {

    private final UnitRepository unitRepository;
    private final HouseholdRepository householdRepository;
    private final HouseholdMembershipRepository membershipRepository;
    private final HouseholdHeadAssignmentRepository headAssignmentRepository;
    private final ResidentRepository residentRepository;
    private final TemporaryResidenceRepository tempResidenceRepository;
    private final TemporaryAbsenceRepository tempAbsenceRepository;
    private final ResidentHistoryRepository residentHistoryRepository;
    private final NationalIdCrypto nationalIdCrypto;

    @Override
    public MonthlyResidencySnapshot queryMonthlySnapshot(YearMonth period) {
        LocalDate periodStart = period.atDay(1);
        LocalDate periodEnd = period.atEndOfMonth();
        LocalDate today = LocalDate.now();
        boolean isCurrentMonth = period.equals(YearMonth.from(today));
        LocalDate referenceDate = isCurrentMonth ? today : periodEnd;

        List<Unit> allUnits = unitRepository.findAll();
        Map<Long, Unit> unitMap = allUnits.stream()
                .collect(Collectors.toMap(Unit::getId, Function.identity()));
        List<Unit> activeUnits = allUnits.stream()
                .filter(Unit::isActive)
                .toList();

        List<Household> allHouseholds = householdRepository.findAll();
        Map<Long, Household> householdMap = allHouseholds.stream()
                .collect(Collectors.toMap(Household::getId, Function.identity()));

        Set<Long> activeHouseholdIds = new HashSet<>();
        Set<Long> occupiedUnitIds = new HashSet<>();
        int newHouseholdsInMonth = 0;
        int endedHouseholdsInMonth = 0;

        for (Household hh : allHouseholds) {
            if (isHouseholdActiveAtEndOfPeriod(hh, periodEnd)) {
                activeHouseholdIds.add(hh.getId());
                Unit u = unitMap.get(hh.getUnitId());
                if (u != null && u.isActive()) {
                    occupiedUnitIds.add(u.getId());
                }
            }
            if (hh.getStartedOn() != null
                    && !hh.getStartedOn().isBefore(periodStart)
                    && !hh.getStartedOn().isAfter(periodEnd)) {
                newHouseholdsInMonth++;
            }
            if (hh.getEndedOn() != null
                    && !hh.getEndedOn().isBefore(periodStart)
                    && !hh.getEndedOn().isAfter(periodEnd)) {
                endedHouseholdsInMonth++;
            }
        }

        int totalActiveUnits = activeUnits.size();
        int occupiedUnits = occupiedUnitIds.size();
        int vacantUnits = Math.max(0, totalActiveUnits - occupiedUnits);

        // Chủ hộ hiệu lực tại cuối kỳ báo cáo
        Map<Long, Long> headByHousehold = new HashMap<>();
        for (HouseholdHeadAssignment ha : headAssignmentRepository.findAll()) {
            if ((ha.getFromDate() == null || !ha.getFromDate().isAfter(periodEnd))
                    && (ha.getToDate() == null || ha.getToDate().isAfter(periodEnd))) {
                headByHousehold.put(ha.getHouseholdId(), ha.getResidentId());
            }
        }

        Map<Long, Resident> residentMap = residentRepository.findAll().stream()
                .collect(Collectors.toMap(Resident::getId, Function.identity()));

        Map<Long, List<TemporaryResidence>> tempResByMembership = isCurrentMonth
                ? Map.of()
                : tempResidenceRepository.findAll().stream()
                        .collect(Collectors.groupingBy(TemporaryResidence::getMembershipId));

        Map<Long, List<TemporaryAbsence>> tempAbsByMembership = isCurrentMonth
                ? Map.of()
                : tempAbsenceRepository.findAll().stream()
                        .collect(Collectors.groupingBy(TemporaryAbsence::getMembershipId));

        // Thành viên đang cư trú trong các hộ hiệu lực tại kỳ báo cáo (khử trùng theo residentId)
        Map<Long, ResidentSnapshotItem> activeResidentsById = new LinkedHashMap<>();
        List<HouseholdMembership> allMemberships = new ArrayList<>(membershipRepository.findAll());
        allMemberships.sort(Comparator
                .comparing(HouseholdMembership::getJoinedOn, Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(HouseholdMembership::getId));

        for (HouseholdMembership mem : allMemberships) {
            if (!activeHouseholdIds.contains(mem.getHouseholdId())) {
                continue;
            }
            if (mem.getJoinedOn() != null && mem.getJoinedOn().isAfter(periodEnd)) {
                continue;
            }
            if (mem.getLeftOn() != null && !mem.getLeftOn().isAfter(periodEnd)) {
                continue;
            }

            Resident res = residentMap.get(mem.getResidentId());
            if (res == null) {
                continue;
            }
            // Với thành viên chưa có ngày rời hộ (leftOn == null), chỉ tính khi vòng đời đang ACTIVE
            if (mem.getLeftOn() == null && res.getLifecycleStatus() != ResidentLifecycleStatus.ACTIVE) {
                continue;
            }

            Household hh = householdMap.get(mem.getHouseholdId());
            Unit unit = hh != null ? unitMap.get(hh.getUnitId()) : null;
            Long headResId = hh != null ? headByHousehold.get(hh.getId()) : null;
            boolean isHead = headResId != null && headResId.equals(res.getId());

            String effectiveResType = resolveEffectiveResidenceType(
                    mem, isCurrentMonth, referenceDate, tempResByMembership, tempAbsByMembership);

            activeResidentsById.put(res.getId(), new ResidentSnapshotItem(
                    res.getId(),
                    res.getFullName(),
                    res.getDateOfBirth(),
                    res.getGender() != null ? res.getGender().name() : null,
                    decryptNationalId(res),
                    maskNationalId(res),
                    res.getPhone(),
                    res.getHometown(),
                    res.getOccupation(),
                    unit != null ? unit.getId() : null,
                    unit != null ? unit.getUnitCode() : null,
                    unit != null ? unit.getFloorNumber() : null,
                    hh != null ? hh.getId() : null,
                    hh != null ? hh.getHouseholdCode() : null,
                    mem.getRelationshipToHead(),
                    isHead,
                    effectiveResType,
                    mem.getJoinedOn()
            ));
        }

        List<ResidentSnapshotItem> sortedResidents = activeResidentsById.values().stream()
                .sorted(Comparator
                        .comparing(ResidentSnapshotItem::unitCode, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(ResidentSnapshotItem::householdCode, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(r -> !r.head())
                        .thenComparing(ResidentSnapshotItem::fullName, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        // Danh sách biến động nhân khẩu phát sinh trong tháng [periodStart, periodEnd]
        List<ResidentHistory> histories = residentHistoryRepository.findAllInPeriod(periodStart, periodEnd);
        List<ResidentChangeEventItem> changeItems = new ArrayList<>(histories.size());
        for (ResidentHistory h : histories) {
            Resident res = residentMap.get(h.getResidentId());
            Household hh = h.getHouseholdId() != null ? householdMap.get(h.getHouseholdId()) : null;
            Unit unit = hh != null ? unitMap.get(hh.getUnitId()) : null;
            changeItems.add(new ResidentChangeEventItem(
                    h.getId(),
                    h.getOccurredOn(),
                    h.getEventType(),
                    h.getResidentId(),
                    res != null ? res.getFullName() : null,
                    maskNationalId(res),
                    decryptNationalId(res),
                    h.getHouseholdId(),
                    hh != null ? hh.getHouseholdCode() : null,
                    unit != null ? unit.getUnitCode() : null,
                    h.getOldValue(),
                    h.getNewValue(),
                    h.getRecordedBy()
            ));
        }

        return new MonthlyResidencySnapshot(
                true,
                periodStart,
                periodEnd,
                referenceDate,
                totalActiveUnits,
                occupiedUnits,
                vacantUnits,
                activeHouseholdIds.size(),
                newHouseholdsInMonth,
                endedHouseholdsInMonth,
                sortedResidents,
                changeItems,
                null
        );
    }

    private static boolean isHouseholdActiveAtEndOfPeriod(Household hh, LocalDate periodEnd) {
        if (hh.getStartedOn() != null && hh.getStartedOn().isAfter(periodEnd)) {
            return false;
        }
        if (hh.getEndedOn() != null) {
            return hh.getEndedOn().isAfter(periodEnd);
        }
        return hh.getStatus() == HouseholdStatus.ACTIVE;
    }

    private static String resolveEffectiveResidenceType(
            HouseholdMembership mem,
            boolean isCurrentMonth,
            LocalDate refDate,
            Map<Long, List<TemporaryResidence>> tempResByMembership,
            Map<Long, List<TemporaryAbsence>> tempAbsByMembership) {
        if (isCurrentMonth && mem.getLeftOn() == null) {
            return mem.getResidenceType() != null
                    ? mem.getResidenceType().name()
                    : ResidenceType.PERMANENT_RESIDENCE.name();
        }
        for (TemporaryResidence tr : tempResByMembership.getOrDefault(mem.getId(), List.of())) {
            if (!tr.getStartDate().isAfter(refDate) && !tr.getEndDate().isBefore(refDate)) {
                return ResidenceType.TEMPORARY_RESIDENCE.name();
            }
        }
        for (TemporaryAbsence ta : tempAbsByMembership.getOrDefault(mem.getId(), List.of())) {
            LocalDate end = ta.getActualEndDate() != null ? ta.getActualEndDate() : ta.getExpectedEndDate();
            if (!ta.getStartDate().isAfter(refDate) && end != null && !end.isBefore(refDate)) {
                return ResidenceType.TEMPORARY_ABSENCE.name();
            }
        }
        return mem.getResidenceType() != null
                ? mem.getResidenceType().name()
                : ResidenceType.PERMANENT_RESIDENCE.name();
    }

    private String decryptNationalId(Resident r) {
        if (r == null || r.getNationalIdEnc() == null) {
            return null;
        }
        return nationalIdCrypto.decrypt(r.getNationalIdEnc());
    }

    private String maskNationalId(Resident r) {
        if (r == null || r.getNationalIdLast4() == null) {
            return null;
        }
        return nationalIdCrypto.mask(r.getNationalIdLast4());
    }
}
