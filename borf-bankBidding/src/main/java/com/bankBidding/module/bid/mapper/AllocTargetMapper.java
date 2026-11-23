package com.bankBidding.module.bid.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bankBidding.module.bid.entity.AllocTarget;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AllocTargetMapper extends BaseMapper<AllocTarget> {

    /**
     * 物理删除某轮的全部分配目标。
     * 不能用 BaseMapper#delete：全局逻辑删除只会把 deleted 置 1，
     * 而唯一键 (season_id, round_no, org_id, metric_code) 不含 deleted，
     * 重新建同一轮次时会撞唯一键。
     */
    @Delete("DELETE FROM biz_alloc_target WHERE season_id = #{seasonId} AND round_no = #{roundNo}")
    int deletePhysicallyByRound(@Param("seasonId") Long seasonId, @Param("roundNo") Integer roundNo);
}
