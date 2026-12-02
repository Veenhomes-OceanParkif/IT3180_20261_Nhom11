package com.bluemoon.prk.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

/**
 * EN: Common database fields for mutable PRK entities.
 * VI: Các trường CSDL dùng chung cho thực thể PRK có thể cập nhật.
 */
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
public abstract class PrkBaseEntity {

    // EN: Database-generated primary key.
    // VI: Khóa chính do CSDL tự sinh.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // EN: Detect conflicting updates to the same record.
    // VI: Phát hiện các cập nhật xung đột trên cùng một bản ghi.
    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    // EN: Automatically set when the record is created.
    // VI: Tự động ghi nhận khi tạo bản ghi.
    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // EN: Automatically updated when the record changes.
    // VI: Tự động cập nhật khi bản ghi thay đổi.
    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}