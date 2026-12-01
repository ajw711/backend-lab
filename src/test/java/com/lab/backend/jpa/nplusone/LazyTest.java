package com.lab.backend.jpa.nplusone;

import jakarta.persistence.EntityManager;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@SpringBootTest
public class LazyTest {

    @Autowired
    EntityManager em;

    @Autowired
    LazyMemberService lazyMemberService;

    @Autowired
    MemberRepository memberRepository;

    /*
     * LazyInitializationException 발생 확인
     *
     * 실행 결과:
     * Member 조회 후 Transaction 종료
     * 이후 LAZY 연관관계인 Team에 접근하자
     * LazyInitializationException 발생
     *
     * Member 조회 시 Team은 실제 Entity가 아니라
     * 초기화되지 않은 Hibernate Proxy 상태였다.
     *
     * 서비스 메서드의 Transaction이 종료되면서
     * 영속성 컨텍스트(Session)도 종료되었다.
     *
     * 이후 getTeam().getName()을 호출하면
     * Proxy를 초기화하기 위해 Team SELECT가 필요하지만
     * 사용할 Session이 없기 때문에 예외가 발생한다.
     *
     * 핵심:
     *
     * 1. LAZY 연관관계는 Proxy 상태로 존재할 수 있음
     * 2. 실제 데이터 접근 시 Proxy 초기화가 필요
     * 3. Proxy 초기화에는 살아있는 영속성 컨텍스트가 필요
     * 4. 영속성 컨텍스트 종료 후 초기화되지 않은 Proxy에 접근하면
     *    LazyInitializationException 발생
     */
    @Test
    void lazyInitializationExceptionTest() {

        Long memberId = lazyMemberService.save();

        Member member = lazyMemberService.findMember(memberId);

        System.out.println("----- transaction really ended -----");

        System.out.println(member.getTeam().getName());
    }

    /*
     * EAGER Loading 동작 확인
     *
     * 실행 결과:
     * Member 조회 시 Team까지 LEFT JOIN으로 함께 조회됨
     *
     * team class:
     * com.lab.backend.jpa.nplusone.Team
     *
     * LAZY와 달리 Hibernate Proxy가 아니라
     * 실제 Team Entity가 바로 조회되었다.
     *
     * 이후 getTeam().getName()을 호출해도
     * 추가 SELECT가 발생하지 않았다.
     *
     * 핵심:
     *
     * LAZY
     * -> 연관 Entity를 Proxy로 두고
     *    실제 접근 시 SELECT 발생
     *
     * EAGER
     * -> 기준 Entity 조회 시 연관 Entity도 즉시 로딩
     * -> 이후 접근 시 추가 조회가 필요하지 않음
     *
     * 단, EAGER라고 해서 항상 JOIN 한 번으로 조회되는 것은 아니다.
     * Hibernate가 별도 SELECT 방식으로 즉시 로딩할 수도 있다.
     */
    @Test
    @Transactional
    void eagerLoadingTest() {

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

    /*
     * EAGER 연관관계에서 N+1 발생 확인
     *
     * 실행 결과:
     * Member 전체 조회 -> SELECT 1번
     * Team 조회 -> SELECT 3번
     *
     * Member.team이 EAGER이므로
     * Member 조회 결과를 반환하기 전에
     * 연관된 Team도 즉시 초기화해야 한다.
     *
     * 하지만 EAGER는 반드시 JOIN으로 조회한다는 의미가 아니다.
     *
     * 이번 findAll()에서는:
     *
     * 1. Member 전체 SELECT
     * 2. 각 Member의 Team을 별도 SELECT로 즉시 조회
     * 3. 총 1 + N 쿼리 발생
     *
     * 이후 getTeam().getName() 시점에는
     * Team이 이미 초기화되어 있으므로 추가 SELECT는 발생하지 않는다.
     *
     * 핵심:
     *
     * EAGER
     * -> 즉시 로딩을 보장
     * -> JOIN을 보장하는 것은 아님
     * -> 따라서 N+1이 발생할 수 있음
     *
     * LAZY를 기본으로 두고
     * 필요한 조회에서 Fetch Join 등을 명시적으로 사용하는 이유 중 하나다.
     */
    @Test
    @Transactional
    void eagerNPlusOneTest() {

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

        System.out.println("----- result -----");

        for (Member member : members) {
            System.out.println(
                    member.getName() + " / " + member.getTeam().getName()
            );
        }
    }

    /*
     * @EntityGraph를 이용한 연관 Entity 즉시 조회 확인
     *
     * 실행 결과:
     * Member와 Team을 LEFT JOIN으로 한 번에 조회
     *
     * 이후 member.getTeam().getName()을 호출해도
     * 추가 SELECT가 발생하지 않음
     *
     * @EntityGraph(attributePaths = "team")를 사용하면
     * 해당 Repository 조회에서 team 연관관계를 함께 로딩하도록 지정할 수 있다.
     *
     * 핵심:
     *
     * 1. Fetch Join처럼 연관 Entity를 함께 조회 가능
     * 2. JPQL에 join fetch를 직접 작성하지 않아도 됨
     * 3. 조회 메서드 단위로 필요한 연관관계를 지정 가능
     * 4. LAZY 연관관계여도 해당 조회에서는 즉시 로딩할 수 있음
     */
    @Test
    @Transactional
    void entityGraphTest() {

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

        System.out.println("----- entity graph -----");

        List<Member> members = memberRepository.findAllBy();

        System.out.println("----- team access -----");

        for (Member member : members) {
            System.out.println(member.getTeam().getName());
        }
    }

    /*
     * EntityManager.getReference() Proxy 동작 확인
     *
     * 실행 결과:
     * getReference() 호출 시 SELECT 발생하지 않음
     * 반환 클래스는 HibernateProxy
     *
     * getId() 호출 시에도 SELECT 발생하지 않음
     * Proxy가 식별자(PK)는 이미 알고 있기 때문
     *
     * getName() 호출 시 실제 Entity 데이터가 필요해지므로
     * 그 시점에 SELECT가 발생했다.
     *
     * 핵심:
     *
     * find()
     * -> 실제 Entity 조회
     * -> 보통 즉시 SELECT
     *
     * getReference()
     * -> 실제 데이터 대신 Proxy 반환
     * -> 실제 필드 접근 시 Proxy 초기화
     * -> 그때 SELECT 발생
     *
     * 따라서 연관관계 연결처럼
     * Entity 전체 데이터가 필요하지 않고 PK만 필요한 경우
     * 불필요한 SELECT를 줄이는 데 활용할 수 있다.
     */
    @Test
    @Transactional
    void getReferenceProxyTest() {

        Team team = new Team("Team-A");

        em.persist(team);
        em.flush();

        Long teamId = team.getId();

        em.clear();

        System.out.println("----- getReference -----");

        Team reference = em.getReference(
                Team.class,
                teamId
        );

        System.out.println(
                "class = " + reference.getClass().getName()
        );

        System.out.println("----- id access -----");

        System.out.println(
                "id = " + reference.getId()
        );

        System.out.println("----- name access -----");

        System.out.println(
                "name = " + reference.getName()
        );
    }

    /*
     * getReference()를 연관관계 연결에 사용하는 경우 확인
     *
     * 실행 결과:
     * getReference() 호출 시 Team SELECT 발생하지 않음
     *
     * 이후 Member를 저장할 때
     * Team 전체 데이터를 조회하지 않고
     * Proxy가 알고 있는 PK를 이용해 team_id를 저장했다.
     *
     * 실행 흐름:
     *
     * 1. getReference(Team.class, teamId)
     *    -> Team SELECT 없음
     *    -> PK를 알고 있는 Proxy 반환
     *
     * 2. Member에 Team Proxy 연결
     *
     * 3. Member persist
     *    -> member INSERT 실행
     *    -> team_id에 Proxy의 PK 사용
     *
     * 핵심:
     *
     * 연관 Entity의 실제 데이터가 필요하지 않고
     * FK 연결을 위해 PK만 필요한 경우
     * getReference()를 사용하면 불필요한 SELECT를 줄일 수 있다.
     */
    @Test
    @Transactional
    void getReferenceAssociationTest() {

        Team team = new Team("Team-A");

        em.persist(team);
        em.flush();

        Long teamId = team.getId();

        em.clear();

        System.out.println("----- getReference -----");

        Team teamReference = em.getReference(
                Team.class,
                teamId
        );

        System.out.println("----- member persist -----");

        Member member = new Member(
                "member-1",
                teamReference
        );

        em.persist(member);
        em.flush();
    }

    /*
     * 존재하지 않는 PK에 getReference() 호출 시 동작 확인
     *
     * 실행 결과:
     * getReference() 호출 시 SELECT 발생하지 않음
     * Hibernate Proxy 반환
     *
     * getId() 호출 시에도 SELECT 발생하지 않음
     * Proxy가 식별자 값은 이미 알고 있기 때문
     *
     * getName() 호출 시 실제 Entity 데이터가 필요해져
     * Proxy 초기화를 위해 SELECT가 발생했다.
     *
     * 하지만 DB에 해당 PK의 Entity가 존재하지 않아
     * EntityNotFoundException이 발생했다.
     *
     * 핵심:
     *
     * 1. getReference()는 호출 시점에 Entity 존재 여부를 확인하지 않음
     * 2. PK만 알고 있는 Proxy를 먼저 반환
     * 3. 실제 필드 접근 시 Proxy 초기화
     * 4. 그 시점에 DB 조회
     * 5. Entity가 없으면 EntityNotFoundException 발생
     *
     * 따라서 외부 입력 ID처럼 존재 여부가 보장되지 않는 경우에는
     * findById() 등으로 먼저 존재 여부를 확인하는 것이 안전할 수 있다.
     */
    @Test
    @Transactional
    void getReferenceNotFoundTest() {

        Long notExistsId = 999999L;

        System.out.println("----- getReference -----");

        Team reference = em.getReference(
                Team.class,
                notExistsId
        );

        System.out.println(
                "class = " + reference.getClass().getName()
        );

        System.out.println("----- id access -----");

        System.out.println(
                "id = " + reference.getId()
        );

        System.out.println("----- name access -----");

        System.out.println(
                "name = " + reference.getName()
        );
    }

    /*
     * Hibernate Proxy 초기화 상태 확인
     *
     * 실행 결과:
     *
     * getReference()
     * -> initialized = false
     *
     * getId()
     * -> initialized = false
     *
     * getName()
     * -> SELECT 발생
     * -> initialized = true
     *
     * getReference()는 실제 Entity를 즉시 조회하지 않고
     * 초기화되지 않은 Proxy를 반환한다.
     *
     * Proxy는 PK 값은 이미 알고 있으므로
     * getId() 호출만으로는 초기화되지 않는다.
     *
     * 하지만 getName()처럼 실제 Entity 데이터가 필요한 필드에 접근하면
     * DB SELECT를 수행하면서 Proxy가 초기화된다.
     *
     * 핵심:
     *
     * 1. Proxy 생성 직후 -> 초기화되지 않은 상태
     * 2. PK 접근 -> 초기화 필요 없음
     * 3. 일반 필드 접근 -> Proxy 초기화
     * 4. 초기화 시 실제 DB SELECT 발생
     */
    @Test
    @Transactional
    void proxyInitializationTest() {

        Team team = new Team("Team-A");

        em.persist(team);
        em.flush();

        Long teamId = team.getId();

        em.clear();

        System.out.println("----- getReference -----");

        Team reference = em.getReference(
                Team.class,
                teamId
        );

        System.out.println(
                "initialized = " + Hibernate.isInitialized(reference)
        );

        System.out.println("----- id access -----");

        System.out.println("id = " + reference.getId());

        System.out.println(
                "initialized = " + Hibernate.isInitialized(reference)
        );

        System.out.println("----- name access -----");

        System.out.println("name = " + reference.getName());

        System.out.println(
                "initialized = " + Hibernate.isInitialized(reference)
        );
    }

    /*
     * Hibernate.initialize()를 이용한 Proxy 강제 초기화 확인
     *
     * 실행 결과:
     * before initialize = false
     *
     * Hibernate.initialize(reference) 호출 시
     * Team SELECT 발생
     *
     * after initialize = true
     *
     * 이후 getName()을 호출해도
     * 이미 Proxy가 초기화되어 있으므로 추가 SELECT는 발생하지 않았다.
     *
     * 핵심:
     *
     * 1. getReference() 직후 Proxy는 초기화되지 않은 상태
     * 2. Hibernate.initialize() 호출 시 실제 Entity 조회
     * 3. Proxy가 초기화된 상태로 변경
     * 4. 이후 일반 필드 접근 시 추가 SELECT 없음
     *
     * 즉 영속성 컨텍스트가 살아 있을 때
     * LAZY Proxy를 미리 초기화해야 하는 경우 사용할 수 있다.
     */
    @Test
    @Transactional
    void forceProxyInitializationTest() {

        Team team = new Team("Team-A");

        em.persist(team);
        em.flush();

        Long teamId = team.getId();

        em.clear();

        Team reference = em.getReference(
                Team.class,
                teamId
        );

        System.out.println(
                "before initialize = " + Hibernate.isInitialized(reference)
        );

        System.out.println("----- Hibernate.initialize -----");

        Hibernate.initialize(reference);

        System.out.println(
                "after initialize = " + Hibernate.isInitialized(reference)
        );

        System.out.println("----- name access -----");

        System.out.println(
                "name = " + reference.getName()
        );
    }

    /*
     * Proxy와 영속성 컨텍스트 동일성 확인
     *
     * 실행 결과:
     * reference class = Team$HibernateProxy
     * findTeam class = Team$HibernateProxy
     * getClass same = true
     *
     * getReference()를 먼저 호출하면
     * Team Proxy가 영속성 컨텍스트에 등록된다.
     *
     * 이후 같은 영속성 컨텍스트에서
     * 동일한 PK를 em.find()로 조회해도
     * 새로운 Team 객체를 생성하지 않는다.
     *
     * 기존에 관리 중인 Proxy를 초기화한 뒤
     * 동일한 객체를 반환한다.
     *
     * 핵심:
     *
     * 1. getReference() -> Proxy가 1차 캐시에 등록됨
     * 2. 같은 PK를 find() -> 기존 Proxy를 재사용
     * 3. 같은 영속성 컨텍스트에서는 동일 PK의 객체 동일성을 보장
     * 4. 따라서 find() 결과도 Proxy일 수 있음
     */
    @Test
    @Transactional
    void proxyClassComparisonTest() {

        Team team = new Team("Team-A");

        em.persist(team);
        em.flush();

        Long teamId = team.getId();

        em.clear();

        Team reference = em.getReference(
                Team.class,
                teamId
        );

        Team findTeam = em.find(
                Team.class,
                teamId
        );

        System.out.println(
                "reference class = " + reference.getClass().getName()
        );

        System.out.println(
                "findTeam class = " + findTeam.getClass().getName()
        );

        System.out.println(
                "getClass same = " +
                        (reference.getClass() == findTeam.getClass())
        );

        System.out.println(
                "instanceof Team = " +
                        (reference instanceof Team)
        );
    }

    /*
     * 실제 Entity와 Hibernate Proxy 클래스 차이 확인
     *
     * 실행 결과:
     * realTeam class = Team
     * proxyTeam class = Team$HibernateProxy
     * getClass same = false
     * proxy instanceof Team = true
     *
     * em.find()는 실제 Entity 객체를 반환하고,
     * em.getReference()는 Hibernate Proxy 객체를 반환할 수 있다.
     *
     * Proxy는 Team을 상속한 형태이므로
     * instanceof Team은 true가 된다.
     *
     * 하지만 실제 런타임 클래스는
     * Team과 Team$HibernateProxy로 서로 다를 수 있다.
     *
     * 핵심:
     *
     * 1. 실제 Entity와 Proxy는 런타임 클래스가 다를 수 있음
     * 2. 따라서 getClass() 직접 비교는 Proxy 환경에서 주의해야 함
     * 3. instanceof는 Proxy도 원본 Entity 타입으로 인식 가능
     */
    @Test
    @Transactional
    void proxyAndRealEntityClassTest() {

        Team team = new Team("Team-A");

        em.persist(team);
        em.flush();

        Long teamId = team.getId();

        em.clear();

        System.out.println("----- find real entity -----");

        Team realTeam = em.find(
                Team.class,
                teamId
        );

        System.out.println(
                "realTeam class = " + realTeam.getClass().getName()
        );

        em.clear();

        System.out.println("----- getReference proxy -----");

        Team proxyTeam = em.getReference(
                Team.class,
                teamId
        );

        System.out.println(
                "proxyTeam class = " + proxyTeam.getClass().getName()
        );

        System.out.println(
                "getClass same = " +
                        (realTeam.getClass() == proxyTeam.getClass())
        );

        System.out.println(
                "proxy instanceof Team = " +
                        (proxyTeam instanceof Team)
        );
    }

    /*
     * JPA Entity equals()에서 Proxy 클래스 문제 확인
     *
     * 실행 결과:
     * real class = Team
     * proxy class = Team$HibernateProxy
     * same id = true
     * equals = false
     *
     * 두 객체는 같은 PK를 가진 동일한 DB Entity를 의미하지만
     * 실제 런타임 클래스는 서로 다르다.
     *
     * 실제 Entity:
     * -> Team
     *
     * Hibernate Proxy:
     * -> Team$HibernateProxy
     *
     * equals() 내부에서
     * getClass() != obj.getClass()
     * 형태로 비교하면
     * Proxy와 실제 Entity를 서로 다른 타입으로 판단하게 된다.
     *
     * 핵심:
     *
     * 1. 실제 Entity와 Proxy는 같은 PK를 가질 수 있음
     * 2. 런타임 클래스는 서로 다를 수 있음
     * 3. getClass() 기반 equals()는 Proxy 환경에서 문제가 생길 수 있음
     * 4. JPA Entity의 equals/hashCode 구현 시 Proxy를 고려해야 함
     */

    /*
     * JPA Entity equals()에서 Proxy 고려한 비교 확인
     *
     * 실행 결과:
     * real class = Team
     * proxy class = Team$HibernateProxy
     * same id = true
     * equals = true
     *
     * Hibernate Proxy는 실제 Team 클래스와
     * 런타임 클래스가 다를 수 있다.
     *
     * 따라서 equals()에서 getClass()를 직접 비교하면
     * 같은 DB Entity를 의미하더라도 false가 될 수 있다.
     *
     * instanceof를 사용하면
     * Hibernate Proxy도 Team 타입으로 인식할 수 있다.
     *
     * 이후 PK를 비교하여
     * 같은 Entity인지 판단할 수 있다.
     *
     * 핵심:
     *
     * 1. Team과 Team$HibernateProxy는 런타임 클래스가 다를 수 있음
     * 2. getClass() 기반 비교는 Proxy 환경에서 깨질 수 있음
     * 3. instanceof를 사용하면 Proxy도 원본 Entity 타입으로 판단 가능
     * 4. 같은 PK를 기준으로 비교하면 equals() = true
     */
    @Test
    @Transactional
    void proxyEqualsTest() {

        Team team = new Team("Team-A");

        em.persist(team);
        em.flush();

        Long teamId = team.getId();

        em.clear();

        Team realTeam = em.find(
                Team.class,
                teamId
        );

        em.clear();

        Team proxyTeam = em.getReference(
                Team.class,
                teamId
        );

        System.out.println(
                "real class = " + realTeam.getClass().getName()
        );

        System.out.println(
                "proxy class = " + proxyTeam.getClass().getName()
        );

        System.out.println(
                "same id = " + realTeam.getId().equals(proxyTeam.getId())
        );

        System.out.println(
                "equals = " + realTeam.equals(proxyTeam)
        );
    }
}
