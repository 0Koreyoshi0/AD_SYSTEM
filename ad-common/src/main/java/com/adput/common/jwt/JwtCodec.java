package com.adput.common.jwt;

import com.adput.common.api.ErrorCode;
import com.adput.common.exception.BizException;
import com.fasterxml.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Map;

/**
 * 极简 JWT（HS256）编解码：{@code base64url(header).base64url(payload).base64url(HMAC-SHA256)}。
 *
 * <p>各站点用各自的密钥签发本域 token，彼此不通用——这正是「站点自治」的体现。</p>
 */
public final class JwtCodec {

    private static final String HEADER_JSON = "{\"alg\":\"HS256\",\"typ\":\"JWT\"}";
    private static final String ALGORITHM = "HmacSHA256";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private JwtCodec() {
    }

    public static String encode(Map<String, Object> claims, String secret) {
        try {
            String header = encodeBytes(HEADER_JSON.getBytes(StandardCharsets.UTF_8));
            String payload = encodeBytes(MAPPER.writeValueAsBytes(claims));
            String signature = encodeBytes(hmac(header + "." + payload, secret));
            return header + "." + payload + "." + signature;
        } catch (Exception e) {
            throw new IllegalStateException("JWT 签发失败", e);
        }
    }

    /**
     * 校验并解析；签名不合法抛 40101，已过期抛 40102。
     */
    public static Map<String, Object> decode(String token, String secret) {
        if (token == null || token.isBlank()) {
            throw new BizException(ErrorCode.SIGN_INVALID, "token 为空");
        }
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            throw new BizException(ErrorCode.SIGN_INVALID, "token 结构不合法");
        }
        String expected = encodeBytes(hmac(parts[0] + "." + parts[1], secret));
        if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), parts[2].getBytes(StandardCharsets.UTF_8))) {
            throw new BizException(ErrorCode.SIGN_INVALID, "token 签名不合法");
        }
        Map<String, Object> claims;
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> parsed = MAPPER.readValue(Base64.getUrlDecoder().decode(parts[1]), Map.class);
            claims = parsed;
        } catch (Exception e) {
            throw new BizException(ErrorCode.SIGN_INVALID, "token 载荷无法解析");
        }
        long exp = asLong(claims.get("exp"));
        if (exp > 0 && exp < System.currentTimeMillis()) {
            throw new BizException(ErrorCode.TICKET_EXPIRED, "登录已过期，请重新登录");
        }
        return claims;
    }

    public static long asLong(Object value) {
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

    private static byte[] hmac(String data, String secret) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), ALGORITHM));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("JWT 签名失败", e);
        }
    }

    private static String encodeBytes(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
