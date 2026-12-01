package com.lab.backend.spring.transaction;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
@RequiredArgsConstructor
public class InnerTransactionService {

    private final TransactionSampleRepository repository;

    /*
     * Propagation.REQUIRED 확인
     *
     * 결과:
     * outer 저장
     * inner-required 저장
     * inner transaction active = true
     * count = 2
     *
     * REQUIRED는 기존 트랜잭션이 있으면 해당 트랜잭션에 참여하고,
     * 기존 트랜잭션이 없으면 새로운 트랜잭션을 생성한다.
     *
     * 이번 실행에서는 outer에서 이미 트랜잭션이 시작되어 있었기 때문에
     * innerRequired()는 별도 트랜잭션을 만들지 않고
     * outer의 트랜잭션에 참여했다.
     *
     * 따라서 outer와 inner 저장은 하나의 트랜잭션으로 묶인다.
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public void innerRequired() {
        repository.save(new TransactionSample("inner-required"));

        System.out.println(
                "inner transaction active = " +
                        TransactionSynchronizationManager.isActualTransactionActive()
        );
    }

    /*
     * REQUIRED에서 inner 예외 발생 시 전체 rollback 확인
     *
     * 결과:
     * before: 0
     * outer insert 실행
     * inner insert 실행
     * RuntimeException 발생
     * after : 0
     *
     * outer와 inner는 모두 REQUIRED이므로
     * 하나의 동일한 트랜잭션에 참여한다.
     *
     * inner에서 RuntimeException이 발생하면
     * 해당 트랜잭션 전체가 rollback된다.
     *
     * 따라서 inner 저장뿐 아니라
     * outer에서 수행한 저장도 함께 rollback된다.
     *
     * 핵심:
     * REQUIRED는 같은 트랜잭션 경계를 공유한다.
     */
    @Transactional
    public void innerRequiredFail() {
        repository.save(new TransactionSample("inner-fail"));

        throw new RuntimeException("inner fail");
    }

    /*
     * REQUIRES_NEW 확인
     *
     * 결과:
     * before: 0
     * outer insert 실행
     * inner-new insert 실행
     * outer에서 RuntimeException 발생
     * after : 1
     *
     * REQUIRES_NEW는 기존 트랜잭션이 있더라도
     * 해당 트랜잭션을 잠시 중단하고
     * 새로운 독립 트랜잭션을 시작한다.
     *
     * 이번 실행에서는:
     *
     * outer
     * -> Transaction A 시작
     *
     * innerRequiresNew()
     * -> Transaction A 중단
     * -> Transaction B 시작
     * -> inner 저장
     * -> Transaction B commit
     *
     * outer 복귀
     * -> RuntimeException
     * -> Transaction A rollback
     *
     * 따라서 outer 데이터는 rollback되지만
     * inner 데이터는 이미 별도 트랜잭션에서 commit되었으므로 남는다.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void innerRequiresNew() {
        repository.save(new TransactionSample("inner-new"));
    }

    /*
     * UnexpectedRollbackException / rollback-only 확인
     *
     * 흐름:
     *
     * 1. outer 트랜잭션 시작
     * 2. outer-before 저장
     * 3. inner(REQUIRED) 호출
     * 4. inner도 같은 트랜잭션에 참여
     * 5. inner에서 RuntimeException 발생
     * 6. 해당 트랜잭션에 rollback-only 딱지가 붙음
     *
     * outer에서는 RuntimeException을 catch했기 때문에
     * 아래 코드는 계속 실행된다.
     *
     * - outer-after save 실행
     * - "outer method end" 출력
     *
     * 하지만 메서드가 끝난 뒤 Spring이 commit하려고 하면
     * 이미 트랜잭션에 rollback-only가 표시되어 있으므로
     * commit할 수 없다.
     *
     * 결국 전체 트랜잭션이 rollback되고
     * UnexpectedRollbackException이 발생한다.
     *
     * 핵심:
     * 예외를 catch하면 코드 실행은 계속할 수 있지만,
     * 이미 rollback-only로 표시된 트랜잭션은 commit할 수 없다.
     */
    @Transactional
    public void innerRequiredFailForRollbackOnly() {
        repository.save(new TransactionSample("inner-rollback-only"));

        throw new RuntimeException("inner fail");
    }
}
