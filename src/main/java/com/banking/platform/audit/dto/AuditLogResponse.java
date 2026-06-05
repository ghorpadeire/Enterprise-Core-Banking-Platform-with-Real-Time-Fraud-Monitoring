package com.banking.platform.audit.dto;

import java.time.OffsetDateTime;

public record AuditLogResponse(Long id, String actor, String action, String entityType, String entityId, String details, OffsetDateTime createdAt) {
}
