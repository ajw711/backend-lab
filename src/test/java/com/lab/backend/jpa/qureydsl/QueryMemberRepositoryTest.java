package com.lab.backend.jpa.qureydsl;

import com.lab.backend.jpa.nplusone.Member;
import com.lab.backend.jpa.nplusone.Team;
import com.lab.backend.querydsl.QueryMember;
import com.lab.backend.querydsl.QueryMemberRepository;
import com.lab.backend.querydsl.QueryTeam;
import com.lab.backend.querydsl.projection.QueryMemberDto;
import jakarta.persistence.EntityManager;
import jakarta.persistence.FlushModeType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static com.lab.backend.jpa.nplusone.QMember.member;
import static com.lab.backend.jpa.nplusone.QTeam.team;

@SpringBootTest
@Transactional
public class QueryMemberRepositoryTest {

    @Autowired
    EntityManager em;

    @Autowired
    QueryMemberRepository queryMemberRepository;


    /*
     * QueryDSL 동적 조건 확인
     *
     * 실행 결과:
     *
     * search("kim", 20)
     * -> name = 'kim' AND age = 20
     *
     * search("kim", null)
     * -> name = 'kim'
     *
     * search(null, 20)
     * -> age = 20
     *
     * search(null, null)
     * -> WHERE 조건 없이 전체 조회
     *
     * QueryDSL의 where()는
     * 전달된 조건 중 null인 조건을 무시한다.
     *
     * 따라서 조건별로 BooleanExpression 메서드를 분리해두면
     * 파라미터 존재 여부에 따라 동적으로 WHERE 절을 구성할 수 있다.
     *
     * 핵심:
     *
     * 1. 조건이 있으면 BooleanExpression 반환
     * 2. 조건이 없으면 null 반환
     * 3. where()는 null 조건을 제외
     * 4. if 문을 중첩하지 않고 동적 검색 조건을 조립할 수 있음
     */
    @Test
    void dynamicQueryTest() {
        em.persist(new QueryMember("kim", 20));
        em.persist(new QueryMember("kim", 30));
        em.persist(new QueryMember("lee", 20));

        em.flush();
        em.clear();

        System.out.println("----- name + age -----");

        List<QueryMember> result1 = queryMemberRepository.search("kim", 20);

        result1.forEach(member -> System.out.println(member.getName() + " / " + member.getAge()));
        System.out.println("----- name only -----");


        List<QueryMember> result2 =
                queryMemberRepository.search("kim", null);

        result2.forEach(member ->
                System.out.println(
                        member.getName() + " / " + member.getAge()
                )
        );

        System.out.println("----- age only -----");

        List<QueryMember> result3 =
                queryMemberRepository.search(null, 20);

        result3.forEach(member ->
                System.out.println(
                        member.getName() + " / " + member.getAge()
                )
        );

        System.out.println("----- no condition -----");

        List<QueryMember> result4 =
                queryMemberRepository.search(null, null);

        result4.forEach(member ->
                System.out.println(
                        member.getName() + " / " + member.getAge()
                )
        );
    }

    /*
     * QueryDSL 연관관계 JOIN 확인
     *
     * 실행 결과:
     * Member와 Team을 JOIN하고
     * Team.name = "Team-A" 조건으로 조회했다.
     *
     * 결과:
     * member-1
     * member-2
     *
     * 생성 SQL:
     * Member와 Team을 JOIN한 뒤
     * Team.name 조건이 WHERE 절에 추가되었다.
     *
     * 핵심:
     *
     * join(member.team, team)
     * -> 연관관계를 이용한 일반 JOIN
     *
     * where(team.name.eq("Team-A"))
     * -> Team 컬럼을 조건으로 사용할 수 있음
     *
     * 일반 JOIN은 연관 Entity 자체를
     * 함께 로딩하는 Fetch Join은 아니다.
     *
     * 따라서 연관관계의 Fetch 전략 등에 따라
     * Team 조회를 위한 추가 SELECT가 발생할 수 있다.
     */
    @Test
    void joinTest() {

        Team teamA = new Team("Team-A");
        Team teamB = new Team("Team-B");

        em.persist(teamA);
        em.persist(teamB);

        em.persist(new Member("member-1", teamA));
        em.persist(new Member("member-2", teamA));
        em.persist(new Member("member-3", teamB));

        em.flush();
        em.clear();

        List<Member> members =
                queryMemberRepository.searchByTeamName("Team-A");

        for (Member member : members) {
            System.out.println(member.getName());
        }
    }

    /*
     * QueryDSL Fetch Join 확인
     *
     * 실행 결과:
     * Member와 Team을 JOIN하여 SELECT 1번 발생
     *
     * 이후 Team 접근을 위해
     * 추가 SELECT가 발생하지 않았다.
     *
     * 일반 JOIN:
     * -> JOIN 조건에는 Team을 사용하지만
     *    연관 Entity 자체를 함께 로딩하는 것은 아님
     *
     * Fetch Join:
     * -> Member 조회 시 Team까지 함께 로딩
     * -> 이후 member.getTeam() 접근 시 추가 SELECT 없음
     *
     * QueryDSL에서는:
     *
     * join(member.team, team)
     *     .fetchJoin()
     *
     * 형태로 Fetch Join을 적용할 수 있다.
     *
     * 핵심:
     *
     * 1. 일반 JOIN != Fetch Join
     * 2. fetchJoin()을 붙이면 연관 Entity까지 함께 조회
     * 3. N+1 문제를 줄이는 데 사용할 수 있음
     */
    @Test
    void fetchJoinTest() {

        Team teamA = new Team("Team-A");
        Team teamB = new Team("Team-B");

        em.persist(teamA);
        em.persist(teamB);

        em.persist(new Member("member-1", teamA));
        em.persist(new Member("member-2", teamA));
        em.persist(new Member("member-3", teamB));

        em.flush();
        em.clear();

        List<Member> members =
                queryMemberRepository.searchByTeamNameFetchJoin("Team-A");

        for (Member member : members) {
            System.out.println(member.getName());
        }
    }

    /*
     * QueryDSL Paging 확인
     *
     * 실행 결과:
     * content size = 2
     * total = 4
     * total pages = 2
     *
     * 실제 데이터 조회 쿼리:
     * -> name = "kim" 조건 적용
     * -> offset = 0
     * -> limit = 2
     *
     * Count 쿼리:
     * -> 동일한 검색 조건을 적용
     * -> 전체 데이터 개수 4건 조회
     *
     * Page 객체를 만들기 위해서는
     * 현재 페이지의 데이터뿐 아니라
     * 전체 데이터 개수도 필요하다.
     *
     * 따라서 일반적으로:
     *
     * 1. Content 조회 쿼리
     *    -> offset / limit 적용
     *
     * 2. Count 조회 쿼리
     *    -> 전체 개수 조회
     *
     * 두 쿼리가 실행된다.
     *
     * 핵심:
     *
     * pageable.getOffset()
     * -> 조회 시작 위치
     *
     * pageable.getPageSize()
     * -> 한 페이지에서 조회할 개수
     *
     * Page
     * -> content + total count를 이용해
     *    전체 페이지 수 등의 정보를 계산할 수 있음
     */
    @Test
    void pagingTest() {

        em.persist(new QueryMember("kim", 20));
        em.persist(new QueryMember("kim", 21));
        em.persist(new QueryMember("kim", 22));
        em.persist(new QueryMember("kim", 23));
        em.persist(new QueryMember("lee", 20));

        em.flush();
        em.clear();

        Page<QueryMember> page =
                queryMemberRepository.searchPage(
                        "kim",
                        null,
                        PageRequest.of(0, 2)
                );

        System.out.println("content size = " + page.getContent().size());
        System.out.println("total = " + page.getTotalElements());
        System.out.println("total pages = " + page.getTotalPages());

        for (QueryMember member : page.getContent()) {
            System.out.println(
                    member.getName() + " / " + member.getAge()
            );
        }
    }

    /*
     * QueryDSL DTO Projection 확인
     *
     * 실행 결과:
     * 1 / kim / 20
     * 2 / kim / 30
     *
     * Entity 자체를 조회하지 않고
     * DTO 생성에 필요한 컬럼만 SELECT했다.
     *
     * Projections.constructor(...)
     * -> 조회한 값을 DTO 생성자에 전달하여
     *    DTO 객체를 생성한다.
     *
     * 핵심:
     *
     * 1. Entity 전체 조회가 필요하지 않은 경우
     *    DTO Projection을 사용할 수 있음
     * 2. 필요한 컬럼만 SELECT 가능
     * 3. API 조회용 데이터처럼
     *    Entity 자체가 필요 없는 경우 유용함
     * 4. constructor projection은
     *    DTO 생성자의 파라미터 순서와 타입이 맞아야 함
     */
    @Test
    void projectionTest() {

        em.persist(new QueryMember("kim", 20));
        em.persist(new QueryMember("kim", 30));
        em.persist(new QueryMember("lee", 40));

        em.flush();
        em.clear();

        List<QueryMemberDto> result =
                queryMemberRepository.findMemberDtos("kim");

        for (QueryMemberDto dto : result) {
            System.out.println(
                    dto.id() + " / "
                            + dto.name() + " / "
                            + dto.age()
            );
        }
    }

    /*
     * Bulk Update와 영속성 컨텍스트 불일치 확인
     *
     * 실행 결과:
     * bulk update -> 2건 UPDATE
     *
     * DB에서는 age가 20 -> 30으로 변경되었지만
     * 이미 영속성 컨텍스트에서 관리 중인 member1의 age는 20 그대로였다.
     *
     * 이후 em.find()를 호출해도
     * DB를 다시 조회하지 않고 1차 캐시에 있는 기존 Entity를 반환하므로
     * age = 20이 그대로 조회되었다.
     *
     * 핵심:
     *
     * 1. Bulk Update는 DB를 직접 변경
     * 2. 영속성 컨텍스트의 Entity 상태는 자동 갱신되지 않음
     * 3. DB 상태와 1차 캐시 상태가 서로 달라질 수 있음
     * 4. em.find()도 1차 캐시를 먼저 보기 때문에 오래된 값이 반환될 수 있음
     */
    @Test
    void bulkUpdatePersistenceContextTest() {

        QueryMember member1 = new QueryMember("kim", 20);
        QueryMember member2 = new QueryMember("lee", 20);

        em.persist(member1);
        em.persist(member2);

        em.flush();

        System.out.println("----- before bulk update -----");

        System.out.println(
                "member1 age = " + member1.getAge()
        );

        long updatedCount =
                queryMemberRepository.bulkUpdateAge(20, 30);

        System.out.println(
                "updated count = " + updatedCount
        );

        System.out.println("----- after bulk update -----");

        System.out.println(
                "member1 age = " + member1.getAge()
        );

        QueryMember findMember =
                em.find(QueryMember.class, member1.getId());

        System.out.println(
                "find member age = " + findMember.getAge()
        );
    }

    /*
     * Bulk Update 이후 em.clear()로 영속성 컨텍스트 초기화 확인
     *
     * 실행 결과:
     * updated count = 2
     * before clear member1 age = 20
     * after clear find member age = 30
     *
     * Bulk Update는 DB를 직접 변경하기 때문에
     * 기존 영속성 컨텍스트의 Entity 상태는 자동으로 갱신되지 않는다.
     *
     * 따라서 bulk update 직후에는
     * DB의 age는 30이지만
     * 1차 캐시의 member1은 여전히 age = 20 상태였다.
     *
     * em.clear()를 호출하면
     * 기존 영속성 컨텍스트가 초기화된다.
     *
     * 이후 em.find()를 호출하면
     * 1차 캐시에 Entity가 없기 때문에 DB를 다시 조회하고
     * 변경된 값인 age = 30을 가져온다.
     *
     * 핵심:
     *
     * 1. Bulk Update -> DB 직접 변경
     * 2. 영속성 컨텍스트 -> 기존 값 유지
     * 3. em.clear() -> 1차 캐시 초기화
     * 4. 다시 조회 -> DB의 최신 값 조회
     */
    @Test
    void bulkUpdateClearTest() {

        QueryMember member1 = new QueryMember("kim", 20);
        QueryMember member2 = new QueryMember("lee", 20);

        em.persist(member1);
        em.persist(member2);

        em.flush();

        long updatedCount =
                queryMemberRepository.bulkUpdateAge(20, 30);

        System.out.println("updated count = " + updatedCount);

        System.out.println(
                "before clear member1 age = " + member1.getAge()
        );

        em.clear();

        System.out.println("----- clear -----");

        QueryMember findMember =
                em.find(QueryMember.class, member1.getId());

        System.out.println(
                "after clear find member age = " + findMember.getAge()
        );
    }

    /*
     * flush 없이 clear() 했을 때 변경사항 유실 확인
     *
     * 실행 결과:
     * before clear age = 30
     * after clear find age = 20
     *
     * Entity의 값을 30으로 변경했지만
     * 아직 flush가 발생하지 않아 UPDATE SQL은 실행되지 않았다.
     *
     * 이 상태에서 em.clear()를 호출하면
     * 해당 Entity는 영속성 컨텍스트의 관리 대상에서 제거된다.
     *
     * 따라서 이후 dirty checking 대상에서도 제외되고
     * 변경된 age = 30은 DB에 반영되지 않는다.
     *
     * 다시 조회하면 DB에 남아 있던 기존 값인
     * age = 20이 조회된다.
     *
     * 핵심:
     *
     * 1. Entity 변경
     * 2. flush 전까지 DB에는 미반영
     * 3. clear()로 영속성 컨텍스트 초기화
     * 4. 미반영 변경사항은 사라질 수 있음
     * 5. clear() 전에 필요한 변경사항은 먼저 flush() 해야 함
     */
    @Test
    void clearWithoutFlushTest() {

        QueryMember member = new QueryMember("kim", 20);

        em.persist(member);

        member.changeAge(30);

        System.out.println("before clear age = " + member.getAge());

        em.clear();

        System.out.println("----- clear -----");

        QueryMember findMember =
                em.find(QueryMember.class, member.getId());

        System.out.println(
                "after clear find age = " + findMember.getAge()
        );
    }

    /*
     * flush 후 clear() 했을 때 변경사항 유지 확인
     *
     * 실행 결과:
     * before flush age = 30
     * flush 시 UPDATE 발생
     * clear 후 다시 조회한 age = 30
     *
     * Entity의 값을 변경한 뒤 flush()를 호출하면
     * Dirty Checking을 통해 변경사항이 DB에 반영된다.
     *
     * 이후 em.clear()로 영속성 컨텍스트를 초기화하더라도
     * 이미 DB에 UPDATE가 실행된 상태이므로
     * 다시 조회하면 변경된 값인 age = 30이 조회된다.
     *
     * 핵심:
     *
     * 1. Entity 변경
     * 2. flush() -> 변경사항을 DB에 반영
     * 3. clear() -> 영속성 컨텍스트 초기화
     * 4. 다시 조회 -> DB의 변경된 값 조회
     *
     * 따라서 clear() 전에 보존해야 할 변경사항이 있다면
     * 먼저 flush()로 DB에 반영해야 한다.
     */
    @Test
    void flushThenClearTest() {

        QueryMember member = new QueryMember("kim", 20);

        em.persist(member);

        member.changeAge(30);

        System.out.println("before flush age = " + member.getAge());

        em.flush();

        System.out.println("----- flush -----");

        em.clear();

        System.out.println("----- clear -----");

        QueryMember findMember =
                em.find(QueryMember.class, member.getId());

        System.out.println(
                "after clear find age = " + findMember.getAge()
        );
    }

    /*
     * @DynamicUpdate 동작 확인
     *
     * 실행 결과:
     * age만 변경했을 때
     * UPDATE SQL에도 age 컬럼만 포함되었다.
     *
     * 기본 Hibernate UPDATE는
     * 변경되지 않은 컬럼까지 포함한 정형 UPDATE SQL을 사용할 수 있다.
     *
     * @DynamicUpdate를 적용하면
     * 실제 변경된 컬럼을 기준으로
     * UPDATE SQL을 동적으로 생성한다.
     *
     * 핵심:
     *
     * 1. Dirty Checking으로 변경 컬럼 감지
     * 2. @DynamicUpdate 적용
     * 3. 실제 변경된 컬럼만 UPDATE 절에 포함
     *
     * 장점:
     * -> 불필요한 컬럼 UPDATE를 줄일 수 있음
     *
     * 주의:
     * -> 변경 컬럼 조합마다 SQL 형태가 달라질 수 있으므로
     *    항상 무조건 유리한 것은 아님
     */
    @Test
    void dynamicUpdateTest() {

        QueryMember member = new QueryMember("kim", 20);

        em.persist(member);
        em.flush();

        member.changeAge(30);

        System.out.println("----- flush -----");

        em.flush();
    }

    /*
     * Dirty Checking을 이용한 개별 UPDATE 확인
     *
     * 실행 결과:
     * QueryMember 5건 조회 후
     * 각 Entity의 age를 변경했다.
     *
     * flush 시 변경된 Entity마다 UPDATE가 발생하여
     * 총 5번의 UPDATE SQL이 실행되었다.
     *
     * 실행 흐름:
     *
     * 1. Entity 조회
     * 2. 각 Entity를 영속성 컨텍스트에서 관리
     * 3. Entity별 age 변경
     * 4. flush 시 Dirty Checking
     * 5. 변경된 Entity마다 UPDATE 실행
     *
     * 핵심:
     *
     * Dirty Checking 방식:
     * -> Entity를 조회해야 함
     * -> Entity 각각을 영속성 컨텍스트에서 관리
     * -> 대상 건수에 따라 UPDATE SQL이 여러 번 발생할 수 있음
     *
     * Bulk Update:
     * -> Entity 조회 없이
     * -> 조건에 맞는 row를 UPDATE SQL 1번으로 변경 가능
     */
    @Test
    void individualUpdateTest() {

        for (int i = 0; i < 5; i++) {
            em.persist(
                    new QueryMember("member-" + i, 20)
            );
        }

        em.flush();
        em.clear();

        List<QueryMember> members =
                queryMemberRepository.findAll();

        System.out.println("----- individual change -----");

        for (QueryMember member : members) {
            member.changeAge(30);
        }

        em.flush();
    }

    /*
     * Dirty Checking과 Bulk Update 쿼리 수 비교
     *
     * 실행 결과:
     *
     * Dirty Checking 방식:
     * -> Entity 조회 SELECT 1번
     * -> 변경된 Entity마다 UPDATE 발생
     * -> 5건 수정 시 UPDATE 5번
     *
     * Bulk Update 방식:
     * -> Entity 조회 없이
     * -> UPDATE SQL 1번으로 5건 변경
     * -> updated count = 5
     *
     * 핵심:
     *
     * 1. Dirty Checking은 Entity 단위로 상태를 추적한다.
     * 2. 변경된 Entity마다 UPDATE SQL이 발생할 수 있다.
     * 3. Bulk Update는 영속성 컨텍스트를 거치지 않고
     *    DB에 직접 UPDATE SQL을 실행한다.
     * 4. 대량 수정에서는 Bulk Update가 쿼리 수와
     *    Entity 관리 비용 측면에서 유리할 수 있다.
     *
     * 주의:
     *
     * Bulk Update 이후에는 영속성 컨텍스트에
     * 기존 Entity 상태가 남아 있을 수 있으므로
     * 필요한 경우 flush/clear를 고려해야 한다.
     */
    @Test
    void bulkUpdatePerformanceTest() {

        for (int i = 0; i < 5; i++) {
            em.persist(
                    new QueryMember("member-" + i, 20)
            );
        }

        em.flush();
        em.clear();

        System.out.println("----- bulk update -----");

        long updatedCount =
                queryMemberRepository.bulkUpdateAge(20, 30);

        System.out.println(
                "updated count = " + updatedCount
        );
    }

    /*
     * Bulk Delete와 영속성 컨텍스트 불일치 확인
     *
     * 실행 결과:
     *
     * age = 20인 QueryMember를 Bulk Delete로 삭제했다.
     * deleted count = 1
     *
     * 하지만 이후 em.find()에서는 SELECT가 발생하지 않았고
     * 기존 QueryMember 객체가 그대로 반환되었다.
     *
     * 이유:
     *
     * Bulk Delete는 영속성 컨텍스트를 거치지 않고
     * DB에 직접 DELETE SQL을 실행한다.
     *
     * 따라서 DB에서는 Entity가 삭제되었지만
     * 영속성 컨텍스트에는 기존 Entity가 여전히 남아 있을 수 있다.
     *
     * em.find()는 먼저 1차 캐시를 확인하기 때문에
     * DB를 조회하지 않고 기존 Entity를 반환했다.
     *
     * 핵심:
     *
     * 1. Bulk Delete -> DB 직접 삭제
     * 2. 영속성 컨텍스트는 자동 갱신되지 않음
     * 3. DB와 1차 캐시 상태가 불일치할 수 있음
     * 4. 이후 조회 결과가 실제 DB 상태와 다르게 보일 수 있음
     */
    @Test
    void bulkDeletePersistenceContextTest() {

        QueryMember member1 = new QueryMember("kim", 20);
        QueryMember member2 = new QueryMember("lee", 30);

        em.persist(member1);
        em.persist(member2);
        em.flush();

        System.out.println("before delete member1 = " + member1.getName());

        long deletedCount =
                queryMemberRepository.bulkDeleteByAge(20);

        System.out.println("deleted count = " + deletedCount);

        QueryMember findMember =
                em.find(QueryMember.class, member1.getId());

        System.out.println(
                "after bulk delete find member = " + findMember
        );
    }

    /*
     * Bulk Delete 이후 clear()로 실제 DB 상태 재조회 확인
     *
     * 실행 결과:
     *
     * deleted count = 1
     * before clear = QueryMember 객체
     * after clear = null
     *
     * Bulk Delete는 DB에 직접 DELETE SQL을 실행하기 때문에
     * 영속성 컨텍스트의 Entity 상태는 자동으로 제거되지 않는다.
     *
     * 따라서 clear() 전에는
     * DB에 row가 없어도 1차 캐시에 Entity가 남아 있어
     * em.find()가 기존 객체를 반환했다.
     *
     * em.clear() 호출 후에는
     * 영속성 컨텍스트가 초기화되므로
     * em.find()가 DB를 다시 조회한다.
     *
     * DB에는 이미 row가 삭제된 상태이므로
     * 최종 조회 결과는 null이 된다.
     *
     * 핵심:
     *
     * 1. Bulk Delete -> DB 직접 삭제
     * 2. 1차 캐시에는 기존 Entity가 남을 수 있음
     * 3. clear() 전 조회 -> stale Entity 반환 가능
     * 4. clear() 후 조회 -> 실제 DB 상태 확인
     * 5. 삭제된 row이므로 null 반환
     */
    @Test
    void bulkDeleteClearTest() {

        QueryMember member1 = new QueryMember("kim", 20);
        QueryMember member2 = new QueryMember("lee", 30);

        em.persist(member1);
        em.persist(member2);
        em.flush();

        long deletedCount =
                queryMemberRepository.bulkDeleteByAge(20);

        System.out.println("deleted count = " + deletedCount);

        QueryMember beforeClear =
                em.find(QueryMember.class, member1.getId());

        System.out.println("before clear = " + beforeClear);

        em.clear();

        System.out.println("----- clear -----");

        QueryMember afterClear =
                em.find(QueryMember.class, member1.getId());

        System.out.println("after clear = " + afterClear);
    }

    /*
     * @Modifying의 flushAutomatically / clearAutomatically 동작 확인
     *
     * 실행 결과:
     *
     * 1. member.changeAge(25)
     * 2. Bulk Update 실행 전 일반 UPDATE 발생
     *    -> age = 25
     * 3. Bulk Update 실행
     *    -> age 25 -> 30
     * 4. Bulk Update 이후 em.find()에서 SELECT 발생
     * 5. 최종 age = 30
     *
     * flushAutomatically = true
     * -> Bulk Query 실행 전에
     *    영속성 컨텍스트의 변경사항을 먼저 flush 한다.
     *
     * 따라서 member의 age=25 변경이
     * 먼저 DB에 반영된 후 Bulk Update의
     * where age=25 조건에 포함될 수 있었다.
     *
     * clearAutomatically = true
     * -> Bulk Query 실행 후
     *    영속성 컨텍스트를 자동으로 clear 한다.
     *
     * 따라서 기존 stale Entity가 남지 않고
     * 이후 em.find()가 DB를 다시 조회해
     * 최신 값인 age=30을 가져왔다.
     *
     * 핵심:
     *
     * 1. flushAutomatically
     *    -> Bulk Query 전에 pending 변경사항 DB 반영
     *
     * 2. clearAutomatically
     *    -> Bulk Query 후 stale 영속성 컨텍스트 제거
     *
     * 3. Bulk Update는 영속성 컨텍스트를 우회하므로
     *    두 옵션이 데이터 불일치 방지에 도움이 된다.
     */
    @Test
    void modifyingAutoFlushClearTest() {

        QueryMember member =
                new QueryMember("kim", 20);

        em.persist(member);

        member.changeAge(25);

        int updatedCount =
                queryMemberRepository
                        .bulkUpdateAgeWithModifying(25, 30);

        System.out.println("updated count = " + updatedCount);

        QueryMember findMember =
                em.find(QueryMember.class, member.getId());

        System.out.println(
                "find age = " + findMember.getAge()
        );
    }

    /*
     * @Modifying flushAutomatically=false와 Hibernate AUTO Flush 확인
     *
     * 실행 결과:
     *
     * member.changeAge(25) 후
     * Bulk Update를 실행했을 때
     *
     * 1. age=25로 일반 UPDATE가 먼저 실행됨
     * 2. 이후 Bulk Update가 실행됨
     * 3. updated count = 1
     * 4. 최종 age = 30
     *
     * flushAutomatically=false라고 해서
     * flush가 절대로 발생하지 않는 것은 아니다.
     *
     * Spring Data JPA가 명시적으로 flush를 수행하지 않을 뿐이고,
     * Hibernate의 기본 FlushMode.AUTO에 의해
     * JPQL/HQL 쿼리 실행 전에 필요한 경우 자동 flush가 발생할 수 있다.
     *
     * 이번에는 QueryMember의 age 변경이
     * 뒤의 QueryMember Bulk Update에 영향을 주기 때문에
     * Hibernate가 먼저 flush를 수행했다.
     *
     * 핵심:
     *
     * 1. flushAutomatically=true
     *    -> Spring Data가 Bulk Query 전에 명시적으로 flush
     *
     * 2. flushAutomatically=false
     *    -> Spring Data가 명시적 flush를 하지 않음
     *
     * 3. 하지만 Hibernate FlushMode.AUTO라면
     *    필요에 따라 Query 실행 전에 Auto Flush가 발생할 수 있음
     *
     * 따라서
     * flushAutomatically=false != flush 절대 안 함
     */
    @Test
    void modifyingWithoutAutoFlushTest() {

        QueryMember member =
                new QueryMember("kim", 20);

        em.persist(member);

        member.changeAge(25);

        int updatedCount =
                queryMemberRepository
                        .bulkUpdateAgeWithoutAutoFlush(25, 30);

        System.out.println("updated count = " + updatedCount);

        QueryMember findMember =
                em.find(QueryMember.class, member.getId());

        System.out.println(
                "find age = " + findMember.getAge()
        );
    }

    /*
     * FlushModeType.COMMIT에서 Bulk Update 실행 확인
     *
     * 실행 결과:
     *
     * member.changeAge(25) 이후
     * 일반 UPDATE SQL은 발생하지 않았다.
     *
     * Bulk Update:
     * where age = 25
     *
     * 하지만 DB에는 아직 age = 20이므로
     * updated count = 0
     *
     * clearAutomatically에 의해 영속성 컨텍스트가 초기화된 후
     * 다시 조회하면 DB 값인 age = 20이 조회된다.
     *
     * 핵심:
     *
     * 1. FlushModeType.AUTO
     *    -> JPQL/HQL 실행 전에 필요한 경우 Hibernate가 자동 flush 가능
     *
     * 2. FlushModeType.COMMIT
     *    -> 일반적으로 쿼리 실행 전 자동 flush를 하지 않고
     *       commit 시점까지 flush를 미룰 수 있음
     *
     * 3. flushAutomatically = false
     *    -> Spring Data가 명시적으로 flush하지 않는다는 의미
     *
     * 4. AUTO 모드에서는 Hibernate 자체 flush가 발생할 수 있고,
     *    COMMIT 모드에서는 이번처럼 발생하지 않을 수 있음
     *
     * 결과:
     * 메모리 age = 25
     * DB age = 20
     * Bulk Update count = 0
     * 재조회 age = 20
     */
    @Test
    void modifyingWithoutAutoFlushWithCommitFlushModeTest() {

        em.setFlushMode(FlushModeType.COMMIT);

        QueryMember member =
                new QueryMember("kim", 20);

        em.persist(member);

        member.changeAge(25);

        int updatedCount =
                queryMemberRepository
                        .bulkUpdateAgeWithoutAutoFlush(25, 30);

        System.out.println("updated count = " + updatedCount);

        QueryMember findMember =
                em.find(QueryMember.class, member.getId());

        System.out.println(
                "find age = " + findMember.getAge()
        );
    }

    /*
     * JDBC Batch를 이용한 Dirty Checking UPDATE 묶음 확인
     *
     * 설정:
     *
     * hibernate.jdbc.batch_size = 5
     * hibernate.order_updates = true
     *
     * 실행 결과:
     *
     * QueryMember 5건을 조회한 뒤
     * 각각 age를 변경하였다.
     *
     * Hibernate SQL 로그에는
     * UPDATE SQL이 5번 출력되었다.
     *
     * 하지만 Session Metrics에서는
     *
     * executing 1 JDBC batches
     *
     * 가 확인되었다.
     *
     * 즉 Hibernate 입장에서는
     * Entity별 UPDATE가 5개 존재하지만,
     * JDBC 레벨에서는 동일한 UPDATE SQL을
     * 하나의 Batch로 묶어 실행할 수 있다.
     *
     * 핵심:
     *
     * Dirty Checking + JDBC Batch
     * -> Entity 단위 UPDATE는 유지
     * -> JDBC 전송을 Batch로 묶어서 처리
     *
     * Bulk Update
     * -> 처음부터 SQL 한 문장으로 여러 row 변경
     *
     * 따라서 둘은 다른 최적화 방식이다.
     *
     * Dirty Checking + Batch:
     * UPDATE ... WHERE id=1
     * UPDATE ... WHERE id=2
     * UPDATE ... WHERE id=3
     * ...
     * -> JDBC Batch로 묶음
     *
     * Bulk Update:
     * UPDATE query_member
     * SET age=30
     * WHERE age=20
     * -> SQL 자체가 1개
     *
     * 추가 확인:
     *
     * @DynamicUpdate를 사용했을 때는
     * 이번 환경에서 JDBC Batch가 적용되지 않았고,
     * @DynamicUpdate 제거 후 동일한 UPDATE SQL 형태가 사용되면서
     * JDBC Batch 1회가 확인되었다.
     */
    @Test
    void individualUpdateWithBatchTest() {

        for (int i = 0; i < 5; i++) {
            em.persist(
                    new QueryMember("member-" + i, 20)
            );
        }

        em.flush();
        em.clear();

        List<QueryMember> members =
                queryMemberRepository.findAll();

        System.out.println("----- individual change -----");

        for (QueryMember member : members) {
            member.changeAge(30);
        }

        em.flush();
    }

    /*
     * JDBC Batch Size 동작 확인
     *
     * 설정:
     * hibernate.jdbc.batch_size = 2
     *
     * 수정 대상:
     * QueryMember 5건
     *
     * 실행 결과:
     *
     * Session Metrics:
     * executing 3 JDBC batches
     *
     * 의미:
     *
     * UPDATE 5건을 batch_size=2 기준으로 처리했기 때문에
     *
     * 1번째 Batch -> 2건
     * 2번째 Batch -> 2건
     * 3번째 Batch -> 1건
     *
     * 총 3개의 JDBC Batch가 실행되었다.
     *
     * 핵심:
     *
     * batch_size는 SQL 개수를 하나로 합치는 옵션이 아니다.
     *
     * Entity별 UPDATE SQL은 여전히 존재하지만,
     * JDBC 레벨에서 지정한 개수만큼 묶어서 전송한다.
     *
     * 예:
     *
     * batch_size = 5
     * 5건 UPDATE -> 1 Batch
     *
     * batch_size = 2
     * 5건 UPDATE -> 3 Batch
     *
     * Bulk Update와 차이:
     *
     * JDBC Batch
     * -> UPDATE SQL 여러 개
     * -> JDBC 전송을 묶음
     *
     * Bulk Update
     * -> SQL 자체가 1개
     */
    @Test
    void individualUpdateWithBatchTest2() {

        for (int i = 0; i < 5; i++) {
            em.persist(
                    new QueryMember("member-" + i, 20)
            );
        }

        em.flush();
        em.clear();

        List<QueryMember> members =
                queryMemberRepository.findAll();

        for (QueryMember member : members) {
            member.changeAge(30);
        }

        em.flush();
    }

    /*
     * order_updates=true 동작 확인
     *
     * 설정:
     *
     * hibernate.jdbc.batch_size = 2
     * hibernate.order_updates = true
     *
     * 변경 순서:
     *
     * Member1
     * Team1
     * Member2
     * Team2
     *
     * 실제 UPDATE 실행 순서:
     *
     * QueryMember UPDATE
     * QueryMember UPDATE
     *
     * QueryTeam UPDATE
     * QueryTeam UPDATE
     *
     * Session Metrics:
     * executing 2 JDBC batches
     *
     * 의미:
     *
     * 애플리케이션에서 변경한 순서와 관계없이
     * Hibernate가 동일한 UPDATE SQL끼리 정렬했다.
     *
     * 그 결과:
     *
     * Member UPDATE 2건
     * -> 1 Batch
     *
     * Team UPDATE 2건
     * -> 1 Batch
     *
     * 총 2 Batch가 실행되었다.
     *
     * 핵심:
     *
     * order_updates=true는 UPDATE SQL 자체를 줄이는 옵션이 아니다.
     *
     * 같은 SQL 형태의 UPDATE를 연속해서 실행하도록 정렬하여
     * JDBC Batch가 효율적으로 동작할 가능성을 높인다.
     *
     * 특히 여러 Entity 타입의 UPDATE가 섞여 있는 경우
     * 효과를 확인하기 쉽다.
     */
    @Test
    void orderUpdatesTest() {

        QueryMember member1 = new QueryMember("member-1", 20);
        QueryMember member2 = new QueryMember("member-2", 20);

        QueryTeam team1 = new QueryTeam("team-1");
        QueryTeam team2 = new QueryTeam("team-2");

        em.persist(member1);
        em.persist(team1);
        em.persist(member2);
        em.persist(team2);

        em.flush();
        em.clear();

        QueryMember findMember1 =
                em.find(QueryMember.class, member1.getId());

        QueryTeam findTeam1 =
                em.find(QueryTeam.class, team1.getId());

        QueryMember findMember2 =
                em.find(QueryMember.class, member2.getId());

        QueryTeam findTeam2 =
                em.find(QueryTeam.class, team2.getId());

        findMember1.changeAge(30);
        findTeam1.changeName("team-A");

        findMember2.changeAge(30);
        findTeam2.changeName("team-B");

        System.out.println("----- flush -----");

        em.flush();
    }

    /*
     * order_updates=true / false 비교
     *
     * 설정:
     *
     * hibernate.jdbc.batch_size = 2
     *
     * order_updates=true 일 때:
     *
     * 실제 UPDATE 순서:
     * Member
     * Member
     * Team
     * Team
     *
     * Session Metrics:
     * executing 2 JDBC batches
     *
     *
     * order_updates=false 일 때:
     *
     * 실제 UPDATE 순서:
     * Member
     * Team
     * Member
     * Team
     *
     * Session Metrics:
     * executing 4 JDBC batches
     *
     * 이유:
     *
     * JDBC Batch는 동일한 SQL 형태가 연속되어야
     * 효율적으로 묶을 수 있다.
     *
     * order_updates=true는
     * 같은 UPDATE SQL끼리 정렬해서
     * Batch가 끊기는 것을 줄여준다.
     *
     * 예:
     *
     * false:
     * Member -> Team -> Member -> Team
     *
     * SQL 종류가 계속 바뀌기 때문에
     * Batch가 매번 끊어져 총 4 Batch 발생
     *
     * true:
     * Member -> Member
     * Team -> Team
     *
     * 같은 SQL끼리 붙기 때문에
     * 총 2 Batch 발생
     *
     * 핵심:
     *
     * order_updates=true는
     * UPDATE 개수 자체를 줄이지 않는다.
     *
     * 같은 SQL을 연속해서 실행하도록 정렬하여
     * JDBC Batch 효율을 높이는 옵션이다.
     */
    @Test
    void orderUpdatesTest2() {

        QueryMember member1 = new QueryMember("member-1", 20);
        QueryMember member2 = new QueryMember("member-2", 20);

        QueryTeam team1 = new QueryTeam("team-1");
        QueryTeam team2 = new QueryTeam("team-2");

        em.persist(member1);
        em.persist(team1);
        em.persist(member2);
        em.persist(team2);

        em.flush();
        em.clear();

        QueryMember findMember1 =
                em.find(QueryMember.class, member1.getId());

        QueryTeam findTeam1 =
                em.find(QueryTeam.class, team1.getId());

        QueryMember findMember2 =
                em.find(QueryMember.class, member2.getId());

        QueryTeam findTeam2 =
                em.find(QueryTeam.class, team2.getId());

        findMember1.changeAge(30);
        findTeam1.changeName("team-A");

        findMember2.changeAge(30);
        findTeam2.changeName("team-B");

        System.out.println("----- flush -----");

        em.flush();
    }

    /*
     * 대량 Persist 시 주기적인 flush / clear 확인
     *
     * 처리 건수:
     * 1000건
     *
     * flush / clear 주기:
     * 100건
     *
     * 실행 결과:
     *
     * executing 10 flushes
     * flushing a total of 1000 entities
     *
     * 즉 100건마다 flush가 발생하여
     * 총 10번의 flush가 수행되었다.
     *
     * flush()
     * -> 영속성 컨텍스트의 변경사항을 DB에 반영
     *
     * clear()
     * -> 영속성 컨텍스트에서 관리 중인 Entity 제거
     *
     * 대량 데이터를 처리하면서 clear()를 하지 않으면
     * 많은 Entity가 계속 영속성 컨텍스트에 남아
     * 메모리 사용량이 증가할 수 있다.
     *
     * 따라서 대량 처리에서는 일정 건수마다
     *
     * persist
     * -> flush
     * -> clear
     *
     * 패턴을 사용하는 것이 일반적이다.
     *
     * 이번 결과:
     *
     * 1000건 INSERT
     * -> 100건마다 flush/clear
     * -> 총 10 flush
     *
     * 또한:
     *
     * executing 1000 JDBC statements
     * executing 0 JDBC batches
     *
     * QueryMember가 IDENTITY PK 전략을 사용하기 때문에
     * persist 시점에 PK를 얻기 위해 INSERT가 즉시 실행되어
     * INSERT JDBC Batch는 적용되지 않았다.
     *
     * 핵심:
     *
     * flush/clear 주기 처리는
     * JDBC Batch와 별개의 문제다.
     *
     * flush/clear
     * -> 영속성 컨텍스트 메모리 관리
     *
     * JDBC Batch
     * -> DB 전송 횟수 최적화
     */
    @Test
    void batchPersistWithFlushClearTest() {

        int total = 1000;
        int batchSize = 100;

        for (int i = 1; i <= total; i++) {

            QueryMember member =
                    new QueryMember("member-" + i, 20);

            em.persist(member);

            if (i % batchSize == 0) {
                em.flush();
                em.clear();

                System.out.println(
                        "flush & clear = " + i
                );
            }
        }
    }
}
