package com.banking.platform.customer.dto;

import com.banking.platform.customer.KycStatus;

public record CustomerResponse(Long id, Long userId, String username, String fullName, String email, String phone, KycStatus kycStatus) {
}
