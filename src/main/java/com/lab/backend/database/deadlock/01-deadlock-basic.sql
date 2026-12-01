/*
 * Deadlock 기본 실습
 *
 * Session A:
 * 1. id=1 UPDATE -> id=1 lock 획득
 * 2. id=2 UPDATE -> Session B의 lock 대기
 *
 * Session B:
 * 1. id=2 UPDATE -> id=2 lock 획득
 * 2. id=1 UPDATE -> Session A의 lock 대기
 *
 * 결과:
 * SQL Error [1213] [40001]
 * Deadlock found when trying to get lock
 *
 * 핵심:
 *
 * Deadlock은 두 트랜잭션이
 * 서로 상대방이 보유한 lock을 기다리는 순환 구조다.
 *
 * DB는 deadlock을 감지하면
 * 둘 중 하나의 transaction을 victim으로 선택해
 * rollback시켜 순환을 끊는다.
 *
 * 애플리케이션에서는
 * deadlock victim이 된 transaction을
 * 처음부터 재시도하는 전략이 필요할 수 있다.
 */
CREATE TABLE IF NOT EXISTS deadlock_account (
                                                id BIGINT PRIMARY KEY,
                                                balance INT NOT NULL
);

DELETE FROM deadlock_account;

INSERT INTO deadlock_account(id, balance)
VALUES
    (1, 1000),
    (2, 1000);

COMMIT;

START TRANSACTION;

UPDATE deadlock_account
SET balance = balance - 100
WHERE id = 1;

UPDATE deadlock_account
SET balance = balance - 100
WHERE id = 2;
---------------------------
START TRANSACTION;

UPDATE deadlock_account
SET balance = balance - 100
WHERE id = 2;

UPDATE deadlock_account
SET balance = balance - 100
WHERE id = 1;


/*
 * SHOW ENGINE INNODB STATUS 분석
 *
 * Transaction 3518:
 * - id=2의 X Lock 보유
 * - id=1의 X Lock 대기
 *
 * Transaction 3517:
 * - id=1의 X Lock 보유
 * - id=2의 X Lock 대기
 *
 * => 서로 상대방의 Lock을 기다리는 순환 구조
 *
 * 결과:
 * WE ROLL BACK TRANSACTION (1)
 * => Transaction 3518이 Deadlock Victim으로 선택됨
 *
 * 주의:
 * Victim은 단순히 "나중에 시작한 Transaction"으로
 * 결정되는 것이 아니다.
 *
 * DB는 Deadlock을 해소하기 위해
 * rollback 비용이 상대적으로 작은 Transaction을
 * 희생시키는 방향으로 판단할 수 있다.
 *
 * 이번 Lock:
 * locks rec but not gap
 *
 * => Gap Lock이 아니라
 * PRIMARY KEY 레코드에 대한 X Record Lock 충돌이다.
 */

SHOW ENGINE INNODB STATUS;


/*
 * Deadlock 예방 - Lock 획득 순서 통일
 *
 * Session A:
 *
 * START TRANSACTION;
 *
 * UPDATE deadlock_account
 * SET balance = balance - 100
 * WHERE id = 1;
 *
 * UPDATE deadlock_account
 * SET balance = balance - 100
 * WHERE id = 2;
 *
 *
 * Session B:
 *
 * START TRANSACTION;
 *
 * UPDATE deadlock_account
 * SET balance = balance - 100
 * WHERE id = 1;
 *
 * 실행 결과:
 *
 * Session B는 id=1의 Lock을 기다림.
 *
 * 이 상태에서 Session A가 COMMIT하면
 * A가 보유한 Lock이 해제되고,
 * Session B의 UPDATE가 이어서 실행됨.
 *
 *
 * 핵심:
 *
 * A: id=1 -> id=2
 * B: id=1 -> id=2
 *
 * 두 Transaction이 동일한 순서로 Lock을 획득하면
 * Lock Wait은 발생할 수 있지만
 * 서로 상대방의 Lock을 기다리는 순환 구조가 만들어지지 않는다.
 *
 * 따라서 Deadlock 가능성을 줄일 수 있다.
 *
 *
 * 비교:
 *
 * A: id=1 -> id=2
 * B: id=2 -> id=1
 *
 * => 서로 상대방의 Lock을 기다릴 수 있음
 * => Deadlock 발생 가능
 *
 *
 * 주의:
 *
 * Lock 획득 순서를 통일한다고 해서
 * Lock Wait 자체가 없어지는 것은 아니다.
 *
 * Deadlock과 Lock Wait은 다른 현상이다.
 */

START TRANSACTION;

UPDATE deadlock_account
SET balance = balance - 100
WHERE id = 1;

UPDATE deadlock_account
SET balance = balance - 100
WHERE id = 2;

-------------------------

UPDATE deadlock_account
SET balance = balance - 100
WHERE id = 1;

------------------------
COMMIT;