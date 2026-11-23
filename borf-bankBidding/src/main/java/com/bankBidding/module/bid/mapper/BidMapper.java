package com.bankBidding.module.bid.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bankBidding.module.bid.entity.Bid;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface BidMapper extends BaseMapper<Bid> {

    /**
     * 物理删除某机构某轮的全部申报。
     * <p>uk_bid 未包含 deleted 列，逻辑删除会留下「已删除但仍占唯一键」的行，
     * 重新提交时必然撞键（Duplicate entry ... for key 'biz_bid.uk_bid'）。</p>
     */
    @Delete("DELETE FROM biz_bid WHERE season_id = #{seasonId} AND org_id = #{orgId} AND round_no = #{roundNo}")
    int deletePhysically(@Param("seasonId") Long seasonId, @Param("orgId") Long orgId,
                         @Param("roundNo") Integer roundNo);
}