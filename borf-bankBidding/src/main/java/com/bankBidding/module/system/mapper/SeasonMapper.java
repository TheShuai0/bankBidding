package com.bankBidding.module.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bankBidding.module.system.entity.Season;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SeasonMapper extends BaseMapper<Season> {

    /**
     * 物理删除赛季行。
     * `sys_season.uk_season_code` 是「只按 code」的唯一索引，逻辑删除会留下 code 占位，
     * 导致同名编码再也建不出来，所以删除赛季必须真删。
     */
    @Delete("DELETE FROM sys_season WHERE id = #{id}")
    int purgeById(@Param("id") Long id);

    // ---------- 删除赛季时级联清理业务数据（物理删除） ----------

    @Delete("DELETE FROM biz_score_org WHERE season_id = #{id}")
    int purgeScoreOrg(@Param("id") Long id);

    @Delete("DELETE FROM biz_score WHERE season_id = #{id}")
    int purgeScore(@Param("id") Long id);

    @Delete("DELETE FROM biz_perf_actual WHERE season_id = #{id}")
    int purgePerf(@Param("id") Long id);

    @Delete("DELETE FROM biz_public WHERE season_id = #{id}")
    int purgePublic(@Param("id") Long id);

    @Delete("DELETE FROM biz_bid_audit WHERE season_id = #{id}")
    int purgeBidAudit(@Param("id") Long id);

    @Delete("DELETE FROM biz_round_skip WHERE season_id = #{id}")
    int purgeRoundSkip(@Param("id") Long id);

    @Delete("DELETE FROM biz_bid WHERE season_id = #{id}")
    int purgeBid(@Param("id") Long id);

    @Delete("DELETE FROM biz_incentive_fee WHERE season_id = #{id}")
    int purgeIncentiveFee(@Param("id") Long id);

    @Delete("DELETE FROM biz_gate_amount WHERE season_id = #{id}")
    int purgeGateAmount(@Param("id") Long id);
}