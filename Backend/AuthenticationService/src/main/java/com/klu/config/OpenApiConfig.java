package com.klu.config;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI authenticationOpenAPI() {
        return new OpenAPI()
            .info(new Info()
                .title("Authentication Service API")
                .version("1.0")
                .description("API documentation for User Registration and Authentication"))
            .servers(List.of(
                new Server().url("http://localhost:8090").description("Via API Gateway"),
                new Server().url("http://localhost:8081").description("Direct Service")
            ))
            .components(new Components().addSecuritySchemes("BearerAuth",
                new SecurityScheme()
                    .name("BearerAuth")
                    .type(SecurityScheme.Type.HTTP)
                    .scheme("bearer")
                    .bearerFormat("JWT")
                    .description("Enter your JWT token obtained from /api/auth/login")))
            .addSecurityItem(new SecurityRequirement().addList("BearerAuth"));
    }
}
