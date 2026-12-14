package com.bluemoon.fin.dto;

import com.bluemoon.fin.entity.ParkingChargeItem;
import com.bluemoon.fin.entity.ChargeItem;
import java.util.Comparator;
import java.math.BigDecimal;
import java.util.List;

public record ParkingChargeLineResponse(Long vehicleId, Long registrationId, String plateNumber,
        String vehicleTypeCode, Long feePolicyId, BigDecimal unitPriceSnapshot, BigDecimal amountDue) {
    public static List<ParkingChargeLineResponse> from(List<ParkingChargeItem> items) {
        if (items == null) return List.of();
        return items.stream().map(i -> new ParkingChargeLineResponse(i.getVehicleId(),
                i.getRegistrationId(), i.getPlateNumber(), i.getVehicleTypeCode(),
                i.getFeePolicyId(), i.getUnitPriceSnapshot(), i.getAmountDue())).toList();
    }
    public static List<ParkingChargeLineResponse> fromStored(List<ChargeItem> items) {
        if (items == null) return List.of();
        return items.stream().map(i -> new ParkingChargeLineResponse(i.getVehicleId(),
                i.getRegistrationId(), i.getPlateNumber(), i.getVehicleTypeCode(),
                i.getFeePolicyId(), i.getUnitPriceSnapshot(), i.getAmount()))
                .sorted(Comparator.comparing(ParkingChargeLineResponse::vehicleId,
                        Comparator.nullsLast(Comparator.naturalOrder()))).toList();
    }
}
