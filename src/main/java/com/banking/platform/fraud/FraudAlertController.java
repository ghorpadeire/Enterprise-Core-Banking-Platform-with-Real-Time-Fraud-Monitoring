package com.banking.platform.fraud;

import com.banking.platform.common.ApiResponse;
import com.banking.platform.fraud.dto.FraudAlertResponse;
import com.banking.platform.fraud.dto.ResolveFraudAlertRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/fraud/alerts")
public class FraudAlertController {

    private final FraudAlertService fraudAlertService;

    public FraudAlertController(FraudAlertService fraudAlertService) {
        this.fraudAlertService = fraudAlertService;
    }

    @GetMapping
    ApiResponse<Page<FraudAlertResponse>> list(Pageable pageable) {
        return ApiResponse.success(fraudAlertService.list(pageable));
    }

    @PutMapping("/{id}/resolve")
    ApiResponse<FraudAlertResponse> resolve(@PathVariable Long id,
                                            @Valid @RequestBody ResolveFraudAlertRequest request,
                                            Authentication authentication) {
        return ApiResponse.success("Fraud alert resolved", fraudAlertService.resolve(id, authentication.getName(), request.notes()));
    }
}
