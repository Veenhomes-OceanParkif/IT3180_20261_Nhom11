package com.bluemoon.prk.dto;

import com.bluemoon.prk.entity.VehicleStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/**
 * EN: Input for a vehicle status change.
 * VI: Dữ liệu đầu vào để thay đổi trạng thái phương tiện.
 */
@Getter
@Setter
@NoArgsConstructor
public class VehicleStatusChangeRequest {

    // EN: Used to reject updates based on outdated client data.
    // VI: Dùng để từ chối cập nhật dựa trên dữ liệu cũ của client.
    @NotNull(message = "Thiếu phiên bản dữ liệu phương tiện")
    @PositiveOrZero(message = "Phiên bản dữ liệu không được âm")
    private Long version;

    // EN: Requested status; the service validates allowed transitions.
    //     Activation must not bypass registration approval.
    // VI: Trạng thái yêu cầu; service kiểm tra chuyển trạng thái hợp lệ.
    //     Kích hoạt xe không được bỏ qua bước phê duyệt đăng ký.
    @NotNull(message = "Vui lòng chọn trạng thái phương tiện")
    private VehicleStatus status;

    // EN: Business-effective date, separate from the recording timestamp.
    //     The service validates backdated and future-dated changes.
    // VI: Ngày hiệu lực nghiệp vụ, khác thời điểm ghi nhận.
    //     Service kiểm tra thay đổi hồi tố và thay đổi trong tương lai.
    @NotNull(message = "Vui lòng nhập ngày hiệu lực")
    private LocalDate effectiveOn;

    // EN: Optional explanation for a vehicle status change.
    // VI: Giải thích tùy chọn khi thay đổi trạng thái phương tiện.
    @Size(max = 500, message = "Lý do không được vượt quá 500 ký tự")
    private String reason;
}