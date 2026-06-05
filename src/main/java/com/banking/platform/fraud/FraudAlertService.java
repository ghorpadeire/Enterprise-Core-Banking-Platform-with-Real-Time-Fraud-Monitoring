package com.banking.platform.fraud;

import com.banking.platform.audit.AuditService;
import com.banking.platform.common.NotFoundException;
import com.banking.platform.fraud.dto.FraudAlertResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FraudAlertService {

    private final FraudAlertRepository fraudAlertRepository;
    private final AuditService auditService;

    public FraudAlertService(FraudAlertRepository fraudAlertRepository, AuditService auditService) {
        this.fraudAlertRepository = fraudAlertRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public Page<FraudAlertResponse> list(Pageable pageable) {
        return fraudAlertRepository.findAllByOrderByCreatedAtDesc(pageable).map(this::toResponse);
    }

    @Transactional
    public FraudAlertResponse resolve(Long id, String analyst, String notes) {
        FraudAlert alert = fraudAlertRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Fraud alert %d was not found".formatted(id)));
        alert.resolve(analyst, notes);
        auditService.log("FRAUD_ALERT_RESOLVED", "FRAUD_ALERT", alert.getId(), "Resolved by " + analyst);
        return toResponse(alert);
    }

    private FraudAlertResponse toResponse(FraudAlert alert) {
        return new FraudAlertResponse(
                alert.getId(),
                alert.getTransactionId(),
                alert.getAccountId(),
                alert.getCustomerId(),
                alert.getRuleCode(),
                alert.getSeverity(),
                alert.getStatus(),
                alert.getAssignedTo(),
                alert.getNotes(),
                alert.getCreatedAt(),
                alert.getResolvedAt()
        );
    }
}
