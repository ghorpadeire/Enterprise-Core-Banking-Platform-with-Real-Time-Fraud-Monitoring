package com.banking.platform.config;

import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    GroupedOpenApi authApi() {
        return GroupedOpenApi.builder().group("auth").pathsToMatch("/api/v1/auth/**").build();
    }

    @Bean
    GroupedOpenApi customerAccountApi() {
        return GroupedOpenApi.builder().group("customers-accounts").pathsToMatch("/api/v1/customers/**", "/api/v1/accounts/**").build();
    }

    @Bean
    GroupedOpenApi transactionApi() {
        return GroupedOpenApi.builder().group("transactions").pathsToMatch("/api/v1/transactions/**").build();
    }

    @Bean
    GroupedOpenApi fraudApi() {
        return GroupedOpenApi.builder().group("fraud").pathsToMatch("/api/v1/fraud/**").build();
    }

    @Bean
    GroupedOpenApi auditApi() {
        return GroupedOpenApi.builder().group("audit").pathsToMatch("/api/v1/audit/**").build();
    }
}
