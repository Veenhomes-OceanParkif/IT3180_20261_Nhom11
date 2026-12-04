package com.bluemoon.hom.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.Map;

@Getter
@Setter
public class ChangeHeadRequest {

    /** Chủ hộ mới (bắt buộc khi đổi chủ hộ; có thể để trống nếu confirmWithoutNewHead = true theo UC-HOM-004 LC1). */
    private Long newHeadResidentId;

    @NotNull(message = "Ngày hiệu lực không được để trống")
    private LocalDate effectiveDate;

    @Size(max = 255, message = "Lý do tối đa 255 ký tự")
    private String reason;

    /** Cán bộ xác nhận kết thúc vai trò chủ hộ khi chưa có người thay, để hộ ở trạng thái 'thiếu chủ hộ' (UC-HOM-004 LC1). */
    private boolean confirmWithoutNewHead;

    /** Tùy chọn: cập nhật quan hệ với chủ hộ mới cho các thành viên khác (residentId -> relationshipToHead). */
    private Map<Long, String> memberRelationships;
}
