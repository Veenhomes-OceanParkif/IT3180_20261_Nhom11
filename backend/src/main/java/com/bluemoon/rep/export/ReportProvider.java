package com.bluemoon.rep.export;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Nguồn dữ liệu của một loại báo cáo xuất được (UC-REP-004).
 * Mỗi báo cáo (thống kê thu phí UC-REP-001, báo cáo nhân khẩu UC-REP-003, ...) cài đặt interface này và
 * khai báo là Spring @Component; không cần sửa ReportExportService.
 * Provider chỉ đọc dữ liệu qua query service của module sở hữu (BR-REP-001).
 */
public interface ReportProvider {

    /** Mã loại báo cáo dùng trong API, ví dụ FEE_STATISTICS. */
    String type();

    String displayName();

    /** Vai trò được xuất báo cáo này (ADMIN, ACCOUNTANT, RESIDENT_MANAGER). */
    Set<String> allowedRoles();

    /** Tên các tham số lọc mà báo cáo nhận (để Desktop hiển thị ô nhập tương ứng). */
    List<String> paramKeys();

    ReportTable build(Map<String, String> params, String actorRole);
}
