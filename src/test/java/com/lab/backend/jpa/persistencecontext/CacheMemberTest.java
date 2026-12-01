package com.lab.backend.jpa.persistencecontext;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class CacheMemberTest {

    @Autowired
    EntityManager em;

    /*
     * 영속성 컨텍스트 1차 캐시 확인
     *
     * 실행 결과:
     * first find, second find 모두 SELECT가 발생하지 않음
     * same object = true
     *
     * em.persist(member)를 호출하면
     * 해당 Entity는 즉시 영속성 컨텍스트의 1차 캐시에 저장된다.
     *
     * 따라서 이후 em.find()를 호출해도
     * DB를 조회하지 않고 1차 캐시에서 Entity를 반환한다.
     *
     * 또한 같은 영속성 컨텍스트에서
     * 동일한 PK를 조회하면 같은 Entity 인스턴스를 반환한다.
     *
     * 핵심:
     *
     * 1. persist() -> Entity가 영속성 컨텍스트에 저장됨
     * 2. find() -> 먼저 1차 캐시를 확인
     * 3. 1차 캐시에 존재하면 SELECT를 실행하지 않음
     * 4. 동일 PK 조회 시 같은 객체의 동일성을 보장함
     */
    @Test
    void firstLevelCacheTest() {
        CacheMember member = new CacheMember("user-A");

        em.persist(member);
        em.flush();

        System.out.println("----- first find -----");

        CacheMember first = em.find(
                CacheMember.class,
                member.getId()
        );

        System.out.println("----- second find -----");
        CacheMember second = em.find(
                CacheMember.class,
                member.getId()
        );

        System.out.println("same object = " + (first == second));
    }

    /*
     * em.clear() 이후 1차 캐시 동작 확인
     *
     * 실행 결과:
     * first find -> SELECT 발생
     * second find -> SELECT 발생하지 않음
     * same object = true
     *
     * em.clear()를 호출하면 현재 영속성 컨텍스트가 초기화되고
     * 관리 중이던 Entity가 모두 준영속 상태가 된다.
     *
     * 따라서 첫 번째 find()에서는
     * 1차 캐시에 Entity가 없기 때문에 DB SELECT가 발생한다.
     *
     * 조회된 Entity는 다시 1차 캐시에 저장되므로
     * 두 번째 find()에서는 SELECT 없이 1차 캐시에서 반환된다.
     *
     * 핵심:
     *
     * 1. clear() -> 영속성 컨텍스트 초기화
     * 2. 첫 조회 -> DB SELECT
     * 3. 조회 결과를 다시 1차 캐시에 저장
     * 4. 두 번째 조회 -> 1차 캐시 사용
     * 5. 같은 영속성 컨텍스트 내 동일 PK는 동일 객체를 반환
     */
    @Test
    void firstLevelCacheClearTest() {

        CacheMember member = new CacheMember("user-A");

        em.persist(member);
        em.flush();

        Long memberId = member.getId();

        em.clear();

        System.out.println("----- first find -----");
        CacheMember first = em.find(
                CacheMember.class,
                memberId
        );

        System.out.println("----- second find -----");
        CacheMember second = em.find(
                CacheMember.class,
                memberId
        );

        System.out.println("same object = " + (first == second));
    }

    /*
     * Dirty Checking 동작 확인
     *
     * 실행 결과:
     * changeName() 호출 시점에는 UPDATE가 발생하지 않음
     * em.flush() 시점에 UPDATE 발생
     *
     * 영속 상태 Entity의 값을 변경하면
     * JPA는 바로 UPDATE를 실행하지 않는다.
     *
     * 영속성 컨텍스트는 Entity의 초기 상태를 관리하고 있다가
     * flush 시점에 현재 상태와 비교한다.
     *
     * 값이 변경된 것이 확인되면
     * 별도의 update/save 호출 없이 UPDATE SQL을 실행한다.
     *
     * 핵심:
     *
     * 1. Entity가 영속 상태여야 함
     * 2. 필드 값 변경
     * 3. flush 시점에 변경 감지
     * 4. 변경된 Entity에 대해 UPDATE 실행
     */
    @Test
    void dirtyCheckingTest() {

        CacheMember member = new CacheMember("before");

        em.persist(member);
        em.flush();

        System.out.println("----- change name -----");

        member.changeName("after");

        System.out.println("----- flush -----");

        em.flush();
    }

    /*
     * flush와 commit 차이 확인
     *
     * 실행 결과:
     * persist() 시 INSERT 발생
     * changeName() 이후 flush 시 UPDATE 발생
     *
     * 이번 Entity는 IDENTITY PK 전략을 사용하므로
     * persist() 시점에 DB에서 PK를 받아오기 위해
     * INSERT SQL이 즉시 실행되었다.
     *
     * 따라서 INSERT가 flush 이전에 실행된 것은
     * flush가 자동으로 발생했다는 의미가 아니라
     * IDENTITY 전략의 특성 때문이다.
     *
     * 반면 Entity 값 변경은 바로 UPDATE되지 않고
     * flush 시점에 Dirty Checking을 통해 UPDATE가 실행되었다.
     *
     * 핵심:
     *
     * 1. flush는 영속성 컨텍스트의 변경 내용을 DB에 SQL로 반영
     * 2. SQL이 실행됐다고 commit된 것은 아님
     * 3. commit은 Transaction을 최종 확정하는 작업
     * 4. Transaction이 rollback되면
     *    flush로 실행된 INSERT/UPDATE도 최종적으로 취소됨
     *
     * 추가:
     * IDENTITY 전략은 PK 생성을 위해
     * persist() 시 INSERT가 즉시 발생할 수 있다.
     *
     * IDENTITY
     * → DB INSERT를 해야 PK를 알 수 있음
     * → persist() 시 INSERT가 바로 나가기 쉬움

       SEQUENCE
     * → INSERT 전에 시퀀스에서 PK를 미리 받을 수 있음
     * → persist() 시 PK만 확보
     * → INSERT는 flush까지 미룰 수 있음
     */
    @Test
    void flushIsNotCommitTest() {

        CacheMember member = new CacheMember("before");

        em.persist(member);

        System.out.println("----- before flush -----");

        em.flush();

        System.out.println("----- after flush -----");

        member.changeName("after");

        em.flush();

        System.out.println("----- second flush -----");
    }

    /*
     * 준영속(detached) 상태에서 Dirty Checking 미동작 확인
     *
     * 실행 결과:
     * persist() 이후 INSERT 발생
     * detach() 이후 name을 변경했지만
     * flush() 시 UPDATE는 발생하지 않음
     *
     * em.detach(member)를 호출하면
     * 해당 Entity는 영속성 컨텍스트의 관리 대상에서 제외된다.
     *
     * 이후 Java 객체의 값은 변경할 수 있지만
     * JPA가 더 이상 해당 Entity의 변경을 추적하지 않는다.
     *
     * 핵심:
     *
     * 1. 영속 상태 -> Dirty Checking 대상
     * 2. detach() -> 준영속 상태로 전환
     * 3. 준영속 상태 -> Dirty Checking 대상 아님
     * 4. 값이 바뀌어도 flush 시 UPDATE가 발생하지 않음
     */
    @Test
    void detachedEntityTest() {

        CacheMember member = new CacheMember("before");

        em.persist(member);
        em.flush();

        System.out.println("----- detach -----");

        em.detach(member);

        member.changeName("after");

        System.out.println("----- flush -----");

        em.flush();
    }

    /*
     * 준영속 Entity merge() 동작 확인
     *
     * 실행 결과:
     * merge() 시 SELECT 발생
     * member == mergedMember = false
     * flush() 시 UPDATE 발생
     *
     * detach()된 member는 준영속 상태이므로
     * JPA가 더 이상 변경을 추적하지 않는다.
     *
     * em.merge(member)를 호출하면
     * 준영속 객체 자체가 다시 영속 상태가 되는 것이 아니라,
     * 해당 객체의 값을 영속 상태 Entity에 복사한다.
     *
     * merge()가 반환한 mergedMember가 실제 영속 상태 Entity이다.
     *
     * 따라서:
     *
     * member
     * -> 여전히 준영속 상태
     *
     * mergedMember
     * -> 영속 상태
     *
     * 핵심:
     *
     * 1. merge()는 준영속 객체의 값을 영속 객체에 복사
     * 2. 원본 객체와 반환 객체는 서로 다른 인스턴스일 수 있음
     * 3. 실제로 이후 관리되는 객체는 merge() 반환값
     * 4. flush 시 영속 상태인 mergedMember의 변경이 UPDATE로 반영됨
     */
    @Test
    void mergeDetachedEntityTest() {

        CacheMember member = new CacheMember("before");

        em.persist(member);
        em.flush();

        Long memberId = member.getId();

        em.detach(member);

        member.changeName("after");

        System.out.println("----- merge -----");

        CacheMember mergedMember = em.merge(member);

        System.out.println("member == mergedMember = " + (member == mergedMember));

        System.out.println("----- flush -----");

        em.flush();
    }
}