package com.lab.backend.jpa.nplusone;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface MemberRepository extends JpaRepository<Member, Long> {

    @Query("""
        select m
        from Member m
        join fetch m.team
       """)
    List<Member> findAllWithTeam();

    @EntityGraph(attributePaths = "team")
    List<Member> findAllBy();

    @Query("""
    select m
    from Member m
    join m.team t
    """)
    List<Member> findAllWithJoin();
}
