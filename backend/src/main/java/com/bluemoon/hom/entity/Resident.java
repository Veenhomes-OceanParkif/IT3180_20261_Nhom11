package com.bluemoon.hom.entity;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Nhân khẩu (UC-HOM-005). Không xóa vật lý (BR-HOM-008). CCCD/CMND chỉ lưu dạng mã hóa + băm. */
@Entity
@Table(name = "residents")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
public class Resident {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Column(name = "date_of_birth", nullable = false)
    private LocalDate dateOfBirth;

    @Enumerated(EnumType.STRING)
    @Column(name = "gender", nullable = false, length = 10)
    private Gender gender;

    @Column(name = "national_id_enc", length = 128)
    private byte[] nationalIdEnc;

    @Column(name = "national_id_hash", unique = true, length = 64)
    private String nationalIdHash;

    @Column(name = "national_id_last4", length = 4)
    private String nationalIdLast4;

    @Column(name = "hometown", length = 150)
    private String hometown;

    @Column(name = "occupation", length = 100)
    private String occupation;

    @Column(name = "phone", length = 15)
    private String phone;

    @Column(name = "email", length = 150)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(name = "lifecycle_status", nullable = false, length = 20)
    private ResidentLifecycleStatus lifecycleStatus = ResidentLifecycleStatus.ACTIVE;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
