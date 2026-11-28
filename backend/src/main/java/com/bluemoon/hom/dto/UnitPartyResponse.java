package com.bluemoon.hom.dto;

import com.bluemoon.hom.entity.PartyRole;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;

@Getter
@Builder
public class UnitPartyResponse {

    private final Long id;
    private final Long unitId;
    private final PartyRole partyRole;
    private final String fullName;
    private final String nationalId;
    private final String phone;
    private final String email;
    private final LocalDate validFrom;
    private final LocalDate validTo;
    private final boolean active;
}
