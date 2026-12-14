package com.bluemoon.fin.integration;

import com.bluemoon.BlueMoonApplication;
import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.common.integration.BillableVehicleProvider;
import com.bluemoon.common.integration.BillableVehicleProvider.BillableVehicle;
import com.bluemoon.common.integration.HouseholdQueryService;
import com.bluemoon.common.integration.HouseholdQueryService.ActiveHouseholdInfo;
import com.bluemoon.fin.dto.FeePolicyCreateRequest;
import com.bluemoon.fin.dto.EndFeePolicyRequest;
import com.bluemoon.fin.entity.*;
import com.bluemoon.fin.repository.*;
import com.bluemoon.fin.service.FeePolicyService;
import com.bluemoon.fin.service.HouseholdChargeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(classes = BlueMoonApplication.class, properties = {
        "spring.datasource.url=jdbc:h2:mem:prk_phase6;DB_CLOSE_DELAY=-1;MODE=MySQL",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "app.demo-seed.enabled=false",
        "app.hom.alert-cron=-"
})
@ActiveProfiles("dev")
class ParkingChargeIntegrationTest {
    private static final LocalDate CUTOFF = LocalDate.of(2026,11,1);
    private static final ActiveHouseholdInfo HH1 = new ActiveHouseholdInfo(101L, "HH1", 501L,
            "A501", "APARTMENT", new BigDecimal("85.50"), CUTOFF.minusDays(10));
    private static final ActiveHouseholdInfo HH2 = new ActiveHouseholdInfo(102L, "HH2", 502L,
            "A502", "APARTMENT", new BigDecimal("70.00"), CUTOFF.minusDays(10));
    private static final BillableVehicle BIKE = new BillableVehicle(1L,501L,"59A112345","MOTORBIKE",11L);
    private static final BillableVehicle CAR = new BillableVehicle(2L,501L,"30A67890","CAR",22L);
    private static final String IP = "127.0.0.1";
    @Autowired FeeTypeRepository feeTypes;
    @Autowired FeePolicyRepository policies;
    @Autowired CollectionPeriodRepository periods;
    @Autowired HouseholdChargeRepository charges;
    @Autowired com.bluemoon.fin.repository.ChargeItemRepository chargeItems;
    @Autowired FeePolicyService policyService;
    @Autowired HouseholdChargeService chargeService;
    // PRK provider was verified against real PRK/HOM data in Phase 5.
    // Replace only intermodule boundary inputs here; FIN and its DB are real.
    @MockBean BillableVehicleProvider vehicles;
    @MockBean HouseholdQueryService households;
    @MockBean AuditLogger auditLogger;
    private FeeType fee;
    private CollectionPeriod period;

    @BeforeEach
    void setup() {
        String key = UUID.randomUUID().toString().substring(0,8);
        fee = feeTypes.save(FeeType.builder().code("P6-" + key).name("Phí gửi xe")
                .category(FeeCategory.PARKING).mandatory(true).active(true).build());
        period = periods.save(CollectionPeriod.builder().feeTypeId(fee.getId()).code("P6-"+key)
                .name("Kỳ phí gửi xe").startDate(CUTOFF).endDate(CUTOFF.plusDays(29))
                .dueDate(CUTOFF.plusDays(39)).status(CollectionPeriodStatus.OPEN).createdBy("admin").build());
        when(households.findAllActiveHouseholds(CUTOFF)).thenReturn(List.of(HH1,HH2));
        when(households.findActiveHouseholdOfUnit(501L,CUTOFF)).thenReturn(Optional.of(HH1));
        when(vehicles.findBillableVehicles(CUTOFF)).thenReturn(List.of(BIKE,CAR));
    }

    private FeePolicyCreateRequest request(ParkingVehicleType type, String price) {
        FeePolicyCreateRequest r = new FeePolicyCreateRequest();
        r.setFeeTypeId(fee.getId());
        r.setCalculationMethod(CalculationMethod.PER_VEHICLE);
        r.setUnitPrice(new BigDecimal(price));
        r.setBillingCycle(BillingCycle.MONTHLY);
        r.setVehicleTypeCode(type);
        r.setEffectiveFrom(CUTOFF.minusMonths(1));
        return r;
    }

    private Long policy(ParkingVehicleType type, String price) {
        return policyService.createPolicy(request(type,price),1L,"admin","ADMIN",IP).getId();
    }

    private void rates() {
        policy(ParkingVehicleType.MOTORBIKE,"70000");
        policy(ParkingVehicleType.CAR,"1200000");
    }

    private com.bluemoon.fin.dto.GenerateChargesResponse generate() {
        return chargeService.generateForPeriod(period.getId(),2L,"accountant","ACCOUNTANT",IP);
    }

    private List<HouseholdCharge> activeCharges() {
        return charges.findByCollectionPeriodIdAndStatusNot(period.getId(),ChargeStatus.CANCELLED);
    }

    @Test
    void previewAndGenerationUseMixedRatesAndPersistEveryPlate() {
        rates();
        var preview = chargeService.previewForPeriod(period.getId());
        assertThat(preview.getToGenerateCount()).isEqualTo(1);
        assertThat(preview.getSkippedNoVehicleCount()).isEqualTo(1);
        assertThat(preview.getTotalAmountDue()).isEqualByComparingTo("1270000");
        assertThat(preview.getItems().getFirst().getParkingItems()).hasSize(2);
        assertThat(activeCharges()).isEmpty();

        var result = generate();
        assertThat(result.getGeneratedCount()).isEqualTo(1);
        assertThat(result.getSkippedNoVehicleCount()).isEqualTo(1);
        assertThat(result.getTotalAmountDue()).isEqualByComparingTo("1270000");
        var charge = chargeService.getCharge(activeCharges().getFirst().getId());
        assertThat(charge.getAmountDue()).isEqualByComparingTo("1270000");
        assertThat(charge.getQuantitySnapshot()).isEqualByComparingTo("2");
        assertThat(charge.getFeePolicyId()).isNull();
        assertThat(charge.getParkingItems()).extracting(i -> i.plateNumber())
                .containsExactly("59A112345","30A67890");
        assertThat(charge.getParkingItems().getFirst().amountDue()).isEqualByComparingTo("70000");
        assertThat(charge.getParkingItems().getLast().amountDue()).isEqualByComparingTo("1200000");
        var stored = chargeItems.findByChargeIdOrderByPlateNumberAsc(charge.getId());
        assertThat(stored).hasSize(2);
        assertThat(stored).extracting(com.bluemoon.fin.entity.ChargeItem::getAmount)
                .containsExactlyInAnyOrder(new BigDecimal("70000.00"), new BigDecimal("1200000.00"));
        assertThat(stored).allSatisfy(i -> assertThat(i.getFeePolicyId()).isNotNull());
    }

    @Test
    void repeatGenerationDoesNotCreateDuplicateOrRepriceExistingCharge() {
        rates();
        generate();
        Long id = activeCharges().getFirst().getId();
        when(vehicles.findBillableVehicles(CUTOFF)).thenReturn(List.of());
        var again = generate();
        assertThat(again.getGeneratedCount()).isZero();
        assertThat(again.getSkippedExistingCount()).isEqualTo(1);
        assertThat(activeCharges()).extracting(HouseholdCharge::getId).containsExactly(id);
        var preview = chargeService.previewForPeriod(period.getId());
        assertThat(preview.getItems().getFirst().isAlreadyExists()).isTrue();
        assertThat(preview.getItems().getFirst().getParkingItems()).hasSize(2);
        assertThat(chargeService.getCharge(id).getAmountDue()).isEqualByComparingTo("1270000");
    }

    @Test
    void noVehiclesCreatesNoChargeEvenWithoutPricePolicy() {
        when(vehicles.findBillableVehicles(CUTOFF)).thenReturn(List.of());
        var result = generate();
        assertThat(result.getGeneratedCount()).isZero();
        assertThat(result.getSkippedNoVehicleCount()).isEqualTo(2);
        assertThat(activeCharges()).isEmpty();
    }

    @Test
    void missingCarPolicyRollsBackEarlierHouseholdCharge() {
        policy(ParkingVehicleType.MOTORBIKE,"70000");
        when(vehicles.findBillableVehicles(CUTOFF)).thenReturn(List.of(BIKE,
                new BillableVehicle(3L,502L,"30A99999","CAR",33L)));
        assertThatThrownBy(this::generate).isInstanceOf(BlueMoonException.class)
                .hasMessageContaining("CAR");
        assertThat(activeCharges()).isEmpty();
    }

    @Test
    void conflictingSameVehiclePoliciesRejectedButDifferentTypesAllowed() {
        rates();
        assertThatThrownBy(() -> policy(ParkingVehicleType.MOTORBIKE,"80000"))
                .isInstanceOf(BlueMoonException.class).hasMessageContaining("chồng lấn");
        assertThatThrownBy(() -> policy(null,"90000"))
                .isInstanceOf(BlueMoonException.class).hasMessageContaining("chồng lấn");
        assertThat(policies.findByFeeTypeIdOrderByEffectiveFromDescIdDesc(fee.getId())).hasSize(2);
    }

    @Test
    void legacyUniformRateStillWorks() {
        policy(null,"90000");
        assertThat(generate().getTotalAmountDue()).isEqualByComparingTo("180000");
        var response = chargeService.getCharge(activeCharges().getFirst().getId());
        assertThat(response.getFeePolicyId()).isNotNull();
        assertThat(response.getUnitPriceSnapshot()).isEqualByComparingTo("90000");
        assertThat(response.getParkingItems()).hasSize(2);
    }

    @Test
    void regenerationPreservesCancelledSnapshotAndBuildsNewSnapshot() {
        rates();
        generate();
        Long oldId = activeCharges().getFirst().getId();
        when(vehicles.findBillableVehicles(CUTOFF)).thenReturn(List.of(BIKE));
        var next = chargeService.regenerateCharge(oldId,"Điều chỉnh",2L,"accountant","ACCOUNTANT",IP);
        assertThat(next.getId()).isNotEqualTo(oldId);
        assertThat(next.getAmountDue()).isEqualByComparingTo("70000");
        assertThat(next.getParkingItems()).hasSize(1);
        var old = chargeService.getCharge(oldId);
        assertThat(old.getStatus()).isEqualTo(ChargeStatus.CANCELLED);
        assertThat(old.getParkingItems()).hasSize(2);
        assertThat(old.getAmountDue()).isEqualByComparingTo("1270000");
    }

    @Test
    void regenerateWithNoVehiclesRejectsAndPreservesOldCharge() {
        rates();
        generate();
        Long oldId = activeCharges().getFirst().getId();
        when(vehicles.findBillableVehicles(CUTOFF)).thenReturn(List.of());
        assertThatThrownBy(() -> chargeService.regenerateCharge(oldId,"Điều chỉnh",2L,
                "accountant","ACCOUNTANT",IP)).isInstanceOf(BlueMoonException.class);
        assertThat(chargeService.getCharge(oldId).getStatus()).isEqualTo(ChargeStatus.UNPAID);
    }

    @Test
    void closedPeriodRejectedWithoutProviderCall() {
        period.setStatus(CollectionPeriodStatus.CLOSED);
        periods.save(period);
        assertThatThrownBy(this::generate).isInstanceOf(BlueMoonException.class).hasMessageContaining("OPEN");
        verifyNoInteractions(vehicles);
    }

    @Test
    void providerFailureDoesNotCreateAnyCharges() {
        rates();
        when(vehicles.findBillableVehicles(CUTOFF)).thenThrow(new IllegalStateException("PRK unavailable"));
        assertThatThrownBy(this::generate).isInstanceOf(IllegalStateException.class);
        assertThat(activeCharges()).isEmpty();
    }

    @Test
    void paidChargeCannotBeRegenerated() {
        rates();
        generate();
        HouseholdCharge old = activeCharges().getFirst();
        old.setAmountPaid(new BigDecimal("50000"));
        old.setStatus(ChargeStatus.PARTIAL);
        charges.save(old);
        assertThatThrownBy(() -> chargeService.regenerateCharge(old.getId(),"Điều chỉnh",2L,
                "accountant","ACCOUNTANT",IP)).isInstanceOf(BlueMoonException.class).hasMessageContaining("UC-FIN-006");
    }

    @Test
    void concurrentGenerationCreatesOnlyOneCharge() throws Exception {
        rates();
        var pool = Executors.newFixedThreadPool(2);
        var start = new CountDownLatch(1);
        try {
            var a = pool.submit(() -> { start.await(); return generate(); });
            var b = pool.submit(() -> { start.await(); return generate(); });
            start.countDown();
            assertThat(a.get(20, TimeUnit.SECONDS).getGeneratedCount()
                    + b.get(20, TimeUnit.SECONDS).getGeneratedCount()).isEqualTo(1);
            assertThat(activeCharges()).hasSize(1);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void expiredTariffDoesNotApplyAndReplacementCanStartNextDay() {
        Long old = policy(ParkingVehicleType.MOTORBIKE,"60000");
        EndFeePolicyRequest end = new EndFeePolicyRequest();
        end.setEffectiveTo(CUTOFF.minusDays(1));
        policyService.endPolicy(old,end,1L,"admin","ADMIN",IP);
        FeePolicyCreateRequest current = request(ParkingVehicleType.MOTORBIKE,"70000");
        current.setEffectiveFrom(CUTOFF);
        policyService.createPolicy(current,1L,"admin","ADMIN",IP);
        policy(ParkingVehicleType.CAR,"1200000");
        assertThat(generate().getTotalAmountDue()).isEqualByComparingTo("1270000");
    }
}
