package com.banking.platform.customer.dto;

import com.banking.platform.customer.KycStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateKycRequest(@NotNull KycStatus kycStatus) {
}
