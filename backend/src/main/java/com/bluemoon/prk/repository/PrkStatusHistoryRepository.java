package com.bluemoon.prk.repository;

import com.bluemoon.prk.entity.PrkHistoryTarget;
import com.bluemoon.prk.entity.PrkStatusHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

import java.time.LocalDate;
import java.util.Optional;

/**
 * EN: Restricted repository for PRK status history.
 *     No delete methods are exposed.
 * VI: Repository giới hạn cho lịch sử trạng thái PRK.
 *     Không cung cấp phương thức xóa.
 */
public interface PrkStatusHistoryRepository
        extends Repository<PrkStatusHistory, Long> {

    /**
     * EN: Save a NEW history entry with a null ID.
     *     The service must never reuse an existing history record.
     * VI: Lưu bản ghi lịch sử MỚI có ID null.
     *     Service không được tái sử dụng bản ghi lịch sử đã tồn tại.
     */
    PrkStatusHistory save(PrkStatusHistory history);

    // EN: Read a single history entry.
    // VI: Đọc một bản ghi lịch sử.
    Optional<PrkStatusHistory> findById(Long id);

    // EN: Read one object's timeline, ordered by effective date.
    // VI: Đọc lịch sử của một đối tượng, sắp xếp theo ngày hiệu lực.
    Page<PrkStatusHistory>
    findByTargetTypeAndTargetIdOrderByEffectiveOnDescIdDesc(
            PrkHistoryTarget targetType,
            Long targetId,
            Pageable pageable
    );

    // EN: Read all vehicle-related events in recording order.
    // VI: Đọc mọi sự kiện liên quan đến xe theo thứ tự ghi nhận.
    Page<PrkStatusHistory>
    findByVehicleIdOrderByRecordedAtDescIdDesc(
            Long vehicleId,
            Pageable pageable
    );

    /**
     * EN: Find the latest effective event on or before a cutoff date.
     *     For the same effective date, the higher ID wins.
     *     This alone does not determine billing eligibility.
     * VI: Tìm sự kiện có hiệu lực gần nhất tại hoặc trước ngày chốt.
     *     Nếu cùng ngày hiệu lực, ưu tiên ID lớn hơn.
     *     Chỉ truy vấn này chưa đủ xác định điều kiện tính phí.
     */
    Optional<PrkStatusHistory>
    findFirstByTargetTypeAndTargetIdAndEffectiveOnLessThanEqualOrderByEffectiveOnDescIdDesc(
            PrkHistoryTarget targetType,
            Long targetId,
            LocalDate cutoffDate
    );
}