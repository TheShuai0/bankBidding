package com.bankBidding.module.home;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bankBidding.auth.CurrentUser;
import com.bankBidding.module.bid.service.BidService;
import com.bankBidding.module.bid.vo.BidPanelVO;
import com.bankBidding.module.rank.RankService;
import com.bankBidding.module.rank.RankVO;
import com.bankBidding.module.system.entity.Notice;
import com.bankBidding.module.system.mapper.NoticeMapper;
import com.bankBidding.module.system.service.SeasonService;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 工作台聚合。 */
@Service
public class HomeService {

    private final SeasonService seasonService;
    private final BidService bidService;
    private final RankService rankService;
    private final NoticeMapper noticeMapper;

    public HomeService(SeasonService seasonService, BidService bidService,
                       RankService rankService, NoticeMapper noticeMapper) {
        this.seasonService = seasonService;
        this.bidService = bidService;
        this.rankService = rankService;
        this.noticeMapper = noticeMapper;
    }

    public HomeVO summary(CurrentUser user) {
        BidPanelVO p = bidService.panel(user, null);
        RankVO rank = rankService.rank(user, "all", null);

        List<HomeVO.MetricBrief> metrics = new ArrayList<>();
        for (BidPanelVO.Item it : p.items()) {
            metrics.add(new HomeVO.MetricBrief(it.code(), it.name(), it.color(),
                    it.alloc(), it.add(), it.cum(), it.target(), it.q(), it.tierName(), it.tagClass(), it.gateOk()));
        }

        long remain = p.deadlineAt() == null ? 0
                : Math.max(0, Duration.between(LocalDateTime.now(), p.deadlineAt()).getSeconds());
        String tip;
        if (p.notIssued()) {
            tip = "分配目标尚未下发，请联系总行";
        } else if (p.skipped()) {
            tip = "本轮已标记不参与";
        } else if (p.submitted()) {
            tip = "本轮已提交，等待审核";
        } else if (!p.roundStatus().equals("RUNNING")) {
            tip = "本轮" + p.roundStatusText();
        } else if (p.finalRound()) {
            tip = "终轮申报中，不设晋级门槛";
        } else if (p.advFails().isEmpty()) {
            tip = "三项均达门槛，提交后可进入下一轮";
        } else {
            tip = String.join("、", p.advFails()) + " 未达门槛，提交后该项止步本轮";
        }

        List<HomeVO.NoticeItem> notices = new ArrayList<>();
        for (Notice n : noticeMapper.selectList(Wrappers.<Notice>lambdaQuery()
                .eq(Notice::getSeasonId, p.seasonId())
                .orderByDesc(Notice::getPublishTime)
                .last("limit 5"))) {
            notices.add(new HomeVO.NoticeItem(n.getId(), n.getTitle(), n.getContent(), n.getPublisher(), n.getPublishTime()));
        }
        long total = noticeMapper.selectCount(Wrappers.<Notice>lambdaQuery()
                .eq(Notice::getSeasonId, p.seasonId()));

        return new HomeVO(p.seasonId(), p.seasonName(), p.roundNo(), p.roundTotal(), p.roundStatus(),
                p.roundStatusText(), p.stepValue(), p.startAt(), p.deadlineAt(), remain,
                p.classCode(), p.className(), p.myGate(), p.nextRoundName(), p.finalRound(),
                p.submitted(), p.skipped(), p.editable(), tip,
                metrics, p.totalAlloc(), p.totalCum(), p.totalTarget(), p.advPass(), p.advFails(),
                rank.myRank(), rank.total(), rank.avgQ(), p.tierName(), p.tagClass(), rank.challengeCount(),
                total, notices);
    }
}