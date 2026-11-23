package com.bankBidding.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DeadlockLoserDataAccessException;

import java.util.function.Supplier;

/**
 * 数据库死锁重试。
 *
 * <p>压测发现：27 个支行同时提交时，`biz_bid` 的「先删后插」（唯一键 gap 锁）会触发
 * MySQL 死锁，直接被 {@link GlobalExceptionHandler} 兜成 500「服务繁忙」。死锁是数据库层的
 * 正常现象，正确做法是**重试整个事务**（必须在事务外重试，不能在同一个事务里重试）。
 *
 * <p>本类只做「调用方重新进入事务」这件事，不参与业务逻辑。
 */
public final class DbRetry {

    private static final Logger log = LoggerFactory.getLogger(DbRetry.class);

    private static final int MAX_ATTEMPTS = 3;
    private static final long BASE_SLEEP_MS = 20;

    private DbRetry() {
    }

    /** 死锁/锁等待失败时最多重试 3 次（每次重试都是全新事务），其它异常原样抛出。 */
    public static <T> T run(String action, Supplier<T> call) {
        RuntimeException last = null;
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                return call.get();
            } catch (DeadlockLoserDataAccessException | CannotAcquireLockException e) {
                last = e;
                log.warn("{} 遇到数据库锁冲突，第 {}/{} 次重试：{}", action, attempt, MAX_ATTEMPTS, e.getMessage());
                if (attempt < MAX_ATTEMPTS) {
                    try {
                        Thread.sleep(BASE_SLEEP_MS * attempt);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw e;
                    }
                }
            }
        }
        throw last == null ? new IllegalStateException(action + " 重试失败") : last;
    }
}