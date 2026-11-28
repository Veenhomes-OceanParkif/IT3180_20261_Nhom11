package com.bluemoon.hom.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

/** Tạm vắng (> 3 tháng, bắt buộc lý do, BR-HOM-011). */
@Entity
@Table(name = "temporary_absences")
@Getter
@Setter
@NoArgsConstructor
public class TemporaryAbsence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "membership_id", nullable = false)
    private Long membershipId;

    @Column(name = "reason", nullable = false, length = 255)
    private String reason;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "expected_end_date", nullable = false)
    private LocalDate expectedEndDate;

    @Column(name = "actual_end_date")
    private LocalDate actualEndDate;
}
