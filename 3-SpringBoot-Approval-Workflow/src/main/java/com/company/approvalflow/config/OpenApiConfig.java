package com.company.approvalflow.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI approvalFlowOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Approval Workflow REST API")
                        .description("API documentation for managing users and multi-stage approval requests")
                        .version("1.0.0")
                        .contact(new Contact()
                                .name("Backend Team")
                                .email("support@approvalflow.local")));
    }
}
