package com.bankBidding.module.system;

import com.bankBidding.auth.CurrentUser;
import com.bankBidding.auth.UserContext;
import com.bankBidding.common.ErrorCode;
import com.bankBidding.common.R;
import com.bankBidding.module.bid.entity.AllocTarget;
import com.bankBidding.module.bid.service.BidQuerySupport;
import com.bankBidding.module.system.entity.Metric;
import com.bankBidding.module.system.entity.Org;
import com.bankBidding.module.system.entity.Round;
import com.bankBidding.module.system.entity.Season;
import com.bankBidding.module.system.entity.Tier;
import com.bankBidding.module.system.service.OrgService;
import com.bankBidding.module.system.service.SeasonService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 赛季/指标/档位/门槛等公共只读数据（支行与总行都用）。 */
@Tag(name = "赛季")
@RestController
@RequestMapping("/api/season")
public class SeasonController {

    private final SeasonService seasonService;
    private final OrgService orgService;
    private final BidQuerySupport support;

    public SeasonController(SeasonService seasonService, OrgService orgService, BidQuerySupport support) {
        this.seasonService = seasonService;
        this.orgService = orgService;
        this.support = support;
    }

    public record SeasonVO(Long id, String code, String name, String status, LocalDate startDate, LocalDate endDate,
                           int roundNo, int roundTotal, String roundStatus, String roundStatusText,
                           long stepValue, Long gate, LocalDateTime startAt, LocalDateTime deadlineAt,
                           long remainingSeconds, boolean finalRound, String scoreStatus) {
    }

    public record MetricVO(String code, String name, String unit, String color) {
    }

    public record TierVO(String code, String name, java.math.BigDecimal minQ, java.math.BigDecimal maxQ,
                         java.math.BigDecimal baseScore, String tagClass) {
    }

    public record GateVO(int roundNo, String name, String status, long stepValue, Long gateA, Long gateB,
                         Long gateC, java.math.BigDecimal capCoef, LocalDateTime startAt, LocalDateTime deadlineAt,
                         boolean finalRound) {
    }

    public record AllocVO(String orgName, String orgClass, String className,
                          List<Item> items) {
        public record Item(String code, String name, long alloc, String status, LocalDateTime issueTime) {
        }
    }

    @Operation(summary = "当前赛季与轮次")
    @GetMapping("/current")
    public R<SeasonVO> current() {
        Season season = seasonService.current();
        List<Round> rounds = seasonService.rounds(season.getId());
        Round round = seasonService.currentRound(season.getId());
        CurrentUser user = UserContext.get();
        String cls = user == null || user.orgId() == null ? null : orgService.byId(user.orgId()).getOrgClass();
        long remain = round.getDeadlineAt() == null ? 0
                : Math.max(0, Duration.between(LocalDateTime.now(), round.getDeadlineAt()).getSeconds());
        return R.ok(new SeasonVO(season.getId(), season.getCode(), season.getName(), season.getStatus(),
                season.getStartDate(), season.getEndDate(), round.getRoundNo(), rounds.size(),
                round.getStatus(), com.bankBidding.module.bid.service.BidService.roundStatusText(round),
                round.getStepValue() == null ? 1000L : round.getStepValue(), round.gateOf(cls),
                round.getStartTime(), round.getDeadlineAt(), remain, round.isFinal(), season.getScoreStatus()));
    }

    @Operation(summary = "赛季指标")
    @GetMapping("/metrics")
    public R<List<MetricVO>> metrics() {
        Season season = seasonService.current();
        List<MetricVO> out = new ArrayList<>();
        for (Metric m : seasonService.metrics(season.getId())) {
            out.add(new MetricVO(m.getCode(), m.getName(), m.getUnit(), m.getColor()));
        }
        return R.ok(out);
    }

    @Operation(summary = "档位配置")
    @GetMapping("/tiers")
    public R<List<TierVO>> tiers() {
        Season season = seasonService.current();
        List<TierVO> out = new ArrayList<>();
        for (Tier t : seasonService.tiers(season.getId())) {
            out.add(new TierVO(t.getCode(), t.getName(), t.getMinQ(), t.getMaxQ(), t.getBaseScore(), t.getTagClass()));
        }
        return R.ok(out);
    }

    @Operation(summary = "三轮步长与晋级门槛")
    @GetMapping("/gates")
    public R<List<GateVO>> gates() {
        Season season = seasonService.current();
        List<GateVO> out = new ArrayList<>();
        for (Round r : seasonService.rounds(season.getId())) {
            out.add(new GateVO(r.getRoundNo(), r.getName(), r.getStatus(),
                    r.getStepValue() == null ? 1000L : r.getStepValue(),
                    r.getGateA(), r.getGateB(), r.getGateC(), r.getCapCoef(),
                    r.getStartTime(), r.getDeadlineAt(), r.isFinal()));
        }
        return R.ok(out);
    }

    @Operation(summary = "本机构分配目标与类别")
    @GetMapping("/alloc-targets")
    public R<AllocVO> allocTargets() {
        CurrentUser user = UserContext.require();
        if (user.orgId() == null) {
            throw ErrorCode.FORBIDDEN.ex("当前账号未绑定机构");
        }
        Season season = seasonService.current();
        Org org = orgService.byId(user.orgId());
        int roundNo;
        try {
            roundNo = seasonService.currentRound(season.getId()).getRoundNo();
        } catch (com.bankBidding.common.BizException e) {
            roundNo = 1;
        }
        Map<String, AllocTarget> map = support.allocMap(season.getId(), user.orgId(), roundNo);
        List<AllocVO.Item> items = new ArrayList<>();
        for (Metric m : seasonService.metrics(season.getId())) {
            AllocTarget t = map.get(m.getCode());
            items.add(new AllocVO.Item(m.getCode(), m.getName(),
                    t == null || t.getAllocValue() == null ? 0L : t.getAllocValue(),
                    t == null ? "NOT_ISSUED" : t.getStatus(),
                    t == null ? null : t.getIssueTime()));
        }
        return R.ok(new AllocVO(org.getName(), org.getOrgClass(), SeasonService.className(org.getOrgClass()), items));
    }

    @Operation(summary = "机构类别一览（只读，供展示与筛选）")
    @GetMapping("/classes")
    public R<List<Map<String, Object>>> classes() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Org org : orgService.all()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("orgId", org.getId());
            m.put("orgName", org.getName());
            m.put("shortName", org.getShortName());
            m.put("orgClass", org.getOrgClass());
            m.put("className", SeasonService.className(org.getOrgClass()));
            out.add(m);
        }
        return R.ok(out);
    }
}