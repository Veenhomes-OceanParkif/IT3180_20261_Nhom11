package com.bluemoon.hom.dto;

import com.bluemoon.hom.entity.Gender;
import com.bluemoon.hom.entity.ResidenceType;
import com.bluemoon.hom.entity.ResidentLifecycleStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;

@Getter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ResidentResponse {

    private final Long id;
    private final String fullName;
    private final LocalDate dateOfBirth;
    private final Gender gender;
    /** Với ACCOUNTANT: chỉ hiển thị dạng ****1234. */
    private final String nationalId;
    private final String hometown;
    private final String occupation;
    private final String phone;
    private final String email;
    private final ResidentLifecycleStatus lifecycleStatus;

    private final Long membershipId;
    private final Long householdId;
    private final String householdCode;
    private final Long unitId;
    private final String unitCode;
    private final Integer floorNumber;
    private final String relationshipToHead;
    private final ResidenceType residenceType;
    private final LocalDate joinedOn;
    private final LocalDate leftOn;
    private final boolean head;
    /** Cảnh báo nghiệp vụ (ví dụ hộ tạm thiếu chủ hộ theo UC-HOM-004 LC1). */
    private final String warning;
}
