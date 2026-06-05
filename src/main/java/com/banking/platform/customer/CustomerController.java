package com.banking.platform.customer;

import com.banking.platform.common.ApiResponse;
import com.banking.platform.customer.dto.CreateCustomerRequest;
import com.banking.platform.customer.dto.CustomerResponse;
import com.banking.platform.customer.dto.UpdateKycRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/customers")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @PostMapping
    ApiResponse<CustomerResponse> create(@Valid @RequestBody CreateCustomerRequest request) {
        return ApiResponse.success("Customer onboarded", customerService.create(request));
    }

    @GetMapping("/{id}")
    ApiResponse<CustomerResponse> get(@PathVariable Long id) {
        return ApiResponse.success(customerService.get(id));
    }

    @PutMapping("/{id}/kyc")
    ApiResponse<CustomerResponse> updateKyc(@PathVariable Long id, @Valid @RequestBody UpdateKycRequest request) {
        return ApiResponse.success("KYC updated", customerService.updateKyc(id, request.kycStatus()));
    }
}
