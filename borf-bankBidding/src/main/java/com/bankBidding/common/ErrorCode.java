package com.bankBidding.common;

/**
 * 错误码表。前端 src/constants/errorCode.ts 必须与本文件保持一致。
 */
public enum ErrorCode {

    OK(0, "ok"),
    PARAM_INVALID(40000, "参数校验失败"),
    UNAUTHORIZED(40100, "登录已失效，请重新进入"),
    FORBIDDEN(40300, "无权限访问"),
    NOT_FOUND(40400, "数据不存在"),

    BID_ALREADY_SUBMITTED(40901, "本轮已申报，不可重复提交"),
    BID_STEP_MISMATCH(40902, "竞标量须为 %d 万元的整数倍"),
    BID_BELOW_MIN(40903, "申报值不得低于本轮下限"),
    BID_ABOVE_MAX(40904, "申报值不得超过上限"),
    ROUND_CLOSED(40905, "本轮未开放或已截止"),
    BID_AUDITED(40906, "已审核，不可变更"),
    SEASON_HAS_BID(40907, "该赛季已有申报记录，不可删除"),
    ROUND_HAS_BID(40908, "该轮已有申报记录，不可删除"),

    WECOM_AUTH_FAILED(41000, "企微身份校验失败，请退出重进"),
    USER_NOT_FOUND(41001, "当前企微账号未开通本应用权限，请联系劳动竞赛办公室"),
    USER_DISABLED(41002, "账号已停用"),

    SERVER_ERROR(50000, "服务繁忙，请稍后重试");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int code() {
        return code;
    }

    public String message() {
        return message;
    }

    public BizException ex() {
        return new BizException(code, message);
    }

    public BizException ex(String message) {
        return new BizException(code, message);
    }

    public BizException ex(Object... args) {
        return new BizException(code, String.format(message, args));
    }
}