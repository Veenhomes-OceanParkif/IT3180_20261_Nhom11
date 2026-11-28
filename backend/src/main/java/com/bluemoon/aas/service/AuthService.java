package com.bluemoon.aas.service;

import com.bluemoon.aas.dto.*;
import com.bluemoon.aas.entity.UserAccount;
import com.bluemoon.aas.entity.UserRole;
import com.bluemoon.aas.entity.UserStatus;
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
import java.time.format.DateTimeFormatter;
import java.util.Optional;

/**
 * Service xác thực & quản lý phiên đăng nhập
 * UC-AAS-001, UC-AAS-002 (WBS 2.1.1)
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final AuditLogger auditLogger;

    @Value("${app.security.max-failed-login-attempts:5}")
    private int maxFailedAttempts;

    @Value("${app.security.lockout-duration-minutes:15}")
    private int lockoutDurationMinutes;

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * Đăng nhập – UC-AAS-001
     * Triển khai đầy đủ các luồng thay thế và khóa tạm 15 phút
     */
    @Transactional(noRollbackFor = BlueMoonException.class)
    public LoginResponse login(LoginRequest request, String clientIp) {
        String username = request.getUsername();

        Optional<UserAccount> userOpt = userAccountRepository.findByUsername(username);

        // Tài khoản không tồn tại → 401 chung (không lộ lý do)
        if (userOpt.isEmpty()) {
            logFailedLogin(null, username, null, clientIp, "Tài khoản không tồn tại");
            throw BlueMoonException.unauthorized("Tên đăng nhập hoặc mật khẩu không đúng");
        }

        UserAccount user = userOpt.get();

        // Kiểm tra DISABLED
        if (user.getStatus() == UserStatus.DISABLED) {
            logFailedLogin(user.getId(), username, user.getRole().name(), clientIp,
                    "Tài khoản bị vô hiệu hóa");
            throw new BlueMoonException(
                    org.springframework.http.HttpStatus.FORBIDDEN,
                    "Tài khoản đã bị vô hiệu hóa. Vui lòng liên hệ quản trị viên hệ thống.");
        }

        // Kiểm tra LOCKED
        if (user.getStatus() == UserStatus.LOCKED) {
            if (LocalDateTime.now().isBefore(user.getLockedUntil())) {
                // Vẫn còn trong thời gian khóa
                logFailedLogin(user.getId(), username, user.getRole().name(), clientIp,
                        "Tài khoản đang bị khóa tạm thời");
                throw new BlueMoonException(
                        org.springframework.http.HttpStatus.LOCKED,
                        "Tài khoản đang bị khóa tạm thời do nhập sai mật khẩu nhiều lần. " +
                        "Khóa hết hạn lúc: " + user.getLockedUntil().format(FORMATTER) +
                        ". Vui lòng liên hệ quản trị viên để mở khóa sớm hơn.");
            } else {
                // Hết thời gian khóa → tự động mở khóa
                user.setStatus(UserStatus.ACTIVE);
                user.setFailedLoginCount(0);
                user.setLockedUntil(null);
                log.info("[Auth] Tự động mở khóa tài khoản hết hạn: username={}", username);
            }
        }

        // So khớp mật khẩu
        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            int newFailCount = user.getFailedLoginCount() + 1;
            user.setFailedLoginCount(newFailCount);

            if (newFailCount >= maxFailedAttempts) {
                user.setStatus(UserStatus.LOCKED);
                user.setLockedUntil(LocalDateTime.now().plusMinutes(lockoutDurationMinutes));
                userAccountRepository.save(user);
                logFailedLogin(user.getId(), username, user.getRole().name(), clientIp,
                        "Sai mật khẩu lần " + newFailCount + " – tài khoản bị khóa " + lockoutDurationMinutes + " phút");
                throw new BlueMoonException(
                        org.springframework.http.HttpStatus.LOCKED,
                        "Sai mật khẩu " + maxFailedAttempts + " lần liên tiếp. " +
                        "Tài khoản bị khóa tạm thời " + lockoutDurationMinutes + " phút. " +
                        "Vui lòng liên hệ quản trị viên để mở khóa sớm hơn.");
            } else {
                userAccountRepository.save(user);
                logFailedLogin(user.getId(), username, user.getRole().name(), clientIp,
                        "Sai mật khẩu lần " + newFailCount);
                throw BlueMoonException.unauthorized("Tên đăng nhập hoặc mật khẩu không đúng");
            }
        }

        // Đăng nhập thành công
        user.setFailedLoginCount(0);
        user.setLockedUntil(null);
        user.setLastLoginAt(LocalDateTime.now());
        userAccountRepository.save(user);

        // Ghi audit LOGIN
        auditLogger.log(AuditLogRequest.builder()
                .actorId(user.getId())
                .actorUsername(username)
                .actorRole(user.getRole().name())
                .actionType(AuditActionType.LOGIN)
                .targetType(AuditTargetType.SYSTEM)
                .details("Đăng nhập thành công")
                .clientIp(clientIp)
                .build());

        // Phát hành JWT
        String token = jwtTokenProvider.generateToken(
                user.getId(), user.getUsername(), user.getRole().name(), user.isMustChangePassword());

        return LoginResponse.builder()
                .accessToken(token)
                .tokenType("Bearer")
                .expiresIn(jwtTokenProvider.getExpirationMs() / 1000)
                .user(LoginResponse.UserInfo.builder()
                        .id(user.getId())
                        .username(user.getUsername())
                        .fullName(user.getFullName())
                        .role(user.getRole().name())
                        .status(user.getStatus().name())
                        .mustChangePassword(user.isMustChangePassword())
                        .lastLoginAt(user.getLastLoginAt() != null ? user.getLastLoginAt().format(FORMATTER) : null)
                        .build())
                .build();
    }

    /**
     * Đăng xuất – UC-AAS-001 LC2
     */
    public void logout(Long userId, String username, String role, String clientIp) {
        auditLogger.log(AuditLogRequest.builder()
                .actorId(userId)
                .actorUsername(username)
                .actorRole(role)
                .actionType(AuditActionType.LOGOUT)
                .targetType(AuditTargetType.SYSTEM)
                .details("Đăng xuất thành công")
                .clientIp(clientIp)
                .build());
    }

    // ---- Helper ----

    private void logFailedLogin(Long actorId, String username, String role, String clientIp, String details) {
        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(username != null ? username : "UNKNOWN")
                .actorRole(role)
                .actionType(AuditActionType.LOGIN_FAILED)
                .targetType(AuditTargetType.SYSTEM)
                .details(details)
                .clientIp(clientIp)
                .build());
    }
}
