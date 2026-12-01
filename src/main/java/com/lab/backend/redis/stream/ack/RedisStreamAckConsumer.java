package com.lab.backend.redis.stream.ack;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.stream.StreamListener;
import org.springframework.stereotype.Component;

/**
 * Redis Stream 메시지를 수신하고 처리 완료 후 ACK를 전달하는 Consumer.
 * 처리 성공 시 XACK, 실패 시 Pending 상태로 남긴다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RedisStreamAckConsumer
        implements StreamListener<String, MapRecord<String, String, String>> {

    private static final String STREAM_KEY = "orders";
    private static final String GROUP_NAME = "spring-order-workers";

    private final StringRedisTemplate redisTemplate;

    @Override
    public void onMessage(MapRecord<String, String, String> message) {
        handle(message);
    }

    /**
     * 메시지를 처리하고 ACK 성공 여부를 반환한다.
     * Recovery 서비스가 실제 복구 건수를 셀 수 있도록 boolean을 돌려준다.
     */
    public boolean handle(MapRecord<String, String, String> message) {
        String messageId = message.getId().getValue();

        try {
            String type = message.getValue().get("type");
            String productId = message.getValue().get("productId");

            if (type == null || productId == null) {
                throw new IllegalArgumentException("필수 필드 누락: " + message.getValue());
            }

            // 현재는 로그 출력으로 비즈니스 작업을 대신한다.
            log.info("주문 이벤트 처리 - messageId: {}, type: {}, productId: {}",
                    messageId, type, productId);

            Long acked = redisTemplate.opsForStream()
                    .acknowledge(STREAM_KEY, GROUP_NAME, message.getId());

            log.info("ACK 처리 결과 - messageId: {}, acknowledgedCount: {}", messageId, acked);
            return acked != null && acked > 0;

        } catch (Exception e) {
            // ACK하지 않으므로 Pending 상태로 남고, Recovery 대상이 된다.
            log.error("주문 이벤트 처리 실패 - messageId: {}", messageId, e);
            return false;
        }
    }
}