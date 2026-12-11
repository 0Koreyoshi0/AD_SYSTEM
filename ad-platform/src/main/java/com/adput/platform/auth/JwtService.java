package com.adput.platform.auth;

import com.adput.common.api.ErrorCode;
import com.adput.common.exception.BizException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 极简 JWT（HS256）：{@code base64url(header).base64url(payload).base64url(HMAC-SHA256)}。
 *
 * <p>只用到 sub / mid / role / name / iat / exp，因此不引入第三方 JWT 库。</p>
 */
@Service
public class JwtService {

    private static final String HEADER_JSON = "{\"alg\":\"HS256\",\"typ\":\"JWT\"}";
    private static final String ALGORITHM = "HmacSHA256";

    private final String secret;
    private final long ttlMillis;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public JwtService(@Value("${adput.jwt.secret}") String secret,
                      @Value("${adput.jwt.ttl-millis:28800000}") long ttlMillis) {
        this.secret = secret;
        this.ttlMillis = ttlMillis;
    }

    public String sign(LoginUser user) {
        return sign(user, ttlMillis);
    }

    public String sign(LoginUser user, long ttl) {
        long now = System.currentTimeMillis();
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("sub", user.userId());
        claims.put("mid", user.memberId());
        claims.put("role", user.role());
        claims.put("name", user.username());
        claims.put("iat", now);
        claims.put("exp", now + ttl);
        try {
            String header = encode(HEADER_JSON.getBytes(StandardCharsets.UTF_8));
            String payload = encode(objectMapper.writeValueAsBytes(claims));
            String signature = encode(hmac(header + "." + payload));
            return header + "." + payload + "." + signature;
        } catch (Exception e) {
            throw new IllegalStateException("JWT 签发失败", e);
        }
    }

    public LoginUser parse(String token) {
        if (token == null || token.isBlank()) {
            throw new BizException(ErrorCode.SIGN_INVALID, "token 为空");
        }
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            throw new BizException(ErrorCode.SIGN_INVALID, "token 结构不合法");
        }
        String expected = encode(hmac(parts[0] + "." + parts[1]));
        if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), parts[2].getBytes(StandardCharsets.UTF_8))) {
            throw new BizException(ErrorCode.SIGN_INVALID, "token 签名不合法");
        }
        Map<?, ?> claims;
        try {
            claims = objectMapper.readValue(Base64.getUrlDecoder().decode(parts[1]), Map.class);
        } catch (Exception e) {
            throw new BizException(ErrorCode.SIGN_INVALID, "token 载荷无法解析");
        }
        long exp = asLong(claims.get("exp"));
        if (exp < System.currentTimeMillis()) {
            throw new BizException(ErrorCode.TICKET_EXPIRED, "登录已过期，请重新登录");
        }
        return new LoginUser(
                asLong(claims.get("sub")),
                asLong(claims.get("mid")),
                String.valueOf(claims.get("role")),
                String.valueOf(claims.get("name")));
    }

    private long asLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value == null) {
            return 0L;
        }
        try {
            return Long.parseLong(value.toString());
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private byte[] hmac(String data) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), ALGORITHM));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("JWT 签名失败", e);
        }
    }

    private static String encode(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
