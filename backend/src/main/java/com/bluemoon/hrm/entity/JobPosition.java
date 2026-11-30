package com.bluemoon.hrm.entity;

import jakarta.persistence.*;
import lombok.*;

/** Danh mục chức danh (FR-HRM-004). Khác System Role của AAS. */
@Entity
@Table(name = "job_positions")
@Getter
@Setter
@NoArgsConstructor
public class JobPosition {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "code", nullable = false, unique = true, length = 30)
    private String code;

    @Column(name = "name", nullable = false, length = 100)
    private String name;
}