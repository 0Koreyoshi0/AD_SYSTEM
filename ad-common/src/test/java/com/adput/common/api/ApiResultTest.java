package com.adput.common.api;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ApiResultTest {

    @Test
    void ok_携带数据且code为0() {
        ApiResult<String> r = ApiResult.ok("hello");
        assertEquals(0, r.code());
        assertEquals("hello", r.data());
    }

    @Test
    void fail_携带错误码与默认消息() {
        ApiResult<Void> r = ApiResult.fail(ErrorCode.SIGN_INVALID);
        assertEquals(40101, r.code());
        assertEquals("票据无效", r.msg());
    }

    @Test
    void fail_可覆盖消息() {
        ApiResult<Void> r = ApiResult.fail(ErrorCode.PARAM_INVALID, "uid 不能为空");
        assertEquals(40001, r.code());
        assertEquals("uid 不能为空", r.msg());
    }
}
