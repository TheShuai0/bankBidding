package com.bankBidding.module.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bankBidding.module.system.entity.OpLog;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface OpLogMapper extends BaseMapper<OpLog> {
}