package com.lab.backend.redis.stream.idempotency;

import java.util.Map;

/**
 * 주문 이벤트 비즈니스 로직.
 * 일반 Consumer(StreamListener)와 Recovery 서비스가 같이 쓴다.
 * ACK은 호출하는 쪽 책임 — 여기선 처리만 하고 실패 시 예외를 던진다.
 *
 * 같은 메시지가 두 번 들어올 수 있으므로(at-least-once) 멱등하게 구현해야 한다.
 */
public interface OrderEventProcessor {

    void process(Map<String, String> payload);
}
