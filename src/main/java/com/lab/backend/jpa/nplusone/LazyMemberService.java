package com.lab.backend.jpa.nplusone;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class LazyMemberService {

    private final EntityManager em;

    @Transactional
    public Long save() {
        Team team = new Team("Team-A");
        Member member = new Member("member-1", team);

        em.persist(team);
        em.persist(member);

        return member.getId();
    }

    @Transactional
    public Member findMember(Long memberId) {
        return em.find(Member.class, memberId);
    }
}
