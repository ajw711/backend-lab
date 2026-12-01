package com.lab.backend.redis.stream.basic;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.StreamRecords;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Redis Streams에 주문 관련 이벤트를 발행하는 컴포넌트.
 *
 * Stream은 이벤트를 시간순으로 저장하는 자료구조이며,
 * 발행된 메시지는 고유한 메시지 ID를 부여받는다.
 *
 * 이 클래스에서는 StringRedisTemplate을 사용하여
 * Redis Stream에 주문 생성 이벤트를 추가한다.
 */
@Component
@RequiredArgsConstructor
public class RedisStreamPublisher {

    private final StringRedisTemplate redisTemplate;

    /**
     * 주문 생성 이벤트를 Redis Stream에 발행한다.
     *
     * [처리 흐름]
     * 1. Stream에 저장할 메시지 필드를 Map으로 구성한다.
     * 2. StreamRecords를 이용해 Redis Stream 레코드를 생성한다.
     * 3. 레코드가 저장될 Stream Key를 지정한다.
     * 4. opsForStream().add()를 호출하여 Redis에 메시지를 추가한다.
     * 5. Redis가 생성한 메시지 ID를 반환한다.
     *
     * [메시지 구조]
     * Stream Key: orders
     * Fields:
     *   - type: created
     *   - productId: 상품 ID
     *
     * @param productId 주문 생성 이벤트에 포함할 상품 ID
     * @return Redis가 생성한 Stream 메시지 ID
     */
    public String publishOrderCreated(Long productId) {

        /*
         * Redis Stream에 저장할 메시지 데이터를 구성한다.
         *
         * Redis Stream의 각 메시지는 여러 개의 필드와 값으로 구성된다.
         * StringRedisTemplate을 사용하므로 필드와 값은 String으로 전달한다.
         *
         * productId는 Long 타입이므로 String으로 변환한다.
         */
        Map<String, String> message = Map.of(
                "type", "created",
                "productId", String.valueOf(productId)
        );

        /*
         * Stream에 저장할 레코드를 생성한다.
         *
         * in("orders"):
         *   메시지가 저장될 Redis Stream Key를 지정한다.
         *
         * ofMap(message):
         *   실제 저장할 필드와 값을 설정한다.
         *
         * 여기서 orders는 Redis에 미리 생성해야 하는 자료구조가 아니라
         * 메시지를 추가할 때 사용할 Stream Key 이름이다.
         */
        MapRecord<String, String, String> record =
                StreamRecords.newRecord()
                        .in("orders")
                        .ofMap(message);

        /*
         * Redis Stream에 메시지를 추가한다.
         *
         * add()는 메시지를 Stream에 저장하고,
         * Redis가 생성한 고유 메시지 ID를 반환한다.
         *
         * getValue():
         *   RecordId 객체에서 실제 메시지 ID 문자열을 가져온다.
         *
         * 메시지 ID는 이후 XREAD, XACK 등의 작업에서
         * 해당 메시지를 식별하는 데 사용된다.
         */
        return redisTemplate.opsForStream()
                .add(record)
                .getValue();
    }
}