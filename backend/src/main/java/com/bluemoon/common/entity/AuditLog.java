package com.bluemoon.common.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Nhật ký kiểm toán bất biến – Append-only
 * FR-AAS-008, BR-AAS-006, NFR-AUD-001
 * Bảng: audit_logs (sẵn sàng cho UC-AAS-004 Sprint 2)
 */
@Entity
@Table(name = "audit_logs")
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** NULL khi login thất bại với username không tồn tại */
    @Column(name = "actor_id")
    private Long actorId;

    @Column(name = "actor_username", nullable = false, length = 50)
    private String actorUsername;

    @Column(name = "actor_role", length = 30)
    private String actorRole;

    @Column(name = "action_type", nullable = false, length = 50)
    private String actionType;

    @Column(name = "target_type", length = 50)
    private String targetType;

    @Column(name = "target_id", length = 100)
    private String targetId;

    /** Chi tiết thay đổi dạng JSON/text. KHÔNG ghi mật khẩu */
    @Column(name = "details", columnDefinition = "TEXT")
    private String details;

    @Column(name = "client_ip", length = 45)
    private String clientIp;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    // Không có setter – bảo đảm bất biến sau khi tạo
}
