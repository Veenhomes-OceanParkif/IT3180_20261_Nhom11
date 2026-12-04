package com.bluemoon.hom.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

/** Thành viên của hộ tại một khoảng thời gian (leftOn == null ⇒ đang ở hộ). */
@Entity
@Table(name = "household_memberships")
@Getter
@Setter
@NoArgsConstructor
public class HouseholdMembership {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "household_id", nullable = false)
    private Long householdId;

    @Column(name = "resident_id", nullable = false)
    private Long residentId;

    @Column(name = "relationship_to_head", nullable = false, length = 50)
    private String relationshipToHead;

    @Enumerated(EnumType.STRING)
    @Column(name = "residence_type", nullable = false, length = 30)
    private ResidenceType residenceType = ResidenceType.PERMANENT_RESIDENCE;

    @Column(name = "joined_on", nullable = false)
    private LocalDate joinedOn;

    @Column(name = "left_on")
    private LocalDate leftOn;
}
