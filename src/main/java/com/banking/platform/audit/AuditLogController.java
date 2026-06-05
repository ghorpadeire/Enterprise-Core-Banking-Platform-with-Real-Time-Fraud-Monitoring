package com.banking.platform.audit;

import com.banking.platform.audit.dto.AuditLogResponse;
import com.banking.platform.common.ApiResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/audit/logs")
public class AuditLogController {

    private final AuditService auditService;

    public AuditLogController(AuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping
    ApiResponse<Page<AuditLogResponse>> list(Pageable pageable) {
        return ApiResponse.success(auditService.list(pageable));
    }
}
