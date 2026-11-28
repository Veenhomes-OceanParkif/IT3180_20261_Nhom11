package com.bluemoon.aas.service;

import com.bluemoon.aas.dto.*;
import com.bluemoon.aas.entity.UserAccount;
import com.bluemoon.aas.entity.UserRole;
import com.bluemoon.aas.entity.UserStatus;
import com.bluemoon.aas.repository.UserAccountRepository;
import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.common.integration.EmployeeExistenceChecker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit Test – AccountManagementService
 * US-AAS-002-AC01, AC02, AC03, AC04
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("AccountManagementService Unit Tests – UC-AAS-003")
class AccountManagementServiceTest {

    @Mock private UserAccountRepository userAccountRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private AuditLogger auditLogger;
    @Mock private EmployeeExistenceChecker employeeExistenceChecker;

    @InjectMocks
    private AccountManagementService accountManagementService;

    private UserAccount existingAdmin;

    @BeforeEach
    void setUp() {
        existingAdmin = UserAccount.builder()
                .id(1L)
                .username("admin")
                .passwordHash("$2a$12$hash")
                .fullName("Quản trị viên")
                .role(UserRole.ADMIN)
                .status(UserStatus.ACTIVE)
                .mustChangePassword(false)
                .failedLoginCount(0)
                .build();
    }

    // ===== US-AAS-002-AC01: Tạo tài khoản =====

    @Test
    @DisplayName("AC01 – ADMIN tạo tài khoản mới thành công, mustChangePassword=true, ghi Audit ACCOUNT_CREATED")
    void createAccount_success() {
        CreateAccountRequest req = new CreateAccountRequest();
        req.setUsername("accountant1");
        req.setFullName("Kế toán Nguyễn Văn A");
        req.setRole(UserRole.ACCOUNTANT);
        req.setTemporaryPassword("TempPass@123");

        when(userAccountRepository.existsByUsername("accountant1")).thenReturn(false);
        when(passwordEncoder.encode("TempPass@123")).thenReturn("$2a$12$tempHash");
        when(userAccountRepository.save(any())).thenAnswer(inv -> {
            UserAccount u = inv.getArgument(0);
            return u;
        });

        AccountResponse response = accountManagementService.createAccount(
                req, 1L, "admin", "ADMIN", "127.0.0.1");

        assertThat(response.getUsername()).isEqualTo("accountant1");
        assertThat(response.getRole()).isEqualTo("ACCOUNTANT");
        assertThat(response.getStatus()).isEqualTo("ACTIVE");
        assertThat(response.isMustChangePassword()).isTrue();

        verify(auditLogger).log(argThat(r -> "ACCOUNT_CREATED".equals(r.getActionType())));
    }

    @Test
    @DisplayName("AC01 – Tạo tài khoản trùng username → 409 Conflict")
    void createAccount_duplicateUsername_throwsConflict() {
        CreateAccountRequest req = new CreateAccountRequest();
        req.setUsername("admin");
        req.setFullName("Test");
        req.setRole(UserRole.ACCOUNTANT);
        req.setTemporaryPassword("TempPass@123");

        when(userAccountRepository.existsByUsername("admin")).thenReturn(true);

        BlueMoonException ex = catchThrowableOfType(
                () -> accountManagementService.createAccount(req, 1L, "admin", "ADMIN", "127.0.0.1"),
                BlueMoonException.class);

        assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(ex.getMessageVi()).contains("đã tồn tại");
    }

    // ===== US-AAS-002-AC02: Phân quyền RBAC =====

    @Test
    @DisplayName("AC02 – RBAC kiểm tra: lấy danh sách tài khoản thành công (mock query)")
    void getAccounts_returnsPaginatedList() {
        var page = new PageImpl<>(List.of(existingAdmin), PageRequest.of(0, 20), 1);
        when(userAccountRepository.findByFilters(isNull(), isNull(), isNull(), any()))
                .thenReturn(page);

        var result = accountManagementService.getAccounts(null, null, null, PageRequest.of(0, 20));

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getUsername()).isEqualTo("admin");
    }

    // ===== US-AAS-002-AC03: Khóa, mở khóa, reset mật khẩu =====

    @Test
    @DisplayName("AC03 – ADMIN khóa tài khoản thành công (ACTIVE → DISABLED)")
    void updateStatus_disableAccount_success() {
        UserAccount target = UserAccount.builder()
                .id(2L).username("accountant1").role(UserRole.ACCOUNTANT)
                .status(UserStatus.ACTIVE).mustChangePassword(false).failedLoginCount(0).build();

        UpdateStatusRequest req = new UpdateStatusRequest();
        req.setStatus(UserStatus.DISABLED);

        when(userAccountRepository.findById(2L)).thenReturn(Optional.of(target));
        when(userAccountRepository.save(any())).thenReturn(target);

        AccountResponse response = accountManagementService.updateStatus(
                2L, req, 1L, "admin", "ADMIN", "127.0.0.1");

        assertThat(response.getStatus()).isEqualTo("DISABLED");
        verify(auditLogger).log(argThat(r -> "ACCOUNT_DISABLED".equals(r.getActionType())));
    }

    @Test
    @DisplayName("AC03 – Chặn khóa ADMIN ACTIVE cuối cùng (BR-AAS-007)")
    void updateStatus_disableLastAdmin_throwsBadRequest() {
        UpdateStatusRequest req = new UpdateStatusRequest();
        req.setStatus(UserStatus.DISABLED);

        when(userAccountRepository.findById(1L)).thenReturn(Optional.of(existingAdmin));
        when(userAccountRepository.countByRoleAndStatus(UserRole.ADMIN, UserStatus.ACTIVE)).thenReturn(1L);

        BlueMoonException ex = catchThrowableOfType(
                () -> accountManagementService.updateStatus(1L, req, 1L, "admin", "ADMIN", "127.0.0.1"),
                BlueMoonException.class);

        assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(ex.getMessageVi()).contains("ADMIN duy nhất");
    }

    @Test
    @DisplayName("AC03 – Mở khóa tài khoản LOCKED → ACTIVE, reset failedLoginCount")
    void unlockAccount_success() {
        UserAccount lockedUser = UserAccount.builder()
                .id(2L).username("accountant1").role(UserRole.ACCOUNTANT)
                .status(UserStatus.LOCKED).failedLoginCount(5).mustChangePassword(false).build();

        when(userAccountRepository.findById(2L)).thenReturn(Optional.of(lockedUser));
        when(userAccountRepository.save(any())).thenReturn(lockedUser);

        AccountResponse response = accountManagementService.unlockAccount(
                2L, 1L, "admin", "ADMIN", "127.0.0.1");

        assertThat(lockedUser.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(lockedUser.getFailedLoginCount()).isEqualTo(0);
        assertThat(lockedUser.getLockedUntil()).isNull();
        verify(auditLogger).log(argThat(r -> "ACCOUNT_UNLOCKED".equals(r.getActionType())));
    }

    @Test
    @DisplayName("AC03 – Mở khóa tài khoản không ở LOCKED → 400 Bad Request")
    void unlockAccount_notLocked_throwsBadRequest() {
        when(userAccountRepository.findById(1L)).thenReturn(Optional.of(existingAdmin));

        BlueMoonException ex = catchThrowableOfType(
                () -> accountManagementService.unlockAccount(1L, 1L, "admin", "ADMIN", "127.0.0.1"),
                BlueMoonException.class);

        assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(ex.getMessageVi()).contains("LOCKED");
    }

    @Test
    @DisplayName("AC03 – Reset mật khẩu tạm thời → mustChangePassword=true, ghi Audit PASSWORD_RESET")
    void resetPassword_success() {
        ResetPasswordRequest req = new ResetPasswordRequest();
        req.setTemporaryPassword("TempNew@456");

        UserAccount target = UserAccount.builder()
                .id(2L).username("accountant1").role(UserRole.ACCOUNTANT)
                .status(UserStatus.ACTIVE).mustChangePassword(false).failedLoginCount(0).build();

        when(userAccountRepository.findById(2L)).thenReturn(Optional.of(target));
        when(passwordEncoder.encode("TempNew@456")).thenReturn("$2a$12$newTemp");
        when(userAccountRepository.save(any())).thenReturn(target);

        accountManagementService.resetPassword(2L, req, 1L, "admin", "ADMIN", "127.0.0.1");

        assertThat(target.isMustChangePassword()).isTrue();
        assertThat(target.getFailedLoginCount()).isEqualTo(0);
        assertThat(target.getLockedUntil()).isNull();
        verify(auditLogger).log(argThat(r -> "PASSWORD_RESET".equals(r.getActionType())));
    }

    // ===== US-AAS-002-AC04: Audit Log bất biến =====

    @Test
    @DisplayName("AC04 – Audit ghi log cho mọi thao tác nhạy cảm (verify không gọi delete)")
    void auditLog_immutable_noDeleteMethods() {
        // AuditLogRepository chỉ expose save() – không có delete, deleteAll, v.v.
        // Test này xác nhận via compile-time / reflection rằng không có method xóa nào
        Class<?> repoClass = com.bluemoon.common.repository.AuditLogRepository.class;
        boolean hasDeleteMethod = java.util.Arrays.stream(repoClass.getMethods())
                .anyMatch(m -> m.getName().startsWith("delete") || m.getName().startsWith("remove"));

        assertThat(hasDeleteMethod)
                .as("AuditLogRepository không được có phương thức delete/remove")
                .isFalse();
    }
}
