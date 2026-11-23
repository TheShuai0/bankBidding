package com.bankBidding.integration.wecom;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.bankBidding.common.BizException;
import com.bankBidding.common.ErrorCode;
import com.bankBidding.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/**
 * 企微服务端对接。corpsecret / access_token 只存在于后端，绝不外泄到前端。
 * <p>mock 模式下 code 直接当作 wecom_userid，便于本地与微信开发者工具内联调。
 */
@Component
public class WecomClient {

    private static final Logger log = LoggerFactory.getLogger(WecomClient.class);

    private final AppProperties.Wecom props;
    private final AccessTokenManager tokenManager;
    private final RestClient restClient;
    private final ObjectMapper mapper = new ObjectMapper();

    public WecomClient(AppProperties appProperties, AccessTokenManager tokenManager) {
        this.props = appProperties.getWecom();
        this.tokenManager = tokenManager;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) Duration.ofSeconds(3).toMillis());
        factory.setReadTimeout((int) Duration.ofSeconds(5).toMillis());
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    public boolean isMock() {
        return props.isMock();
    }

    /**
     * 小程序免登：code → userid。
     * <p>真实链路：gettoken → /cgi-bin/miniprogram/jscode2session?access_token&js_code&grant_type=authorization_code
     */
    public String exchangeCode(String code) {
        if (code == null || code.isBlank()) {
            throw new BizException(ErrorCode.WECOM_AUTH_FAILED.code(), "缺少企微登录 code");
        }
        if (props.isMock()) {
            log.info("[wecom-mock] code={} 直接作为 userid 使用", code);
            return code;
        }
        try {
            String token = tokenManager.getAccessToken();
            String url = props.getBaseUrl()
                    + "/cgi-bin/miniprogram/jscode2session?access_token=" + token
                    + "&js_code=" + code
                    + "&grant_type=authorization_code";
            String body = restClient.get().uri(url).retrieve().body(String.class);
            JsonNode node = mapper.readTree(body);
            int errcode = node.path("errcode").asInt(-1);
            if (errcode != 0) {
                log.warn("jscode2session 失败 errcode={} errmsg={}", errcode, node.path("errmsg").asText());
                throw new BizException(ErrorCode.WECOM_AUTH_FAILED.code(),
                        "企微身份校验失败(" + errcode + ")");
            }
            String userid = node.path("userid").asText(null);
            if (userid == null || userid.isBlank()) {
                throw new BizException(ErrorCode.WECOM_AUTH_FAILED.code(), "企微未返回 userid");
            }
            return userid;
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            log.error("调用企微 jscode2session 异常", e);
            throw new BizException(ErrorCode.WECOM_AUTH_FAILED.code(), "企微身份校验异常，请稍后重试");
        }
    }
}