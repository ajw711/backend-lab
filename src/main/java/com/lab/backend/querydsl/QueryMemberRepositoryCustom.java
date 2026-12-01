package com.lab.backend.querydsl;

import com.lab.backend.jpa.nplusone.Member;
import com.lab.backend.querydsl.projection.QueryMemberDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface QueryMemberRepositoryCustom {

    List<QueryMember> search(String name, Integer age);
    List<Member> searchByTeamName(String teamName);
    List<Member> searchByTeamNameFetchJoin(String teamName);
    Page<QueryMember> searchPage(
            String name,
            Integer age,
            Pageable pageable
    );
    List<QueryMemberDto> findMemberDtos(String name);
    long bulkUpdateAge(
            Integer beforeAge,
            Integer afterAge
    );
    long bulkDeleteByAge(Integer age);
}