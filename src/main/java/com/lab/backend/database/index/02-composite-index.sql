/*
 * 복합 인덱스 적용 전/후 비교
 *
 * 조건:
 * WHERE status = 'ACTIVE'
 *   AND age = 30
 *
 * 복합 인덱스 적용 전:
 *
 * type = ALL
 * key = NULL
 * rows ≈ 300,000
 *
 * status 단일 인덱스는 후보였지만
 * status='ACTIVE'만으로 걸리는 데이터가 많아
 * Full Table Scan이 선택되었다.
 *
 * 복합 인덱스:
 * (status, age)
 *
 * 적용 후:
 *
 * type = ref
 * key = idx_member_status_age
 * rows ≈ 5,124
 * Extra = Using index condition
 *
 * 두 조건을 복합 인덱스에서 함께 사용하면서
 * 조회해야 할 후보 row 수가 크게 감소했다.
 *
 * 핵심:
 *
 * 단일 인덱스:
 * status만 이용
 *
 * 복합 인덱스:
 * status + age를 함께 이용
 *
 * WHERE 조건에 맞는 컬럼 조합을 적절히 인덱스로 구성하면
 * 탐색 범위를 크게 줄일 수 있다.
 */

-- 인덱스 생성 전
explain
select *
from member
where status = 'ACTIVE'
  and age = 30;

create index idx_member_status_age
    on member(status, age);

-- 인덱스 생성 후
explain
select *
from member
where status = 'ACTIVE'
  and age = 30;


/*
 * 복합 인덱스 선두 컬럼 확인
 *
 * 인덱스:
 * (status, age)
 *
 * 1. WHERE status = 'ACTIVE'
 *
 * 결과:
 * possible_keys = idx_member_status, idx_member_status_age
 * key = NULL
 * type = ALL
 *
 * status는 복합 인덱스의 선두 컬럼이므로
 * 인덱스를 사용할 수 있는 조건이다.
 *
 * 하지만 ACTIVE 데이터 비율이 매우 높아
 * 옵티마이저가 Full Table Scan을 선택했다.
 *
 *
 * 2. WHERE age = 30
 *
 * 결과:
 * possible_keys = NULL
 * key = NULL
 * type = ALL
 *
 * age는 복합 인덱스의 두 번째 컬럼이다.
 *
 * 선두 컬럼인 status 조건 없이 age만 조회하면
 * (status, age) 인덱스를 효율적인 탐색에 사용할 수 없다.
 *
 * 핵심:
 *
 * (A, B) 복합 인덱스에서
 *
 * WHERE A = ?
 * -> 인덱스 사용 가능
 *
 * WHERE A = ? AND B = ?
 * -> 인덱스 사용 가능
 *
 * WHERE B = ?
 * -> 일반적으로 인덱스를 효율적으로 사용하기 어려움
 *
 * 단,
 * 인덱스를 사용할 수 있다는 것과
 * 옵티마이저가 실제로 선택한다는 것은 별개의 문제다.
 *
 * 선택도가 낮으면
 * 사용 가능한 인덱스가 있어도 Full Scan을 선택할 수 있다.
 */

explain
select *
from member
where status = 'ACTIVE';

explain
select *
from member
where age = 30;


/*
 * 복합 인덱스와 범위 조건
 *
 * 인덱스:
 * (status, age)
 *
 * 1.
 * WHERE status = 'BLOCKED'
 *   AND age >= 55
 *
 * 결과:
 * type = range
 * key = idx_member_status_age
 * rows ≈ 4,391
 *
 * 첫 번째 컬럼 status를 동등조건으로 고정한 뒤
 * 두 번째 컬럼 age에서 범위 탐색을 수행했다.
 *
 * 따라서 (status, age) 복합 인덱스를
 * 효율적으로 사용할 수 있었다.
 *
 *
 * 2.
 * WHERE status >= 'INACTIVE'
 *   AND age = 30
 *
 * 결과:
 * type = ALL
 * key = NULL
 * rows ≈ 300,000
 *
 * 첫 번째 컬럼인 status에서 이미 범위 조건이 시작되었다.
 *
 * 이 경우 뒤의 age 조건은
 * 첫 번째 사례처럼 인덱스 탐색 범위를
 * 강하게 좁히는 데 사용하기 어렵다.
 *
 * 핵심:
 *
 * (A, B) 인덱스에서
 *
 * A = ? AND B >= ?
 * -> A를 고정한 뒤 B 범위 탐색 가능
 *
 * A >= ? AND B = ?
 * -> A에서 범위가 시작되면
 *    뒤 컬럼 B의 탐색 활용이 제한될 수 있음
 *
 * 단,
 * 실제 인덱스 선택 여부는
 * 데이터 분포와 옵티마이저 비용 계산에 따라 달라진다.
 */

explain
select *
from member
where status = 'BLOCKED'
  and age >= 55;

explain
select *
from member
where status >= 'INACTIVE'
  and age >= 30;