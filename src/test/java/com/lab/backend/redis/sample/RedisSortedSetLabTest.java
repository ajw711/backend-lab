package com.lab.backend.redis.sample;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class RedisSortedSetLabTest {

    @Autowired
    private RedisSortedSetLab redisSortedSetLab;

    /**
     * Redis Sorted Set 저장 및 순위 조회 확인
     */
    @Test
    void saveAndGetRanking() {
        redisSortedSetLab.saveRanking();

        Set<String> result = redisSortedSetLab.getRanking();

        assertThat(result)
                .containsExactly("user2", "user3", "user1");
    }

    /**
     * Redis Sorted Set 특정 점수 조회 확인
     */
    @Test
    void getScore() {
        redisSortedSetLab.saveRanking();

        Double score = redisSortedSetLab.getScore("user2");

        assertThat(score).isEqualTo(300);
    }
}