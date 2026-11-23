package com.bankBidding.integration.wecom;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.bankBidding.common.BizException;
import com.bankBidding.common.ErrorCode;
import com.bankBidding.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * 企微 access_token 管理器：全局唯一、7200 秒有效，必须集中缓存并提前刷新。
 * <p>缓存优先 Redis，Redis 不可用时降级到进程内单例（单实例部署可接受）。
 */
@Component
public class AccessTokenManager {

    private static final Logger log = LoggerFactory.getLogger(AccessTokenManager.class);
    private static final String KEY = "wecom:access_token";
    private static final long SAFE_TTL_SECONDS = 6600; // 提前 10 分钟失效

    private final AppProperties.Wecom props;
    private final StringRedisTemplate redis;
    private final RestClient restClient;
    private final ObjectMapper mapper = new ObjectMapper();

    private volatile String localToken;
    private volatile long localExpireAt;

    public AccessTokenManager(AppProperties appProperties, StringRedisTemplate redis) {
        this.props = appProperties.getWecom();
        this.redis = redis;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) Duration.ofSeconds(3).toMillis());
        factory.setReadTimeout((int) Duration.ofSeconds(5).toMillis());
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    public synchronized String getAccessToken() {
        if (props.isMock()) {
            return "mock-access-token";
        }
        try {
            String cached = redis.opsForValue().get(KEY);
            if (cached != null && !cached.isBlank()) {
                return cached;
            }
        } catch (Exception e) {
            log.debug("Redis 不可用，降级到进程内 token 缓存: {}", e.getMessage());
        }
        if (localToken != null && System.currentTimeMillis() < localExpireAt) {
            return localToken;
        }
        return refresh();
    }

    private String refresh() {
        if (props.getCorpId().isBlank() || props.getCorpSecret().isBlank()) {
            throw new BizException(ErrorCode.WECOM_AUTH_FAILED.code(),
                    "未配置企微 corpid/corpsecret（app.wecom.*）");
        }
        String url = props.getBaseUrl() + "/cgi-bin/gettoken?corpid=" + props.getCorpId()
                + "&corpsecret=" + props.getCorpSecret();
        try {
            String body = restClient.get().uri(url).retrieve().body(String.class);
            JsonNode node = mapper.readTree(body);
            if (node.path("errcode").asInt(-1) != 0) {
                throw new BizException(ErrorCode.WECOM_AUTH_FAILED.code(),
                        "获取企微 access_token 失败: " + node.path("errmsg").asText());
            }
            String token = node.path("access_token").asText();
            long expiresIn = node.path("expires_in").asLong(7200);
            localToken = token;
            localExpireAt = System.currentTimeMillis() + SAFE_TTL_SECONDS * 1000;
            try {
                redis.opsForValue().set(KEY, token,
                        Math.min(SAFE_TTL_SECONDS, Math.max(60, expiresIn - 600)), TimeUnit.SECONDS);
            } catch (Exception ignored) {
                log.debug("Redis 写入 access_token 失败，仅用进程内缓存");
            }
            return token;
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            log.error("获取企微 access_token 异常", e);
            throw new BizException(ErrorCode.WECOM_AUTH_FAILED.code(), "获取企微凭证异常");
        }
    }
}