/*
 * 단순 JOIN 실행계획
 *
 * 조건:
 * member.name = 'member-12345'
 *
 * 실행 순서:
 *
 * 1. member
 *    key = idx_member_name
 *    rows = 1
 *
 *    name 인덱스를 이용해
 *    member를 먼저 1건 조회한다.
 *
 * 2. orders
 *    key = fk_orders_member
 *    ref = m.id
 *    rows = 1
 *
 *    앞에서 조회한 member.id를 이용해
 *    orders.member_id 인덱스를 조회한다.
 *
 * 개념적으로:
 *
 * member 1건
 * -> orders 인덱스 조회 1번
 *
 * 이런 식으로 앞 테이블 결과마다
 * 뒤 테이블을 반복해서 찾는 구조가
 * Nested Loop의 기본적인 동작이다.
 *
 * 핵심:
 *
 * 앞 단계의 예상 rows가 적을수록
 * 뒤 테이블 반복 조회 횟수도 줄어들 가능성이 높다.
 */

explain
select
    m.id,
    m.name,
    o.id,
    o.amount
from member m
         join orders o
              on o.member_id = m.id
where m.name = 'member_12345';


/*
 * Nested Loop에서 외부 결과 건수 증가 확인
 *
 * 조건:
 * WHERE m.status = 'ACTIVE'
 *
 * member:
 * type = ALL
 * rows ≈ 296,982
 *
 * status='ACTIVE' 데이터가 많기 때문에
 * member 테이블을 Full Scan한다.
 *
 * orders:
 * type = ref
 * key = fk_orders_member
 * ref = m.id
 * rows = 1
 *
 * member에서 나온 각 row의 id를 이용해
 * orders.member_id 인덱스를 반복 조회한다.
 *
 * 핵심:
 *
 * Nested Loop는
 * 외부 테이블의 결과 row 수만큼
 * 내부 테이블 조회가 반복될 수 있다.
 *
 * 외부 결과가 1건이면:
 * -> 내부 lookup 약 1번
 *
 * 외부 결과가 수십만 건이면:
 * -> 내부 lookup도 수십만 번 가능
 *
 * 따라서 외부 결과 row 수가
 * Nested Loop 비용에 큰 영향을 준다.
 */

explain
select
    m.id,
    m.name,
    o.id,
    o.amount
from member m
         join orders o
              on o.member_id = m.id
where m.status = 'ACTIVE';



/*
 * JOIN 순서와 인덱스
 *
 * 인덱스 추가 전:
 *
 * member -> orders
 *
 * member를 약 30만 건 읽고
 * 각 member.id로 orders를 조회했다.
 *
 * 이유:
 * orders의 status, amount 조건을
 * 효율적으로 찾을 인덱스가 없었다.
 *
 * 인덱스 추가:
 *
 * CREATE INDEX idx_orders_status_amount
 * ON orders(status, amount);
 *
 * 인덱스 추가 후:
 *
 * orders:
 * type = range
 * rows = 1
 *
 * member:
 * type = eq_ref
 * key = PRIMARY
 * rows = 1
 *
 * 실행 흐름:
 *
 * orders 조건으로 약 1건 조회
 * -> o.member_id 획득
 * -> member PK 조회
 *
 * 핵심:
 *
 * JOIN 순서는 SQL 작성 순서가 아니라
 * 옵티마이저의 비용 판단에 의해 결정될 수 있다.
 *
 * 선택적인 조건 + 적절한 인덱스가 있으면
 * 해당 테이블을 먼저 읽는 실행계획으로 바뀔 수 있다.
 */

explain
select
    m.id,
    m.name,
    o.id,
    o.amount
from member m
         join orders o
              on o.member_id = m.id
where o.status = 'CANCEL'
  and o.amount >= 990000;


/*
 * ref vs eq_ref
 *
 * orders -> member 방향:
 *
 * o.member_id = m.id
 *
 * member.id는 PRIMARY KEY이므로
 * orders 한 row당 member는 최대 1건만 매칭된다.
 *
 * 따라서 member 접근:
 * type = eq_ref
 *
 * 반대로 member -> orders 방향에서는
 * orders.member_id가 일반 인덱스이므로
 * 한 member에 여러 order가 매칭될 수 있다.
 *
 * 따라서 orders 접근:
 * type = ref
 *
 * 핵심:
 *
 * eq_ref
 * - PK 또는 UNIQUE 동등 비교
 * - 앞 row 1건당 뒤 row 최대 1건
 *
 * ref
 * - 일반 인덱스 동등 비교
 * - 앞 row 1건당 뒤 row 여러 건 가능
 */

explain
select
    m.id,
    m.name,
    o.id,
    o.amount
from orders o
         join member m
              on m.id = o.member_id
where o.status = 'CANCEL'
  and o.amount >= 900000;