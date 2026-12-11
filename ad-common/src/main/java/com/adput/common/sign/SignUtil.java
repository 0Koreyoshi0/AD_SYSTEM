package com.adput.common.sign;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;

/**
 * 跨站票据签名：{@code Base64URL(HMAC-SHA256(secret, siteCode|uid|ts|nonce))}。
 *
 * <p>站点之间不共享会话，登录态靠 URL 携带 uid + 本签名表达；校验方用各自持有但两侧一致的
 * {@code app_secret} 重算并比较。比较走 {@link MessageDigest#isEqual} 防时序攻击。</p>
 */
public final class SignUtil {

    /** 时间窗：±5 分钟。 */
    public static final long WINDOW_MS = 300_000L;

    private static final String ALGORITHM = "HmacSHA256";

    private SignUtil() {
    }

    public static String sign(String secret, String siteCode, String uid, long ts, String nonce) {
        String payload = payload(siteCode, uid, ts, nonce);
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(requireSecret(secret).getBytes(StandardCharsets.UTF_8), ALGORITHM));
            byte[] digest = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 计算失败", e);
        }
    }

    public static boolean verify(String secret, String siteCode, String uid, long ts, String nonce, String sign) {
        if (sign == null || sign.isBlank()) {
            return false;
        }
        String expected = sign(secret, siteCode, uid, ts, nonce);
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                sign.getBytes(StandardCharsets.UTF_8));
    }

    /** 判定时间戳是否在允许的时间窗内（防重放的第一道闸）。 */
    public static boolean withinWindow(long ts, long now) {
        return Math.abs(now - ts) <= WINDOW_MS;
    }

    private static String payload(String siteCode, String uid, long ts, String nonce) {
        return nullToEmpty(siteCode) + "|" + nullToEmpty(uid) + "|" + ts + "|" + nullToEmpty(nonce);
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static String requireSecret(String secret) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException("secret 不能为空");
        }
        return secret;
    }
}
