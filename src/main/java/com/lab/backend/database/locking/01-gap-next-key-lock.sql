/*
 * Gap / Next-Key Lock
 *
 * Session A:
 *
 * SELECT *
 * FROM isolation_member
 * WHERE id BETWEEN 10 AND 30
 * FOR UPDATE;
 *
 * -> 범위에 대해 locking read 수행
 *
 * Session B:
 *
 * INSERT INTO isolation_member(id, name, balance)
 * VALUES (15, 'member-15', 1500);
 *
 * -> 즉시 실행되지 않고 대기
 *
 * 의미:
 *
 * InnoDB는 범위 FOR UPDATE에서
 * 기존 row만 잠그는 것이 아니라
 * row 사이의 gap까지 보호할 수 있다.
 *
 * 따라서 범위 안에 새로운 row를 INSERT하려는
 * 다른 트랜잭션이 대기하게 된다.
 *
 * 핵심:
 *
 * Record Lock
 * -> 기존 row 잠금
 *
 * Gap Lock
 * -> row 사이 구간 잠금
 *
 * Next-Key Lock
 * -> Record Lock + Gap Lock
 *
 * 이런 범위 잠금은
 * Phantom Read 방지와 연결된다.
 */

DELETE FROM isolation_member;

INSERT INTO isolation_member(id, name, balance)
VALUES
    (10, 'member-10', 1000),
    (20, 'member-20', 2000),
    (30, 'member-30', 3000);

COMMIT;

SET SESSION TRANSACTION ISOLATION LEVEL REPEATABLE READ;
start transaction;
select *
from isolation_member
where id between 10 and 30
    for update;

------------------------
START TRANSACTION;

INSERT INTO isolation_member(id, name, balance)
VALUES (15, 'member-15', 1500);



/*
 * Gap / Next-Key Lock 범위 확인
 *
 * 데이터:
 * 10, 20, 30, 100
 *
 * Session A:
 *
 * SELECT *
 * FROM isolation_member
 * WHERE id BETWEEN 10 AND 30
 * FOR UPDATE;
 *
 * Session B:
 * INSERT id=15
 * -> 대기
 *
 * INSERT id=35
 * -> 대기 가능
 *    (30,100) gap 영향
 *
 * INSERT id=110
 * -> 바로 실행
 *
 * 의미:
 *
 * 범위 FOR UPDATE는
 * 테이블 전체를 잠그는 것이 아니라
 * 인덱스 레코드와 주변 gap을 잠근다.
 *
 * 따라서 조회 범위와 인접한 gap에
 * 새로운 row를 INSERT하려는 트랜잭션은
 * 대기할 수 있다.
 *
 * 반면 잠긴 인덱스 범위에서 충분히 벗어난
 * id=110은 바로 INSERT 가능했다.
 */


DELETE FROM isolation_member;

INSERT INTO isolation_member(id, name, balance)
VALUES
    (10, 'member-10', 1000),
    (20, 'member-20', 2000),
    (30, 'member-30', 3000),
    (100, 'member-100', 10000);

COMMIT;

SELECT *
FROM isolation_member
ORDER BY id;


START TRANSACTION;
SELECT *
FROM isolation_member
WHERE id BETWEEN 10 AND 30
    FOR UPDATE;

---------------------------
START TRANSACTION;

INSERT INTO isolation_member(id, name, balance)
VALUES (110, 'member-110', 11000);


/*
 * READ COMMITTED와 Gap Lock
 *
 * Session A:
 *
 * SET SESSION TRANSACTION ISOLATION LEVEL READ COMMITTED;
 *
 * SELECT *
 * FROM isolation_member
 * WHERE id BETWEEN 10 AND 30
 * FOR UPDATE;
 *
 * Session B:
 *
 * INSERT INTO isolation_member(id, name, balance)
 * VALUES (15, 'member-15', 1500);
 *
 * 결과:
 * 바로 실행됨.
 *
 * 비교:
 *
 * REPEATABLE READ
 * -> 같은 범위 FOR UPDATE에서
 *    id=15 INSERT가 대기함.
 *
 * READ COMMITTED
 * -> id=15 INSERT가 바로 실행됨.
 *
 * 의미:
 *
 * READ COMMITTED에서는
 * 일반적으로 Gap Lock 사용이 줄어들어
 * 범위 안 새로운 row INSERT를 허용할 수 있다.
 *
 * 핵심:
 *
 * REPEATABLE READ
 * -> Phantom 방지를 위해 범위 잠금이 더 강할 수 있음
 *
 * READ COMMITTED
 * -> 동시성은 더 높을 수 있지만
 *    같은 조건의 결과 집합이 바뀔 수 있음
 */

SET SESSION TRANSACTION ISOLATION LEVEL READ COMMITTED;

START TRANSACTION;

SELECT *
FROM isolation_member
WHERE id BETWEEN 10 AND 30
    FOR UPDATE;
---------------------------

START TRANSACTION;

INSERT INTO isolation_member(id, name, balance)
VALUES (15, 'member-15', 1500);

/*
 * PK 단건 FOR UPDATE와 Gap Lock 차이
 *
 * Session A:
 *
 * SELECT *
 * FROM isolation_member
 * WHERE id = 20
 * FOR UPDATE;
 *
 * Session B:
 * INSERT id=15
 * -> 바로 실행
 *
 * Session C:
 * INSERT id=25
 * -> 바로 실행
 *
 * 의미:
 *
 * PRIMARY KEY의 정확한 동등 조건으로
 * 단건 row를 조회한 경우,
 * 해당 row 중심의 Record Lock이 걸린다.
 *
 * 따라서 주변 gap에 대한 INSERT는
 * 막히지 않았다.
 *
 * 비교:
 *
 * id = 20
 * -> Record Lock 중심
 *
 * id BETWEEN 10 AND 30
 * -> 범위 검색
 * -> Gap / Next-Key Lock 발생 가능
 *
 * 핵심:
 *
 * FOR UPDATE의 락 범위는
 * 단순히 FOR UPDATE 사용 여부가 아니라
 * 어떤 인덱스를 어떤 조건으로 탐색했는지에 따라 달라진다.
 */

DELETE FROM isolation_member;

INSERT INTO isolation_member(id, name, balance)
VALUES
    (10, 'member-10', 1000),
    (20, 'member-20', 2000),
    (30, 'member-30', 3000),
    (100, 'member-100', 10000);

COMMIT;


SET SESSION TRANSACTION ISOLATION LEVEL REPEATABLE READ;

START TRANSACTION;

SELECT *
FROM isolation_member
WHERE id = 20
    FOR UPDATE;

----------------------------
INSERT INTO isolation_member(id, name, balance)
VALUES (15, 'member-15', 1500);

---------------------------
INSERT INTO isolation_member(id, name, balance)
VALUES (25, 'member-25', 2500);


/*
 * 인덱스 없는 조건과 FOR UPDATE
 *
 * balance 컬럼에는 인덱스가 없음.
 *
 * Session A:
 *
 * SELECT *
 * FROM isolation_member
 * WHERE balance BETWEEN 1000 AND 3000
 * FOR UPDATE;
 *
 * Session B:
 *
 * UPDATE isolation_member
 * SET balance = 11000
 * WHERE id = 100;
 *
 * 결과:
 * 대기 발생.
 *
 * 의미:
 *
 * balance 조건을 처리할 인덱스가 없어서
 * DB가 넓은 범위를 스캔해야 한다.
 *
 * 그 과정에서 조건에 직접 포함되지 않는 row까지
 * 락 영향 범위가 넓어질 수 있다.
 *
 * 핵심:
 *
 * 인덱스는 조회 성능뿐 아니라
 * locking read의 락 범위와 동시성에도 영향을 준다.
 *
 * 따라서 FOR UPDATE / UPDATE / DELETE에서
 * WHERE 조건과 인덱스 설계가 중요하다.
 */

DELETE FROM isolation_member;

INSERT INTO isolation_member(id, name, balance)
VALUES
    (10, 'member-10', 1000),
    (20, 'member-20', 2000),
    (30, 'member-30', 3000),
    (100, 'member-100', 10000);

COMMIT;

SET SESSION TRANSACTION ISOLATION LEVEL REPEATABLE READ;

START TRANSACTION;

SELECT *
FROM isolation_member
WHERE balance BETWEEN 1000 AND 3000
    FOR UPDATE;

-----------------------

START TRANSACTION;

UPDATE isolation_member
SET balance = 11000
WHERE id = 100;


/*
 * 인덱스와 Next-Key Lock 범위
 *
 * balance 인덱스:
 *
 * 1000
 * 2000
 * 3000
 * 10000
 * 20000
 *
 * Session A:
 *
 * SELECT *
 * FROM isolation_member
 * WHERE balance BETWEEN 1000 AND 3000
 * FOR UPDATE;
 *
 * Session B:
 *
 * id=100, balance=10000 UPDATE
 * -> 대기
 *
 * id=200, balance=20000 UPDATE
 * -> 바로 실행
 *
 * 의미:
 *
 * 테이블 전체가 잠긴 것이 아니다.
 *
 * InnoDB는 인덱스 범위 탐색 과정에서
 * Next-Key Lock을 사용하며,
 * 검색 범위의 끝을 보호하기 위해
 * 다음 인덱스 레코드 경계까지
 * 락 영향이 갈 수 있다.
 *
 * 핵심:
 *
 * 인덱스가 있으면
 * 락 범위가 탐색 경로 기준으로 더 정교해진다.
 *
 * 하지만 조건에 포함되지 않는 row라도
 * 범위의 경계 레코드라면
 * 락 영향을 받을 수 있다.
 */

INSERT INTO isolation_member(id, name, balance)
VALUES (200, 'member-200', 20000);

COMMIT;


START TRANSACTION;

SELECT *
FROM isolation_member
WHERE balance BETWEEN 1000 AND 3000
    FOR UPDATE;

-----------------------

START TRANSACTION;

UPDATE isolation_member
SET balance = 21000
WHERE id = 200;