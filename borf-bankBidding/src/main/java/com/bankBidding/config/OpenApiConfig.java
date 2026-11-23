package com.bankBidding.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.Components;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI laborBidOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("劳动竞赛竞标 · 企微小程序 API")
                        .version("v0.6.0")
                        .description("统一响应 { code, message, data }；code=0 成功。"
                                + "除 /api/auth/login 与 /api/health 外均需 Bearer Token。"))
                .components(new Components().addSecuritySchemes("bearer",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearer"));
    }
}