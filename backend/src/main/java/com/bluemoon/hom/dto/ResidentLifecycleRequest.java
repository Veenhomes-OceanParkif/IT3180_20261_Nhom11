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

    /** Chủ hộ mới để bàn giao đồng thời nếu nhân khẩu rời hộ là chủ hộ hiện tại. */
    private Long newHeadResidentId;

    /** Cán bộ xác nhận cho phép hộ tạm ở trạng thái 'thiếu chủ hộ' khi chủ hộ rời hộ chưa có người thay (UC-HOM-004 LC1). */
    private boolean confirmWithoutNewHead;
}
