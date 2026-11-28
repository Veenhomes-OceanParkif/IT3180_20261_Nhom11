package com.bluemoon.aas.security;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * Principal chứa thông tin người dùng đã xác thực trong SecurityContext
 */
@Getter
@AllArgsConstructor
public class BlueMoonPrincipal {
    private final Long id;
    private final String username;
    private final String role;
    private final boolean mustChangePassword;
}
