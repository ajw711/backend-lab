package com.lab.backend.spring.transaction;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class TransactionLabServiceTest {

    @Autowired
    private TransactionLabService transactionLabService;

    @Autowired
    private TransactionSampleRepository transactionSampleRepository;


    /*
     * @Transactional commit / rollback 확인
     *
     * rollbackTest 결과:
     * before: 0
     * insert SQL 실행
     * RuntimeException 발생
     * after : 0
     *
     * commitTest 결과:
     * before: 0
     * insert SQL 실행
     * after : 1
     *
     * 핵심:
     * SQL이 실행되었다고 바로 DB에 확정되는 것은 아니다.
     *
     * @Transactional 메서드가 정상 종료되면 commit되고,
     * RuntimeException이 발생하면 기본적으로 rollback된다.
     *
     * rollbackTest에서도 insert SQL은 실행되었지만
     * 트랜잭션이 rollback되어 최종 DB에는 데이터가 남지 않았다.
     */
    @Test
    void commitTest() {
        long before = transactionSampleRepository.count();

        transactionLabService.commitTest();

        long after = transactionSampleRepository.count();

        System.out.println("before: " + before);
        System.out.println("after : " + after);
    }

    @Test
    void rollbackTest() {
        long before = transactionSampleRepository.count();

        try {
            transactionLabService.rollbackTest();
        } catch (RuntimeException e) {
            System.out.println("exception: " + e.getMessage());
        }

        long after = transactionSampleRepository.count();

        System.out.println("before: " + before);
        System.out.println("after : " + after);
    }


    /*
     * Checked Exception의 기본 트랜잭션 동작 확인
     *
     * 결과:
     * before: 0
     * insert 실행
     * Exception 발생
     * after : 1
     *
     * @Transactional의 기본 rollback 규칙에서는
     * RuntimeException과 Error는 rollback 대상이지만,
     * checked Exception은 기본적으로 rollback 대상이 아니다.
     *
     * 따라서 Exception이 발생했지만
     * 트랜잭션은 commit되어 데이터가 DB에 남았다.
     *
     * 핵심:
     * 예외가 발생했다고 무조건 rollback되는 것은 아니다.
     * 예외 타입에 따라 기본 rollback 규칙이 다르다.
     */
    @Test
    void checkedExceptionTest() {
        long before = transactionSampleRepository.count();

        try {
            transactionLabService.checkedExceptionTest();
        } catch (Exception e) {
            System.out.println("exception: " + e.getMessage());
        }

        long after = transactionSampleRepository.count();

        System.out.println("before: " + before);
        System.out.println("after : " + after);
    }

    /*
     * rollbackFor를 이용한 Checked Exception rollback 확인
     *
     * 결과:
     * before: 0
     * insert 실행
     * checked Exception 발생
     * after : 0
     *
     * 기본 @Transactional에서는 checked Exception이
     * rollback 대상이 아니었지만,
     *
     * @Transactional(rollbackFor = Exception.class)
     *
     * 를 지정하면 Exception도 rollback 대상으로 처리된다.
     *
     * 핵심:
     * Spring의 기본 rollback 규칙만으로 부족한 경우
     * rollbackFor를 이용해 rollback 대상 예외를 명시할 수 있다.
     */
    @Test
    void checkedExceptionRollbackTest() {
        long before = transactionSampleRepository.count();

        try {
            transactionLabService.checkedExceptionRollbackTest();
        } catch (Exception e) {
            System.out.println("exception: " + e.getMessage());
        }

        long after = transactionSampleRepository.count();

        System.out.println("before: " + before);
        System.out.println("after : " + after);
    }

    /*
     * @Transactional(readOnly = true) 확인
     *
     * 결과:
     * transaction active = true
     * readOnly = true
     *
     * readOnly=true도 트랜잭션 자체는 활성화된다.
     *
     * 다만 이 트랜잭션은 조회 목적이라는 힌트를
     * Spring/JPA/Hibernate 쪽에 전달한다.
     *
     * 핵심:
     * readOnly=true는 "트랜잭션 없음"이 아니라
     * "읽기 중심 트랜잭션"이다.
     */
    @Test
    void readOnlyTest() {
        transactionLabService.readOnlyTest();
    }

    /*
     * @Transactional(readOnly = true)에서 dirty checking 확인
     *
     * 결과:
     * - update SQL이 실행되지 않음
     * - 최종 DB 값: before
     *
     * readOnly 트랜잭션 안에서 엔티티의 필드 값을 변경했지만
     * Hibernate가 변경 내용을 flush하지 않아
     * UPDATE SQL이 실행되지 않았다.
     *
     * 따라서 DB 값은 변경되지 않았다.
     *
     * 핵심:
     * readOnly=true는 단순한 의미 표시만이 아니라
     * Hibernate의 flush 동작에도 영향을 줄 수 있다.
     *
     * 조회 전용 로직에서는 readOnly=true를 사용하면
     * 불필요한 변경 감지/flush 비용을 줄이는 데 도움이 될 수 있다.
     */
    @Test
    void readOnlyDirtyCheckingTest() {
        TransactionSample saved =
                transactionSampleRepository.save(
                        new TransactionSample("before")
                );

        transactionLabService.readOnlyDirtyCheckingTest(saved.getId());

        TransactionSample result =
                transactionSampleRepository.findById(saved.getId())
                        .orElseThrow();

        System.out.println("name = " + result.getName());
    }
}