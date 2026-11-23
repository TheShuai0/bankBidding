package com.bankBidding.module.admin;

import com.bankBidding.auth.UserContext;
import com.bankBidding.common.R;
import com.bankBidding.module.score.ScoreService;
import com.bankBidding.module.score.ScoreVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 竞赛配置与数据统计接口。仅「总行竞赛办公室」(HQ_ADMIN) 可调用；
 * 结果公示在 /api/hq，同样由竞赛办公室执行（已取消审批角色）。
 */
@Tag(name = "总行配置台")
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;
    private final AllocAdminService allocService;
    private final ScoreService scoreService;
    private final StatsService statsService;

    public AdminController(AdminService adminService, AllocAdminService allocService, ScoreService scoreService,
                           StatsService statsService) {
        this.adminService = adminService;
        this.allocService = allocService;
        this.scoreService = scoreService;
        this.statsService = statsService;
    }

    // ==================== 项目（指标）名称配置 ====================

    @Operation(summary = "赛季的项目列表（含可配置的名称）")
    @GetMapping("/seasons/{seasonId}/metrics")
    public R<List<AdminVo.Metric>> metrics(@PathVariable Long seasonId) {
        return R.ok(adminService.metrics(UserContext.require(), seasonId));
    }

    @Operation(summary = "修改项目名称")
    @PutMapping("/seasons/{seasonId}/metrics")
    public R<List<AdminVo.Metric>> saveMetrics(@PathVariable Long seasonId,
                                               @RequestBody List<AdminDto.MetricReq> req) {
        return R.ok(adminService.saveMetrics(UserContext.require(), seasonId, req));
    }

    @Operation(summary = "新增项目（数量可配置，编码自动生成）")
    @PostMapping("/seasons/{seasonId}/metrics")
    public R<List<AdminVo.Metric>> addMetric(@PathVariable Long seasonId,
                                             @RequestBody AdminDto.MetricCreateReq req) {
        return R.ok(adminService.addMetric(UserContext.require(), seasonId, req));
    }

    @Operation(summary = "删除项目（已有分配目标或竞标数据的项目不可删）")
    @DeleteMapping("/seasons/{seasonId}/metrics/{code}")
    public R<List<AdminVo.Metric>> deleteMetric(@PathVariable Long seasonId, @PathVariable String code) {
        return R.ok(adminService.deleteMetric(UserContext.require(), seasonId, code));
    }

    // ==================== 数据统计（桌面端三张表） ====================

    @Operation(summary = "统计表：增量 / 全量 / 激励费用")
    @GetMapping("/seasons/{seasonId}/stats")
    public R<StatsDto.Table> stats(@PathVariable Long seasonId,
                                   @RequestParam(required = false) Integer roundNo,
                                   @RequestParam(defaultValue = "increment") String type) {
        return R.ok(statsService.table(UserContext.require(), seasonId, roundNo, type));
    }

    @Operation(summary = "导出统计表（每轮一个 sheet）：type=increment/full/incentive")
    @GetMapping("/seasons/{seasonId}/stats/export")
    public org.springframework.http.ResponseEntity<byte[]> exportStats(@PathVariable Long seasonId,
                                                                      @RequestParam(defaultValue = "increment") String type) {
        try {
            byte[] data = statsService.exportTable(UserContext.require(), seasonId, type);
            return xlsx(data, "统计表-" + type);
        } catch (java.io.IOException e) {
            throw new IllegalStateException("导出 Excel 失败", e);
        }
    }

    @Operation(summary = "导出竞标汇总表（单 sheet）")
    @GetMapping("/fee-summary/export")
    public org.springframework.http.ResponseEntity<byte[]> exportFeeSummary(@RequestParam String seasonIds) {
        java.util.List<Long> ids = parseIds(seasonIds);
        try {
            byte[] data = statsService.exportFeeSummary(UserContext.require(), ids);
            return xlsx(data, "竞标汇总表");
        } catch (java.io.IOException e) {
            throw new IllegalStateException("导出 Excel 失败", e);
        }
    }

    /** 统一设置 xlsx 下载头（文件名做 RFC 5987 编码，兼容中文）。 */
    private org.springframework.http.ResponseEntity<byte[]> xlsx(byte[] data, String baseName) {
        String filename = baseName + "-" + java.time.LocalDateTime.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmm")) + ".xlsx";
        String encoded = java.net.URLEncoder.encode(filename, java.nio.charset.StandardCharsets.UTF_8)
                .replace("+", "%20");
        return org.springframework.http.ResponseEntity.ok()
                .header("Content-Type", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                .header("Content-Disposition", "attachment; filename=\"export.xlsx\"; filename*=UTF-8''" + encoded)
                .body(data);
    }

    private java.util.List<Long> parseIds(String seasonIds) {
        java.util.List<Long> ids = new java.util.ArrayList<>();
        if (seasonIds != null) {
            for (String part : seasonIds.split(",")) {
                String s = part.trim();
                if (!s.isEmpty()) {
                    ids.add(Long.valueOf(s));
                }
            }
        }
        return ids;
    }
    @Operation(summary = "多赛季激励费用汇总（大屏右侧「赛季汇总」，按 A/B/C 三类行）")
    @GetMapping("/fee-summary")
    public R<StatsDto.FeeSummary> feeSummary(@RequestParam String seasonIds) {
        java.util.List<Long> ids = new java.util.ArrayList<>();
        for (String part : seasonIds.split(",")) {
            String s = part.trim();
            if (!s.isEmpty()) {
                ids.add(Long.valueOf(s));
            }
        }
        return R.ok(statsService.feeSummary(UserContext.require(), ids));
    }

    @Operation(summary = "激励费用配置查询")
    @GetMapping("/seasons/{seasonId}/incentive-fees")
    public R<List<StatsDto.FeeItem>> fees(@PathVariable Long seasonId) {
        return R.ok(statsService.fees(UserContext.require(), seasonId));
    }

    @Operation(summary = "保存激励费用配置")
    @PutMapping("/seasons/{seasonId}/incentive-fees")
    public R<List<StatsDto.FeeItem>> saveFees(@PathVariable Long seasonId, @RequestBody StatsDto.FeesReq req) {
        return R.ok(statsService.saveFees(UserContext.require(), seasonId, req));
    }

    // ==================== 赛季 ====================

    @Operation(summary = "赛季列表")
    @GetMapping("/seasons")
    public R<List<AdminVo.Season>> seasons() {
        return R.ok(adminService.seasons(UserContext.require()));
    }

    @Operation(summary = "赛季详情")
    @GetMapping("/seasons/{id}")
    public R<AdminVo.Season> season(@PathVariable Long id) {
        return R.ok(adminService.season(UserContext.require(), id));
    }

    @Operation(summary = "新建赛季（自动继承指标、档位与参与行社）")
    @PostMapping("/seasons")
    public R<AdminVo.Season> createSeason(@RequestBody AdminDto.SeasonReq req) {
        return R.ok(adminService.createSeason(UserContext.require(), req));
    }

    @Operation(summary = "修改赛季")
    @PutMapping("/seasons/{id}")
    public R<AdminVo.Season> updateSeason(@PathVariable Long id, @RequestBody AdminDto.SeasonReq req) {
        return R.ok(adminService.updateSeason(UserContext.require(), id, req));
    }

    @Operation(summary = "删除赛季（有申报记录时拒绝）")
    @DeleteMapping("/seasons/{id}")
    public R<Void> deleteSeason(@PathVariable Long id) {
        adminService.deleteSeason(UserContext.require(), id);
        return R.ok();
    }

    @Operation(summary = "发布赛季（草稿 → 进行中，要求分配目标已全部下达）")
    @PostMapping("/seasons/{id}/publish")
    public R<AdminVo.Season> publishSeason(@PathVariable Long id) {
        return R.ok(adminService.publishSeason(UserContext.require(), id));
    }

    @Operation(summary = "结束赛季")
    @PostMapping("/seasons/{id}/finish")
    public R<AdminVo.Season> finishSeason(@PathVariable Long id) {
        return R.ok(adminService.finishSeason(UserContext.require(), id));
    }

    // ==================== 轮次 ====================

    @Operation(summary = "轮次列表")
    @GetMapping("/seasons/{seasonId}/rounds")
    public R<List<AdminVo.Round>> rounds(@PathVariable Long seasonId) {
        return R.ok(adminService.rounds(UserContext.require(), seasonId));
    }

    @Operation(summary = "新建轮次")
    @PostMapping("/seasons/{seasonId}/rounds")
    public R<AdminVo.Round> createRound(@PathVariable Long seasonId, @RequestBody AdminDto.RoundReq req) {
        return R.ok(adminService.createRound(UserContext.require(), seasonId, req));
    }

    @Operation(summary = "修改轮次（未开启可改步长/门槛；时间可改）")
    @PutMapping("/seasons/{seasonId}/rounds/{roundNo}")
    public R<AdminVo.Round> updateRound(@PathVariable Long seasonId, @PathVariable Integer roundNo,
                                        @RequestBody AdminDto.RoundReq req) {
        return R.ok(adminService.updateRound(UserContext.require(), seasonId, roundNo, req));
    }

    @Operation(summary = "删除轮次（有申报记录时拒绝）")
    @DeleteMapping("/seasons/{seasonId}/rounds/{roundNo}")
    public R<Void> deleteRound(@PathVariable Long seasonId, @PathVariable Integer roundNo) {
        adminService.deleteRound(UserContext.require(), seasonId, roundNo);
        return R.ok();
    }

    @Operation(summary = "开放本轮（未开始 → 申报中）")
    @PostMapping("/seasons/{seasonId}/rounds/{roundNo}/open")
    public R<AdminVo.Round> openRound(@PathVariable Long seasonId, @PathVariable Integer roundNo) {
        return R.ok(adminService.openRound(UserContext.require(), seasonId, roundNo));
    }

    @Operation(summary = "截止本轮（申报中 → 已截止）")
    @PostMapping("/seasons/{seasonId}/rounds/{roundNo}/close")
    public R<AdminVo.Round> closeRound(@PathVariable Long seasonId, @PathVariable Integer roundNo) {
        return R.ok(adminService.closeRound(UserContext.require(), seasonId, roundNo));
    }

    // ==================== 参与行社 ====================

    @Operation(summary = "参与行社选项")
    @GetMapping("/seasons/{seasonId}/orgs")
    public R<List<AdminVo.OrgOption>> orgs(@PathVariable Long seasonId) {
        return R.ok(adminService.orgOptions(UserContext.require(), seasonId));
    }

    @Operation(summary = "保存参与行社（全量覆盖）")
    @PutMapping("/seasons/{seasonId}/orgs")
    public R<List<AdminVo.OrgOption>> saveOrgs(@PathVariable Long seasonId, @RequestBody AdminDto.OrgsReq req) {
        return R.ok(adminService.saveOrgs(UserContext.require(), seasonId, req));
    }

    // ==================== 目标分配 ====================

    @Operation(summary = "分配目标矩阵（按轮次：行社 × 三项指标；roundNo 缺省取进行中轮次）")
    @GetMapping("/seasons/{seasonId}/alloc-targets")
    public R<AdminVo.AllocMatrix> allocTargets(@PathVariable Long seasonId,
                                              @RequestParam(required = false) Integer roundNo) {
        return R.ok(allocService.allocMatrix(UserContext.require(), seasonId, roundNo));
    }

    @Operation(summary = "保存某轮分配目标（issue=true 时同时下达）")
    @PutMapping("/seasons/{seasonId}/alloc-targets")
    public R<AdminVo.AllocMatrix> saveAllocTargets(@PathVariable Long seasonId,
                                                   @RequestParam(required = false) Integer roundNo,
                                                   @RequestBody AdminDto.AllocReq req) {
        return R.ok(allocService.saveAlloc(UserContext.require(), seasonId, roundNo, req));
    }

    @Operation(summary = "撤回某轮某行社分配目标（该轮已有申报时拒绝）")
    @PostMapping("/seasons/{seasonId}/alloc-targets/withdraw")
    public R<AdminVo.AllocMatrix> withdrawAlloc(@PathVariable Long seasonId,
                                                @RequestParam(required = false) Integer roundNo,
                                                @RequestBody AdminDto.WithdrawReq req) {
        return R.ok(allocService.withdraw(UserContext.require(), seasonId, roundNo, req));
    }

    // ==================== 门槛与类别 ====================

    @Operation(summary = "三轮步长与晋级门槛")
    @GetMapping("/seasons/{seasonId}/gates")
    public R<List<AdminVo.Round>> gates(@PathVariable Long seasonId) {
        return R.ok(allocService.gates(UserContext.require(), seasonId));
    }

    @Operation(summary = "保存步长/门槛（已开启轮次不可改；超 80% 需 confirm）")
    @PutMapping("/seasons/{seasonId}/gates")
    public R<List<AdminVo.Round>> saveGates(@PathVariable Long seasonId, @RequestBody AdminDto.GatesReq req) {
        return R.ok(allocService.saveGates(UserContext.require(), seasonId, req));
    }

    @Operation(summary = "晋级门槛（万元，轮次 × 类别 × 指标）")
    @GetMapping("/seasons/{seasonId}/gate-amounts")
    public R<List<AdminVo.GateAmountItem>> gateAmounts(@PathVariable Long seasonId) {
        return R.ok(adminService.gateAmounts(UserContext.require(), seasonId));
    }

    @Operation(summary = "保存晋级门槛（万元）")
    @PutMapping("/seasons/{seasonId}/gate-amounts")
    public R<List<AdminVo.GateAmountItem>> saveGateAmounts(@PathVariable Long seasonId,
                                                           @RequestBody AdminDto.GateAmountsReq req) {
        return R.ok(adminService.saveGateAmounts(UserContext.require(), seasonId, req));
    }

    @Operation(summary = "档位与分数配置")
    @GetMapping("/seasons/{seasonId}/tiers")
    public R<List<AdminVo.TierItem>> tiers(@PathVariable Long seasonId) {
        return R.ok(adminService.tiers(UserContext.require(), seasonId));
    }

    @Operation(summary = "保存档位与分数（Q 区间 + 基本分）")
    @PutMapping("/seasons/{seasonId}/tiers")
    public R<List<AdminVo.TierItem>> saveTiers(@PathVariable Long seasonId, @RequestBody AdminDto.TiersReq req) {
        return R.ok(adminService.saveTiers(UserContext.require(), seasonId, req));
    }

    @Operation(summary = "机构类别维护")
    @GetMapping("/seasons/{seasonId}/classes")
    public R<AdminVo.ClassMatrix> classes(@PathVariable Long seasonId) {
        return R.ok(allocService.classes(UserContext.require(), seasonId));
    }

    @Operation(summary = "保存机构类别（仅对未开始轮次生效）")
    @PutMapping("/seasons/{seasonId}/classes")
    public R<AdminVo.ClassMatrix> saveClasses(@PathVariable Long seasonId,
                                              @RequestBody AdminDto.ClassesReq req) {
        return R.ok(allocService.saveClasses(UserContext.require(), seasonId, req));
    }

    // ==================== 实绩与计分 ====================

    @Operation(summary = "实绩矩阵（机构 × 三项指标）")
    @GetMapping("/seasons/{seasonId}/perf")
    public R<List<ScoreVO.PerfRow>> perf(@PathVariable Long seasonId) {
        return R.ok(scoreService.perf(seasonId));
    }

    @Operation(summary = "批量保存实绩")
    @PutMapping("/seasons/{seasonId}/perf")
    public R<List<ScoreVO.PerfRow>> savePerf(@PathVariable Long seasonId, @RequestBody AdminDto.PerfReq req) {
        scoreService.savePerf(UserContext.require(), seasonId,
                req.rows() == null ? List.of() : req.rows());
        return R.ok(scoreService.perf(seasonId));
    }

    @Operation(summary = "赛季计分结果")
    @GetMapping("/seasons/{seasonId}/score")
    public R<ScoreVO.SeasonScore> score(@PathVariable Long seasonId) {
        return R.ok(scoreService.seasonScore(seasonId));
    }

    @Operation(summary = "生成计分（校验未审完/未公示申报）")
    @PostMapping("/seasons/{seasonId}/score/generate")
    public R<ScoreVO.SeasonScore> generateScore(@PathVariable Long seasonId) {
        return R.ok(scoreService.generate(UserContext.require(), seasonId));
    }

    @Operation(summary = "发布计分结果")
    @PostMapping("/seasons/{seasonId}/score/publish")
    public R<ScoreVO.SeasonScore> publishScore(@PathVariable Long seasonId) {
        scoreService.publish(UserContext.require(), seasonId);
        return R.ok(scoreService.seasonScore(seasonId));
    }

    @Operation(summary = "撤回计分发布")
    @PostMapping("/seasons/{seasonId}/score/withdraw")
    public R<ScoreVO.SeasonScore> withdrawScore(@PathVariable Long seasonId) {
        scoreService.withdraw(UserContext.require(), seasonId);
        return R.ok(scoreService.seasonScore(seasonId));
    }

    // ==================== 行社档案 ====================

    @Operation(summary = "行社全量档案")
    @GetMapping("/orgs")
    public R<List<AdminVo.OrgItem>> allOrgs() {
        return R.ok(adminService.allOrgs(UserContext.require()));
    }

    @Operation(summary = "新增行社（编码留空自动生成）")
    @PostMapping("/orgs")
    public R<AdminVo.OrgItem> createOrg(@RequestBody AdminDto.OrgReq req) {
        return R.ok(adminService.createOrg(UserContext.require(), req));
    }

    @Operation(summary = "修改行社")
    @PutMapping("/orgs/{id}")
    public R<AdminVo.OrgItem> updateOrg(@PathVariable Long id, @RequestBody AdminDto.OrgReq req) {
        return R.ok(adminService.updateOrg(UserContext.require(), id, req));
    }

    @Operation(summary = "删除行社（有申报记录的不可删）")
    @DeleteMapping("/orgs/{id}")
    public R<Void> deleteOrg(@PathVariable Long id) {
        adminService.deleteOrg(UserContext.require(), id);
        return R.ok();
    }

    @Operation(summary = "实绩录入结构（供前端渲染表头）")
    @GetMapping("/seasons/{seasonId}/perf/meta")
    public R<Map<String, Object>> perfMeta(@PathVariable Long seasonId) {
        return R.ok(scoreService.perfMeta(seasonId));
    }
}