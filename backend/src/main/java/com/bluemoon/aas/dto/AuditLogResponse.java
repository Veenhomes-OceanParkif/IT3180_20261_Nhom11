package com.bluemoon.aas.dto;

import com.bluemoon.common.entity.AuditLog;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * DTO phản hồi bản ghi Nhật ký thao tác – UC-AAS-004.
 */
@Getter
@Builder
public class AuditLogResponse {

    private Long id;
    private Long actorId;
    private String actorUsername;
    private String actorRole;
    private String actionType;
    private String targetType;
    private String targetId;
    private String details;
    private String clientIp;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    public static AuditLogResponse from(AuditLog log) {
        return AuditLogResponse.builder()
                .id(log.getId())
                .actorId(log.getActorId())
                .actorUsername(log.getActorUsername())
                .actorRole(log.getActorRole())
                .actionType(log.getActionType())
                .targetType(log.getTargetType())
                .targetId(log.getTargetId())
                .details(log.getDetails())
                .clientIp(log.getClientIp())
                .createdAt(log.getCreatedAt())
                .build();
    }
}
