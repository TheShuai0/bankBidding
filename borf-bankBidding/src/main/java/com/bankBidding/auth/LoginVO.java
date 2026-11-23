package com.bankBidding.auth;

import java.util.List;

public record LoginVO(String token, long expiresIn, UserInfo userInfo, List<String> permissions) {

    public record UserInfo(
            Long userId,
            String name,
            String wecomUserid,
            Long orgId,
            String orgName,
            String role,
            String roleName,
            String jobTitle,
            String avatar
    ) {
    }

    /**
     * 权限点。前端只据此显隐入口，真正的判定在后端。
     * V1.0 口径：取消审批角色，竞赛办公室同时具备配置、看板与公示。
     */
    public static List<String> permissionsOf(String role) {
        return switch (role) {
            case "HQ_ADMIN" -> List.of(
                    "home:view", "rank:view", "mine:view", "hq:view",
                    "cfg:view", "cfg:manage", "hq:public");
            default -> List.of(
                    "home:view", "bid:view", "bid:submit", "mine:view");
        };
    }

    public static String roleNameOf(String role) {
        return switch (role) {
            case "HQ_ADMIN" -> "总行竞赛办公室";
            default -> "支行竞标人";
        };
    }
}