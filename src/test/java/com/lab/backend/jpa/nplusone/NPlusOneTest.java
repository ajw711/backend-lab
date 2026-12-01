package com.lab.backend.jpa.nplusone;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@SpringBootTest
@Transactional
public class NPlusOneTest {

    @Autowired
    EntityManager em;

    @Autowired
    MemberRepository memberRepository;

    @Autowired
    TeamRepository teamRepository;

    @Autowired
    LazyMemberService lazyMemberService;

    /*
     * N+1 문제 확인
     *
     * 실행 결과:
     * Member 전체 조회 시 SELECT 1번 발생
     *
     * 이후 각 Member의 Team에 접근할 때
     * Team마다 추가 SELECT가 발생
     *
     * 총 쿼리:
     * 1(Member 조회) + 3(Team 조회) = 4번
     *
     * @ManyToOne(fetch = LAZY)이므로
     * Member 조회 시 Team Entity 자체를 바로 조회하지 않고
     * 프록시 형태로 가지고 있다.
     *
     * 이후 member.getTeam().getName()처럼
     * 실제 Team 데이터에 접근하는 순간
     * 각 Team을 조회하기 위한 SELECT가 추가로 발생한다.
     *
     * 핵심:
     *
     * 1. 기준 Entity 조회 -> SELECT 1번
     * 2. 연관 Entity 실제 접근 -> 필요할 때 추가 SELECT
     * 3. 연관 Entity가 N개라면 최대 N번의 추가 SELECT 발생 가능
     * 4. 이런 형태를 N+1 문제라고 한다.
     */
    @Test
    void nPlusOneTest() {
        Team teamA = new Team("Team-A");
        Team teamB = new Team("Team-B");
        Team teamC = new Team("Team-C");

        em.persist(teamA);
        em.persist(teamB);
        em.persist(teamC);

        em.persist(new Member("member-1", teamA));
        em.persist(new Member("member-2", teamB));
        em.persist(new Member("member-3", teamC));

        em.flush();
        em.clear();

        System.out.println("----- member findAll -----");
        List<Member> members = memberRepository.findAll();

        System.out.println("----- team access -----");

        for (Member member : members) {
            System.out.println(member.getTeam().getName());
        }
    }

    /*
     * Fetch Join으로 N+1 해결 확인
     *
     * 실행 결과:
     * Member와 Team을 JOIN하여 SELECT 1번 발생
     *
     * 이후 member.getTeam().getName()을 호출해도
     * Team 조회를 위한 추가 SELECT가 발생하지 않음
     *
     * Fetch Join은 연관 Entity를
     * 기준 Entity와 함께 한 번의 SQL로 조회한다.
     *
     * 따라서:
     *
     * 일반 LAZY 조회
     * -> Member 조회 1번
     * -> Team 접근 시 추가 SELECT N번
     *
     * Fetch Join
     * -> Member + Team을 한 번에 조회
     * -> 연관 Entity 접근 시 추가 SELECT 없음
     *
     * 핵심:
     *
     * 1. N+1 문제를 줄이는 대표적인 방법
     * 2. 연관 Entity까지 즉시 함께 조회
     * 3. 조회된 연관 Entity도 영속성 컨텍스트에서 관리됨
     * 4. 이후 연관 Entity 접근 시 추가 조회가 발생하지 않음
     */
    @Test
    void fetchJoinTest() {

        Team teamA = new Team("Team-A");
        Team teamB = new Team("Team-B");
        Team teamC = new Team("Team-C");

        em.persist(teamA);
        em.persist(teamB);
        em.persist(teamC);

        em.persist(new Member("member-1", teamA));
        em.persist(new Member("member-2", teamB));
        em.persist(new Member("member-3", teamC));

        em.flush();
        em.clear();

        System.out.println("----- fetch join -----");

        List<Member> members = memberRepository.findAllWithTeam();

        System.out.println("----- team access -----");

        for (Member member : members) {
            System.out.println(member.getTeam().getName());
        }
    }

    /*
     * 일반 Join과 Fetch Join 차이 확인
     *
     * 실행 결과:
     * 일반 Join으로 Member 조회 시
     * SQL에는 Team JOIN이 포함되었지만
     * Team Entity 데이터는 함께 로딩되지 않았다.
     *
     * 이후 member.getTeam().getName()을 호출하자
     * Team별 추가 SELECT가 발생했다.
     *
     * 일반 Join:
     * -> SQL의 조인 조건/검색 조건을 위해 사용
     * -> 연관 Entity를 반드시 함께 로딩하는 것은 아님
     * -> LAZY 연관관계는 실제 접근 시 추가 SELECT 발생 가능
     *
     * Fetch Join:
     * -> 연관 Entity까지 함께 조회
     * -> 조회 시점에 연관 Entity가 초기화됨
     * -> 이후 접근 시 추가 SELECT 없음
     *
     * 핵심:
     *
     * join != fetch join
     *
     * 단순 join은 SQL 조인을 수행하는 것이고
     * fetch join은 연관 Entity 로딩까지 함께 수행한다.
     */
    @Test
    void normalJoinTest() {

        Team teamA = new Team("Team-A");
        Team teamB = new Team("Team-B");
        Team teamC = new Team("Team-C");

        em.persist(teamA);
        em.persist(teamB);
        em.persist(teamC);

        em.persist(new Member("member-1", teamA));
        em.persist(new Member("member-2", teamB));
        em.persist(new Member("member-3", teamC));

        em.flush();
        em.clear();

        System.out.println("----- normal join -----");

        List<Member> members = memberRepository.findAllWithJoin();

        System.out.println("----- team access -----");

        for (Member member : members) {
            System.out.println(member.getTeam().getName());
        }
    }

    /*
     * 동일한 연관 Entity를 여러 Entity가 참조할 때
     * 1차 캐시로 인해 추가 조회가 줄어드는지 확인
     *
     * 실행 결과:
     * Member 전체 조회 -> SELECT 1번
     * Team 조회 -> SELECT 1번
     *
     * 세 Member가 모두 같은 Team을 참조하고 있었기 때문에
     * 첫 번째 Team 접근 시에만 SELECT가 발생했다.
     *
     * 첫 번째 Team 조회 후
     * 해당 Team Entity가 1차 캐시에 저장되므로
     * 이후 동일한 PK의 Team에 접근할 때는
     * 추가 SELECT가 발생하지 않았다.
     *
     * 핵심:
     *
     * N+1은 항상 정확히
     * "기준 Entity 개수만큼 추가 SELECT"가 발생하는 것은 아니다.
     *
     * 동일한 연관 Entity를 여러 객체가 참조하면
     * 영속성 컨텍스트의 1차 캐시 때문에
     * 실제 추가 SELECT 수는 줄어들 수 있다.
     */
    @Test
    void sameTeamFirstLevelCacheTest() {

        Team teamA = new Team("Team-A");

        em.persist(teamA);

        em.persist(new Member("member-1", teamA));
        em.persist(new Member("member-2", teamA));
        em.persist(new Member("member-3", teamA));

        em.flush();
        em.clear();

        System.out.println("----- member findAll -----");

        List<Member> members = memberRepository.findAll();

        System.out.println("----- team access -----");

        for (Member member : members) {
            System.out.println(member.getTeam().getName());
        }
    }

    /*
     * OneToMany Collection Fetch Join 확인
     *
     * 실행 결과:
     * Team 1개에 Member 3개가 존재
     *
     * SQL JOIN 결과는 DB 관점에서
     * Team-A + member-1
     * Team-A + member-2
     * Team-A + member-3
     * 처럼 자식 수만큼 row가 증가한다.
     *
     * 하지만 Hibernate 6 이상에서는
     * Fetch Join으로 인해 발생한 루트 Entity 중복을
     * 메모리에서 자동으로 제거한다.
     *
     * 따라서:
     *
     * DB JOIN row -> 3개
     * Team 결과 List -> 1개
     * Team.members -> 3개
     *
     * 핵심:
     *
     * 1. OneToMany Fetch Join은 DB 결과 row를 증가시킬 수 있음
     * 2. 현재 Hibernate에서는 루트 Entity 중복은 자동 제거됨
     * 3. 따라서 teams.size()는 1
     * 4. Team 내부 members 컬렉션에는 3개의 Member가 정상적으로 들어감
     */
    @Test
    void oneToManyFetchJoinTest() {

        Team teamA = new Team("Team-A");

        Member member1 = new Member("member-1", teamA);
        Member member2 = new Member("member-2", teamA);
        Member member3 = new Member("member-3", teamA);

        teamA.addMember(member1);
        teamA.addMember(member2);
        teamA.addMember(member3);

        em.persist(teamA);
        em.persist(member1);
        em.persist(member2);
        em.persist(member3);

        em.flush();
        em.clear();

        System.out.println("----- oneToMany fetch join -----");

        List<Team> teams = em.createQuery("""
            select t
            from Team t
            join fetch t.members
            """, Team.class)
                .getResultList();

        System.out.println("team result size = " + teams.size());

        for (Team team : teams) {
            System.out.println(
                    "team = " + team.getName()
                            + ", member count = " + team.getMembers().size()
            );
        }
    }

    /*
     * Collection Fetch Join + Paging 동작 확인
     *
     * 실행 결과:
     * Team을 먼저 서브쿼리에서 limit/offset으로 페이징한 뒤
     * 선택된 Team에 대해 Member를 Fetch Join하는 SQL이 생성되었다.
     *
     * 따라서 현재 환경에서는
     * Collection Fetch Join + Paging이
     * DB 레벨에서 부모 Entity 기준으로 처리되었다.
     *
     * 실행 흐름:
     *
     * 1. Team을 기준으로 limit/offset 적용
     * 2. 페이징 대상 Team을 먼저 선택
     * 3. 선택된 Team과 Member를 JOIN
     * 4. Team.members 컬렉션까지 함께 조회
     *
     * 추가로 Page<Team>을 사용했기 때문에
     * 전체 개수 계산을 위한 count 쿼리가 별도로 실행되었다.
     *
     * 핵심:
     *
     * 1. Collection Fetch Join은 자식 수만큼 SQL row가 증가할 수 있음
     * 2. 과거에는 Paging과 조합 시 메모리 페이징 문제가 자주 있었음
     * 3. 최신 Hibernate는 지원 가능한 DB/Dialect에서는
     *    부모를 먼저 페이징한 뒤 Fetch Join하는 SQL을 생성할 수 있음
     * 4. 실제 동작은 Hibernate 버전과 DB/Dialect에 따라 달라질 수 있으므로
     *    생성된 SQL을 직접 확인해야 함
     */
    @Test
    void collectionFetchJoinPagingTest() {

        Team teamA = new Team("Team-A");
        Team teamB = new Team("Team-B");

        Member member1 = new Member("member-1", teamA);
        Member member2 = new Member("member-2", teamA);
        Member member3 = new Member("member-3", teamB);

        teamA.addMember(member1);
        teamA.addMember(member2);
        teamB.addMember(member3);

        em.persist(teamA);
        em.persist(teamB);

        em.persist(member1);
        em.persist(member2);
        em.persist(member3);

        em.flush();
        em.clear();

        System.out.println("----- collection fetch join paging -----");

        Page<Team> page = teamRepository.findAllWithMembers(
                PageRequest.of(0, 1)
        );

        System.out.println("result size = " + page.getContent().size());
    }

    /*
     * LAZY Loading과 Proxy 동작 확인
     *
     * 실행 결과:
     * Member 조회 시 Member SELECT만 발생
     * getTeam() 호출 시 Team SELECT는 발생하지 않음
     * Team 객체 대신 Hibernate Proxy 반환
     *
     * 이후 getTeam().getName()을 호출하자
     * 실제 Team 데이터가 필요해지면서 Team SELECT 발생
     *
     * 실행 흐름:
     *
     * 1. Member 조회
     *    -> Member SELECT
     *
     * 2. member.getTeam()
     *    -> 실제 Team을 바로 조회하지 않음
     *    -> Hibernate Proxy 반환
     *
     * 3. member.getTeam().getName()
     *    -> 실제 Team 데이터 필요
     *    -> Proxy 초기화
     *    -> Team SELECT 발생
     *
     * 핵심:
     *
     * LAZY 연관관계는 연관 Entity를 즉시 조회하지 않고
     * Proxy를 먼저 제공한 뒤,
     * 실제 데이터가 필요한 시점에 SELECT를 실행한다.
     */
    @Test
    void lazyLoadingProxyTest() {

        Team team = new Team("Team-A");
        Member member = new Member("member-1", team);

        em.persist(team);
        em.persist(member);

        em.flush();
        em.clear();

        System.out.println("----- member find -----");

        Member findMember = em.find(
                Member.class,
                member.getId()
        );

        System.out.println(
                "team class = " + findMember.getTeam().getClass().getName()
        );

        System.out.println("----- team name access -----");

        System.out.println(
                "team name = " + findMember.getTeam().getName()
        );
    }

    @Test
    void lazyInitializationExceptionTest() {

        Team team = new Team("Team-A");
        Member member = new Member("member-1", team);

        em.persist(team);
        em.persist(member);
        em.flush();

        Long memberId = member.getId();

        em.clear();

        Member findMember = lazyMemberService.findMember(memberId);

        System.out.println("----- transaction ended -----");

        System.out.println(
                findMember.getTeam().getName()
        );
    }

}
