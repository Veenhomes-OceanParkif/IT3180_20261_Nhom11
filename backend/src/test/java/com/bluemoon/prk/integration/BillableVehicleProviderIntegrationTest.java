package com.bluemoon.prk.integration;

import com.bluemoon.BlueMoonApplication;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.common.integration.BillableVehicleProvider;
import com.bluemoon.common.integration.BillableVehicleProvider.BillableVehicle;
import com.bluemoon.hom.entity.Household;
import com.bluemoon.hom.entity.HouseholdStatus;
import com.bluemoon.hom.entity.Unit;
import com.bluemoon.hom.entity.UnitType;
import com.bluemoon.prk.entity.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

/**
 * Exercises the actual PRK JPQL and HOM integration, using historical fixtures.
 * Historical dates are seeded directly because the normal PRK lifecycle APIs
 * intentionally accept only today's effective date.
 * Each test's fixtures are rolled back.
 */
@SpringBootTest(classes = BlueMoonApplication.class, properties = {
        "spring.datasource.url=jdbc:h2:mem:prk_phase5;DB_CLOSE_DELAY=-1;MODE=MySQL",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "app.demo-seed.enabled=false",
        "app.hom.alert-cron=-"
})
@ActiveProfiles("dev")
@Transactional
class BillableVehicleProviderIntegrationTest {

    private static final LocalDate CUTOFF = LocalDate.of(2026, 11, 30);
    private static final LocalDate START = CUTOFF.minusDays(10);
    private static final LocalDate AFTER = CUTOFF.plusDays(1);

    @Autowired BillableVehicleProvider provider;
    @Autowired EntityManager em;

    private long unit(String code, LocalDate householdStart, LocalDate householdEnd) {
        Unit unit = new Unit();
        unit.setUnitCode(code);
        unit.setUnitType(UnitType.APARTMENT);
        unit.setFloorNumber(9);
        unit.setAreaM2(new BigDecimal("80.00"));
        em.persist(unit);
        if (householdStart != null) {
            Household household = new Household();
            household.setHouseholdCode("HH-" + code);
            household.setUnitId(unit.getId());
            household.setStartedOn(householdStart);
            household.setEndedOn(householdEnd);
            household.setStatus(householdEnd == null ? HouseholdStatus.ACTIVE : HouseholdStatus.ENDED);
            em.persist(household);
        }
        return unit.getId();
    }

    private Vehicle vehicle(long unit, String plate, String type, VehicleStatus current) {
        Vehicle v = new Vehicle();
        v.setUnitId(unit);
        v.setPlateNumber(plate);
        v.setVehicleTypeCode(type);
        v.setStatus(current);
        em.persist(v);
        return v;
    }

    private void details(Vehicle v, String plate, String type, LocalDate date) {
        em.persist(VehicleDetailsHistory.builder().vehicleId(v.getId()).unitId(v.getUnitId())
                .plateNumber(plate).vehicleTypeCode(type).effectiveOn(date)
                .changedBy(1L).changedByUsername("admin").build());
    }

    private void status(PrkHistoryTarget target, long id, Vehicle v,
                        String previous, String next, LocalDate date) {
        PrkStatusHistory h = new PrkStatusHistory();
        h.setTargetType(target);
        h.setTargetId(id);
        h.setVehicleId(v.getId());
        h.setPreviousStatus(previous);
        h.setNewStatus(next);
        h.setEffectiveOn(date);
        h.setChangedBy(1L);
        h.setChangedByUsername("admin");
        em.persist(h);
    }

    private VehicleRegistration registration(Vehicle v, RegistrationStatus current,
                                             LocalDate start, LocalDate end) {
        VehicleRegistration r = new VehicleRegistration();
        r.setVehicleId(v.getId());
        r.setUnitId(v.getUnitId());
        r.setSubmittedBy(1L);
        r.setStatus(current);
        r.setEffectiveFrom(start);
        r.setEffectiveTo(end);
        if (start != null) {
            r.setReviewedBy(1L);
            r.setReviewedAt(start.atStartOfDay());
        }
        if (current == RegistrationStatus.CANCELLED) {
            r.setCancelledBy(1L);
            r.setCancelledAt(end == null ? CUTOFF.atStartOfDay() : end.atStartOfDay());
        }
        em.persist(r);
        return r;
    }

    private VehicleRegistration approved(Vehicle v, LocalDate start, LocalDate end) {
        VehicleRegistration r = registration(v,
                end == null ? RegistrationStatus.APPROVED : RegistrationStatus.CANCELLED, start, end);
        status(PrkHistoryTarget.REGISTRATION, r.getId(), v, null, "PENDING", start.minusDays(1));
        status(PrkHistoryTarget.REGISTRATION, r.getId(), v, "PENDING", "APPROVED", start);
        if (end != null) {
            status(PrkHistoryTarget.REGISTRATION, r.getId(), v, "APPROVED", "CANCELLED", end);
        }
        return r;
    }

    private VehicleRegistration active(long unitId, String plate, String type) {
        Vehicle v = vehicle(unitId, plate, type, VehicleStatus.ACTIVE);
        details(v, plate, type, START);
        status(PrkHistoryTarget.VEHICLE, v.getId(), v, null, "INACTIVE", START.minusDays(1));
        status(PrkHistoryTarget.VEHICLE, v.getId(), v, "INACTIVE", "ACTIVE", START);
        return approved(v, START, null);
    }

    private List<BillableVehicle> read(LocalDate date) {
        em.flush();
        em.clear();
        return provider.findBillableVehicles(date);
    }

    @Test
    void returnsExactlyFiveFieldsForEachQualifiedVehicleInStableOrder() {
        long u = unit("P501", START, null);
        var motorcycle = active(u, "59A112345", "MOTORBIKE");
        var car = active(u, "30A67890", "CAR");
        assertThat(read(CUTOFF)).containsExactly(
                new BillableVehicle(motorcycle.getVehicleId(), u, "59A112345", "MOTORBIKE", motorcycle.getId()),
                new BillableVehicle(car.getVehicleId(), u, "30A67890", "CAR", car.getId()));
    }

    @Test
    void excludesPendingRejectedAndNeverApprovedRegistrations() {
        long u = unit("P502", START, null);
        for (RegistrationStatus state : List.of(RegistrationStatus.PENDING,
                RegistrationStatus.REJECTED, RegistrationStatus.CANCELLED)) {
            Vehicle v = vehicle(u, "59P" + state.ordinal(), "MOTORBIKE", VehicleStatus.INACTIVE);
            details(v, v.getPlateNumber(), v.getVehicleTypeCode(), START);
            status(PrkHistoryTarget.VEHICLE, v.getId(), v, null, "INACTIVE", START);
            var r = registration(v, state, null, null);
            status(PrkHistoryTarget.REGISTRATION, r.getId(), v, null, state.name(), START);
        }
        assertThat(read(CUTOFF)).isEmpty();
    }

    @Test
    void excludesApprovedVehicleWithoutActiveHousehold() {
        active(unit("P503", null, null), "59P503", "MOTORBIKE");
        active(unit("P504", AFTER, null), "59P504", "CAR");
        active(unit("P505", START.minusDays(5), START.minusDays(1)), "59P505", "CAR");
        assertThat(read(CUTOFF)).isEmpty();
    }

    @Test
    void startsOnApprovalDateNotBefore() {
        long u = unit("P506", START.minusDays(1), null);
        Vehicle v = vehicle(u, "59P506", "CAR", VehicleStatus.ACTIVE);
        details(v, v.getPlateNumber(), "CAR", START);
        status(PrkHistoryTarget.VEHICLE, v.getId(), v, null, "INACTIVE", START);
        status(PrkHistoryTarget.VEHICLE, v.getId(), v, "INACTIVE", "ACTIVE", CUTOFF);
        var r = approved(v, CUTOFF, null);
        assertThat(read(CUTOFF.minusDays(1))).isEmpty();
        assertThat(read(CUTOFF)).containsExactly(
                new BillableVehicle(v.getId(), u, "59P506", "CAR", r.getId()));
    }

    @Test
    void cancelledAfterCutoffRemainsHistoricallyEligibleButNotOnEndDate() {
        long u = unit("P507", START, null);
        Vehicle v = vehicle(u, "59P507", "MOTORBIKE", VehicleStatus.INACTIVE);
        details(v, v.getPlateNumber(), "MOTORBIKE", START);
        status(PrkHistoryTarget.VEHICLE, v.getId(), v, null, "ACTIVE", START);
        status(PrkHistoryTarget.VEHICLE, v.getId(), v, "ACTIVE", "INACTIVE", AFTER);
        var r = approved(v, START, AFTER);
        assertThat(read(CUTOFF)).containsExactly(
                new BillableVehicle(v.getId(), u, "59P507", "MOTORBIKE", r.getId()));
        assertThat(read(AFTER)).isEmpty();
    }

    @Test
    void latestInactiveStatusWinsEvenIfRegistrationRemainsApproved() {
        long u = unit("P508", START, null);
        Vehicle v = vehicle(u, "59P508", "CAR", VehicleStatus.INACTIVE);
        details(v, v.getPlateNumber(), "CAR", START);
        status(PrkHistoryTarget.VEHICLE, v.getId(), v, null, "ACTIVE", START);
        status(PrkHistoryTarget.VEHICLE, v.getId(), v, "ACTIVE", "INACTIVE", CUTOFF);
        approved(v, START, null);
        assertThat(read(CUTOFF)).isEmpty();
        assertThat(read(CUTOFF.minusDays(1))).hasSize(1);
    }

    @Test
    void historicalPlateTypeAndSameDayHighestIdAreUsed() {
        long u = unit("P509", START, null);
        Vehicle v = vehicle(u, "30P509NEW", "CAR", VehicleStatus.ACTIVE);
        details(v, "59P509OLD", "MOTORBIKE", START);
        details(v, "59P509MID", "MOTORBIKE", CUTOFF);
        details(v, "59P509LAST", "MOTORBIKE", CUTOFF);
        details(v, "30P509NEW", "CAR", AFTER);
        status(PrkHistoryTarget.VEHICLE, v.getId(), v, null, "INACTIVE", START);
        status(PrkHistoryTarget.VEHICLE, v.getId(), v, "INACTIVE", "ACTIVE", START);
        var r = approved(v, START, null);
        assertThat(read(CUTOFF)).containsExactly(
                new BillableVehicle(v.getId(), u, "59P509LAST", "MOTORBIKE", r.getId()));
        assertThat(read(AFTER)).containsExactly(
                new BillableVehicle(v.getId(), u, "30P509NEW", "CAR", r.getId()));
    }

    @Test
    void historicalHouseholdIsEligibleUntilItsInclusiveEndDate() {
        long u = unit("P510", START, CUTOFF);
        active(u, "59P510", "CAR");
        assertThat(read(CUTOFF)).hasSize(1);
        assertThat(read(AFTER)).isEmpty();
    }

    @Test
    void repeatedReadIsImmutableAndDoesNotWriteVehicleOrHistory() {
        long u = unit("P511", START, null);
        active(u, "59P511", "MOTORBIKE");
        em.flush();
        long vehicleCount = count("Vehicle");
        long regCount = count("VehicleRegistration");
        long historyCount = count("PrkStatusHistory");
        long detailsCount = count("VehicleDetailsHistory");
        var first = read(CUTOFF);
        assertThat(first).hasSize(1);
        assertThat(read(CUTOFF)).isEqualTo(first);
        assertThatThrownBy(first::clear).isInstanceOf(UnsupportedOperationException.class);
        assertThat(count("Vehicle")).isEqualTo(vehicleCount);
        assertThat(count("VehicleRegistration")).isEqualTo(regCount);
        assertThat(count("PrkStatusHistory")).isEqualTo(historyCount);
        assertThat(count("VehicleDetailsHistory")).isEqualTo(detailsCount);
    }

    @Test
    void rejectsNullCutoff() {
        assertThatThrownBy(() -> provider.findBillableVehicles(null))
                .isInstanceOf(BlueMoonException.class);
    }

    @Test
    void noVehiclesReturnsEmptyList() {
        unit("P512", START, null);
        assertThat(read(CUTOFF)).isEmpty();
    }

    @Test
    void duplicateEligibleRegistrationsFailInsteadOfDoubleCharging() {
        long u = unit("P513", START, null);
        Vehicle v = vehicle(u, "59P513", "CAR", VehicleStatus.ACTIVE);
        details(v, v.getPlateNumber(), "CAR", START);
        status(PrkHistoryTarget.VEHICLE, v.getId(), v, null, "ACTIVE", START);
        approved(v, START, null);
        approved(v, START, null);
        assertThatThrownBy(() -> read(CUTOFF)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Multiple billable registrations");
    }

    private long count(String entityName) {
        return em.createQuery("select count(e) from " + entityName + " e", Long.class)
                .getSingleResult();
    }
}
