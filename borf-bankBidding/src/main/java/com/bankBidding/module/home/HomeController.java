package com.bankBidding.module.home;

import com.bankBidding.auth.UserContext;
import com.bankBidding.common.R;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "工作台")
@RestController
@RequestMapping("/api/home")
public class HomeController {

    private final HomeService homeService;

    public HomeController(HomeService homeService) {
        this.homeService = homeService;
    }

    @Operation(summary = "工作台首页聚合")
    @GetMapping("/summary")
    public R<HomeVO> summary() {
        return R.ok(homeService.summary(UserContext.require()));
    }
}