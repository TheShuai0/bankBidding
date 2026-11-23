package com.bankBidding.module.system;

import com.bankBidding.common.R;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class HealthController {

    @GetMapping("/health")
    public R<Map<String, Object>> health() {
        return R.ok(Map.of(
                "status", "UP",
                "time", LocalDateTime.now().toString(),
                "app", "borf-bankBidding",
                "version", "0.6.0"
        ));
    }
}