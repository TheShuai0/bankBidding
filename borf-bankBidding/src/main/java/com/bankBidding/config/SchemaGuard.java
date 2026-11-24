package com.bankBidding.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * 离线部署自检。
 *
 * <p>本版本不再内置 Flyway（不联网、不自动建表），建表脚本在
 * {@code borf-bankBidding/db/init/01-schema.sql}，由部署人员先用 mysql 客户端执行。
 * 应用启动后检查必需的表是否存在：缺表时给出明确提示并终止启动，
 * 避免跑到页面上才出现一堆 500。
 *
 * <p>可用 {@code app.schema-check=false} 关闭检查。
 */
@Slf4j
@Component
public class SchemaGuard implements ApplicationRunner {

    /** 业务必需表（与 db/init/01-schema.sql 保持一致） */
    private static final List<String> REQUIRED = List.of(
            "sys_org", "sys_user", "sys_season", "sys_season_org",
            "biz_round", "biz_metric", "biz_tier", "biz_gate_amount",
            "biz_alloc_target", "biz_bid", "biz_bid_audit", "biz_public",
            "biz_round_skip", "biz_perf_actual", "biz_score", "biz_score_org",
            "biz_incentive_fee", "biz_notice", "sys_op_log");

    private final JdbcTemplate jdbc;

    @Value("${app.schema-check:true}")
    private boolean enabled;

    public SchemaGuard(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled) {
            log.warn("app.schema-check=false，已跳过库表自检");
            return;
        }
        String schema;
        try {
            schema = jdbc.queryForObject("SELECT DATABASE()", String.class);
        } catch (Exception e) {
            throw new IllegalStateException("无法连接数据库，请检查 application-prod.yml 或 DB_HOST/DB_USERNAME/DB_PASSWORD："
                    + e.getMessage(), e);
        }
        List<String> present = jdbc.queryForList(
                        "SELECT table_name FROM information_schema.tables WHERE table_schema = DATABASE()", String.class)
                .stream().map(s -> s.toLowerCase(Locale.ROOT)).collect(Collectors.toList());

        List<String> missing = new ArrayList<>();
        for (String t : REQUIRED) {
            if (!present.contains(t)) {
                missing.add(t);
            }
        }
        if (!missing.isEmpty()) {
            throw new IllegalStateException(String.format(
                    "数据库 %s 缺少 %d 张表：%s%n"
                            + "请先执行建表脚本（离线部署，不再自动迁移）：%n"
                            + "  mysql -h<主机> -u<用户> -p %s < borf-bankBidding/db/init/01-schema.sql%n"
                            + "如需示例数据再执行：数据表数据/all-data.sql",
                    schema, missing.size(), String.join(", ", missing), schema));
        }

        Integer orgs = jdbc.queryForObject("SELECT COUNT(*) FROM sys_org WHERE deleted = 0", Integer.class);
        Integer seasons = jdbc.queryForObject("SELECT COUNT(*) FROM sys_season WHERE deleted = 0", Integer.class);
        log.info("库表自检通过：库={} 表={}张 支行={} 赛事={}", schema, REQUIRED.size(), orgs, seasons);
    }
}