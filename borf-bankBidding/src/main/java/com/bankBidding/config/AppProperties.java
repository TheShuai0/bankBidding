package com.bankBidding.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 应用自定义配置。
 *
 * <p>离线部署版本只保留 JWT 一项：数据库连接在 application-prod.yml，
 * 不再有 Nacos 注册、Redis、企微外呼等需要外部服务的配置。
 */
@Data
@Component
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private Jwt jwt = new Jwt();

    @Data
    public static class Jwt {
        /** HS256 密钥，必须 >= 32 字符；生产用环境变量 APP_JWT_SECRET 注入 */
        private String secret = "labor-bid-default-secret-change-me-please-32";
        /** 秒 */
        private long ttlSeconds = 7200;
    }
}