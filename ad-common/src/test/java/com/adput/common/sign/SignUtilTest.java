package com.adput.common.sign;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SignUtilTest {

    private static final String SECRET = "s3cr3t";
    private static final long TS = 1765456789012L;

    @Test
    void sign_相同入参_签名稳定() {
        String s1 = SignUtil.sign(SECRET, "mall", "U100001", TS, "n1");
        String s2 = SignUtil.sign(SECRET, "mall", "U100001", TS, "n1");
        assertEquals(s1, s2);
        assertFalse(s1.isBlank(), "签名不应为空");
    }

    @Test
    void verify_正确入参_通过() {
        String sign = SignUtil.sign(SECRET, "mall", "U100001", TS, "n1");
        assertTrue(SignUtil.verify(SECRET, "mall", "U100001", TS, "n1", sign));
    }

    @Test
    void verify_篡改uid_验签失败() {
        String sign = SignUtil.sign(SECRET, "mall", "U100001", TS, "n1");
        assertFalse(SignUtil.verify(SECRET, "mall", "U999999", TS, "n1", sign));
    }

    @Test
    void verify_篡改nonce_验签失败() {
        String sign = SignUtil.sign(SECRET, "mall", "U100001", TS, "n1");
        assertFalse(SignUtil.verify(SECRET, "mall", "U100001", TS, "n2", sign));
    }

    @Test
    void verify_不同密钥_验签失败() {
        String sign = SignUtil.sign(SECRET, "mall", "U100001", TS, "n1");
        assertFalse(SignUtil.verify("other-secret", "mall", "U100001", TS, "n1", sign));
    }
}
