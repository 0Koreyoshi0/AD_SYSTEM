package com.adput.mall.auth;

import com.adput.common.constant.UserType;
import com.adput.common.jwt.JwtCodec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

/** 电商站自己的 JWT（与平台、媒体站的 token 互不通用）。 */
@Service
public class MallJwtService {

    private final String secret;
    private final long ttlMillis;

    public MallJwtService(@Value("${adput.mall.jwt-secret}") String secret,
                          @Value("${adput.mall.jwt-ttl-millis:28800000}") long ttlMillis) {
        this.secret = secret;
        this.ttlMillis = ttlMillis;
    }

    public String sign(MallLoginUser user) {
        return sign(user, ttlMillis);
    }

    public String sign(MallLoginUser user, long ttl) {
        long now = System.currentTimeMillis();
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("sub", user.userId());
        claims.put("type", user.userType().name());
        claims.put("uid", user.uid());
        claims.put("name", user.username());
        claims.put("iat", now);
        claims.put("exp", now + ttl);
        return JwtCodec.encode(claims, secret);
    }

    public MallLoginUser parse(String token) {
        Map<String, Object> claims = JwtCodec.decode(token, secret);
        Object uid = claims.get("uid");
        return new MallLoginUser(
                JwtCodec.asLong(claims.get("sub")),
                UserType.valueOf(String.valueOf(claims.get("type"))),
                uid == null ? null : String.valueOf(uid),
                String.valueOf(claims.get("name")));
    }
}
