package com.adput.platform.auth;

import com.adput.common.api.ErrorCode;
import com.adput.common.exception.BizException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtServiceTest {

    private static final String SECRET = "jwt-test-secret-0123456789-0123456789";
    private static final long TTL = 3_600_000L;

    private final JwtService jwtService = new JwtService(SECRET, TTL);

    @Test
    void signAndParse_正常token_还原用户信息() {
        String token = jwtService.sign(new LoginUser(7L, 3L, "ADMIN", "admin"));
        LoginUser parsed = jwtService.parse(token);
        assertEquals(7L, parsed.userId());
        assertEquals(3L, parsed.memberId());
        assertEquals("ADMIN", parsed.role());
        assertEquals("admin", parsed.username());
    }

    @Test
    void parse_过期token_抛40102() {
        String expired = jwtService.sign(new LoginUser(7L, 3L, "ADMIN", "admin"), -1_000L);
        BizException e = assertThrows(BizException.class, () -> jwtService.parse(expired));
        assertEquals(ErrorCode.TICKET_EXPIRED, e.errorCode());
    }

    @Test
    void parse_篡改签名_抛40101() {
        String token = jwtService.sign(new LoginUser(7L, 3L, "ADMIN", "admin"));
        String tampered = token.substring(0, token.length() - 2) + (token.endsWith("A") ? "BB" : "AA");
        BizException e = assertThrows(BizException.class, () -> jwtService.parse(tampered));
        assertEquals(ErrorCode.SIGN_INVALID, e.errorCode());
    }

    @Test
    void sign_不同用户_产出不同token() {
        String a = jwtService.sign(new LoginUser(1L, 1L, "ADMIN", "admin"));
        String b = jwtService.sign(new LoginUser(2L, 2L, "ADVERTISER", "advertiser1"));
        assertNotEquals(a, b);
    }
}
