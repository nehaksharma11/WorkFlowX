package com.workflowx.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    private static final String BEARER_AUTH = "bearerAuth";

    @Bean
    OpenAPI workflowXOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("WorkFlowX API")
                        .version("v1")
                        .description("Employee, task, leave approval, notification, audit, and reporting APIs."))
                .components(new Components()
                        .addSecuritySchemes(BEARER_AUTH, new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")));
    }

    @Bean
    OpenApiCustomizer bearerSecurityOnProtectedOperations() {
        return openApi -> openApi.getPaths().forEach((path, pathItem) ->
                pathItem.readOperationsMap().forEach((method, operation) -> {
                    boolean publicEndpoint = path.startsWith("/api/auth/")
                            || (path.equals("/api/departments")
                            && method == io.swagger.v3.oas.models.PathItem.HttpMethod.GET);
                    if (!publicEndpoint && path.startsWith("/api/")) {
                        operation.addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH));
                    }
                }));
    }
}
