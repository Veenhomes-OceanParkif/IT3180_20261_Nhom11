package com.bluemoon.hrm.dto;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class CatalogResponse {
    private final Long id;
    private final String code;
    private final String name;
}