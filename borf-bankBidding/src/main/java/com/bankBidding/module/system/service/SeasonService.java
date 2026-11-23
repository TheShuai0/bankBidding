package com.bankBidding.module.system.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bankBidding.common.BizException;
import com.bankBidding.common.ErrorCode;
import com.bankBidding.domain.BidEngine;
import com.bankBidding.module.system.entity.Metric;
import com.bankBidding.module.system.entity.Round;
import com.bankBidding.module.system.entity.Season;
import com.bankBidding.module.system.entity.Tier;
import com.bankBidding.module.system.mapper.MetricMapper;
import com.bankBidding.module.system.mapper.RoundMapper;
import com.bankBidding.module.system.mapper.SeasonMapper;
import com.bankBidding.module.system.mapper.TierMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Service
public class SeasonService {

    private final SeasonMapper seasonMapper;
    private final RoundMapper roundMapper;
    private final MetricMapper metricMapper;
    private final TierMapper tierMapper;
    private final NoticeService noticeService;

    public SeasonService(SeasonMapper seasonMapper, RoundMapper roundMapper,
                         MetricMapper metricMapper, TierMapper tierMapper,
                         NoticeService noticeService) {
        this.seasonMapper = seasonMapper;
        this.roundMapper = roundMapper;
        this.metricMapper = metricMapper;
        this.tierMapper = tierMapper;
        this.noticeService = noticeService;
    }

    public static String className(String code) {
        if (code == null) {
            return "未分类";
        }
        return switch (code) {
            case "A" -> "A 类行";
            case "B" -> "B 类行";
            case "C" -> "C 类行";
            default -> code + " 类行";
        };
    }

    public Season current() {
        Season running = seasonMapper.selectOne(Wrappers.<Season>lambdaQuery()
                .eq(Season::getStatus, "RUNNING")
                .orderByDesc(Season::getId)
                .last("limit 1"));
        if (running != null) {
            return running;
        }
        Season latest = seasonMapper.selectOne(Wrappers.<Season>lambdaQuery()
                .orderByDesc(Season::getId).last("limit 1"));
        if (latest == null) {
            throw new BizException(ErrorCode.NOT_FOUND.code(), "尚未配置竞赛赛季");
        }
        return latest;
    }

    public Season byId(Long seasonId) {
        Season season = seasonMapper.selectById(seasonId);
        if (season == null) {
            throw new BizException(ErrorCode.NOT_FOUND.code(), "赛季不存在");
        }
        return season;
    }

    /**
     * 赛季全部轮次。读取时做两件事：
     * <ol>
     *   <li>按时间窗推进轮次状态（未开始 → 申报中 → 已截止）并落库；</li>
     *   <li>幂等补齐流程公告（竞赛开启、每轮开启/结束、下一轮预告、结果公示）。</li>
     * </ol>
     */
    public List<Round> rounds(Long seasonId) {
        List<Round> all = roundMapper.selectList(Wrappers.<Round>lambdaQuery()
                .eq(Round::getSeasonId, seasonId)
                .orderByAsc(Round::getRoundNo));
        // 只有「进行中」的赛季才按时间窗推进轮次状态：
        // 草稿赛季的轮次保持未开始，管理员才能改步长/门槛/时间窗（否则建完赛季就“已开启”改不了）
        Season s = seasonMapper.selectById(seasonId);
        if (s != null && "RUNNING".equals(s.getStatus())) {
            advanceByTime(all);
        }
        syncNotices(seasonId, all);
        return all;
    }

    public Round round(Long seasonId, int roundNo) {
        return rounds(seasonId).stream()
                .filter(x -> x.getRoundNo() != null && x.getRoundNo().intValue() == roundNo)
                .findFirst()
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND.code(), "第 " + roundNo + " 轮不存在"));
    }

    /** 当前轮次：优先取申报中，否则取最近一个已开始/已公示的轮次。 */
    public Round currentRound(Long seasonId) {
        List<Round> all = rounds(seasonId);
        if (all.isEmpty()) {
            throw new BizException(ErrorCode.NOT_FOUND.code(), "尚未配置竞标轮次");
        }
        // 优先落到「正在竞标」的轮次；没有则落到下一个「未开始」的轮次；
        // 都收官了才回退到最近一个已结束/已公示的轮次
        return all.stream().filter(Round::isRunning).findFirst()
                .orElseGet(() -> all.stream()
                        .filter(r -> "NOT_STARTED".equals(r.getStatus()))
                        .min(Comparator.comparing(Round::getRoundNo))
                        .orElseGet(() -> all.stream()
                                .filter(r -> !"NOT_STARTED".equals(r.getStatus()))
                                .max(Comparator.comparing(Round::getRoundNo))
                                .orElse(all.get(0))));
    }

    /** 最近一个已公示轮次；无则返回 null。 */
    public Round latestPublishedRound(Long seasonId) {
        return rounds(seasonId).stream()
                .filter(Round::isPublished)
                .max(Comparator.comparing(Round::getRoundNo))
                .orElse(null);
    }

    /** 下一轮（末轮返回 null）。 */
    public Round nextRound(Long seasonId, int roundNo) {
        return rounds(seasonId).stream()
                .filter(r -> r.getRoundNo() != null && r.getRoundNo() > roundNo)
                .min(Comparator.comparing(Round::getRoundNo))
                .orElse(null);
    }

    public int roundTotal(Long seasonId) {
        return rounds(seasonId).size();
    }

    public List<Metric> metrics(Long seasonId) {
        return metricMapper.selectList(Wrappers.<Metric>lambdaQuery()
                .eq(Metric::getSeasonId, seasonId)
                .orderByAsc(Metric::getSort));
    }

    public List<Tier> tiers(Long seasonId) {
        return tierMapper.selectList(Wrappers.<Tier>lambdaQuery()
                .eq(Tier::getSeasonId, seasonId)
                .orderByAsc(Tier::getMinQ));
    }

    public List<BidEngine.TierDef> tierDefs(Long seasonId) {
        return tiers(seasonId).stream()
                .map(t -> new BidEngine.TierDef(t.getCode(), t.getName(), t.getMinQ(), t.getMaxQ(),
                        t.getBaseScore(), t.getCoefHit(), t.getCoefBase(), t.getCoefBelow(), t.getTagClass()))
                .toList();
    }

    public Metric metric(Long seasonId, String code) {
        return metrics(seasonId).stream()
                .filter(m -> m.getCode().equalsIgnoreCase(code))
                .findFirst()
                .orElseThrow(() -> new BizException(ErrorCode.PARAM_INVALID.code(), "未知指标 " + code));
    }

    /** 本类首轮门槛（用于档位 Q）。 */
    public long firstGate(Long seasonId, String orgClass) {
        return rounds(seasonId).stream()
                .filter(r -> r.getRoundNo() != null && r.getRoundNo() == 1)
                .findFirst()
                .map(r -> {
                    Long g = r.gateOf(orgClass);
                    return g == null ? 0L : g;
                })
                .orElse(0L);
    }

    /** 轮次是否仍可申报（状态 RUNNING 且未过截止时间）。 */
    public boolean isOpenForBid(Round round, LocalDateTime now) {
        if (!round.isRunning()) {
            return false;
        }
        return round.getDeadlineAt() == null || !now.isAfter(round.getDeadlineAt());
    }

    // ------------------------------------------------------------------
    // 状态推进
    // ------------------------------------------------------------------

    /**
     * 轮次状态按时间窗自动推进：
     * <ul>
     *   <li>PUBLISHED / CLOSED 是终态，不再变（管理员延后截止时间时由 updateRound 显式恢复）；</li>
     *   <li>RUNNING 过了截止时间 → 自动 CLOSED；未过截止仍是 RUNNING（支持管理员提前开放）；</li>
     *   <li>NOT_STARTED 到达开始时间 → 自动 RUNNING；已过截止 → CLOSED。</li>
     * </ul>
     */
    private void advanceByTime(List<Round> list) {
        LocalDateTime now = LocalDateTime.now();
        for (Round r : list) {
            String next = nextStatus(r, now);
            if (next != null && !next.equals(r.getStatus())) {
                r.setStatus(next);
                roundMapper.updateById(r);
            }
        }
    }

    public static String nextStatus(Round r, LocalDateTime now) {
        String st = r.getStatus();
        if ("PUBLISHED".equals(st) || "CLOSED".equals(st)) {
            return null;
        }
        boolean started = r.getStartTime() != null && !now.isBefore(r.getStartTime());
        boolean over = r.getDeadlineAt() != null && !now.isBefore(r.getDeadlineAt());
        if ("RUNNING".equals(st)) {
            return over ? "CLOSED" : "RUNNING";
        }
        if (over) {
            return "CLOSED";
        }
        return started ? "RUNNING" : "NOT_STARTED";
    }

    // ------------------------------------------------------------------
    // 流程公告
    // ------------------------------------------------------------------

    private void syncNotices(Long seasonId, List<Round> rounds) {
        Season season = seasonMapper.selectById(seasonId);
        if (season == null) {
            return;
        }
        String status = season.getStatus();
        String name = season.getName() == null ? "本次劳动竞赛" : season.getName();
        if (("RUNNING".equals(status) || "FINISHED".equals(status)) && !rounds.isEmpty()) {
            noticeService.ensure(seasonId, null, name + "正式开启",
                    name + "已正式开启。三项指标由总行下达分配目标，支行在分配目标之上自主申报竞标量；"
                            + "共 " + rounds.size() + " 轮，步长依次为 " + stepsText(rounds) + " 万元，竞标量须为当轮步长整数倍；"
                            + "累计竞标量不超过本指标分配目标。申报一经生效，竞赛周期内不得下调、不得变更。",
                    openAt(season), 0);
        }
        if ("FINISHED".equals(status)) {
            noticeService.ensure(seasonId, null, name + "已结束",
                    name + "已结束，感谢各支行参与。成绩以各轮公示结果与赛季计分为准，可在「我的」页查看最终得分。",
                    LocalDateTime.now(), 1);
        }
        // 草稿赛季不发轮次公告：轮次状态还没最终确定
        if ("RUNNING".equals(status) || "FINISHED".equals(status)) {
            noticeService.publishRoundNotices(season, rounds, false);
        }
    }

    /** 轮次可配置（≥1 轮），公告里的步长按实际配置拼接。 */
    private static String stepsText(List<Round> rounds) {
        return rounds.stream()
                .map(r -> r.getStepValue() == null ? "—" : String.format(Locale.US, "%,d", r.getStepValue()))
                .collect(Collectors.joining("／"));
    }

    /** 管理员改时间/开放/截止之后调用：按最新配置覆盖公告正文与时间。 */
    public void refreshNotices(Long seasonId) {
        Season season = seasonMapper.selectById(seasonId);
        if (season == null) {
            return;
        }
        noticeService.publishRoundNotices(season, rounds(seasonId), true);
    }

    /** 竞赛开启公告的时间：已经到赛季开始日就按开始日，否则按提前发布当天（避免出现“未来时间”的公告）。 */
    private static LocalDateTime openAt(Season season) {
        if (season.getStartDate() != null) {
            LocalDateTime at = season.getStartDate().atStartOfDay();
            if (!at.isAfter(LocalDateTime.now())) {
                return at;
            }
        }
        return LocalDateTime.now();
    }
}