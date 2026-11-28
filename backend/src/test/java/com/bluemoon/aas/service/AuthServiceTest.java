package com.bluemoon.aas.service;

import com.bluemoon.aas.dto.LoginRequest;
import com.bluemoon.aas.dto.LoginResponse;
import com.bluemoon.aas.entity.UserAccount;
import com.bluemoon.aas.entity.UserRole;
import com.bluemoon.aas.entity.UserStatus;
import com.bluemoon.aas.repository.UserAccountRepository;
import com.bluemoon.aas.security.JwtTokenProvider;
import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.exception.BlueMoonException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit Test – AuthService
 * US-AAS-001-AC01, AC02, AC03, AC05, AC06
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("AuthService Unit Tests – UC-AAS-001")
class AuthServiceTest {

    @Mock private UserAccountRepository userAccountRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtTokenProvider jwtTokenProvider;
    @Mock private AuditLogger auditLogger;

    @InjectMocks
    private AuthService authService;

    private UserAccount activeAdmin;
    private LoginRequest loginRequest;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(authService, "maxFailedAttempts", 5);
        ReflectionTestUtils.setField(authService, "lockoutDurationMinutes", 15);

        activeAdmin = UserAccount.builder()
                .id(1L)
                .username("admin")
                .passwordHash("$2a$12$hashed")
                .fullName("Quản trị viên")
                .role(UserRole.ADMIN)
                .status(UserStatus.ACTIVE)
                .mustChangePassword(false)
                .failedLoginCount(0)
                .build();

        loginRequest = new LoginRequest();
        loginRequest.setUsername("admin");
        loginRequest.setPassword("Admin@12345");
    }

    // ===== US-AAS-001-AC01: Đăng nhập đúng =====

    @Test
    @DisplayName("AC01 – Đăng nhập đúng thông tin → nhận JWT, cập nhật lastLoginAt, ghi Audit LOGIN")
    void login_success_returnsJwtAndAuditLog() {
        when(userAccountRepository.findByUsername("admin")).thenReturn(Optional.of(activeAdmin));
        when(passwordEncoder.matches("Admin@12345", "$2a$12$hashed")).thenReturn(true);
        when(userAccountRepository.save(any())).thenReturn(activeAdmin);
        when(jwtTokenProvider.generateToken(anyLong(), anyString(), anyString(), anyBoolean()))
                .thenReturn("test.jwt.token");
        when(jwtTokenProvider.getExpirationMs()).thenReturn(86400000L);

        LoginResponse response = authService.login(loginRequest, "127.0.0.1");

        assertThat(response).isNotNull();
        assertThat(response.getAccessToken()).isEqualTo("test.jwt.token");
        assertThat(response.getTokenType()).isEqualTo("Bearer");
        assertThat(response.getUser().getUsername()).isEqualTo("admin");

        // Xác nhận lastLoginAt được cập nhật
        verify(userAccountRepository).save(argThat(u -> u.getLastLoginAt() != null));

        // Xác nhận Audit LOGIN được ghi
        verify(auditLogger).log(argThat(req -> "LOGIN".equals(req.getActionType())));
    }

    // ===== US-AAS-001-AC02: Khóa tạm 15 phút sau 5 lần sai =====

    @Test
    @DisplayName("AC02 – Sai mật khẩu 5 lần liên tiếp → tài khoản bị LOCKED 15 phút")
    void login_wrongPassword5Times_accountLocked() {
        activeAdmin.setFailedLoginCount(4); // Lần thứ 5 sẽ lock

        when(userAccountRepository.findByUsername("admin")).thenReturn(Optional.of(activeAdmin));
        when(passwordEncoder.matches(anyString(), anyString())).thenReturn(false);
        when(userAccountRepository.save(any())).thenReturn(activeAdmin);

        BlueMoonException ex = catchThrowableOfType(
                () -> authService.login(loginRequest, "127.0.0.1"),
                BlueMoonException.class);

        assertThat(ex.getStatus()).isEqualTo(HttpStatus.LOCKED);
        assertThat(ex.getMessageVi()).contains("bị khóa tạm thời");
        assertThat(activeAdmin.getStatus()).isEqualTo(UserStatus.LOCKED);
        assertThat(activeAdmin.getLockedUntil()).isAfter(LocalDateTime.now());
    }

    @Test
    @DisplayName("AC02 – Tài khoản LOCKED chưa hết hạn → từ chối ngay, không kiểm tra mật khẩu, ghi LOGIN_FAILED")
    void login_lockedAccountNotExpired_reject() {
        activeAdmin.setStatus(UserStatus.LOCKED);
        activeAdmin.setLockedUntil(LocalDateTime.now().plusMinutes(10));

        when(userAccountRepository.findByUsername("admin")).thenReturn(Optional.of(activeAdmin));

        BlueMoonException ex = catchThrowableOfType(
                () -> authService.login(loginRequest, "127.0.0.1"),
                BlueMoonException.class);

        assertThat(ex.getStatus()).isEqualTo(HttpStatus.LOCKED);
        assertThat(ex.getMessageVi()).contains("bị khóa tạm thời");

        // Không được kiểm tra mật khẩu
        verify(passwordEncoder, never()).matches(anyString(), anyString());

        // Ghi Audit LOGIN_FAILED
        verify(auditLogger).log(argThat(req -> "LOGIN_FAILED".equals(req.getActionType())));
    }

    @Test
    @DisplayName("AC02 – Tài khoản LOCKED hết hạn → tự động mở khóa, kiểm tra mật khẩu tiếp tục")
    void login_lockExpired_autoUnlock() {
        activeAdmin.setStatus(UserStatus.LOCKED);
        activeAdmin.setLockedUntil(LocalDateTime.now().minusMinutes(1)); // Đã hết hạn
        activeAdmin.setFailedLoginCount(5);

        when(userAccountRepository.findByUsername("admin")).thenReturn(Optional.of(activeAdmin));
        when(passwordEncoder.matches("Admin@12345", "$2a$12$hashed")).thenReturn(true);
        when(userAccountRepository.save(any())).thenReturn(activeAdmin);
        when(jwtTokenProvider.generateToken(anyLong(), anyString(), anyString(), anyBoolean()))
                .thenReturn("test.jwt.token");
        when(jwtTokenProvider.getExpirationMs()).thenReturn(86400000L);

        LoginResponse response = authService.login(loginRequest, "127.0.0.1");

        assertThat(response).isNotNull();
        assertThat(activeAdmin.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(activeAdmin.getFailedLoginCount()).isEqualTo(0);
    }

    // ===== US-AAS-001-AC03: Mật khẩu BCrypt =====

    @Test
    @DisplayName("AC03 – Tài khoản không tồn tại → 401, thông báo chung, không lộ lý do")
    void login_userNotFound_returns401WithGenericMessage() {
        when(userAccountRepository.findByUsername("nonexistent")).thenReturn(Optional.empty());

        loginRequest.setUsername("nonexistent");
        BlueMoonException ex = catchThrowableOfType(
                () -> authService.login(loginRequest, "127.0.0.1"),
                BlueMoonException.class);

        assertThat(ex.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(ex.getMessageVi()).isEqualTo("Tên đăng nhập hoặc mật khẩu không đúng");
        verify(auditLogger).log(argThat(req -> "LOGIN_FAILED".equals(req.getActionType())));
    }

    // ===== US-AAS-001-AC05: Thông báo tiếng Việt =====

    @Test
    @DisplayName("AC05 – Tài khoản DISABLED → 403 với thông báo tiếng Việt rõ ràng")
    void login_disabledAccount_returns403() {
        activeAdmin.setStatus(UserStatus.DISABLED);

        when(userAccountRepository.findByUsername("admin")).thenReturn(Optional.of(activeAdmin));

        BlueMoonException ex = catchThrowableOfType(
                () -> authService.login(loginRequest, "127.0.0.1"),
                BlueMoonException.class);

        assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(ex.getMessageVi()).contains("vô hiệu hóa").contains("quản trị viên");

        // Không được kiểm tra mật khẩu khi DISABLED
        verify(passwordEncoder, never()).matches(anyString(), anyString());
    }

    @Test
    @DisplayName("AC05 – Sai mật khẩu → 401, không lộ lý do, tăng failed_login_count")
    void login_wrongPassword_returns401AndIncrementsFailCount() {
        when(userAccountRepository.findByUsername("admin")).thenReturn(Optional.of(activeAdmin));
        when(passwordEncoder.matches("Admin@12345", "$2a$12$hashed")).thenReturn(false);
        when(userAccountRepository.save(any())).thenReturn(activeAdmin);

        BlueMoonException ex = catchThrowableOfType(
                () -> authService.login(loginRequest, "127.0.0.1"),
                BlueMoonException.class);

        assertThat(ex.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(ex.getMessageVi()).isEqualTo("Tên đăng nhập hoặc mật khẩu không đúng");
        assertThat(activeAdmin.getFailedLoginCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("Reset failedLoginCount về 0 sau đăng nhập thành công")
    void login_success_resetsFailedLoginCount() {
        activeAdmin.setFailedLoginCount(3);

        when(userAccountRepository.findByUsername("admin")).thenReturn(Optional.of(activeAdmin));
        when(passwordEncoder.matches("Admin@12345", "$2a$12$hashed")).thenReturn(true);
        when(userAccountRepository.save(any())).thenReturn(activeAdmin);
        when(jwtTokenProvider.generateToken(anyLong(), anyString(), anyString(), anyBoolean()))
                .thenReturn("test.jwt.token");
        when(jwtTokenProvider.getExpirationMs()).thenReturn(86400000L);

        authService.login(loginRequest, "127.0.0.1");

        assertThat(activeAdmin.getFailedLoginCount()).isEqualTo(0);
        assertThat(activeAdmin.getLockedUntil()).isNull();
    }
}
