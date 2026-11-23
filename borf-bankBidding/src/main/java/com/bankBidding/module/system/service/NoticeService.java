package com.bankBidding.module.system.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bankBidding.module.system.entity.Notice;
import com.bankBidding.module.system.entity.Round;
import com.bankBidding.module.system.entity.Season;
import com.bankBidding.module.system.mapper.NoticeMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 公告发布。
 * <p>竞赛流程会自动发公告：竞赛开启/结束、每轮开启/结束、上一轮结束时的下一轮预告、轮次结果公示。</p>
 * <p>两种写入方式：</p>
 * <ul>
 *   <li>{@link #ensure}：幂等发布，已存在同标题公告就跳过——用于每次读取时对齐，不会重复刷屏；</li>
 *   <li>{@link #upsert}（force）：内容与时间按最新配置刷新——用于管理员改完轮次时间之后，
 *       避免公告里还写着旧的时间窗。</li>
 * </ul>
 */
@Service
public class NoticeService {

    public static final String PUBLISHER = "劳动竞赛办公室";
    private static final DateTimeFormatter MD = DateTimeFormatter.ofPattern("MM-dd HH:mm");

    private final NoticeMapper noticeMapper;

    public NoticeService(NoticeMapper noticeMapper) {
        this.noticeMapper = noticeMapper;
    }

    public boolean ensure(Long seasonId, Integer roundNo, String title, String content,
                          LocalDateTime publishTime, int sort) {
        return upsert(seasonId, roundNo, title, content, publishTime, sort, false);
    }

    public boolean upsert(Long seasonId, Integer roundNo, String title, String content,
                          LocalDateTime publishTime, int sort, boolean force) {
        var q = Wrappers.<Notice>lambdaQuery()
                .eq(Notice::getSeasonId, seasonId)
                .eq(Notice::getTitle, title);
        if (roundNo == null) {
            q.isNull(Notice::getRoundNo);
        } else {
            q.eq(Notice::getRoundNo, roundNo);
        }
        Notice exists = noticeMapper.selectOne(q.last("limit 1"));
        LocalDateTime time = publishTime == null ? LocalDateTime.now() : publishTime;
        if (exists != null) {
            if (!force) {
                return false;
            }
            exists.setContent(content);
            exists.setPublishTime(time);
            exists.setSort(sort);
            noticeMapper.updateById(exists);
            return true;
        }
        Notice n = new Notice();
        n.setSeasonId(seasonId);
        n.setRoundNo(roundNo);
        n.setTitle(title);
        n.setContent(content);
        n.setPublisher(PUBLISHER);
        n.setPublishTime(time);
        n.setSort(sort);
        noticeMapper.insert(n);
        return true;
    }

    public void remove(Long seasonId, Integer roundNo, String title) {
        var q = Wrappers.<Notice>lambdaQuery()
                .eq(Notice::getSeasonId, seasonId)
                .eq(Notice::getTitle, title);
        if (roundNo == null) {
            q.isNull(Notice::getRoundNo);
        } else {
            q.eq(Notice::getRoundNo, roundNo);
        }
        noticeMapper.delete(q);
    }

    /** 删除该赛季的全部公告（赛季被删除时一并清理）。 */
    public void removeBySeason(Long seasonId) {
        noticeMapper.delete(Wrappers.<Notice>lambdaQuery().eq(Notice::getSeasonId, seasonId));
    }

    /** 按轮次当前状态发布/刷新公告。 */
    public void publishRoundNotices(Season season, List<Round> rounds, boolean force) {
        for (int i = 0; i < rounds.size(); i++) {
            Round r = rounds.get(i);
            int no = r.getRoundNo() == null ? i + 1 : r.getRoundNo();
            String cn = cn(no);
            if ("RUNNING".equals(r.getStatus())) {
                upsert(season.getId(), no, "第" + cn + "轮竞标已开启",
                        "第" + cn + "轮竞标于 " + md(r.getStartTime()) + " 正式开启，"
                                + md(r.getDeadlineAt()) + " 截止，本轮步长 " + fmt(r.getStepValue()) + " 万元。"
                                + gateSentence(r, "本轮") + "三项指标分别判定，某项达标该项进入下一轮，未达门槛仍可提交但止步本轮。",
                        at(r.getStartTime()), 10 + no, force);
            } else if ("CLOSED".equals(r.getStatus())) {
                upsert(season.getId(), no, "第" + cn + "轮竞标已结束",
                        "第" + cn + "轮竞标已于 " + md(r.getDeadlineAt())
                                + " 截止，进入总行审核环节；审核通过并公示后计分生效。",
                        at(r.getDeadlineAt()), 10 + no, force);
                Round next = i + 1 < rounds.size() ? rounds.get(i + 1) : null;
                if (next != null) {
                    int nn = next.getRoundNo() == null ? no + 1 : next.getRoundNo();
                    String ncn = cn(nn);
                    upsert(season.getId(), nn, "第" + ncn + "轮竞标预告",
                            "第" + ncn + "轮竞标将于 " + md(next.getStartTime()) + " 至 "
                                    + md(next.getDeadlineAt()) + " 开放，本轮步长 " + fmt(next.getStepValue())
                                    + " 万元。" + gateSentence(next, "本轮")
                                    + "仅在上一轮达门槛的指标可继续加投，请提前测算加码空间。",
                            at(r.getDeadlineAt()), 10 + nn, force);
                }
            } else if ("PUBLISHED".equals(r.getStatus())) {
                upsert(season.getId(), no, "第" + cn + "轮竞标结果已公示",
                        "第" + cn + "轮竞标结果已公示，计分生效。可在「战况」页查看本轮排名、累计竞标量与加投倍数。",
                        at(r.getPublicTime() != null ? r.getPublicTime() : r.getDeadlineAt()), 10 + no, force);
            }
        }
    }

    private static String gateSentence(Round r, String prefix) {
        if (r.isFinal()) {
            return "本轮为终轮，不设晋级门槛。";
        }
        return prefix + "晋级门槛：A 类 " + fmt(r.getGateA()) + " ／ B 类 " + fmt(r.getGateB())
                + " ／ C 类 " + fmt(r.getGateC()) + " 万元。";
    }

    private static String fmt(Long v) {
        return v == null ? "—" : String.format("%,d", v);
    }

    public static String md(LocalDateTime t) {
        return t == null ? "待定" : t.format(MD);
    }

    /** 公告时间不能出现在未来（提前开放/提前截止时按“当前时间”记）。 */
    public static LocalDateTime at(LocalDateTime t) {
        LocalDateTime now = LocalDateTime.now();
        return t == null || t.isAfter(now) ? now : t;
    }

    /** 1 → 一 … 12 → 十二（文案与原型/种子数据保持一致） */
    public static String cn(int no) {
        String[] d = {"零", "一", "二", "三", "四", "五", "六", "七", "八", "九"};
        if (no <= 0) {
            return String.valueOf(no);
        }
        if (no < 10) {
            return d[no];
        }
        if (no == 10) {
            return "十";
        }
        if (no < 20) {
            return "十" + d[no - 10];
        }
        return String.valueOf(no);
    }
}