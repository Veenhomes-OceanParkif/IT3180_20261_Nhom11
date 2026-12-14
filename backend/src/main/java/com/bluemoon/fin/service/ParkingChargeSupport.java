package com.bluemoon.fin.service;

import com.bluemoon.common.integration.BillableVehicleProvider;
import com.bluemoon.common.integration.BillableVehicleProvider.BillableVehicle;
import com.bluemoon.fin.entity.ChargeItem;
import com.bluemoon.fin.entity.FeeType;
import com.bluemoon.fin.entity.HouseholdCharge;
import com.bluemoon.fin.entity.ParkingChargeItem;
import com.bluemoon.fin.repository.ChargeItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Hỗ trợ khoản thu PER_VEHICLE (phí gửi xe, UC-FIN-004 LC1): lấy xe đủ điều kiện từ PRK qua
 * {@link BillableVehicleProvider} và tạo các dòng chi tiết theo từng biển số.
 *
 * <p>PRK áp dụng mọi loại xe; PRK_&lt;LOẠI XE&gt; giới hạn theo loại xe.
 * Đơn giá riêng được chọn bởi ParkingChargeCalculator; lưu chính xác dòng snapshot đã tính,
 * không truy vấn lại dữ liệu phương tiện tại thời điểm lưu.</p>
 */
@Component
@RequiredArgsConstructor
public class ParkingChargeSupport {

    static final String PREFIX = "PRK_";

    private final BillableVehicleProvider billableVehicleProvider;
    private final ChargeItemRepository chargeItemRepository;

    /** Xe đủ điều kiện của căn hộ tại ngày chốt, đã lọc theo loại xe của khoản thu. */
    public List<BillableVehicle> vehiclesFor(FeeType feeType, Long unitId, LocalDate cutoff) {
        String type = vehicleTypeOf(feeType.getCode());
        List<BillableVehicle> out = new ArrayList<>();
        for (BillableVehicle v : billableVehicleProvider.findBillableVehiclesOfUnit(unitId, cutoff)) {
            if (type == null || type.equalsIgnoreCase(v.vehicleTypeCode())) out.add(v);
        }
        return out;
    }

    /** Persist the exact per-vehicle draft used to calculate the obligation. */
    public List<ChargeItem> saveItems(Long chargeId, List<ParkingChargeItem> draftItems) {
        List<ChargeItem> items = draftItems.stream()
                .map(v -> ChargeItem.builder().chargeId(chargeId)
                        .vehicleId(v.getVehicleId()).registrationId(v.getRegistrationId())
                        .feePolicyId(v.getFeePolicyId()).plateNumber(v.getPlateNumber())
                        .vehicleTypeCode(v.getVehicleTypeCode())
                        .unitPriceSnapshot(v.getUnitPriceSnapshot()).amount(v.getAmountDue())
                        .build()).toList();
        return items.isEmpty() ? items : chargeItemRepository.saveAll(items);
    }

    /** Read immutable persisted snapshots, including older FIN V8 rows. */
    public List<com.bluemoon.fin.dto.ParkingChargeLineResponse> readItems(HouseholdCharge charge) {
        if (charge.getCalculationMethod() != com.bluemoon.fin.entity.CalculationMethod.PER_VEHICLE)
            return List.of();
        if (charge.getId() == null)
            return com.bluemoon.fin.dto.ParkingChargeLineResponse.from(charge.getParkingItems());
        return com.bluemoon.fin.dto.ParkingChargeLineResponse.fromStored(
                chargeItemRepository.findByChargeIdOrderByPlateNumberAsc(charge.getId()));
    }

    /** "PRK_MOTORBIKE" → "MOTORBIKE"; "PRK" hoặc mã khác → null (mọi loại xe). */
    static String vehicleTypeOf(String feeTypeCode) {
        if (feeTypeCode == null) return null;
        String c = feeTypeCode.trim().toUpperCase(Locale.ROOT);
        return c.startsWith(PREFIX) && c.length() > PREFIX.length() ? c.substring(PREFIX.length()) : null;
    }
}
