package com.bluemoon.fin.dto;

import com.bluemoon.fin.entity.ApplicableUnitType;
import com.bluemoon.fin.entity.BillingCycle;
import com.bluemoon.fin.entity.CalculationMethod;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Yêu cầu tạo mới Chính sách tính phí – UC-FIN-002 (WBS 3.2.2).
 */
@Getter
@Setter
public class FeePolicyCreateRequest {

    @NotNull(message = "Loại khoản thu (feeTypeId) không được để trống")
    private Long feeTypeId;

    @NotNull(message = "Phương thức tính phí không được để trống")
    private CalculationMethod calculationMethod;

    @NotNull(message = "Đơn giá không được để trống")
    @DecimalMin(value = "0.00", message = "Đơn giá phải lớn hơn hoặc bằng 0")
    @Digits(integer = 13, fraction = 2, message = "Đơn giá kiểu DECIMAL(15,2), tối đa 2 chữ số thập phân")
    private BigDecimal unitPrice;

    @NotNull(message = "Chu kỳ tính phí không được để trống")
    private BillingCycle billingCycle;

    /** Không bắt buộc; để null nếu áp dụng cho toàn bộ loại Unit. */
    private ApplicableUnitType unitType;

    private com.bluemoon.fin.entity.ParkingVehicleType vehicleTypeCode;

    @NotNull(message = "Ngày bắt đầu hiệu lực không được để trống")
    private LocalDate effectiveFrom;

    private LocalDate effectiveTo;

    @Size(max = 300, message = "Ghi chú tối đa 300 ký tự")
    private String note;
}
