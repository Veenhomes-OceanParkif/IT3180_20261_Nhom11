package com.bluemoon.aas.service;

import com.bluemoon.aas.dto.*;
import com.bluemoon.aas.entity.UserAccount;
import com.bluemoon.aas.repository.UserAccountRepository;
import com.bluemoon.aas.security.JwtTokenProvider;
import com.bluemoon.common.audit.AuditActionType;
import com.bluemoon.common.audit.AuditLogRequest;
import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.audit.AuditTargetType;
import com.bluemoon.common.exception.BlueMoonException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Service quản lý thông tin cá nhân & đổi mật khẩu
 * UC-AAS-002, FR-AAS-003, FR-AAS-004, FR-AAS-010 (WBS 2.1.1)
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ProfileService {

    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final AuditLogger auditLogger;

    @Value("${app.security.max-failed-login-attempts:5}")
    private int maxFailedAttempts;

    @Value("${app.security.lockout-duration-minutes:15}")
    private int lockoutDurationMinutes;

    /**
     * Xem thông tin cá nhân – GET /api/v1/me
     */
    public UserProfileResponse getProfile(Long userId) {
        UserAccount user = findUserById(userId);
        return toProfileResponse(user);
    }

    /**
     * Cập nhật thông tin cá nhân – PUT /api/v1/me
     * Không cho sửa username, role, status
     */
    @Transactional
    public UserProfileResponse updateProfile(Long userId, String username, String role,
                                             UpdateProfileRequest request, String clientIp) {
        UserAccount user = findUserById(userId);

        if (request.getFullName() != null) user.setFullName(request.getFullName());
        // null = xóa, "" = xóa, có giá trị = cập nhật
        if (request.getPhone() != null) {
            user.setPhone(request.getPhone().isBlank() ? null : request.getPhone());
        }
        if (request.getEmail() != null) {
            user.setEmail(request.getEmail().isBlank() ? null : request.getEmail());
        }

        userAccountRepository.save(user);

        auditLogger.log(AuditLogRequest.builder()
                .actorId(userId)
                .actorUsername(username)
                .actorRole(role)
                .actionType(AuditActionType.ACCOUNT_UPDATED)
                .targetType(AuditTargetType.USER_ACCOUNT)
                .targetId(String.valueOf(userId))
                .details("Cập nhật thông tin cá nhân: fullName, phone, email")
                .clientIp(clientIp)
                .build());

        return toProfileResponse(user);
    }

    /**
     * Đổi mật khẩu – POST /api/v1/me/change-password
     * UC-AAS-002, FR-AAS-003, FR-AAS-004
     * Áp dụng chính sách khóa 5 lần sai như UC-AAS-001
     */
    @Transactional(noRollbackFor = BlueMoonException.class)
    public LoginResponse changePassword(Long userId, String username, String role,
                                        ChangePasswordRequest request, String clientIp) {
        UserAccount user = findUserById(userId);

        // Kiểm tra newPassword != currentPassword
        if (request.getNewPassword().equals(request.getCurrentPassword())) {
            throw BlueMoonException.badRequest("Mật khẩu mới phải khác mật khẩu hiện tại");
        }

        // Kiểm tra confirmNewPassword khớp newPassword
        if (!request.getNewPassword().equals(request.getConfirmNewPassword())) {
            throw BlueMoonException.badRequest("Xác nhận mật khẩu mới không khớp");
        }

        // Kiểm tra currentPassword (SRS UC-AAS-002 luồng thay thế 4.1)
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            int newFailCount = user.getFailedLoginCount() + 1;
            user.setFailedLoginCount(newFailCount);

            if (newFailCount >= maxFailedAttempts) {
                user.setStatus(com.bluemoon.aas.entity.UserStatus.LOCKED);
                user.setLockedUntil(LocalDateTime.now().plusMinutes(lockoutDurationMinutes));
                userAccountRepository.save(user);
                throw new BlueMoonException(
                        org.springframework.http.HttpStatus.LOCKED,
                        "Nhập sai mật khẩu " + maxFailedAttempts + " lần. Tài khoản bị khóa tạm thời " +
                        lockoutDurationMinutes + " phút. Vui lòng liên hệ quản trị viên.");
            }

            userAccountRepository.save(user);
            throw BlueMoonException.badRequest(
                    "Mật khẩu hiện tại không đúng. Còn " + (maxFailedAttempts - newFailCount) +
                    " lần thử trước khi tài khoản bị khóa.");
        }

        // Thành công – băm mật khẩu mới
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        user.setMustChangePassword(false);
        user.setFailedLoginCount(0);
        user.setLockedUntil(null);
        userAccountRepository.save(user);

        // Ghi audit
        auditLogger.log(AuditLogRequest.builder()
                .actorId(userId)
                .actorUsername(username)
                .actorRole(role)
                .actionType(AuditActionType.PASSWORD_CHANGED)
                .targetType(AuditTargetType.USER_ACCOUNT)
                .targetId(String.valueOf(userId))
                .details("Đổi mật khẩu thành công")
                .clientIp(clientIp)
                .build());

        // Cấp JWT mới với mustChangePassword = false
        String newToken = jwtTokenProvider.generateToken(
                user.getId(), user.getUsername(), user.getRole().name(), false);

        return LoginResponse.builder()
                .accessToken(newToken)
                .tokenType("Bearer")
                .expiresIn(jwtTokenProvider.getExpirationMs() / 1000)
                .user(LoginResponse.UserInfo.builder()
                        .id(user.getId())
                        .username(user.getUsername())
                        .fullName(user.getFullName())
                        .role(user.getRole().name())
                        .status(user.getStatus().name())
                        .mustChangePassword(false)
                        .build())
                .build();
    }

    // ---- Helpers ----

    private UserAccount findUserById(Long userId) {
        return userAccountRepository.findById(userId)
                .orElseThrow(() -> BlueMoonException.notFound("Không tìm thấy tài khoản"));
    }

    private UserProfileResponse toProfileResponse(UserAccount user) {
        return UserProfileResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .fullName(user.getFullName())
                .role(user.getRole().name())
                .phone(user.getPhone())
                .email(user.getEmail())
                .status(user.getStatus().name())
                .mustChangePassword(user.isMustChangePassword())
                .lastLoginAt(user.getLastLoginAt())
                .employeeId(user.getEmployeeId())
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                .build();
    }
}
