package com.bluemoon.hom.integration;

import com.bluemoon.common.crypto.NationalIdCrypto;
import com.bluemoon.common.integration.ResidencySummaryQueryProvider;
import com.bluemoon.hom.entity.*;
import com.bluemoon.hom.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Cài đặt truy vấn tổng hợp cư trú từ phân hệ HOM phục vụ UC-REP-002 (BR-REP-001).
 * Áp dụng che số CCCD dạng ****1234 đối với vai trò ACCOUNTANT.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class HomResidencySummaryQueryProvider implements ResidencySummaryQueryProvider {

    private final UnitRepository unitRepository;
    private final HouseholdRepository householdRepository;
    private final HouseholdMembershipRepository membershipRepository;
    private final HouseholdHeadAssignmentRepository headAssignmentRepository;
    private final ResidentRepository residentRepository;
    private final NationalIdCrypto nationalIdCrypto;

    @Override
    public Optional<ResidencySummary> findByUnitCode(String unitCode, String actorRole) {
        if (unitCode == null || unitCode.isBlank()) {
            return Optional.empty();
        }
        Optional<Unit> unitOpt = unitRepository.findByUnitCode(unitCode.trim().toUpperCase());
        if (unitOpt.isEmpty()) {
            return Optional.empty();
        }
        Unit unit = unitOpt.get();
        Optional<Household> activeHh = householdRepository.findByUnitIdAndStatus(unit.getId(), HouseholdStatus.ACTIVE);
        return Optional.of(buildSummary(unit, activeHh.orElse(null), null, actorRole));
    }

    @Override
    public Optional<ResidencySummary> findByNationalId(String nationalId, String actorRole) {
        String normalized = nationalIdCrypto.normalize(nationalId);
        if (normalized == null) {
            return Optional.empty();
        }
        String hash = nationalIdCrypto.hash(nationalIdCrypto.requireValid(normalized));
        Optional<Resident> resOpt = residentRepository.findByNationalIdHash(hash);
        if (resOpt.isEmpty()) {
            return Optional.empty();
        }
        Resident matched = resOpt.get();
        MatchedResidentInfo matchedInfo = new MatchedResidentInfo(
                matched.getId(),
                matched.getFullName(),
                formatNationalId(matched, actorRole),
                matched.getLifecycleStatus().name()
        );

        Optional<HouseholdMembership> activeMem = membershipRepository.findByResidentIdAndLeftOnIsNull(matched.getId());
        Household hh = null;
        if (activeMem.isPresent()) {
            hh = householdRepository.findById(activeMem.get().getHouseholdId()).orElse(null);
        } else {
            List<HouseholdMembership> historyMems = membershipRepository.findByResidentId(matched.getId());
            hh = historyMems.stream()
                    .max(Comparator.comparing(HouseholdMembership::getJoinedOn).thenComparing(HouseholdMembership::getId))
                    .flatMap(m -> householdRepository.findById(m.getHouseholdId()))
                    .orElse(null);
        }

        Unit unit = (hh != null && hh.getUnitId() != null)
                ? unitRepository.findById(hh.getUnitId()).orElse(null)
                : null;

        return Optional.of(buildSummary(unit, hh, matchedInfo, actorRole));
    }

    private ResidencySummary buildSummary(Unit unit,
                                          Household hh,
                                          MatchedResidentInfo matchedResident,
                                          String actorRole) {
        Long headResId = null;
        String headName = null;
        List<MemberItem> memberItems = List.of();
        int activeCount = 0;

        if (hh != null) {
            Optional<HouseholdHeadAssignment> headOpt = headAssignmentRepository.findByHouseholdIdAndToDateIsNull(hh.getId());
            if (headOpt.isPresent()) {
                headResId = headOpt.get().getResidentId();
                headName = residentRepository.findById(headResId).map(Resident::getFullName).orElse(null);
            }
            Long finalHeadId = headResId;
            List<HouseholdMembership> activeMems = membershipRepository.findByHouseholdIdAndLeftOnIsNull(hh.getId());
            activeCount = activeMems.size();
            memberItems = activeMems.stream()
                    .map(m -> {
                        Resident r = residentRepository.findById(m.getResidentId()).orElse(null);
                        if (r == null) return null;
                        boolean isHead = finalHeadId != null && finalHeadId.equals(r.getId());
                        return new MemberItem(
                                r.getId(),
                                r.getFullName(),
                                m.getRelationshipToHead(),
                                m.getResidenceType().name(),
                                r.getLifecycleStatus().name(),
                                formatNationalId(r, actorRole),
                                isHead
                        );
                    })
                    .filter(Objects::nonNull)
                    .toList();
        }

        boolean occupied = hh != null && hh.getStatus() == HouseholdStatus.ACTIVE;
        if (unit != null && !occupied) {
            occupied = householdRepository.findByUnitIdAndStatus(unit.getId(), HouseholdStatus.ACTIVE).isPresent();
        }

        return new ResidencySummary(
                unit != null ? unit.getId() : null,
                unit != null ? unit.getUnitCode() : null,
                unit != null ? unit.getUnitType().name() : null,
                unit != null ? unit.getFloorNumber() : null,
                unit != null ? unit.getAreaM2() : null,
                unit != null ? unit.isActive() : null,
                unit != null ? (occupied ? "Đang ở" : "Trống") : "Không còn cư trú tại căn hộ",
                hh != null ? hh.getId() : null,
                hh != null ? hh.getHouseholdCode() : null,
                hh != null ? hh.getStatus().name() : null,
                hh != null ? hh.getStartedOn() : null,
                headResId,
                headName,
                activeCount,
                memberItems,
                matchedResident
        );
    }

    private String formatNationalId(Resident r, String actorRole) {
        if (r.getNationalIdEnc() == null && r.getNationalIdLast4() == null) {
            return null;
        }
        if ("ACCOUNTANT".equals(actorRole)) {
            return NationalIdCrypto.mask(r.getNationalIdLast4());
        }
        return r.getNationalIdEnc() != null
                ? nationalIdCrypto.decrypt(r.getNationalIdEnc())
                : NationalIdCrypto.mask(r.getNationalIdLast4());
    }
}
