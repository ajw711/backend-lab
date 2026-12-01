
package com.lab.backend.redis.resilience;

/*
 * 목적:
 * 상품 변경 정보를 이벤트로 전달한다.
 *
 * 핵심:
 * 이벤트 발행과 Redis 캐시 무효화를 분리한다.
 */
public record ProductChangedEvent(Long productId) {
}
