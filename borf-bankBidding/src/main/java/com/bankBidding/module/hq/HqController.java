package com.bankBidding.module.hq;

import com.bankBidding.auth.UserContext;
import com.bankBidding.common.PageResult;
import com.bankBidding.common.R;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "总行审核与公示")
@RestController
@RequestMapping("/api/hq")
public class HqController {

    private final HqService hqService;

    public HqController(HqService hqService) {
        this.hqService = hqService;
    }

    @Operation(summary = "申报审核列表（status=PENDING/SUBMITTED/AUDIT_PASS/AUDIT_REJECT）")
    @GetMapping("/audits")
    public R<PageResult<HqVO.AuditItem>> audits(@RequestParam(required = false) Integer roundNo,
                                                @RequestParam(required = false) String status,
                                                @RequestParam(defaultValue = "1") int page,
                                                @RequestParam(defaultValue = "20") int size) {
        return R.ok(hqService.audits(UserContext.require(), roundNo, status, page, size));
    }

    @Operation(summary = "审核通过")
    @PostMapping("/audits/pass")
    public R<Void> pass(@RequestBody HqService.AuditReq req) {
        hqService.audit(UserContext.require(), req, true);
        return R.ok();
    }

    @Operation(summary = "审核退回（必须填原因）")
    @PostMapping("/audits/reject")
    public R<Void> reject(@RequestBody HqService.AuditReq req) {
        hqService.audit(UserContext.require(), req, false);
        return R.ok();
    }

    @Operation(summary = "结果公示页数据")
    @GetMapping("/publics")
    public R<HqVO.PublicRound> publicRound(@RequestParam(required = false) Integer roundNo) {
        return R.ok(hqService.publicView(UserContext.require(), roundNo));
    }

    @Operation(summary = "公示本轮（要求本轮全部审核完成）")
    @PostMapping("/publics/publish")
    public R<HqVO.PublicRound> publish(@RequestParam Integer roundNo) {
        hqService.publish(UserContext.require(), roundNo);
        return R.ok(hqService.publicView(UserContext.require(), roundNo));
    }

    @Operation(summary = "撤销公示（必须填原因）")
    @PostMapping("/publics/cancel")
    public R<HqVO.PublicRound> cancel(@RequestBody HqService.CancelReq req) {
        hqService.cancelPublic(UserContext.require(), req);
        return R.ok(hqService.publicView(UserContext.require(), req.roundNo()));
    }

    @Operation(summary = "全行看板")
    @GetMapping("/overview")
    public R<HqVO.Overview> overview(@RequestParam(required = false) Integer roundNo) {
        return R.ok(hqService.overview(UserContext.require(), roundNo));
    }
}