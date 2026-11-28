package com.bluemoon.aas.service;

import com.bluemoon.aas.dto.*;
import com.bluemoon.aas.entity.UserAccount;
import com.bluemoon.aas.entity.UserRole;
import com.bluemoon.aas.entity.UserStatus;
import com.bluemoon.aas.repository.UserAccountRepository;
import com.bluemoon.common.audit.AuditActionType;
import com.bluemoon.common.audit.AuditLogRequest;
import com.bluemoon.common.audit.AuditLogger;
import com.bluemoon.common.audit.AuditTargetType;
import com.bluemoon.common.exception.BlueMoonException;
import com.bluemoon.common.integration.EmployeeExistenceChecker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service quản lý tài khoản bởi ADMIN
 * UC-AAS-003, FR-AAS-005..008 (WBS 2.1.2)
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AccountManagementService {

    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogger auditLogger;
    private final EmployeeExistenceChecker employeeExistenceChecker;

    /**
     * Danh sách tài khoản có phân trang và lọc – GET /api/v1/admin/accounts
     */
    public Page<AccountResponse> getAccounts(String keyword, String roleStr, String statusStr, Pageable pageable) {
        UserRole role = roleStr != null && !roleStr.isBlank() ? UserRole.valueOf(roleStr) : null;
        UserStatus status = statusStr != null && !statusStr.isBlank() ? UserStatus.valueOf(statusStr) : null;

        return userAccountRepository.findByFilters(keyword, role, status, pageable)
                .map(AccountResponse::from);
    }

    /**
     * Chi tiết tài khoản – GET /api/v1/admin/accounts/{id}
     */
    public AccountResponse getAccountById(Long id) {
        return AccountResponse.from(findById(id));
    }

    /**
     * Tạo tài khoản mới – POST /api/v1/admin/accounts
     * UC-AAS-003, FR-AAS-005
     */
    @Transactional
    public AccountResponse createAccount(CreateAccountRequest request,
                                         Long actorId, String actorUsername, String actorRole,
                                         String clientIp) {
        // Kiểm tra trùng username
        if (userAccountRepository.existsByUsername(request.getUsername())) {
            throw BlueMoonException.conflict(
                    "Tên đăng nhập '" + request.getUsername() + "' đã tồn tại trong hệ thống");
        }

        // Kiểm tra trùng employeeId
        if (request.getEmployeeId() != null) {
            if (userAccountRepository.existsByEmployeeId(request.getEmployeeId())) {
                throw BlueMoonException.conflict(
                        "Mã nhân sự " + request.getEmployeeId() + " đã liên kết với tài khoản khác");
            }
            if (!employeeExistenceChecker.exists(request.getEmployeeId())) {
                throw BlueMoonException.badRequest(
                        "Mã nhân sự " + request.getEmployeeId() + " không tồn tại trong hệ thống HRM");
            }
        }

        UserAccount newUser = UserAccount.builder()
                .username(request.getUsername())
                .passwordHash(passwordEncoder.encode(request.getTemporaryPassword()))
                .fullName(request.getFullName())
                .role(request.getRole())
                .phone(request.getPhone())
                .email(request.getEmail())
                .employeeId(request.getEmployeeId())
                .status(UserStatus.ACTIVE)
                .mustChangePassword(true)
                .failedLoginCount(0)
                .build();

        userAccountRepository.save(newUser);

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.ACCOUNT_CREATED)
                .targetType(AuditTargetType.USER_ACCOUNT)
                .targetId(String.valueOf(newUser.getId()))
                .details(String.format("Tạo tài khoản: username=%s, role=%s, employeeId=%s",
                        newUser.getUsername(), newUser.getRole(), newUser.getEmployeeId()))
                .clientIp(clientIp)
                .build());

        return AccountResponse.from(newUser);
    }

    /**
     * Cập nhật tài khoản – PUT /api/v1/admin/accounts/{id}
     * UC-AAS-003 LC1
     */
    @Transactional
    public AccountResponse updateAccount(Long id, UpdateAccountRequest request,
                                         Long actorId, String actorUsername, String actorRole,
                                         String clientIp) {
        UserAccount user = findById(id);
        StringBuilder changes = new StringBuilder();

        // Kiểm tra đổi role ADMIN cuối cùng (BR-AAS-007)
        if (request.getRole() != null && request.getRole() != user.getRole()) {
            if (user.getRole() == UserRole.ADMIN && user.getStatus() == UserStatus.ACTIVE) {
                long activeAdminCount = userAccountRepository.countByRoleAndStatus(UserRole.ADMIN, UserStatus.ACTIVE);
                if (activeAdminCount <= 1) {
                    throw BlueMoonException.badRequest(
                            "Không thể đổi vai trò của tài khoản ADMIN duy nhất đang hoạt động trong hệ thống");
                }
            }
            changes.append("role: ").append(user.getRole()).append(" → ").append(request.getRole()).append("; ");
            user.setRole(request.getRole());
        }

        if (request.getFullName() != null) {
            changes.append("fullName cập nhật; ");
            user.setFullName(request.getFullName());
        }
        if (request.getPhone() != null) {
            user.setPhone(request.getPhone().isBlank() ? null : request.getPhone());
            changes.append("phone cập nhật; ");
        }
        if (request.getEmail() != null) {
            user.setEmail(request.getEmail().isBlank() ? null : request.getEmail());
            changes.append("email cập nhật; ");
        }

        // Cập nhật employeeId
        if (request.getEmployeeId() != null) {
            if (userAccountRepository.existsByEmployeeIdAndIdNot(request.getEmployeeId(), id)) {
                throw BlueMoonException.conflict("Mã nhân sự đã liên kết với tài khoản khác");
            }
            user.setEmployeeId(request.getEmployeeId());
            changes.append("employeeId cập nhật; ");
        }

        userAccountRepository.save(user);

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.ACCOUNT_UPDATED)
                .targetType(AuditTargetType.USER_ACCOUNT)
                .targetId(String.valueOf(id))
                .details("Cập nhật bởi ADMIN: " + changes)
                .clientIp(clientIp)
                .build());

        return AccountResponse.from(user);
    }

    /**
     * Thay đổi trạng thái tài khoản – PATCH /api/v1/admin/accounts/{id}/status
     * UC-AAS-003 LC2, FR-AAS-007
     */
    @Transactional
    public AccountResponse updateStatus(Long id, UpdateStatusRequest request,
                                        Long actorId, String actorUsername, String actorRole,
                                        String clientIp) {
        UserAccount user = findById(id);

        // Chặn DISABLED ADMIN cuối (BR-AAS-007)
        if (request.getStatus() == UserStatus.DISABLED && user.getRole() == UserRole.ADMIN
                && user.getStatus() == UserStatus.ACTIVE) {
            long activeAdminCount = userAccountRepository.countByRoleAndStatus(UserRole.ADMIN, UserStatus.ACTIVE);
            if (activeAdminCount <= 1) {
                throw BlueMoonException.badRequest(
                        "Không thể vô hiệu hóa tài khoản ADMIN duy nhất đang hoạt động trong hệ thống");
            }
        }

        UserStatus oldStatus = user.getStatus();
        user.setStatus(request.getStatus());
        userAccountRepository.save(user);

        String actionType = request.getStatus() == UserStatus.DISABLED
                ? AuditActionType.ACCOUNT_DISABLED
                : AuditActionType.ACCOUNT_ACTIVATED;

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(actionType)
                .targetType(AuditTargetType.USER_ACCOUNT)
                .targetId(String.valueOf(id))
                .details(String.format("Trạng thái: %s → %s. Lý do: %s",
                        oldStatus, request.getStatus(),
                        request.getReason() != null ? request.getReason() : "Không có"))
                .clientIp(clientIp)
                .build());

        return AccountResponse.from(user);
    }

    /**
     * Mở khóa tài khoản LOCKED – POST /api/v1/admin/accounts/{id}/unlock
     * UC-AAS-003 LC3, FR-AAS-007
     */
    @Transactional
    public AccountResponse unlockAccount(Long id,
                                         Long actorId, String actorUsername, String actorRole,
                                         String clientIp) {
        UserAccount user = findById(id);

        if (user.getStatus() != UserStatus.LOCKED) {
            throw BlueMoonException.badRequest(
                    "Tài khoản không ở trạng thái bị khóa tạm thời (LOCKED)");
        }

        user.setStatus(UserStatus.ACTIVE);
        user.setFailedLoginCount(0);
        user.setLockedUntil(null);
        userAccountRepository.save(user);

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.ACCOUNT_UNLOCKED)
                .targetType(AuditTargetType.USER_ACCOUNT)
                .targetId(String.valueOf(id))
                .details("Mở khóa tài khoản: username=" + user.getUsername())
                .clientIp(clientIp)
                .build());

        return AccountResponse.from(user);
    }

    /**
     * Đặt lại mật khẩu tạm thời – POST /api/v1/admin/accounts/{id}/reset-password
     * UC-AAS-003 LC4
     */
    @Transactional
    public void resetPassword(Long id, ResetPasswordRequest request,
                               Long actorId, String actorUsername, String actorRole,
                               String clientIp) {
        UserAccount user = findById(id);

        user.setPasswordHash(passwordEncoder.encode(request.getTemporaryPassword()));
        user.setMustChangePassword(true);
        user.setFailedLoginCount(0);
        user.setLockedUntil(null);
        userAccountRepository.save(user);

        auditLogger.log(AuditLogRequest.builder()
                .actorId(actorId)
                .actorUsername(actorUsername)
                .actorRole(actorRole)
                .actionType(AuditActionType.PASSWORD_RESET)
                .targetType(AuditTargetType.USER_ACCOUNT)
                .targetId(String.valueOf(id))
                .details("Đặt lại mật khẩu tạm thời bởi ADMIN cho username=" + user.getUsername())
                .clientIp(clientIp)
                .build());
    }

    // ---- Helper ----
    private UserAccount findById(Long id) {
        return userAccountRepository.findById(id)
                .orElseThrow(() -> BlueMoonException.notFound(
                        "Không tìm thấy tài khoản với ID: " + id));
    }
}
