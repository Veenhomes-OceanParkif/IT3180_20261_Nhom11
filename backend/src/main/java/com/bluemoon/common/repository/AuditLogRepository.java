package com.bluemoon.common.repository;

import com.bluemoon.common.entity.AuditLog;
import org.springframework.data.repository.Repository;

/**
 * Repository cho AuditLog – Chỉ ghi, không có update/delete
 * FR-AAS-008, BR-AAS-006, NFR-AUD-001
 *
 * <p>Chủ đích KHÔNG kế thừa JpaRepository/CrudRepository để tránh
 * vô tình expose các phương thức xóa/sửa (delete, deleteById, deleteAll...)
 * đảm bảo tính bất biến của bản ghi audit log.</p>
 *
 * <p>UC-AAS-004 (tra cứu, lọc, xuất Excel Audit Log) sẽ được triển khai
 * trong Sprint 2 (WBS 3.1.1) với repository/service riêng biệt.</p>
 */
public interface AuditLogRepository extends Repository<AuditLog, Long> {

    /**
     * Lưu một bản ghi audit log mới.
     * Đây là phương thức DUY NHẤT được phép gọi từ bên ngoài.
     */
    AuditLog save(AuditLog auditLog);
}
