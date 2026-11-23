package com.bankBidding.module.system.service;

import com.bankBidding.auth.CurrentUser;
import com.bankBidding.module.system.entity.OpLog;
import com.bankBidding.module.system.mapper.OpLogMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/** 敏感操作留痕。 */
@Service
public class OpLogService {

    private final OpLogMapper mapper;

    public OpLogService(OpLogMapper mapper) {
        this.mapper = mapper;
    }

    public void log(Long seasonId, String action, String target, String detail, CurrentUser user) {
        OpLog log = new OpLog();
        log.setSeasonId(seasonId);
        log.setAction(action);
        log.setTarget(target);
        log.setDetail(detail);
        log.setOperatorId(user == null ? null : user.userId());
        log.setOperatorName(user == null ? null : user.name());
        log.setOpTime(LocalDateTime.now());
        mapper.insert(log);
    }
}