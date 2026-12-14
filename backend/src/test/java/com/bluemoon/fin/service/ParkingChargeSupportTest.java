package com.bluemoon.fin.service;

import com.bluemoon.common.integration.BillableVehicleProvider;
import com.bluemoon.common.integration.BillableVehicleProvider.BillableVehicle;
import com.bluemoon.fin.entity.ChargeItem;
import com.bluemoon.fin.entity.FeeCategory;
import com.bluemoon.fin.entity.FeeType;
import com.bluemoon.fin.entity.HouseholdCharge;
import com.bluemoon.fin.repository.ChargeItemRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Unit Tests – ParkingChargeSupport (UC-FIN-004 LC1)")
class ParkingChargeSupportTest {

    static final LocalDate CUTOFF = LocalDate.of(2026, 11, 1);

    @Mock BillableVehicleProvider provider;
    @Mock ChargeItemRepository chargeItemRepository;
    @InjectMocks ParkingChargeSupport support;

    private FeeType fee(String code) {
        return FeeType.builder().id(5L).code(code).name("Phí gửi xe").category(FeeCategory.PARKING).mandatory(true).active(true).build();
    }

    private List<BillableVehicle> vehicles() {
        return List.of(new BillableVehicle(1L, 501L, "59A1-123.45", "MOTORBIKE", 77L),
                new BillableVehicle(2L, 501L, "30H-999.99", "CAR", 78L),
                new BillableVehicle(3L, 501L, "59A1-222.22", "MOTORBIKE", 79L));
    }

    @Test
    @DisplayName("Quy ước mã khoản thu: PRK = mọi loại xe; PRK_<LOẠI> = một loại xe")
    void vehicleTypeConvention() {
        assertThat(ParkingChargeSupport.vehicleTypeOf("PRK")).isNull();
        assertThat(ParkingChargeSupport.vehicleTypeOf("prk_motorbike")).isEqualTo("MOTORBIKE");
        assertThat(ParkingChargeSupport.vehicleTypeOf("PRK_CAR")).isEqualTo("CAR");
        assertThat(ParkingChargeSupport.vehicleTypeOf("MGMT")).isNull();
        assertThat(ParkingChargeSupport.vehicleTypeOf(null)).isNull();
    }

    @Test
    @DisplayName("Khoản PRK_MOTORBIKE chỉ lấy xe máy; khoản PRK lấy mọi loại xe")
    void vehiclesFilteredByFeeType() {
        when(provider.findBillableVehiclesOfUnit(501L, CUTOFF)).thenReturn(vehicles());

        assertThat(support.vehiclesFor(fee("PRK_MOTORBIKE"), 501L, CUTOFF)).hasSize(2);
        assertThat(support.vehiclesFor(fee("PRK_CAR"), 501L, CUTOFF)).extracting(BillableVehicle::plateNumber).containsExactly("30H-999.99");
        assertThat(support.vehiclesFor(fee("PRK"), 501L, CUTOFF)).hasSize(3);
    }

    @Test
    @DisplayName("Lưu dòng chi tiết theo từng biển số kèm snapshot đơn giá")
    void saveItemsPerPlate() {
        when(chargeItemRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));
        HouseholdCharge charge = HouseholdCharge.builder().id(9L).unitId(501L)
                .unitPriceSnapshot(new BigDecimal("70000"))
                .parkingItems(List.of(
                    new com.bluemoon.fin.entity.ParkingChargeItem(1L, 77L, "59A1-123.45", "MOTORBIKE", 200L, new BigDecimal("70000"), new BigDecimal("70000")),
                    new com.bluemoon.fin.entity.ParkingChargeItem(3L, 79L, "59A1-222.22", "MOTORBIKE", 200L, new BigDecimal("70000"), new BigDecimal("70000"))))
                .build();

        List<ChargeItem> saved = support.saveItems(charge.getId(), charge.getParkingItems());

        assertThat(saved).hasSize(2);
        assertThat(saved).allSatisfy(i -> {
            assertThat(i.getChargeId()).isEqualTo(9L);
            assertThat(i.getUnitPriceSnapshot()).isEqualByComparingTo("70000");
            assertThat(i.getAmount()).isEqualByComparingTo("70000");
        });
        assertThat(saved).extracting(ChargeItem::getPlateNumber).containsExactly("59A1-123.45", "59A1-222.22");
    }

    @Test
    @DisplayName("Không có xe đủ điều kiện → không lưu dòng nào")
    void noVehiclesNoItems() {
        HouseholdCharge charge = HouseholdCharge.builder().id(9L).unitId(501L).unitPriceSnapshot(new BigDecimal("70000")).build();

        assertThat(support.saveItems(charge.getId(), charge.getParkingItems())).isEmpty();
        verifyNoInteractions(chargeItemRepository);
    }
}
