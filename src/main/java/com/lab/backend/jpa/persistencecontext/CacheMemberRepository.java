package com.lab.backend.jpa.persistencecontext;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CacheMemberRepository extends JpaRepository<CacheMember, Long> {
}
