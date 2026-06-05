package com.banking.platform.customer;

import com.banking.platform.auth.Role;
import com.banking.platform.auth.User;
import com.banking.platform.auth.UserRepository;
import com.banking.platform.auth.UserStatus;
import com.banking.platform.audit.AuditService;
import com.banking.platform.common.NotFoundException;
import com.banking.platform.customer.dto.CreateCustomerRequest;
import com.banking.platform.customer.dto.CustomerResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public CustomerService(CustomerRepository customerRepository, UserRepository userRepository, PasswordEncoder passwordEncoder, AuditService auditService) {
        this.customerRepository = customerRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @Transactional
    public CustomerResponse create(CreateCustomerRequest request) {
        User user = userRepository.save(new User(request.username(), passwordEncoder.encode(request.password()), Role.CUSTOMER, UserStatus.ACTIVE));
        Customer customer = customerRepository.save(new Customer(user, request.fullName(), request.email(), request.phone(), KycStatus.PENDING));
        auditService.log("CUSTOMER_ONBOARDED", "CUSTOMER", customer.getId(), "Customer created with pending KYC");
        return toResponse(customer);
    }

    @Transactional(readOnly = true)
    public CustomerResponse get(Long id) {
        return customerRepository.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new NotFoundException("Customer %d was not found".formatted(id)));
    }

    @Transactional
    public CustomerResponse updateKyc(Long id, KycStatus kycStatus) {
        Customer customer = customerRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Customer %d was not found".formatted(id)));
        customer.updateKycStatus(kycStatus);
        auditService.log("CUSTOMER_KYC_UPDATED", "CUSTOMER", customer.getId(), "KYC status set to " + kycStatus);
        return toResponse(customer);
    }

    private CustomerResponse toResponse(Customer customer) {
        return new CustomerResponse(
                customer.getId(),
                customer.getUser().getId(),
                customer.getUser().getUsername(),
                customer.getFullName(),
                customer.getEmail(),
                customer.getPhone(),
                customer.getKycStatus()
        );
    }
}
