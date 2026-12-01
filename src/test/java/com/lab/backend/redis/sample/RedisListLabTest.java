package com.lab.backend.redis.sample;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class RedisListLabTest {

    @Autowired
    private RedisListLab redisListLab;

    /**
     * Redis List 저장 및 전체 조회 확인
     */
    @Test
    void saveAndGetJobs() {
        redisListLab.saveJobs();

        List<String> result = redisListLab.getJobs();

        assertThat(result)
                .containsExactly("job1", "job2", "job3");
    }

    /**
     * Redis List FIFO 처리 확인
     */
    @Test
    void popJob() {
        redisListLab.saveJobs();

        String job = redisListLab.popJob();

        assertThat(job).isEqualTo("job1");
    }
}