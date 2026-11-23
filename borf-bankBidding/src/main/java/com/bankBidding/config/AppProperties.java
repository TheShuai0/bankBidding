package com.bankBidding.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

@Data
@Component
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private Jwt jwt = new Jwt();
    private Wecom wecom = new Wecom();
    private Nacos nacos = new Nacos();

    @Data
    public static class Jwt {
        /** HS256 密钥，必须 >= 32 字符；生产用环境变量 APP_JWT_SECRET 注入 */
        private String secret = "labor-bid-default-secret-change-me-please-32";
        /** 秒 */
        private long ttlSeconds = 7200;
    }

    @Data
    public static class Wecom {
        private String corpId = "";
        private String agentId = "";
        private String corpSecret = "";
        /** true 时不调用企微，直接用 code 当作 wecom_userid（仅本地/联调） */
        private boolean mock = true;
        private String baseUrl = "https://qyapi.weixin.qq.com";
        /** 未在 sys_user 中登记时，是否自动以默认机构+支行竞标人身份登录（仅 mock 模式生效） */
        private boolean autoRegisterInMock = true;
    }

    /** Nacos 注册配置（见 application-prod.yml 的 app.nacos） */
    @Data
    public static class Nacos {
        private boolean enabled = false;
        private String serverAddr = "127.0.0.1:8848";
        private String username = "";
        private String password = "";
        /** public 命名空间可留空 */
        private String namespace = "";
        private String group = "DEFAULT_GROUP";
        private String serviceName = "";
        private String clusterName = "DEFAULT";
        /** 留空自动探测本机 IP */
        private String ip = "";
        private Map<String, String> metadata = new LinkedHashMap<>();
    }
}