package com.bluemoon.fin.bootstrap;

import com.bluemoon.fin.entity.FeeCategory;
import com.bluemoon.fin.entity.FeeType;
import com.bluemoon.fin.repository.FeeTypeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Khởi tạo danh mục loại khoản thu tiêu chuẩn của chung cư BlueMoon khi cơ sở dữ liệu trống (BR-FIN-008),
 * giúp ADMIN có thể cấu hình Chính sách tính phí (UC-FIN-002) ngay sau khi triển khai.
 * Đơn giá không gán sẵn ở đây mà do ADMIN cấu hình qua FeePolicy (BR-FIN-003).
 */
@Component
@Order(20)
@RequiredArgsConstructor
@Slf4j
public class FinCatalogBootstrapRunner implements ApplicationRunner {

    private final FeeTypeRepository feeTypeRepository;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (feeTypeRepository.count() > 0) {
            return;
        }
        List<FeeType> defaults = List.of(
                FeeType.builder()
                        .code("SVC")
                        .name("Phí dịch vụ chung cư")
                        .category(FeeCategory.SERVICE)
                        .mandatory(true)
                        .active(true)
                        .description("Phí dịch vụ vận hành chung cư bắt buộc hàng tháng")
                        .build(),
                FeeType.builder()
                        .code("MGMT")
                        .name("Phí quản lý chung cư")
                        .category(FeeCategory.MANAGEMENT)
                        .mandatory(true)
                        .active(true)
                        .description("Phí quản lý nhà chung cư bắt buộc hàng tháng")
                        .build(),
                FeeType.builder()
                        .code("PRK")
                        .name("Phí gửi xe nội bộ")
                        .category(FeeCategory.PARKING)
                        .mandatory(true)
                        .active(true)
                        .description("Phí gửi xe theo phương tiện đăng ký hợp lệ")
                        .build(),
                FeeType.builder()
                        .code("DONATE")
                        .name("Quỹ đóng góp tự nguyện")
                        .category(FeeCategory.DONATION)
                        .mandatory(false)
                        .active(true)
                        .description("Các đợt vận động đóng góp tự nguyện tại chung cư")
                        .build()
        );
        feeTypeRepository.saveAll(defaults);
        log.info("[Bootstrap-FIN] Đã khởi tạo {} loại khoản thu mặc định (SVC, MGMT, PRK, DONATE)", defaults.size());
    }
}
