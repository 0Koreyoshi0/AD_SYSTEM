package com.adput.platform.identity;

import com.adput.common.constant.SiteCode;
import com.adput.common.sign.SignUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 跨站票据：由平台用平台密钥签名，所有站点凭同一份 PLATFORM_SECRET 本地校验，
 * 因此站点之间无需互相认识、也不需要回调平台。
 */
@Service
public class TicketService {

    /** 票据签名用的固定 nonce 位，与普通 API 签名区分开。 */
    private static final String TICKET_SALT = "ticket";

    private final String platformSecret;
    private final long ttlMillis;

    public TicketService(@Value("${adput.platform.secret}") String platformSecret,
                         @Value("${adput.platform.ticket-ttl-seconds:1800}") long ttlSeconds) {
        this.platformSecret = platformSecret;
        this.ttlMillis = ttlSeconds * 1000L;
    }

    public String sign(String uid, long expireAt) {
        return SignUtil.sign(platformSecret, SiteCode.PLATFORM, uid, expireAt, TICKET_SALT);
    }

    public boolean matches(String uid, long expireAt, String ticket) {
        return SignUtil.verify(platformSecret, SiteCode.PLATFORM, uid, expireAt, TICKET_SALT, ticket);
    }

    public long ttlMillis() {
        return ttlMillis;
    }
}
