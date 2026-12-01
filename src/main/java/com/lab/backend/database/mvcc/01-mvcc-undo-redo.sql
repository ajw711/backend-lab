CREATE TABLE IF NOT EXISTS mvcc_account (
                                            id BIGINT PRIMARY KEY,
                                            balance INT NOT NULL
);

DELETE FROM mvcc_account;

INSERT INTO mvcc_account(id, balance)
VALUES (1, 1000);

COMMIT;


/*
 * 1. MVCC Snapshot Read vs Locking Read
 *
 * Session A:
 * RR Transaction에서 1000 조회
 *
 * Session B:
 * 2000으로 UPDATE 후 COMMIT
 *
 * Session A:
 * 일반 SELECT -> 여전히 1000
 *
 * 같은 Transaction에서 FOR UPDATE 시
 * MariaDB 13에서는
 * "Record has changed since last read" 발생 확인
 *
 * 이후 ROLLBACK 후 새 Transaction에서
 * FOR UPDATE -> 2000
 */

-- Session A
SET SESSION TRANSACTION ISOLATION LEVEL REPEATABLE READ;

START TRANSACTION;

SELECT *
FROM mvcc_account
WHERE id = 1;
-- 1000


-- Session B
START TRANSACTION;

UPDATE mvcc_account
SET balance = 2000
WHERE id = 1;

COMMIT;


-- Session A
SELECT *
FROM mvcc_account
WHERE id = 1;
-- 여전히 1000

SELECT *
FROM mvcc_account
WHERE id = 1
    FOR UPDATE;
-- MariaDB 13: 1020 발생 가능

ROLLBACK;

START TRANSACTION;

SELECT *
FROM mvcc_account
WHERE id = 1
    FOR UPDATE;
-- 2000

ROLLBACK;


/*
 * 2. Undo Log - Rollback
 *
 * 초기 값: 2000
 *
 * UPDATE -> 5000
 * ROLLBACK
 * -> 다시 2000
 *
 * Undo Log 역할:
 * 1. Transaction rollback
 * 2. MVCC 과거 버전 제공
 */

-- 기준값 보장
UPDATE mvcc_account
SET balance = 2000
WHERE id = 1;

COMMIT;

START TRANSACTION;

UPDATE mvcc_account
SET balance = 5000
WHERE id = 1;

SELECT *
FROM mvcc_account
WHERE id = 1;
-- 5000

ROLLBACK;

SELECT *
FROM mvcc_account
WHERE id = 1;
-- 2000


/*
 * 3. Undo Log + MVCC Snapshot
 *
 * Session A:
 * 2000 조회 후 snapshot 유지
 *
 * Session B:
 * 3000으로 UPDATE + COMMIT
 *
 * Session A:
 * 여전히 2000
 *
 * Session A COMMIT 후:
 * 새 조회 -> 3000
 */

-- Session A
SET SESSION TRANSACTION ISOLATION LEVEL REPEATABLE READ;

START TRANSACTION;

SELECT *
FROM mvcc_account
WHERE id = 1;
-- 2000


-- Session B
START TRANSACTION;

UPDATE mvcc_account
SET balance = 3000
WHERE id = 1;

COMMIT;


-- Session A
SELECT *
FROM mvcc_account
WHERE id = 1;
-- 여전히 2000

COMMIT;

SELECT *
FROM mvcc_account
WHERE id = 1;
-- 3000


/*
 * 4. Redo Log + Dirty Page
 *
 * 핵심:
 *
 * COMMIT != 데이터 페이지 즉시 flush
 *
 * innodb_flush_log_at_trx_commit = 1이면
 * COMMIT 시 Redo Log durability를 확보하고,
 * Dirty Page는 이후 background flush될 수 있다.
 */

SHOW VARIABLES LIKE 'innodb_flush_log_at_trx_commit';

SHOW GLOBAL STATUS LIKE 'Innodb_buffer_pool_pages_dirty';

START TRANSACTION;

UPDATE mvcc_account
SET balance = balance + 1
WHERE id = 1;

COMMIT;

SHOW GLOBAL STATUS LIKE 'Innodb_buffer_pool_pages_dirty';



/*
 * Undo Log vs Redo Log
 *
 * Undo Log:
 * - 변경 이전 상태를 보관
 * - Transaction ROLLBACK에 사용
 * - MVCC에서 과거 row version 제공
 *
 * Redo Log:
 * - 변경 이후 상태를 다시 적용하기 위한 로그
 * - COMMIT된 변경의 durability 보장
 * - Crash Recovery에 사용
 *
 * 예:
 *
 * balance 3000 -> 4000
 *
 * Undo:
 * "이전 값은 3000"
 *
 * Redo:
 * "4000으로 변경해야 함"
 *
 * 핵심:
 *
 * Undo = 되돌리기 / 과거 버전
 * Redo = 다시 적용 / 장애 복구
 */