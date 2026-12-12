package com.bluemoon.aas.bootstrap;

import com.bluemoon.aas.entity.UserAccount;
import com.bluemoon.aas.entity.UserRole;
import com.bluemoon.aas.entity.UserStatus;
import com.bluemoon.aas.repository.UserAccountRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Khởi tạo tài khoản ADMIN mặc định lần đầu (BR-AAS-001, UC-AAS-001 LC1)
 * Chạy khi ứng dụng khởi động, chỉ tạo nếu chưa có ADMIN nào
 */
@Component
@Order(10)
@RequiredArgsConstructor
@Slf4j
public class AdminBootstrapRunner implements ApplicationRunner {

    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.bootstrap.admin.username:admin}")
    private String adminUsername;

    @Value("${app.bootstrap.admin.password:Admin@12345}")
    private String adminPassword;

    @Value("${app.bootstrap.admin.full-name:Quản trị viên hệ thống}")
    private String adminFullName;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        long adminCount = userAccountRepository.countByRoleAndStatus(UserRole.ADMIN, UserStatus.ACTIVE);

        if (adminCount == 0) {
            // Kiểm tra xem username đã tồn tại chưa (có thể DISABLED)
            if (!userAccountRepository.existsByUsername(adminUsername)) {
                UserAccount admin = UserAccount.builder()
                        .username(adminUsername)
                        .passwordHash(passwordEncoder.encode(adminPassword))
                        .fullName(adminFullName)
                        .role(UserRole.ADMIN)
                        .status(UserStatus.ACTIVE)
                        .mustChangePassword(true)
                        .failedLoginCount(0)
                        .build();

                userAccountRepository.save(admin);
                log.info("[Bootstrap] Đã tạo tài khoản ADMIN mặc định: username={}", adminUsername);
                log.warn("[Bootstrap] ⚠️  Vui lòng đổi mật khẩu ADMIN ngay sau khi đăng nhập lần đầu!");
            } else {
                log.info("[Bootstrap] Tài khoản ADMIN '{}' đã tồn tại nhưng không ở trạng thái ACTIVE. Bỏ qua.", adminUsername);
            }
        } else {
            log.info("[Bootstrap] Hệ thống đã có {} tài khoản ADMIN đang hoạt động. Bỏ qua khởi tạo.", adminCount);
        }
    }
}
