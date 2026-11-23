package com.bankBidding.module.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bankBidding.module.system.entity.Metric;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface MetricMapper extends BaseMapper<Metric> {

    /** 物理删除某赛季的指标（删除赛季时用，避免留下 deleted=1 的孤儿行） */
    @Delete("DELETE FROM biz_metric WHERE season_id = #{seasonId}")
    int purgeBySeason(@Param("seasonId") Long seasonId);

    /**
     * 物理删除单个项目。
     * 注意：biz_metric 的唯一键是 (season_id, code) 且不带 deleted，
     * 逻辑删除会留下一行「占位」数据，导致同编码再也插不进来（DuplicateKey）。
     */
    @Delete("DELETE FROM biz_metric WHERE id = #{id}")
    int purgeById(@Param("id") Long id);

    /** 含逻辑删除行的编码列表：生成新编码时用，避免与已删除行撞唯一键 */
    @Select("SELECT code FROM biz_metric WHERE season_id = #{seasonId}")
    List<String> allCodes(@Param("seasonId") Long seasonId);
}