package com.lab.backend.jpa.nplusone;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;



public interface TeamRepository extends JpaRepository<Team, Long> {

    @Query("""
        select t
        from Team t
        join fetch t.members
    """)
    Page<Team> findAllWithMembers(Pageable pageable);
}
