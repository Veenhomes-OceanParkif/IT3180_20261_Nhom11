package com.bluemoon.common.service;

import com.bluemoon.common.audit.AuditLogRequest;
import com.bluemoon.common.entity.AuditLog;
import com.bluemoon.common.repository.AuditLogRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit Test – AuditLogService
 * US-AAS-002-AC04: Audit Log bất biến
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("AuditLogService Unit Tests – FR-AAS-008")
class AuditLogServiceTest {

    @Mock private AuditLogRepository auditLogRepository;

    @InjectMocks
    private AuditLogService auditLogService;

    @Test
    @DisplayName("Ghi audit log thành công với đầy đủ thông tin")
    void log_success() {
        AuditLogRequest request = AuditLogRequest.builder()
                .actorId(1L)
                .actorUsername("admin")
                .actorRole("ADMIN")
                .actionType("LOGIN")
                .targetType("SYSTEM")
                .details("Đăng nhập thành công")
                .clientIp("127.0.0.1")
                .build();

        AuditLog saved = AuditLog.builder()
                .actorId(1L).actorUsername("admin").actorRole("ADMIN")
                .actionType("LOGIN").details("Đăng nhập thành công").build();

        when(auditLogRepository.save(any())).thenReturn(saved);

        assertThatCode(() -> auditLogService.log(request)).doesNotThrowAnyException();
        verify(auditLogRepository).save(any(AuditLog.class));
    }

    @Test
    @DisplayName("Ghi audit log actorUsername=UNKNOWN khi null")
    void log_nullUsername_usesUnknown() {
        AuditLogRequest request = AuditLogRequest.builder()
                .actorUsername(null)
                .actionType("LOGIN_FAILED")
                .build();

        when(auditLogRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        auditLogService.log(request);

        verify(auditLogRepository).save(argThat(log -> "UNKNOWN".equals(log.getActorUsername())));
    }

    @Test
    @DisplayName("Lỗi DB khi ghi audit log không làm crash ứng dụng")
    void log_dbError_doesNotPropagateException() {
        when(auditLogRepository.save(any())).thenThrow(new RuntimeException("DB down"));

        AuditLogRequest request = AuditLogRequest.builder()
                .actorUsername("admin")
                .actionType("LOGIN")
                .build();

        // Không được ném exception
        assertThatCode(() -> auditLogService.log(request)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("AuditLog entity không có setter – đảm bảo bất biến")
    void auditLog_noSetters_immutable() {
        Class<AuditLog> clazz = AuditLog.class;
        boolean hasPublicSetter = java.util.Arrays.stream(clazz.getMethods())
                .anyMatch(m -> m.getName().startsWith("set") && m.getParameterCount() == 1);

        assertThat(hasPublicSetter)
                .as("AuditLog không được có public setter – đảm bảo bất biến")
                .isFalse();
    }
}
