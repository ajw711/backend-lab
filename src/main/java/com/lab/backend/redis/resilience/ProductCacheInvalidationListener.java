
package com.lab.backend.redis.resilience;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class ProductCacheInvalidationListener {

    private static final Logger log =
            LoggerFactory.getLogger(ProductCacheInvalidationListener.class);

    private final RedisFallbackCache redisCache;

    /*
     * 목적:
     * DB 커밋 이후 Redis 캐시를 무효화한다.
     *
     * 진행:
     * 1. AFTER_COMMIT 이벤트를 수신한다.
     * 2. Redis 캐시 삭제를 시도한다.
     * 3. Redis 장애가 발생하면 로그를 남기고 처리한다.
     *
     * 예상 결과:
     * Redis 삭제 실패가 이미 완료된 DB 커밋을 되돌리지 않는다.
     *
     * 핵심:
     * DB 커밋과 Redis 캐시 무효화는 별개의 작업이다.
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handle(ProductChangedEvent event) {

        String key = "resilience:product:" + event.productId();

        try {
            redisCache.delete(key);
        } catch (DataAccessException e) {
            log.warn("Redis cache invalidation failed. key={}", key, e);
        }
    }
}
