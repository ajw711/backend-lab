package com.lab.backend.querydsl;

import com.lab.backend.jpa.nplusone.Member;import com.lab.backend.querydsl.projection.QueryMemberDto;import com.querydsl.core.types.Projections;import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import lombok.RequiredArgsConstructor;import org.springframework.data.domain.Page;import org.springframework.data.domain.PageImpl;import org.springframework.data.domain.Pageable;

import java.util.List;

import static com.lab.backend.jpa.nplusone.QMember.member;import static com.lab.backend.jpa.nplusone.QTeam.team;import static com.lab.backend.querydsl.QQueryMember.queryMember;

@RequiredArgsConstructor
public class QueryMemberRepositoryImpl
        implements QueryMemberRepositoryCustom {

    private final JPAQueryFactory jpaQueryFactory;

    @Override
    public List<QueryMember> search(String name, Integer age) {
        return jpaQueryFactory
                .selectFrom(queryMember)
                .where(
                        nameEq(name),
                        ageEq(age)
                )
                .fetch();
    }

    @Override
    public List<Member> searchByTeamName(String teamName) {
        return jpaQueryFactory
                .selectFrom(member)
                .join(member.team, team)
                .where(team.name.eq(teamName))
                .fetch();
    }

    @Override
    public List<Member> searchByTeamNameFetchJoin(String teamName) {
        return jpaQueryFactory
                .selectFrom(member)
                .join(member.team, team)
                .fetchJoin()
                .where(team.name.eq(teamName))
                .fetch();
    }

    @Override
    public Page<QueryMember> searchPage(String name, Integer age, Pageable pageable) {
        List<QueryMember> content = jpaQueryFactory
                .selectFrom(queryMember)
                .where(
                        nameEq(name), ageEq(age)
                )
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();
        Long total = jpaQueryFactory
                .select(queryMember.count())
                .from(queryMember)
                .where(nameEq(name), ageEq(age))
                .fetchOne();

        return new PageImpl<>(
                content,
                pageable,
                total == null ? 0 : total
        );
    }

    @Override
    public List<QueryMemberDto> findMemberDtos(String name) {
        return jpaQueryFactory
                .select(
                        Projections.constructor(
                                QueryMemberDto.class,
                                queryMember.id,
                                queryMember.name,
                                queryMember.age
                        )
                )
                .from(queryMember)
                .where(nameEq(name))
                .fetch();
    }

    @Override
    public long bulkUpdateAge(Integer beforeAge, Integer afterAge) {
        return jpaQueryFactory
                .update(queryMember)
                .set(queryMember.age, afterAge)
                .where(queryMember.age.eq(beforeAge))
                .execute();
    }

    @Override
    public long bulkDeleteByAge(Integer age) {
        return jpaQueryFactory
                .delete(queryMember)
                .where(queryMember.age.eq(age))
                .execute();
    }

    private BooleanExpression nameEq(String name) {
        return name == null
                ? null
                : queryMember.name.eq(name);
    }

    private BooleanExpression ageEq(Integer age) {
        return age == null
                ? null
                : queryMember.age.eq(age);
    }
}