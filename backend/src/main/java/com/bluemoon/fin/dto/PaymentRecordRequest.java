package com.bluemoon.fin.dto;

import com.bluemoon.fin.entity.PaymentMethod;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentRecordRequest {

    @NotNull(message = "Nghĩa vụ thu không được để trống")
    private Long householdChargeId;

    @NotNull(message = "Số tiền thực nhận không được để trống")
    @DecimalMin(value = "0.01", message = "Số tiền thực nhận phải lớn hơn 0")
    @Digits(integer = 13, fraction = 2, message = "Số tiền thực nhận tối đa 2 chữ số thập phân")
    private BigDecimal amountReceived;

    @NotNull(message = "Phương thức thanh toán không được để trống")
    private PaymentMethod paymentMethod;

    /**
     * Thời điểm thu (mặc định thời điểm hiện tại nếu không truyền; không được ở tương lai).
     */
    private Instant paidAt;

    @Size(max = 120, message = "Tên người nộp tối đa 120 ký tự")
    private String payerName;

    /**
     * Mã giao dịch ngân hàng – bắt buộc và duy nhất khi paymentMethod = BANK_TRANSFER (FR-FIN-013).
     */
    @Size(max = 80, message = "Số tham chiếu tối đa 80 ký tự")
    private String referenceNo;

    @Size(max = 300, message = "Ghi chú tối đa 300 ký tự")
    private String note;

    /**
     * Xác nhận ghi nhận thanh toán vượt khi charge đã ở trạng thái PAID (UC-FIN-005 5.1).
     */
    @Builder.Default
    private boolean confirmOverpayment = false;
}
