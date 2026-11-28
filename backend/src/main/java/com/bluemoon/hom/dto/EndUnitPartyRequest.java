package com.bluemoon.hom.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
public class EndUnitPartyRequest {

    @NotNull(message = "Ngày kết thúc hiệu lực không được để trống")
    private LocalDate validTo;
}
