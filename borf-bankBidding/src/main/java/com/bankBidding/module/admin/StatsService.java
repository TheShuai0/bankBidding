package com.bankBidding.module.admin;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bankBidding.auth.CurrentUser;
import com.bankBidding.common.ErrorCode;
import com.bankBidding.common.XlsxWriter;
import com.bankBidding.module.bid.entity.AllocTarget;
import com.bankBidding.module.bid.entity.Bid;
import com.bankBidding.module.bid.mapper.AllocTargetMapper;
import com.bankBidding.module.bid.mapper.BidMapper;
import com.bankBidding.module.bid.service.BidQuerySupport;
import com.bankBidding.module.system.entity.GateAmount;
import com.bankBidding.module.system.entity.IncentiveFee;
import com.bankBidding.module.system.entity.Metric;
import com.bankBidding.module.system.entity.Org;
import com.bankBidding.module.system.entity.Round;
import com.bankBidding.module.system.entity.Season;
import com.bankBidding.module.system.mapper.GateAmountMapper;
import com.bankBidding.module.system.mapper.IncentiveFeeMapper;
import com.bankBidding.module.system.service.OrgService;
import com.bankBidding.module.system.service.SeasonService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 管理端数据统计（桌面端三张表）：
 * <ul>
 *   <li>increment 增量表：支行本轮各指标竞标量；</li>
 *   <li>full 全量表：本轮 + 之前轮次累计竞标量 + 管理端设定的基础数据（分配目标）；</li>
 *   <li>incentive 激励费用表：按「本行本轮该项竞标量 ÷ 全行本轮该项总竞标量」分摊该轮该指标奖励费。</li>
 * </ul>
 */
@Service
public class StatsService {

    /** 单家支行单轮单项最多分得该项奖励费的 30% */
    public static final BigDecimal MAX_SHARE_RATE = new BigDecimal("0.30");

    private final SeasonService seasonService;
    private final OrgService orgService;
    private final BidQuerySupport support;
    private final BidMapper bidMapper;
    private final AllocTargetMapper allocMapper;
    private final IncentiveFeeMapper feeMapper;
    private final GateAmountMapper gateAmountMapper;

    public StatsService(SeasonService seasonService, OrgService orgService, BidQuerySupport support,
                        BidMapper bidMapper, AllocTargetMapper allocMapper, IncentiveFeeMapper feeMapper,
                        GateAmountMapper gateAmountMapper) {
        this.seasonService = seasonService;
        this.orgService = orgService;
        this.support = support;
        this.bidMapper = bidMapper;
        this.allocMapper = allocMapper;
        this.feeMapper = feeMapper;
        this.gateAmountMapper = gateAmountMapper;
    }

    public StatsDto.Table table(CurrentUser user, Long seasonId, Integer roundNo, String type) {
        if (!user.canConfig()) {
            throw ErrorCode.FORBIDDEN.ex("仅总行竞赛办公室可查看统计");
        }
        Season season = seasonService.byId(seasonId);
        List<Round> rounds = seasonService.rounds(seasonId);
        Round round = rounds.stream()
                .filter(r -> r.getRoundNo() != null && r.getRoundNo().equals(roundNo == null ? 0 : roundNo))
                .findFirst()
                .orElseGet(() -> rounds.isEmpty() ? null
                        : rounds.stream().filter(r -> "RUNNING".equals(r.getStatus())).findFirst()
                                .orElse(rounds.get(rounds.size() - 1)));
        int rn = round == null || round.getRoundNo() == null ? 1 : round.getRoundNo();
        List<Metric> metrics = seasonService.metrics(seasonId);
        List<Org> orgs = orgService.participating(seasonId);
        String t = type == null || type.isBlank() ? "increment" : type.toLowerCase();

        Map<Long, Map<String, Long>> allocByOrg = new HashMap<>();
        for (AllocTarget a : allocMapper.selectList(Wrappers.<AllocTarget>lambdaQuery()
                .eq(AllocTarget::getSeasonId, seasonId).eq(AllocTarget::getRoundNo, rn))) {
            allocByOrg.computeIfAbsent(a.getOrgId(), k -> new HashMap<>())
                    .put(a.getMetricCode(), a.getAllocValue() == null ? 0L : a.getAllocValue());
        }

        // 本轮申报 + 截至本轮的累计（含本轮）
        List<Bid> seasonBids = bidMapper.selectList(Wrappers.<Bid>lambdaQuery().eq(Bid::getSeasonId, seasonId));
        Map<Long, Map<String, Long>> addByOrg = new HashMap<>();
        Map<Long, Map<String, Long>> cumByOrg = new HashMap<>();
        for (Bid b : seasonBids) {
            if (!BidQuerySupport.EFFECTIVE.contains(b.getStatus()) || b.getRoundNo() == null) {
                continue;
            }
            long add = b.getAddValue() == null ? 0L : b.getAddValue();
            if (b.getRoundNo().equals(rn)) {
                addByOrg.computeIfAbsent(b.getOrgId(), k -> new HashMap<>()).merge(b.getMetricCode(), add, Long::sum);
            }
            if (b.getRoundNo() <= rn) {
                cumByOrg.computeIfAbsent(b.getOrgId(), k -> new HashMap<>()).merge(b.getMetricCode(), add, Long::sum);
            }
        }

        // 第 2/3 轮：上一轮某项未达门槛 → 本轮该项不可竞标（仅「增量表」用「未晋级」标记；
// 全量表展示的是累计量 + 分配目标，属于纯数据，不显示晋级状态）
        Map<Long, Map<String, Long>> prevAddByOrg = new HashMap<>();
        Map<String, Long> prevGates = new HashMap<>();
        Long prevRoundGate = null;
        if (rn >= 2 && "increment".equals(t)) {
            int prevRn = rn - 1;
            for (Bid b : seasonBids) {
                if (!BidQuerySupport.EFFECTIVE.contains(b.getStatus())
                        || b.getRoundNo() == null || b.getRoundNo() != prevRn) {
                    continue;
                }
                prevAddByOrg.computeIfAbsent(b.getOrgId(), k -> new HashMap<>())
                        .merge(b.getMetricCode(), b.getAddValue() == null ? 0L : b.getAddValue(), Long::sum);
            }
            for (GateAmount g : gateAmountMapper.selectList(Wrappers.<GateAmount>lambdaQuery()
                    .eq(GateAmount::getSeasonId, seasonId).eq(GateAmount::getRoundNo, prevRn))) {
                if (g.getAmount() != null) {
                    prevGates.put(g.getOrgClass() + '|' + g.getMetricCode(),
                            g.getAmount().setScale(0, RoundingMode.HALF_UP).longValue());
                }
            }
            Round pr = rounds.stream().filter(x -> x.getRoundNo() != null && x.getRoundNo() == prevRn)
                    .findFirst().orElse(null);
            prevRoundGate = pr == null ? null : pr.gateOf(null);
        }

        Map<String, Long> totals = new HashMap<>();
        if ("incentive".equals(t)) {
            for (Map<String, Long> m : addByOrg.values()) {
                m.forEach((code, v) -> totals.merge(code, v, Long::sum));
            }
        }
        Map<String, BigDecimal> fees = new HashMap<>();
        if ("incentive".equals(t)) {
            for (IncentiveFee f : feeMapper.selectList(Wrappers.<IncentiveFee>lambdaQuery()
                    .eq(IncentiveFee::getSeasonId, seasonId).eq(IncentiveFee::getRoundNo, rn))) {
                fees.put(f.getMetricCode(), f.getAmount() == null ? BigDecimal.ZERO : f.getAmount());
            }
        }

        // 激励费用表：每家支行「截至本轮」的累计费用 = 第 1..rn 轮各自分摊（含 30% 上限）之和
        Map<Long, BigDecimal> feeCumByOrg = "incentive".equals(t)
                ? feeByOrg(seasonId, rn)
                : Map.of();
        List<StatsDto.Row> rows = new ArrayList<>();
        // 激励费用表并列排序用：该行本轮最早一次提交时间
        Map<Long, LocalDateTime> submitByOrg = new HashMap<>();
        if ("incentive".equals(t)) {
            for (Bid b : seasonBids) {
                if (!BidQuerySupport.EFFECTIVE.contains(b.getStatus())
                        || b.getRoundNo() == null || b.getRoundNo() != rn || b.getSubmitTime() == null) {
                    continue;
                }
                submitByOrg.merge(b.getOrgId(), b.getSubmitTime(),
                        (a, c) -> a.isBefore(c) ? a : c);
            }
        }
        for (Org org : orgs) {
            Map<String, Long> add = addByOrg.getOrDefault(org.getId(), Map.of());
            Map<String, Long> cum = cumByOrg.getOrDefault(org.getId(), Map.of());
            Map<String, Long> alloc = allocByOrg.getOrDefault(org.getId(), Map.of());
            Long gate = round == null ? null : round.gateOf(org.getOrgClass());
            boolean participated = !add.isEmpty();
            boolean advanced = true;
            List<BigDecimal> values = new ArrayList<>();
            List<Boolean> notAdvanced = new ArrayList<>();
            BigDecimal total = BigDecimal.ZERO;

            // 激励费用表：第一列不再是「存款日均」的费用分摊，而是该行本轮投标金额（各项目加投合计，万元）；
            // 其余项目列仍显示各自的费用分摊，最后「本轮费用」列 = 该行本轮分摊合计（精确到元）。
            long bidTotal = 0L;
            if ("incentive".equals(t)) {
                for (Metric m : metrics) {
                    bidTotal += add.getOrDefault(m.getCode(), 0L);
                }
                values.add(BigDecimal.valueOf(bidTotal));
                notAdvanced.add(false);
            }

            boolean firstMetric = true;
            for (Metric m : metrics) {
                long addV = add.getOrDefault(m.getCode(), 0L);
                long cumV = cum.getOrDefault(m.getCode(), 0L);
                long allocV = alloc.getOrDefault(m.getCode(), 0L);
                BigDecimal v;
                switch (t) {
                    case "full" -> v = BigDecimal.valueOf(cumV + allocV);
                    case "incentive" -> {
                        long denom = totals.getOrDefault(m.getCode(), 0L);
                        BigDecimal fee = fees.getOrDefault(m.getCode(), BigDecimal.ZERO);
                        v = denom <= 0 ? BigDecimal.ZERO
                                : fee.multiply(BigDecimal.valueOf(addV))
                                        .divide(BigDecimal.valueOf(denom), 2, RoundingMode.HALF_UP);
                        // 单家支行单轮单项最多分得该项总额的 30%，超出部分不再分配（未分完也不强补）
                        BigDecimal cap = fee.multiply(MAX_SHARE_RATE).setScale(2, RoundingMode.DOWN);
                        if (v.compareTo(cap) > 0) {
                            v = cap;
                        }
                        // 该项目的分摊始终计入「本轮费用」总额；但第一列已被「本轮投标金额」占用，不再单独展示
                        total = total.add(v);
                        if (firstMetric) {
                            firstMetric = false;
                            continue;
                        }
                    }
                    default -> v = BigDecimal.valueOf(addV);
                }
                values.add(v);
                boolean na = false;
                if (rn >= 2 && "increment".equals(t)) {
                    Long pg = prevGates.get(org.getOrgClass() + '|' + m.getCode());
                    if (pg == null) {
                        pg = prevRoundGate;
                    }
                    long pa = prevAddByOrg.getOrDefault(org.getId(), Map.of()).getOrDefault(m.getCode(), 0L);
                    na = pg == null ? pa <= 0 : pa < pg;
                }
                notAdvanced.add(na);
                if (!"incentive".equals(t)) {
                    total = total.add(v);
                }
                if (gate != null && addV < gate) {
                    advanced = false;
                }
            }
            // 费用精确到整数（元）
            if ("incentive".equals(t)) {
                total = total.setScale(0, RoundingMode.HALF_UP);
            }
            BigDecimal feeCum = "incentive".equals(t)
                    ? feeCumByOrg.getOrDefault(org.getId(), BigDecimal.ZERO).setScale(0, RoundingMode.HALF_UP)
                    : null;
            LocalDateTime submitTime = "incentive".equals(t) ? submitByOrg.get(org.getId()) : null;
            rows.add(new StatsDto.Row(String.valueOf(org.getId()), org.getName(), org.getOrgClass(),
                    SeasonService.className(org.getOrgClass()), values, total,
                    round != null && round.isFinal() ? Boolean.TRUE : (participated ? advanced : Boolean.FALSE),
                    feeCum, submitTime, notAdvanced));
        }
        // 激励费用表按「累计费用 ↓ → 本轮费用 ↓ → 本轮投标时间 ↑」排序（无提交时间的排最后）
        if ("incentive".equals(t)) {
            rows.sort(Comparator
                    .comparing((StatsDto.Row r) -> r.feeCum() == null ? BigDecimal.ZERO : r.feeCum(),
                            Comparator.reverseOrder())
                    .thenComparing(r -> r.total() == null ? BigDecimal.ZERO : r.total(), Comparator.reverseOrder())
                    .thenComparing(StatsDto.Row::submitTime, Comparator.nullsLast(Comparator.naturalOrder())));
        }
        List<StatsDto.Metric> metricRefs;
        if ("incentive".equals(t)) {
            metricRefs = new ArrayList<>();
            metricRefs.add(new StatsDto.Metric("BID_TOTAL", "本轮投标金额"));
            metrics.stream().skip(1).forEach(m -> metricRefs.add(new StatsDto.Metric(m.getCode(), m.getName())));
        } else {
            metricRefs = metrics.stream().map(m -> new StatsDto.Metric(m.getCode(), m.getName())).toList();
        }
        return new StatsDto.Table(seasonId, season.getName(), rn, round == null ? null : round.getName(),
                t, metricRefs, rows);
    }

    /**
     * 每家支行「截至第 maxRound 轮」的累计激励费用（元）。
     * 每轮按「本行该项竞标量 ÷ 全行该项总量」分摊，单家单项不超过该项总额的 30%。
     */
    private Map<Long, BigDecimal> feeByOrg(Long seasonId, int maxRound) {
        Map<Long, BigDecimal> out = new HashMap<>();
        Map<Integer, Map<String, BigDecimal>> feeByRound = new HashMap<>();
        for (IncentiveFee f : feeMapper.selectList(Wrappers.<IncentiveFee>lambdaQuery()
                .eq(IncentiveFee::getSeasonId, seasonId))) {
            if (f.getRoundNo() == null || f.getRoundNo() > maxRound || f.getAmount() == null) {
                continue;
            }
            feeByRound.computeIfAbsent(f.getRoundNo(), k -> new HashMap<>())
                    .put(f.getMetricCode(), f.getAmount());
        }
        if (feeByRound.isEmpty()) {
            return out;
        }
        List<Bid> bids = bidMapper.selectList(Wrappers.<Bid>lambdaQuery().eq(Bid::getSeasonId, seasonId));
        for (Map.Entry<Integer, Map<String, BigDecimal>> e : feeByRound.entrySet()) {
            int rd = e.getKey();
            Map<String, BigDecimal> roundFee = e.getValue();
            Map<Long, Map<String, Long>> addByOrgRound = new HashMap<>();
            Map<String, Long> roundTotals = new HashMap<>();
            for (Bid b : bids) {
                if (!BidQuerySupport.EFFECTIVE.contains(b.getStatus())
                        || b.getRoundNo() == null || b.getRoundNo() != rd) {
                    continue;
                }
                long add = b.getAddValue() == null ? 0L : b.getAddValue();
                addByOrgRound.computeIfAbsent(b.getOrgId(), k -> new HashMap<>())
                        .merge(b.getMetricCode(), add, Long::sum);
                roundTotals.merge(b.getMetricCode(), add, Long::sum);
            }
            for (Map.Entry<Long, Map<String, Long>> oe : addByOrgRound.entrySet()) {
                BigDecimal sum = BigDecimal.ZERO;
                for (Map.Entry<String, Long> me : oe.getValue().entrySet()) {
                    BigDecimal f = roundFee.get(me.getKey());
                    long denom = roundTotals.getOrDefault(me.getKey(), 0L);
                    if (f == null || denom <= 0) {
                        continue;
                    }
                    BigDecimal share = f.multiply(BigDecimal.valueOf(me.getValue()))
                            .divide(BigDecimal.valueOf(denom), 2, RoundingMode.HALF_UP);
                    BigDecimal cap = f.multiply(MAX_SHARE_RATE).setScale(2, RoundingMode.DOWN);
                    if (share.compareTo(cap) > 0) {
                        share = cap;
                    }
                    sum = sum.add(share);
                }
                out.merge(oe.getKey(), sum, BigDecimal::add);
            }
        }
        return out;
    }

    /**
     * 大屏右侧「赛季汇总」：给定若干赛季，按 A/B/C 三类行归集各自的激励费用总额（元，整数）。
     * 口径与激励费用表的「累计费用」一致（各轮分摊之和，含 30% 上限）。
     */
    public StatsDto.FeeSummary feeSummary(CurrentUser user, List<Long> seasonIds) {
        if (!user.canConfig()) {
            throw ErrorCode.FORBIDDEN.ex("仅总行竞赛办公室可查看统计");
        }
        List<Season> seasons = new ArrayList<>();
        Map<Long, Map<Long, BigDecimal>> feeBySeason = new LinkedHashMap<>();
        Map<Long, Map<Long, Long>> bidBySeason = new LinkedHashMap<>();
        Map<Long, Org> orgById = new LinkedHashMap<>();
        List<StatsDto.FeeSummary.SeasonFee> rows = new ArrayList<>();
        BigDecimal ta = BigDecimal.ZERO, tb = BigDecimal.ZERO, tc = BigDecimal.ZERO;

        for (Long sid : seasonIds) {
            Season s = seasonService.byId(sid);
            seasons.add(s);
            Map<Long, BigDecimal> fee = feeByOrg(sid, Integer.MAX_VALUE);
            Map<Long, Long> bid = new HashMap<>();
            for (Bid b : bidMapper.selectList(Wrappers.<Bid>lambdaQuery().eq(Bid::getSeasonId, sid))) {
                if (!BidQuerySupport.EFFECTIVE.contains(b.getStatus()) || b.getRoundNo() == null) {
                    continue;
                }
                bid.merge(b.getOrgId(), b.getAddValue() == null ? 0L : b.getAddValue(), Long::sum);
            }
            feeBySeason.put(sid, fee);
            bidBySeason.put(sid, bid);
            BigDecimal a = BigDecimal.ZERO, b = BigDecimal.ZERO, c = BigDecimal.ZERO;
            for (Org o : orgService.participating(sid)) {
                orgById.putIfAbsent(o.getId(), o);
                BigDecimal v = fee.getOrDefault(o.getId(), BigDecimal.ZERO);
                String cls = o.getOrgClass() == null ? "" : o.getOrgClass().toUpperCase();
                switch (cls) {
                    case "A" -> a = a.add(v);
                    case "B" -> b = b.add(v);
                    default -> c = c.add(v);
                }
            }
            BigDecimal tot = a.add(b).add(c);
            rows.add(new StatsDto.FeeSummary.SeasonFee(sid, s.getName(),
                    a.setScale(0, RoundingMode.HALF_UP), b.setScale(0, RoundingMode.HALF_UP),
                    c.setScale(0, RoundingMode.HALF_UP), tot.setScale(0, RoundingMode.HALF_UP)));
            ta = ta.add(a);
            tb = tb.add(b);
            tc = tc.add(c);
        }

        // 每家支行：所选赛季的投标金额合计（万元）+ 激励费用合计（元）+ 各赛季明细
        List<StatsDto.FeeSummary.OrgFee> orgRows = new ArrayList<>();
        for (Org o : orgById.values()) {
            BigDecimal feeTotal = BigDecimal.ZERO;
            BigDecimal bidTotal = BigDecimal.ZERO;
            List<StatsDto.FeeSummary.Cell> cells = new ArrayList<>();
            for (Season s : seasons) {
                BigDecimal f = feeBySeason.getOrDefault(s.getId(), Map.of())
                        .getOrDefault(o.getId(), BigDecimal.ZERO);
                long bd = bidBySeason.getOrDefault(s.getId(), Map.of()).getOrDefault(o.getId(), 0L);
                cells.add(new StatsDto.FeeSummary.Cell(s.getId(), s.getName(),
                        BigDecimal.valueOf(bd), f.setScale(0, RoundingMode.HALF_UP)));
                feeTotal = feeTotal.add(f);
                bidTotal = bidTotal.add(BigDecimal.valueOf(bd));
            }
            String cls = o.getOrgClass() == null ? "" : o.getOrgClass().toUpperCase();
            orgRows.add(new StatsDto.FeeSummary.OrgFee(String.valueOf(o.getId()), o.getName(), cls,
                    bidTotal, feeTotal.setScale(0, RoundingMode.HALF_UP), cells));
        }

        // 排序：激励费用降序 → 存款降序 → 贷款降序 → 财富降序 → 投标金额降序
        List<String> tieKeywords = List.of("存款", "贷款", "财富");
        orgRows.sort((x, y) -> {
            int c = y.feeTotal().compareTo(x.feeTotal());
            if (c != 0) {
                return c;
            }
            for (String kw : tieKeywords) {
                BigDecimal vx = bidByKeyword(x, kw);
                BigDecimal vy = bidByKeyword(y, kw);
                c = vy.compareTo(vx);
                if (c != 0) {
                    return c;
                }
            }
            return y.bidTotal().compareTo(x.bidTotal());
        });

        BigDecimal tt = ta.add(tb).add(tc);
        return new StatsDto.FeeSummary(rows, new StatsDto.FeeSummary.Total(
                ta.setScale(0, RoundingMode.HALF_UP), tb.setScale(0, RoundingMode.HALF_UP),
                tc.setScale(0, RoundingMode.HALF_UP), tt.setScale(0, RoundingMode.HALF_UP)), orgRows);
    }

    /** 取某机构在「名称包含关键字」的赛季里的投标金额（用于并列排序）。 */
    private BigDecimal bidByKeyword(StatsDto.FeeSummary.OrgFee org, String keyword) {
        if (org.cells() == null) {
            return BigDecimal.ZERO;
        }
        return org.cells().stream()
                .filter(c -> c.seasonName() != null && c.seasonName().contains(keyword))
                .map(StatsDto.FeeSummary.Cell::bid)
                .findFirst()
                .orElse(BigDecimal.ZERO);
    }
    // ------------------------------------------------------------------
    // 导出 Excel（每轮一个 sheet）
    // ------------------------------------------------------------------

    /** 导出三张明细表之一：每轮一个工作表，列与页面一致（本轮费用/累计费用、全量表「累计」前缀）。 */
    public byte[] exportTable(CurrentUser user, Long seasonId, String type) throws IOException {
        if (!user.canConfig()) {
            throw ErrorCode.FORBIDDEN.ex("仅总行竞赛办公室可导出统计");
        }
        String t = type == null || type.isBlank() ? "increment" : type.toLowerCase();
        List<Round> rounds = seasonService.rounds(seasonId);
        List<XlsxWriter.Sheet> sheets = new ArrayList<>();
        if (rounds.isEmpty()) {
            sheets.add(new XlsxWriter.Sheet("第1轮", toRows(table(user, seasonId, null, t))));
        } else {
            for (Round r : rounds) {
                sheets.add(new XlsxWriter.Sheet("第" + r.getRoundNo() + "轮",
                        toRows(table(user, seasonId, r.getRoundNo(), t))));
            }
        }
        return XlsxWriter.write(sheets);
    }

    /** 导出「竞标汇总表」：单工作表，列为各所选赛季金额 + 激励费用。 */
    public byte[] exportFeeSummary(CurrentUser user, List<Long> seasonIds) throws IOException {
        StatsDto.FeeSummary data = feeSummary(user, seasonIds);
        List<List<Object>> rows = new ArrayList<>();
        List<Object> header = new ArrayList<>();
        header.add("支行");
        header.add("类别");
        for (StatsDto.FeeSummary.SeasonFee s : data.seasons()) {
            header.add(s.seasonName());
        }
        header.add("激励费用(元)");
        rows.add(header);
        for (StatsDto.FeeSummary.OrgFee o : data.orgs()) {
            List<Object> row = new ArrayList<>();
            row.add(o.orgName());
            row.add(SeasonService.className(o.orgClass()));
            for (StatsDto.FeeSummary.Cell c : o.cells()) {
                row.add(c.bid());
            }
            row.add(o.feeTotal());
            rows.add(row);
        }
        List<Object> total = new ArrayList<>();
        total.add("合计");
        total.add("");
        for (StatsDto.FeeSummary.SeasonFee s : data.seasons()) {
            total.add(s.a().add(s.b()).add(s.c()));
        }
        total.add(data.total().total());
        rows.add(total);
        return XlsxWriter.write(List.of(new XlsxWriter.Sheet("竞标汇总", rows)));
    }

    /** 统计表 → 二维数据（类别分组 + 组内按合计/费用降序，与页面阅读顺序一致）。 */
    private List<List<Object>> toRows(StatsDto.Table table) {
        boolean full = "full".equals(table.type());
        boolean incentive = "incentive".equals(table.type());
        List<Object> header = new ArrayList<>();
        header.add("序号");
        header.add("支行");
        header.add("类别");
        for (StatsDto.Metric m : table.metrics()) {
            // 与页面一致：全量表加「累计」前缀、增量表加「本轮」前缀
            String name = m.name();
            if (full && name != null && !name.startsWith("累计")) {
                name = "累计" + name;
            } else if (!full && !incentive && name != null && !name.startsWith("本轮")) {
                name = "本轮" + name;
            }
            header.add(name);
        }
        if (incentive) {
            header.add("本轮费用(元)");
            header.add("累计费用(元)");
        }
        List<List<Object>> rows = new ArrayList<>();
        rows.add(header);

        List<StatsDto.Row> sorted = new ArrayList<>(table.rows());
        sorted.sort(Comparator
                .comparing((StatsDto.Row r) -> r.orgClass() == null ? "" : r.orgClass())
                .thenComparing(r -> incentive && r.feeCum() != null ? r.feeCum() : r.total(),
                        Comparator.nullsLast(Comparator.reverseOrder())));
        String lastClass = null;
        int seq = 0;
        for (StatsDto.Row r : sorted) {
            if (!java.util.Objects.equals(lastClass, r.orgClass())) {
                lastClass = r.orgClass();
                seq = 0;
            }
            seq++;
            List<Object> row = new ArrayList<>();
            row.add(seq);
            row.add(r.orgName());
            row.add(r.className());
            for (BigDecimal v : r.values()) {
                row.add(v);
            }
            if (incentive) {
                row.add(r.total());
                row.add(r.feeCum());
            }
            rows.add(row);
        }
        return rows;
    }
    // ------------------------------------------------------------------
    // 激励费用配置
    // ------------------------------------------------------------------

    public List<StatsDto.FeeItem> fees(CurrentUser user, Long seasonId) {
        if (!user.canConfig()) {
            throw ErrorCode.FORBIDDEN.ex("仅总行竞赛办公室可配置激励费用");
        }
        seasonService.byId(seasonId);
        Map<String, StatsDto.FeeItem> map = new LinkedHashMap<>();
        for (IncentiveFee f : feeMapper.selectList(Wrappers.<IncentiveFee>lambdaQuery()
                .eq(IncentiveFee::getSeasonId, seasonId)
                .orderByAsc(IncentiveFee::getRoundNo))) {
            map.put(f.getRoundNo() + "|" + f.getMetricCode(),
                    new StatsDto.FeeItem(f.getRoundNo(), f.getMetricCode(), f.getAmount()));
        }
        return new ArrayList<>(map.values());
    }

    @Transactional(rollbackFor = Exception.class)
    public List<StatsDto.FeeItem> saveFees(CurrentUser user, Long seasonId, StatsDto.FeesReq req) {
        if (!user.canConfig()) {
            throw ErrorCode.FORBIDDEN.ex("仅总行竞赛办公室可配置激励费用");
        }
        seasonService.byId(seasonId);
        List<StatsDto.FeeItem> items = req.items() == null ? List.of() : req.items();
        for (StatsDto.FeeItem it : items) {
            if (it.roundNo() == null || it.roundNo() < 1) {
                throw ErrorCode.PARAM_INVALID.ex("轮次不合法");
            }
            if (it.amount() == null || it.amount().compareTo(BigDecimal.ZERO) < 0) {
                throw ErrorCode.PARAM_INVALID.ex("激励费用不能小于 0");
            }
        }
        feeMapper.delete(Wrappers.<IncentiveFee>lambdaQuery().eq(IncentiveFee::getSeasonId, seasonId));
        for (StatsDto.FeeItem it : items) {
            IncentiveFee f = new IncentiveFee();
            f.setSeasonId(seasonId);
            f.setRoundNo(it.roundNo());
            f.setMetricCode(it.metricCode());
            f.setAmount(it.amount());
            feeMapper.insert(f);
        }
        return fees(user, seasonId);
    }
}
