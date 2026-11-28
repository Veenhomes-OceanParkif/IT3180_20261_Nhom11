package com.bluemoon.aas.service;

import com.bluemoon.aas.dto.ChangePasswordRequest;
import com.bluemoon.aas.dto.LoginResponse;
import com.bluemoon.aas.dto.UpdateProfileRequest;
import com.bluemoon.aas.dto.UserProfileResponse;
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

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit Test – ProfileService
 * US-AAS-001-AC04 (đổi mật khẩu, xem/cập nhật thông tin cá nhân)
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ProfileService Unit Tests – UC-AAS-002")
class ProfileServiceTest {

    @Mock private UserAccountRepository userAccountRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtTokenProvider jwtTokenProvider;
    @Mock private AuditLogger auditLogger;

    @InjectMocks
    private ProfileService profileService;

    private UserAccount user;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(profileService, "maxFailedAttempts", 5);
        ReflectionTestUtils.setField(profileService, "lockoutDurationMinutes", 15);

        user = UserAccount.builder()
                .id(1L)
                .username("accountant1")
                .passwordHash("$2a$12$currentHash")
                .fullName("Kế toán Nguyễn Văn A")
                .role(UserRole.ACCOUNTANT)
                .status(UserStatus.ACTIVE)
                .mustChangePassword(true)
                .failedLoginCount(0)
                .build();
    }

    // ===== US-AAS-001-AC04: Đổi mật khẩu =====

    @Test
    @DisplayName("AC04 – Đổi mật khẩu thành công → mustChangePassword=false, ghi Audit, cấp JWT mới")
    void changePassword_success_setsFlags() {
        ChangePasswordRequest req = new ChangePasswordRequest();
        req.setCurrentPassword("OldPass@123");
        req.setNewPassword("NewPass@456");
        req.setConfirmNewPassword("NewPass@456");

        when(userAccountRepository.findById(1L)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("OldPass@123", "$2a$12$currentHash")).thenReturn(true);
        when(passwordEncoder.encode("NewPass@456")).thenReturn("$2a$12$newHash");
        when(userAccountRepository.save(any())).thenReturn(user);
        when(jwtTokenProvider.generateToken(anyLong(), anyString(), anyString(), eq(false)))
                .thenReturn("new.jwt.token");
        when(jwtTokenProvider.getExpirationMs()).thenReturn(86400000L);

        LoginResponse response = profileService.changePassword(1L, "accountant1", "ACCOUNTANT",
                req, "127.0.0.1");

        assertThat(response.getAccessToken()).isEqualTo("new.jwt.token");
        assertThat(user.isMustChangePassword()).isFalse();
        assertThat(user.getFailedLoginCount()).isEqualTo(0);

        verify(auditLogger).log(argThat(r -> "PASSWORD_CHANGED".equals(r.getActionType())));
    }

    @Test
    @DisplayName("AC04 – Mật khẩu mới trùng mật khẩu cũ → 400 Bad Request")
    void changePassword_sameAsOld_throwsBadRequest() {
        ChangePasswordRequest req = new ChangePasswordRequest();
        req.setCurrentPassword("SamePass@123");
        req.setNewPassword("SamePass@123");
        req.setConfirmNewPassword("SamePass@123");

        when(userAccountRepository.findById(1L)).thenReturn(Optional.of(user));

        BlueMoonException ex = catchThrowableOfType(
                () -> profileService.changePassword(1L, "accountant1", "ACCOUNTANT", req, "127.0.0.1"),
                BlueMoonException.class);

        assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(ex.getMessageVi()).contains("phải khác");
    }

    @Test
    @DisplayName("AC04 – confirmNewPassword không khớp → 400 Bad Request")
    void changePassword_confirmMismatch_throwsBadRequest() {
        ChangePasswordRequest req = new ChangePasswordRequest();
        req.setCurrentPassword("OldPass@123");
        req.setNewPassword("NewPass@456");
        req.setConfirmNewPassword("DifferentPass@789");

        when(userAccountRepository.findById(1L)).thenReturn(Optional.of(user));

        BlueMoonException ex = catchThrowableOfType(
                () -> profileService.changePassword(1L, "accountant1", "ACCOUNTANT", req, "127.0.0.1"),
                BlueMoonException.class);

        assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(ex.getMessageVi()).contains("không khớp");
    }

    @Test
    @DisplayName("AC04 – Sai mật khẩu hiện tại → 400, tăng failedLoginCount")
    void changePassword_wrongCurrent_incrementsFailCount() {
        ChangePasswordRequest req = new ChangePasswordRequest();
        req.setCurrentPassword("WrongPass");
        req.setNewPassword("NewPass@456");
        req.setConfirmNewPassword("NewPass@456");

        when(userAccountRepository.findById(1L)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("WrongPass", "$2a$12$currentHash")).thenReturn(false);
        when(userAccountRepository.save(any())).thenReturn(user);

        BlueMoonException ex = catchThrowableOfType(
                () -> profileService.changePassword(1L, "accountant1", "ACCOUNTANT", req, "127.0.0.1"),
                BlueMoonException.class);

        assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(ex.getMessageVi()).contains("Mật khẩu hiện tại không đúng");
        assertThat(user.getFailedLoginCount()).isEqualTo(1);
    }

    // ===== US-AAS-001-AC04: Xem thông tin cá nhân =====

    @Test
    @DisplayName("AC04 – GET /me trả đúng thông tin (không lộ passwordHash)")
    void getProfile_returnsCorrectInfo() {
        when(userAccountRepository.findById(1L)).thenReturn(Optional.of(user));

        UserProfileResponse profile = profileService.getProfile(1L);

        assertThat(profile.getUsername()).isEqualTo("accountant1");
        assertThat(profile.getFullName()).isEqualTo("Kế toán Nguyễn Văn A");
        assertThat(profile.getRole()).isEqualTo("ACCOUNTANT");
        // Không có trường passwordHash trong DTO
    }

    @Test
    @DisplayName("AC04 – PUT /me cập nhật fullName, phone, email thành công")
    void updateProfile_success() {
        UpdateProfileRequest req = new UpdateProfileRequest();
        req.setFullName("Kế toán Nguyễn Văn B");
        req.setPhone("0987654321");
        req.setEmail("accountant@bluemoon.vn");

        when(userAccountRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userAccountRepository.save(any())).thenReturn(user);

        UserProfileResponse updated = profileService.updateProfile(1L, "accountant1", "ACCOUNTANT",
                req, "127.0.0.1");

        assertThat(user.getFullName()).isEqualTo("Kế toán Nguyễn Văn B");
        assertThat(user.getPhone()).isEqualTo("0987654321");
        assertThat(user.getEmail()).isEqualTo("accountant@bluemoon.vn");
        verify(auditLogger).log(argThat(r -> "ACCOUNT_UPDATED".equals(r.getActionType())));
    }
}
