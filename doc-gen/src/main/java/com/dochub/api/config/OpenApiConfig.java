package com.dochub.api.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * SpringDoc OpenAPI 配置。
 * <p>
 * 添加 X-API-Key 认证方式，Swagger UI 右上角 Authorize 按钮可一键设置。
 */
@Configuration
public class OpenApiConfig {

    /** 认证头名称 */
    public static final String SECURITY_SCHEME_NAME = "X-API-Key";

    @Bean
    public OpenAPI docHubOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("DOC-Hub（文枢）智能文档生成平台")
                        .description("企业级智能文档生成 API，支持 Word、Excel、PDF 格式")
                        .version("0.1.0"))
                .components(new Components()
                        .addSecuritySchemes(SECURITY_SCHEME_NAME,
                                new SecurityScheme()
                                        .name(SECURITY_SCHEME_NAME)
                                        .type(SecurityScheme.Type.APIKEY)
                                        .in(SecurityScheme.In.HEADER)
                                        .description("输入租户 API Key。默认测试 Key: dk_default_test_key")))
                .addSecurityItem(new SecurityRequirement().addList(SECURITY_SCHEME_NAME));
    }
}
