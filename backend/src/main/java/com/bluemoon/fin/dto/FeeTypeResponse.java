package com.bluemoon.fin.dto;

import com.bluemoon.fin.entity.FeeCategory;
import com.bluemoon.fin.entity.FeeType;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class FeeTypeResponse {

    private Long id;
    private String code;
    private String name;
    private FeeCategory category;
    private boolean mandatory;
    private boolean active;
    private String description;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String notice;

    public static FeeTypeResponse from(FeeType ft, String notice) {
        return FeeTypeResponse.builder()
                .id(ft.getId())
                .code(ft.getCode())
                .name(ft.getName())
                .category(ft.getCategory())
                .mandatory(ft.isMandatory())
                .active(ft.isActive())
                .description(ft.getDescription())
                .createdAt(ft.getCreatedAt())
                .updatedAt(ft.getUpdatedAt())
                .notice(notice)
                .build();
    }
}
