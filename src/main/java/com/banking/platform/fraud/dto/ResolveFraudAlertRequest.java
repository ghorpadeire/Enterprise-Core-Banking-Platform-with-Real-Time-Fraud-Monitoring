package com.banking.platform.fraud.dto;

import jakarta.validation.constraints.NotBlank;

public record ResolveFraudAlertRequest(@NotBlank String notes) {
}
