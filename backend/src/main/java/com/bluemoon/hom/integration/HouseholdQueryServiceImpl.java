package com.bluemoon.hom.integration;

import com.bluemoon.common.integration.HouseholdQueryService;
import com.bluemoon.hom.entity.Household;
import com.bluemoon.hom.entity.HouseholdStatus;
import com.bluemoon.hom.entity.Unit;
import com.bluemoon.hom.repository.HouseholdRepository;
import com.bluemoon.hom.repository.UnitRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Implementation của {@link HouseholdQueryService} để FIN / PRK / REP đọc dữ liệu HOM qua Java interface.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class HouseholdQueryServiceImpl implements HouseholdQueryService {

    private final UnitRepository unitRepository;
    private final HouseholdRepository householdRepository;

    @Override
    public Optional<UnitInfo> findUnit(Long unitId) {
        return unitRepository.findById(unitId)
                .map(u -> new UnitInfo(u.getId(), u.getUnitCode(), u.getUnitType().name(),
                        u.getFloorNumber(), u.getAreaM2(), u.isActive()));
    }

    @Override
    public boolean unitExists(Long unitId) {
        return unitRepository.findById(unitId).map(Unit::isActive).orElse(false);
    }

    @Override
    public Optional<ActiveHouseholdInfo> findActiveHouseholdOfUnit(Long unitId, LocalDate asOf) {
        LocalDate date = asOf != null ? asOf : LocalDate.now();
        Optional<Unit> unitOpt = unitRepository.findById(unitId);
        if (unitOpt.isEmpty()) return Optional.empty();
        Unit u = unitOpt.get();

        return householdRepository.findOfUnitAsOf(unitId, date).stream()
                .findFirst()
                .map(h -> new ActiveHouseholdInfo(h.getId(), h.getHouseholdCode(),
                        u.getId(), u.getUnitCode(), u.getUnitType().name(), u.getAreaM2(), h.getStartedOn()));
    }

    @Override
    public List<ActiveHouseholdInfo> findAllActiveHouseholds(LocalDate asOf) {
        LocalDate date = asOf != null ? asOf : LocalDate.now();
        return unitRepository.findAllActiveOrdered().stream()
                .map(u -> householdRepository.findOfUnitAsOf(u.getId(), date).stream()
                        .findFirst()
                        .filter(h -> h.getStatus() == HouseholdStatus.ACTIVE || (h.getEndedOn() != null && !h.getEndedOn().isBefore(date)))
                        .map(h -> new ActiveHouseholdInfo(h.getId(), h.getHouseholdCode(),
                                u.getId(), u.getUnitCode(), u.getUnitType().name(), u.getAreaM2(), h.getStartedOn())))
                .flatMap(Optional::stream)
                .toList();
    }
}
