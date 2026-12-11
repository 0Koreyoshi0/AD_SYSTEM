package com.adput.common.api;

/**
 * 全局错误码（见方案 §4.5）。前端与跨站调用方按 code 分支处理，不解析 msg。
 */
public enum ErrorCode {

    OK(0, "成功"),
    PARAM_INVALID(40001, "参数不合法"),
    BIZ_RULE(40002, "业务规则校验失败"),
    SIGN_INVALID(40101, "票据无效"),
    TICKET_EXPIRED(40102, "票据已过期"),
    SITE_SECRET_INVALID(40103, "站点密钥错误"),
    SITE_DISABLED(40104, "站点已禁用"),
    NO_PERMISSION(40301, "无权限"),
    NOT_FOUND(40401, "资源不存在"),
    STATE_CONFLICT(40901, "状态冲突"),
    RATE_LIMITED(42901, "请求过于频繁"),
    INTERNAL_ERROR(50001, "系统内部错误"),
    DEPENDENCY_UNAVAILABLE(50002, "依赖服务不可用"),
    NO_AD(50301, "无可用广告");

    private final int code;
    private final String msg;

    ErrorCode(int code, String msg) {
        this.code = code;
        this.msg = msg;
    }

    /** 由数字码反查枚举，跨站透传错误时用；未知码归入 INTERNAL_ERROR。 */
    public static ErrorCode of(int code) {
        for (ErrorCode value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        return INTERNAL_ERROR;
    }

    public int code() {
        return code;
    }

    public String msg() {
        return msg;
    }
}
