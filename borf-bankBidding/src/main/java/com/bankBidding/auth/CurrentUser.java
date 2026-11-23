package com.bankBidding.auth;

/**
 * 登录态用户。由 JWT 解析得到，请求结束后清理。
 *
 * 角色权限口径（V1.0）：
 *   HQ_ADMIN      总行竞赛办公室 —— 配置（赛季/轮次/参与行社/目标）＋ 全行看板 ＋ 结果公示
 *   BRANCH_BIDDER 支行           —— 申报、撤回、查看本行记录
 *
 * 已取消「行领导（审核）」角色与审批环节：不再需要审核申报。
 */
public record CurrentUser(
        Long userId,
        String name,
        String wecomUserid,
        Long orgId,
        String orgName,
        String role,
        String jobTitle
) {

    public boolean isHq() {
        return "HQ_ADMIN".equals(role) || "HQ_LEADER".equals(role);
    }

    /** 公示与结果发布：无审批环节后由竞赛办公室执行 */
    public boolean canAudit() {
        return "HQ_ADMIN".equals(role) || "HQ_LEADER".equals(role);
    }

    /** 竞赛配置：竞赛办公室 */
    public boolean canConfig() {
        return "HQ_ADMIN".equals(role);
    }
}