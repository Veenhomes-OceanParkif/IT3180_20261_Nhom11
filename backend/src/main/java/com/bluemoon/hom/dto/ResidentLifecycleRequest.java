package com.bluemoon.hom.dto;

import com.bluemoon.hom.entity.ResidentLifecycleStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
public class ResidentLifecycleRequest {

    @NotNull(message = "Trạng thái đích không được để trống")
    private ResidentLifecycleStatus targetStatus;

    @NotNull(message = "Ngày hiệu lực không được để trống")
    private LocalDate effectiveDate;

    @Size(max = 255)
    private String reason;

    /** Bắt buộc nếu nhân khẩu là chủ hộ hiện tại và hộ vẫn còn thành viên ACTIVE khác. */
    private Long newHeadResidentId;
}
