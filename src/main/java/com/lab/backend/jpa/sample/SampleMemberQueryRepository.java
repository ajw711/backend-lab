package com.lab.backend.jpa.sample;

import com.querydsl.jpa.impl.JPAQueryFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;

@RequiredArgsConstructor
@Repository
public class SampleMemberQueryRepository {

    private final JPAQueryFactory queryFactory;

    public List<SampleMember> findAll() {
        return queryFactory
                .selectFrom(QSampleMember.sampleMember)
                .fetch();
    }
}