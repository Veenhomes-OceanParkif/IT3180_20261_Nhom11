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

    @NotNull(message = "Chủ hộ mới không được để trống")
    private Long newHeadResidentId;

    @NotNull(message = "Ngày hiệu lực không được để trống")
    private LocalDate effectiveDate;

    @Size(max = 255, message = "Lý do tối đa 255 ký tự")
    private String reason;

    /** Tùy chọn: cập nhật quan hệ với chủ hộ mới cho các thành viên khác (residentId -> relationshipToHead). */
    private Map<Long, String> memberRelationships;
}
