package com.lab.backend.redis.stream.basic;

import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.stream.StreamListener;
import org.springframework.stereotype.Component;

/**
 * Redis Stream에서 주문 이벤트를 수신하는 Consumer.
 *
 * Consumer Group에 속한 Consumer는 Stream에 저장된 메시지를
 * 그룹 내 다른 Consumer와 분배하여 처리한다.
 *
 * 이 클래스는 Stream 메시지를 수신하고 내용을 확인하는 역할을 담당한다.
 *
 * 현재 단계에서는 메시지 수신까지만 구현하며,
 * ACK를 통한 처리 완료 처리는 다음 단계에서 구현한다.
 */
@Slf4j
@Component
public class RedisStreamConsumer
        implements StreamListener<String, MapRecord<String, String, String>> {

    /**
     * Redis Stream으로부터 전달된 메시지를 처리한다.
     *
     * [처리 흐름]
     * 1. Redis Stream에서 메시지를 전달받는다.
     * 2. 메시지 ID를 확인한다.
     * 3. 메시지에 포함된 필드와 값을 확인한다.
     *
     * 아직 ACK를 호출하지 않으므로 수신한 메시지는
     * Consumer Group의 Pending 목록에 남아 있게 된다.
     *
     * @param message Redis Stream에서 전달된 메시지
     */
    @Override
    public void onMessage(
            MapRecord<String, String, String> message
    ) {

        /*
         * Stream 메시지를 식별하는 고유 ID를 확인한다.
         */
        String messageId = message.getId().getValue();

        /*
         * 메시지에 포함된 필드와 값을 확인한다.
         *
         * 예시:
         * type = created
         * productId = 1
         */
        String type = message.getValue().get("type");
        String productId = message.getValue().get("productId");

        log.info(
                "Stream 메시지 수신 - messageId: {}, type: {}, productId: {}",
                messageId,
                type,
                productId
        );
    }
}