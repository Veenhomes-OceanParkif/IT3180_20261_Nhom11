package com.bluemoon.hom.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

/** Lịch sử chủ hộ (UC-HOM-004). toDate == null ⇒ chủ hộ hiện hành (BR-HOM-005). */
@Entity
@Table(name = "household_head_assignments")
@Getter
@Setter
@NoArgsConstructor
public class HouseholdHeadAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "household_id", nullable = false)
    private Long householdId;

    @Column(name = "resident_id", nullable = false)
    private Long residentId;

    @Column(name = "from_date", nullable = false)
    private LocalDate fromDate;

    @Column(name = "to_date")
    private LocalDate toDate;

    @Column(name = "changed_by", nullable = false, length = 50)
    private String changedBy;

    @Column(name = "reason", length = 255)
    private String reason;
}
