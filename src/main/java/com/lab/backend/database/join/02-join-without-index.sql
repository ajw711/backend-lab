/*
 * JOIN 컬럼 인덱스 추가 전/후
 *
 * 인덱스 추가 전:
 *
 * join_child:
 * type = ALL
 * rows ≈ 100,000
 *
 * child.parent_id를 찾을 인덱스가 없어서
 * child 전체를 스캔해야 했다.
 *
 * 인덱스 추가:
 *
 * CREATE INDEX idx_join_child_parent_id
 * ON join_child(parent_id);
 *
 * 인덱스 추가 후:
 *
 * join_parent:
 * type = ALL
 * rows = 1000
 *
 * join_child:
 * type = ref
 * key = idx_join_child_parent_id
 * rows ≈ 101
 *
 * 실행 흐름:
 *
 * parent 1000건 스캔
 * -> name='parent-123'인 parent 조회
 * -> parent.id로 child.parent_id 인덱스 조회
 * -> 약 100건 조회
 *
 * 핵심:
 *
 * JOIN 컬럼에 인덱스가 있으면
 * 앞 테이블의 key 값을 이용해
 * 뒤 테이블의 매칭 row를 바로 찾을 수 있다.
 *
 * 따라서 JOIN 컬럼 인덱스는
 * Nested Loop의 내부 테이블 접근 비용을 크게 줄일 수 있다.
 */

explain
select
    p.id,
    p.name,
    c.id,
    c.value
from join_parent p
         join join_child c
              on c.parent_id = p.id
where p.name = 'parent-123';

CREATE INDEX idx_join_child_parent_id
    ON join_child(parent_id);

explain
select
    p.id,
    p.name,
    c.id,
    c.value
from join_parent p
         join join_child c
              on c.parent_id = p.id
where p.name = 'parent-123';

/*
 * 양쪽 JOIN 경로에 인덱스가 있는 경우
 *
 * parent:
 * type = ref
 * key = idx_join_parent_name
 * rows = 1
 *
 * name 조건으로 parent를 인덱스로 1건 조회한다.
 *
 * child:
 * type = ref
 * key = idx_join_child_parent_id
 * ref = p.id
 * rows ≈ 101
 *
 * parent에서 찾은 id를 이용해
 * child.parent_id 인덱스로 매칭 row를 찾는다.
 *
 * 실행 흐름:
 *
 * parent.name 인덱스
 * -> parent 1건
 * -> p.id
 * -> child.parent_id 인덱스
 * -> 약 100건
 *
 * 핵심:
 *
 * JOIN 성능은
 * 1. 첫 테이블의 필터 조건을 얼마나 빠르게 찾는지
 * 2. 다음 테이블의 JOIN 컬럼을 얼마나 빠르게 찾는지
 *
 * 두 가지가 같이 중요하다.
 */

CREATE INDEX idx_join_parent_name
    ON join_parent(name);

explain
select
    p.id,
    p.name,
    c.id,
    c.value
from join_parent p
         join join_child c
              on c.parent_id = p.id
where p.name = 'parent-123';


/*
 * JOIN EXPLAIN 예상치 vs 실제 실행값
 *
 * parent:
 * rows = 1
 * r_rows = 1
 *
 * child:
 * rows = 101
 * r_rows = 100
 *
 * rows:
 * 옵티마이저가 실행 전에 예상한 row 수
 *
 * r_rows:
 * 실제 실행에서 읽은 row 수
 *
 * 이번 결과에서는
 * parent 1 -> 실제 1
 * child 101 -> 실제 100
 *
 * 으로 예상과 실제가 거의 일치했다.
 *
 * 의미:
 * 옵티마이저 통계가 현재 데이터 분포를
 * 비교적 정확하게 반영하고 있다.
 *
 * 핵심:
 *
 * JOIN에서도 예상 rows가 중요하다.
 *
 * Nested Loop에서는 앞 단계의 결과 row 수가
 * 뒤 테이블 접근 반복 횟수에 영향을 주기 때문에,
 * rows 추정이 크게 틀리면
 * JOIN 순서나 접근 방법 선택도 잘못될 수 있다.
 */

analyze
select
    p.id,
    p.name,
    c.id,
    c.value
from join_parent p
         join join_child c
              on c.parent_id = p.id
where p.name = 'parent-123';

/*
 * 데이터 편향(skew)과 JOIN row 추정 오류
 *
 * parent-123에 child 약 50,000건을 추가했다.
 *
 * EXPLAIN:
 * child rows = 143
 *
 * ANALYZE:
 * child r_rows = 50,100
 *
 * 즉 옵티마이저는 약 143건으로 예상했지만,
 * 실제로는 50,100건을 읽었다.
 *
 * 원인:
 *
 * 대부분의 parent는 child가 약 100건 수준이지만,
 * parent-123에만 데이터가 집중되어 있다.
 *
 * 일반적인 인덱스 통계는 전체 분포를 요약해서
 * cardinality를 추정하기 때문에
 * 특정 값에 데이터가 몰린 skew를 정확히 반영하지 못할 수 있다.
 *
 * 결과:
 *
 * 예상:
 * 1 parent × 약 143 child
 *
 * 실제:
 * 1 parent × 50,100 child
 *
 * 약 350배 차이.
 *
 * 핵심:
 *
 * JOIN 옵티마이저는 예상 rows를 기반으로
 * JOIN 순서와 접근 방법의 비용을 계산한다.
 *
 * 따라서 통계 추정이 크게 틀리면
 * 실행계획 선택 역시 비효율적일 수 있다.
 */

INSERT INTO join_child(parent_id, value)
SELECT
    (SELECT id
     FROM join_parent
     WHERE name = 'parent-123'),
    CONCAT('skew-child-', a.n * 1000 + b.n)
FROM numbers a
         CROSS JOIN numbers b
WHERE a.n * 1000 + b.n < 50000;

analyze table join_child;

explain
select
    p.id,
    p.name,
    c.id,
    c.value
from join_parent p
         join join_child c
              on c.parent_id = p.id
where p.name = 'parent-123';

analyze
select
    p.id,
    p.name,
    c.id,
    c.value
from join_parent p
         join join_child c
              on c.parent_id = p.id
where p.name = 'parent-123';