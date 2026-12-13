package com.bluemoon.fin.service;

import com.bluemoon.common.integration.BillableVehicleProvider;
import com.bluemoon.common.integration.BillableVehicleProvider.BillableVehicle;
import com.bluemoon.fin.entity.ChargeItem;
import com.bluemoon.fin.entity.FeeType;
import com.bluemoon.fin.entity.HouseholdCharge;
import com.bluemoon.fin.repository.ChargeItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Hỗ trợ khoản thu PER_VEHICLE (phí gửi xe, UC-FIN-004 LC1): lấy xe đủ điều kiện từ PRK qua
 * {@link BillableVehicleProvider} và tạo các dòng chi tiết theo từng biển số.
 *
 * <p>Quy ước chọn loại xe theo mã khoản thu (vì mỗi Fee Policy chỉ có một đơn giá):
 * mã {@code PRK} áp dụng cho mọi loại xe; mã {@code PRK_<LOẠI XE>} (ví dụ {@code PRK_MOTORBIKE},
 * {@code PRK_CAR}) chỉ tính xe thuộc loại đó. Nhờ vậy xe máy 70.000 đ và ô tô 1.200.000 đ (BR-PRK-006)
 * được cấu hình bằng hai loại khoản thu, mỗi loại một Fee Policy.</p>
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

    /** Tạo dòng chi tiết theo biển số cho charge vừa lưu. */
    public List<ChargeItem> saveItems(HouseholdCharge charge, FeeType feeType, LocalDate cutoff) {
        BigDecimal price = charge.getUnitPriceSnapshot().setScale(2, RoundingMode.HALF_UP);
        List<ChargeItem> items = new ArrayList<>();
        for (BillableVehicle v : vehiclesFor(feeType, charge.getUnitId(), cutoff)) {
            items.add(ChargeItem.builder()
                    .chargeId(charge.getId())
                    .vehicleId(v.vehicleId())
                    .registrationId(v.registrationId())
                    .plateNumber(v.plateNumber())
                    .vehicleTypeCode(v.vehicleTypeCode())
                    .unitPriceSnapshot(price)
                    .amount(price)
                    .build());
        }
        return items.isEmpty() ? items : chargeItemRepository.saveAll(items);
    }

    /** "PRK_MOTORBIKE" → "MOTORBIKE"; "PRK" hoặc mã khác → null (mọi loại xe). */
    static String vehicleTypeOf(String feeTypeCode) {
        if (feeTypeCode == null) return null;
        String c = feeTypeCode.trim().toUpperCase(Locale.ROOT);
        return c.startsWith(PREFIX) && c.length() > PREFIX.length() ? c.substring(PREFIX.length()) : null;
    }
}
