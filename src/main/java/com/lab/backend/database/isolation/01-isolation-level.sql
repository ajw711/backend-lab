/*
 * REPEATABLE READ - 반복 조회 일관성
 *
 * Session A:
 * START TRANSACTION;
 *
 * SELECT balance
 * FROM isolation_member
 * WHERE id = 1;
 *
 * 결과: 1000
 *
 * Session B:
 * UPDATE isolation_member
 * SET balance = 2000
 * WHERE id = 1;
 *
 * COMMIT;
 *
 * 다시 Session A:
 *
 * SELECT balance
 * FROM isolation_member
 * WHERE id = 1;
 *
 * 결과: 1000
 *
 * 의미:
 *
 * 다른 트랜잭션이 2000으로 변경 후 COMMIT했더라도
 * Session A는 자신의 트랜잭션에서 생성된
 * 일관된 읽기 스냅샷을 계속 사용한다.
 *
 * 따라서 같은 일반 SELECT를 반복했을 때
 * 동일한 값을 볼 수 있다.
 *
 * 핵심:
 *
 * REPEATABLE READ는
 * 같은 트랜잭션 안의 반복적인 consistent read에서
 * 동일한 스냅샷을 유지한다.
 */

select connection_id();
start transaction;
select *
from isolation_member
where id = 1;

select connection_id();
start transaction;
update isolation_member set balance = 1000
where id = 1;
commit;

/*
 * READ COMMITTED - Non-Repeatable Read
 *
 * Session A:
 * balance = 1000 조회
 *
 * Session B:
 * balance = 2000으로 변경 후 COMMIT
 *
 * 다시 Session A:
 * balance = 2000 조회
 *
 * 의미:
 *
 * READ COMMITTED에서는
 * 각 SELECT 시점에 커밋된 최신 데이터를 볼 수 있다.
 *
 * 따라서 같은 트랜잭션 안에서도
 * 같은 row를 반복 조회했을 때
 * 값이 달라질 수 있다.
 *
 * 이 현상을 Non-Repeatable Read라고 한다.
 */

update isolation_member
set balance = 1000
where id = 1;
commit;

set session transaction isolation level read committed;
start transaction;
select *
from isolation_member
where id = 1;

------------------------
start transaction;
update isolation_member
set balance = 2000
where id = 1;
commit;


/*
 * READ UNCOMMITTED - Dirty Read
 *
 * Session B:
 * balance = 9999로 UPDATE
 * 아직 COMMIT 하지 않음
 *
 * Session A:
 * READ UNCOMMITTED 상태에서 SELECT
 *
 * 결과:
 * balance = 9999
 *
 * 의미:
 *
 * 다른 트랜잭션이 아직 COMMIT하지 않은
 * 변경값을 읽었다.
 *
 * 이후 Session B가 ROLLBACK하면
 * 9999는 실제로 확정되지 않은 값이 된다.
 *
 * 이런 현상을 Dirty Read라고 한다.
 */

set session transaction isolation level read uncommitted;
start transaction;
select *
from isolation_member
where id = 1;

------------------------

start transaction;
update isolation_member
set balance = 9999
where id = 1;
rollback;


/*
 * READ COMMITTED - Phantom Read
 *
 * Session A:
 * WHERE balance >= 1000
 * COUNT(*) = 1
 *
 * Session B:
 * 조건을 만족하는 새로운 row INSERT
 * COMMIT
 *
 * 다시 Session A:
 * COUNT(*) = 2
 *
 * 의미:
 *
 * 같은 조건으로 다시 조회했는데
 * 처음에는 없던 row가 새로 나타났다.
 *
 * 기존 row 값이 변경된 것이 아니라
 * 조회 결과 집합 자체가 달라졌다.
 *
 * 이를 Phantom Read라고 한다.
 *
 * Non-Repeatable Read:
 * 같은 row의 값이 변경됨
 *
 * Phantom Read:
 * 조건에 맞는 row 집합이 변경됨
 */


delete from isolation_member
where id > 1;

update isolation_member
set balance = 1000
where id = 1;
commit;

set session transaction isolation level read committed;
start transaction;

select count(*)
from isolation_member
where balance >= 1000;

-------------------
start transaction;
insert into isolation_member(id, name, balance)
values(2, "member-2", 1500);
commit;
-------------------

select count(*)
from isolation_member
where balance >= 1000;

/*
 * REPEATABLE READ - Phantom Read 방지 확인
 *
 * Session A:
 * WHERE balance >= 1000
 * COUNT(*) = 1
 *
 * Session B:
 * 조건을 만족하는 새로운 row INSERT
 * COMMIT
 *
 * 다시 Session A:
 * COUNT(*) = 1
 *
 * 의미:
 *
 * Session B가 새로운 row를 COMMIT했지만
 * Session A의 일반 SELECT는
 * 처음 만들어진 MVCC snapshot을 계속 사용한다.
 *
 * 따라서 같은 조건의 반복 조회에서
 * 새로 INSERT된 row가 보이지 않았다.
 *
 * 핵심:
 *
 * InnoDB REPEATABLE READ의 일반 consistent read에서는
 * 같은 트랜잭션 동안 동일한 snapshot을 사용한다.
 */

delete from isolation_member
where id = 2;
commit;

set session transaction isolation level repeatable read;
start transaction;

select count(*)
from isolation_member
where balance >= 1000;
------------
start transaction;
insert into isolation_member(id, name, balance)
values(2, "member-2", 1500);
commit;
------------
select count(*)
from isolation_member
where balance >= 1000;


/*
 * REPEATABLE READ - Consistent Read vs Locking Read
 *
 * 기존 트랜잭션:
 *
 * 일반 SELECT:
 * balance = 1000
 *
 * 다른 트랜잭션이 balance = 2000으로 변경 후 COMMIT.
 *
 * 다시 일반 SELECT:
 * balance = 1000
 *
 * -> 기존 MVCC snapshot을 계속 사용한다.
 *
 * 같은 트랜잭션에서 FOR UPDATE 시도:
 * ERROR 1020
 *
 * 이미 읽었던 row가 다른 트랜잭션에 의해 변경되어
 * locking read 과정에서 충돌이 발생했다.
 *
 * ROLLBACK 후 새 트랜잭션:
 *
 * SELECT ... FOR UPDATE
 * -> balance = 2000
 *
 * 새 트랜잭션에서는 최신 커밋된 row를 기준으로
 * locking read를 수행한다.
 *
 * 핵심:
 *
 * 일반 SELECT와 SELECT ... FOR UPDATE는
 * 같은 REPEATABLE READ에서도 읽기 방식이 다르다.
 */

DELETE FROM isolation_member
WHERE id = 2;

UPDATE isolation_member
SET balance = 1000
WHERE id = 1;

COMMIT;

set session transaction isolation level repeatable read;
start transaction;

select *
from isolation_member
where id = 1;

-----------------
start transaction;
update isolation_member
set balance = 2000
where id = 1;
commit;
-----------------

select *
from isolation_member
where id = 1;

select *
from isolation_member
where id = 1
for update;


/*
 * SELECT ... FOR UPDATE와 Row Lock
 *
 * Session A:
 *
 * START TRANSACTION;
 *
 * SELECT *
 * FROM isolation_member
 * WHERE id = 1
 * FOR UPDATE;
 *
 * -> id=1 row에 lock 획득
 *
 *
 * Session B:
 *
 * UPDATE isolation_member
 * SET balance = 3000
 * WHERE id = 1;
 *
 * -> 즉시 실행되지 않고 대기
 *
 * Session A가 COMMIT한 뒤
 * Session B의 UPDATE가 실행됨.
 *
 * 실제 결과:
 * UPDATE 실행 시간이 약 30초 발생.
 *
 * 핵심:
 *
 * SELECT ... FOR UPDATE는
 * 단순 조회가 아니라 locking read다.
 *
 * 조회한 row에 lock을 잡기 때문에
 * 다른 트랜잭션의 UPDATE/DELETE가
 * 해당 lock이 해제될 때까지 기다릴 수 있다.
 */

start transaction;
select *
from isolation_member
where id = 1
    for update;
------------------
start transaction;
update isolation_member
set balance = 3000
where id = 1;

commit;
------------------
commit;

select *
from isolation_member
where id = 1;


/*
 * Row Lock 범위 확인
 *
 * Session A:
 *
 * SELECT *
 * FROM isolation_member
 * WHERE id = 1
 * FOR UPDATE;
 *
 * -> id=1 row에 lock 획득
 *
 *
 * Session B:
 *
 * UPDATE isolation_member
 * SET balance = 2500
 * WHERE id = 2;
 *
 * -> 바로 실행됨
 *
 * 의미:
 *
 * id=1에 걸린 row lock은
 * 다른 row인 id=2 수정까지 막지 않는다.
 *
 * 핵심:
 *
 * SELECT ... FOR UPDATE는
 * 조건에 맞는 row에 lock을 잡는다.
 *
 * 따라서 서로 다른 row라면
 * 동시에 수정 가능한 경우가 많다.
 */

INSERT INTO isolation_member(id, name, balance)
VALUES (2, 'member-2', 1500)
    ON DUPLICATE KEY UPDATE
                         name = VALUES(name),
                         balance = VALUES(balance);

COMMIT;

START TRANSACTION;

SELECT *
FROM isolation_member
WHERE id = 1
    FOR UPDATE;
-------------------
START TRANSACTION;

UPDATE isolation_member
SET balance = 2500
WHERE id = 2;