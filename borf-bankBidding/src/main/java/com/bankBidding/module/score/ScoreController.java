package com.bankBidding.module.score;

import com.bankBidding.auth.UserContext;
import com.bankBidding.common.R;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "我的成绩")
@RestController
@RequestMapping("/api/score")
public class ScoreController {

    private final ScoreService scoreService;

    public ScoreController(ScoreService scoreService) {
        this.scoreService = scoreService;
    }

    @Operation(summary = "我的赛季成绩（未发布时不可见）")
    @GetMapping("/mine")
    public R<ScoreVO.MyScore> mine() {
        return R.ok(scoreService.myScore(UserContext.require()));
    }
}