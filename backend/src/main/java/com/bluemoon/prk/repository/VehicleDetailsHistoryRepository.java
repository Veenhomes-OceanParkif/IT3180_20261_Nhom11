package com.bluemoon.prk.repository;

import com.bluemoon.prk.entity.VehicleDetailsHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

import java.time.LocalDate;
import java.util.Optional;

/**
 * EN: Restricted access to historical vehicle details.
 *     No delete methods are exposed.
 * VI: Truy cập giới hạn vào lịch sử thông tin phương tiện.
 *     Không cung cấp phương thức xóa.
 */
public interface VehicleDetailsHistoryRepository
        extends Repository<VehicleDetailsHistory, Long> {

    // EN: Insert a new snapshot with a null ID.
    // VI: Thêm bản chụp mới có ID null.
    VehicleDetailsHistory save(VehicleDetailsHistory history);

    // EN: Read one snapshot.
    // VI: Đọc một bản chụp lịch sử.
    Optional<VehicleDetailsHistory> findById(Long id);

    // EN: List snapshots by effective date, newest first.
    // VI: Liệt kê bản chụp theo ngày hiệu lực, mới nhất trước.
    Page<VehicleDetailsHistory>
    findByVehicleIdOrderByEffectiveOnDescIdDesc(
            Long vehicleId,
            Pageable pageable
    );

    /**
     * EN: Find details effective at the cutoff.
     *     For equal effective dates, the highest ID wins.
     *     An empty result means no qualifying snapshot exists.
     *
     * VI: Tìm thông tin có hiệu lực tại ngày chốt.
     *     Nếu cùng ngày hiệu lực, ưu tiên ID lớn nhất.
     *     Kết quả rỗng nghĩa là không có bản chụp phù hợp.
     */
    Optional<VehicleDetailsHistory>
    findFirstByVehicleIdAndEffectiveOnLessThanEqualOrderByEffectiveOnDescIdDesc(
            Long vehicleId,
            LocalDate cutoffDate
    );
}