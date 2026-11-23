package com.bankBidding.auth;

/**
 * 口令工具（**明文存储**）。
 * <p>按需求取消加密：数据库 `sys_user.password_hash` 直接保存明文口令，
 * 校验时做字符串比较；改动口令时也直接写明文。</p>
 */
public final class PasswordHasher {

    private PasswordHasher() {
    }

    /** 返回明文口令本身（保留方法名以兼容调用方）。 */
    public static String hash(String raw) {
        return raw == null ? null : raw.trim();
    }

    /** 明文比较。 */
    public static boolean matches(String raw, String stored) {
        if (raw == null || stored == null) {
            return false;
        }
        return stored.equals(raw.trim());
    }
}