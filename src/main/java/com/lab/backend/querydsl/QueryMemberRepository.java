package com.lab.backend.querydsl;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface QueryMemberRepository extends JpaRepository<QueryMember, Long>, QueryMemberRepositoryCustom {

    @Modifying(
            flushAutomatically = true,
            clearAutomatically = true
    )
    @Query("""
    update QueryMember m
       set m.age = :afterAge
     where m.age = :beforeAge
""")
    int bulkUpdateAgeWithModifying(
            @Param("beforeAge") Integer beforeAge,
            @Param("afterAge") Integer afterAge
    );

    @Modifying(clearAutomatically = true)
    @Query("""
    update QueryMember m
       set m.age = :afterAge
     where m.age = :beforeAge
""")
    int bulkUpdateAgeWithoutAutoFlush(
            @Param("beforeAge") Integer beforeAge,
            @Param("afterAge") Integer afterAge
    );
}
