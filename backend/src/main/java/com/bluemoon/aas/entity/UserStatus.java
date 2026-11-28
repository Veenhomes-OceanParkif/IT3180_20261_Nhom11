package com.bluemoon.aas.entity;

/**
 * Trạng thái tài khoản – FR-AAS-007
 */
public enum UserStatus {
    /** Tài khoản đang hoạt động bình thường */
    ACTIVE,
    /** Khóa tạm thời do sai mật khẩu nhiều lần (BR-AAS-003) */
    LOCKED,
    /** Vô hiệu hóa vĩnh viễn bởi ADMIN (FR-AAS-007) */
    DISABLED
}
