package com.bluemoon.hom.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

/** Tạm trú (>= 30 ngày, BR-HOM-010). */
@Entity
@Table(name = "temporary_residences")
@Getter
@Setter
@NoArgsConstructor
public class TemporaryResidence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "membership_id", nullable = false)
    private Long membershipId;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(name = "note", length = 255)
    private String note;
}
