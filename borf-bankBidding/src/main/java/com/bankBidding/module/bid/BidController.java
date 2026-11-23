package com.bankBidding.module.bid;

import com.bankBidding.auth.UserContext;
import com.bankBidding.common.DbRetry;
import com.bankBidding.common.R;
import com.bankBidding.module.bid.service.BidService;
import com.bankBidding.module.bid.vo.BidPanelVO;
import com.bankBidding.module.bid.vo.HistoryVO;
import com.bankBidding.module.bid.vo.SubmitReq;
import com.bankBidding.module.bid.vo.SubmitVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "竞标")
@RestController
@RequestMapping("/api/bids")
public class BidController {

    private final BidService bidService;

    public BidController(BidService bidService) {
        this.bidService = bidService;
    }

    @Operation(summary = "竞标申报页：分配目标、本轮步长与区间、累计、逐项晋级、试算")
    @GetMapping("/panel")
    public R<BidPanelVO> panel(@RequestParam(required = false) Integer roundNo) {
        return R.ok(bidService.panel(UserContext.require(), roundNo));
    }

    @Operation(summary = "一次性返回本赛季所有轮次的面板（支行端首屏只发一次请求）")
    @GetMapping("/panels")
    public R<java.util.List<BidPanelVO>> panels() {
        return R.ok(bidService.panels(UserContext.require()));
    }
    @Operation(summary = "暂存草稿")
    @PostMapping("/draft")
    public R<SubmitVO> draft(@Valid @RequestBody SubmitReq req) {
        return R.ok(DbRetry.run("暂存草稿", () -> bidService.draft(UserContext.require(), req)));
    }

    @Operation(summary = "提交本轮申报（三项同成功同失败，幂等）")
    @PostMapping("/submit")
    public R<SubmitVO> submit(@Valid @RequestBody SubmitReq req) {
        return R.ok(DbRetry.run("提交申报", () -> bidService.submit(UserContext.require(), req)));
    }

    @Operation(summary = "撤回本轮申报（撤回后可修改重报，仅限本轮仍可申报）")
    @PostMapping("/withdraw")
    public R<SubmitVO> withdraw(@RequestParam Integer roundNo) {
        return R.ok(DbRetry.run("撤回申报", () -> bidService.withdraw(UserContext.require(), roundNo)));
    }


    @Operation(summary = "我的三轮竞标记录")
    @GetMapping("/history")
    public R<HistoryVO> history() {
        return R.ok(bidService.history(UserContext.require()));
    }
}