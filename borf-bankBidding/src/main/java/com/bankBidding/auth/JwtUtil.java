package com.bankBidding.auth;

import com.bankBidding.common.BizException;
import com.bankBidding.common.ErrorCode;
import com.bankBidding.config.AppProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

/**
 * JWT（HS256）签发与校验。
 *
 * <p>不依赖第三方 JWT 库：用 JDK 自带的 HmacSHA256 + Base64URL 实现，
 * 令牌格式与标准 JWT 完全一致（header.payload.signature），已有令牌继续有效、无需重新登录。
 * 这样部署包不再需要 jjwt 相关的加密组件依赖。
 */
@Component
public class JwtUtil {

    /** 与 jjwt 规则一致：按密钥长度选 HS256 / HS384 / HS512，历史令牌继续有效 */
    private final String alg;
    private static final Base64.Encoder B64_ENC = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder B64_DEC = Base64.getUrlDecoder();

    private final SecretKeySpec key;
    private final long ttlSeconds;
    private final ObjectMapper json;

    public JwtUtil(AppProperties props, ObjectMapper json) {
        byte[] bytes = props.getJwt().getSecret().getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("app.jwt.secret 必须至少 32 字节");
        }
        this.alg = bytes.length >= 64 ? "HS512" : bytes.length >= 48 ? "HS384" : "HS256";
        this.key = new SecretKeySpec(bytes, macName(alg));
        this.ttlSeconds = props.getJwt().getTtlSeconds();
        this.json = json;
    }

    /** 签发令牌 */
    public String issue(CurrentUser user) {
        long now = System.currentTimeMillis() / 1000;
        ObjectNode payload = json.createObjectNode();
        payload.put("sub", String.valueOf(user.userId()));
        payload.put("name", user.name());
        if (user.wecomUserid() != null) {
            payload.put("wecom", user.wecomUserid());
        }
        if (user.orgId() != null) {
            payload.put("orgId", user.orgId());
        }
        if (user.role() != null) {
            payload.put("role", user.role());
        }
        payload.put("iat", now);
        payload.put("exp", now + ttlSeconds);

        String head = B64_ENC.encodeToString(("{\"alg\":\"" + alg + "\",\"typ\":\"JWT\"}").getBytes(StandardCharsets.UTF_8));
        String body = B64_ENC.encodeToString(payload.toString().getBytes(StandardCharsets.UTF_8));
        String signingInput = head + "." + body;
        return signingInput + "." + sign(signingInput, alg);
    }

    /** 校验并解析令牌；任何异常统一按 401 处理 */
    public CurrentUser parse(String token) {
        try {
            if (token == null) {
                throw new IllegalArgumentException("empty token");
            }
            String[] parts = token.split("\\.");
            if (parts.length != 3) {
                throw new IllegalArgumentException("bad token");
            }
            String header = new String(B64_DEC.decode(parts[0]), StandardCharsets.UTF_8);
            String tokenAlg = json.readTree(header).path("alg").asText("HS256");
            String signingInput = parts[0] + "." + parts[1];
            // 常量时间比较，避免签名比对被计时攻击
            if (!MessageDigest.isEqual(
                    sign(signingInput, tokenAlg).getBytes(StandardCharsets.UTF_8),
                    parts[2].getBytes(StandardCharsets.UTF_8))) {
                throw new IllegalArgumentException("bad signature");
            }
            JsonNode c = json.readTree(B64_DEC.decode(parts[1]));
            long exp = c.path("exp").asLong(0);
            if (exp > 0 && exp < System.currentTimeMillis() / 1000) {
                throw new IllegalArgumentException("token expired");
            }
            Long orgId = c.hasNonNull("orgId") ? c.get("orgId").asLong() : null;
            return new CurrentUser(
                    Long.valueOf(c.path("sub").asText()),
                    c.path("name").asText(null),
                    c.path("wecom").asText(null),
                    orgId,
                    null,
                    c.path("role").asText(null),
                    null);
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException(ErrorCode.UNAUTHORIZED.code(), ErrorCode.UNAUTHORIZED.message());
        }
    }

    public long ttlSeconds() {
        return ttlSeconds;
    }

/** HS256/HS384/HS512 → JCA 的 HmacSHA256/HmacSHA384/HmacSHA512 */
    private static String macName(String algorithm) {
        return "HmacSHA" + algorithm.substring(2);
    }

    private String sign(String signingInput, String algorithm) {
        try {
            Mac mac = Mac.getInstance(macName(algorithm));
            mac.init(key);
            byte[] raw = mac.doFinal(signingInput.getBytes(StandardCharsets.UTF_8));
            return B64_ENC.encodeToString(raw);
        } catch (Exception e) {
            throw new IllegalStateException("JWT 签名失败", e);
        }
    }
}