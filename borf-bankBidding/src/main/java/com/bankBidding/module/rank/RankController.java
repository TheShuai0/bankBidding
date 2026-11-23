package com.bankBidding.module.rank;

import com.bankBidding.auth.UserContext;
import com.bankBidding.common.R;
import com.bankBidding.module.rank.RankService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "战况")
@RestController
@RequestMapping("/api/rank")
public class RankController {

    private final RankService rankService;

    public RankController(RankService rankService) {
        this.rankService = rankService;
    }

    @Operation(summary = "全行战况：加投倍数与晋级（metric=all/DEP/LOAN/WLTH）")
    @GetMapping
    public R<RankVO> rank(@RequestParam(required = false) String metric,
                          @RequestParam(required = false) Integer roundNo) {
        return R.ok(rankService.rank(UserContext.require(), metric, roundNo));
    }
}