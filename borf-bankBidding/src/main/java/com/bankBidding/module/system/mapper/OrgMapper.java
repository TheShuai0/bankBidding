package com.bankBidding.module.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bankBidding.module.system.entity.Org;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface OrgMapper extends BaseMapper<Org> {

    /**
     * 物理删除行社。sys_org.org_code 上有唯一索引，逻辑删除会把编码占住导致下次自动编码撞键，
     * 因此行社档案走物理删除（调用前已确认无申报记录引用）。
     */
    @Delete("DELETE FROM sys_org WHERE id = #{id}")
    int deletePhysically(@Param("id") Long id);

    /** 含已删除行的总行数，用于生成不会重复的自动编码。 */
    @Select("SELECT COUNT(*) FROM sys_org")
    long countAll();

    /**
     * 行社主键沿用种子的小整数序列（1,2,3…）。
     * <p>不用雪花 ID：19 位整数超过 JS 的 Number.MAX_SAFE_INTEGER，小程序端 JSON.parse 会丢精度，
     * 导致「新增行社后编辑/删除都报该行社不存在」。</p>
     * <p>只统计小整数段，历史上误写入的雪花 ID 行不会把序列带跑。</p>
     */
    @Select("SELECT COALESCE(MAX(id), 0) + 1 FROM sys_org WHERE id < 10000000")
    Long nextId();
}