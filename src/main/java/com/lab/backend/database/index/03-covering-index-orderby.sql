/*
 * 커버링 인덱스 확인
 *
 * 인덱스:
 * (status, age)
 *
 * 1.
 * SELECT status, age
 * FROM member
 * WHERE status = 'BLOCKED'
 *   AND age = 30;
 *
 * 결과:
 * Extra = Using where; Using index
 *
 * 필요한 조회 컬럼이 모두 인덱스에 포함되어 있기 때문에
 * 테이블 본체를 추가로 조회하지 않고
 * 인덱스만으로 결과를 반환할 수 있다.
 *
 * 이를 커버링 인덱스라고 한다.
 *
 *
 * 2.
 * SELECT *
 * FROM member
 * WHERE status = 'BLOCKED'
 *   AND age = 30;
 *
 * 결과:
 * Extra = Using index condition
 *
 * 조건 검색에는 인덱스를 사용하지만
 * name, created_at 등 인덱스에 없는 컬럼이 필요하기 때문에
 * 실제 테이블 row를 추가로 읽어야 한다.
 *
 * 핵심:
 *
 * Using index
 * -> 인덱스만으로 조회 완료 가능
 *
 * Using index condition
 * -> 인덱스로 조건 검색은 하지만
 *    필요한 컬럼을 위해 테이블 접근이 필요할 수 있음
 */

explain
select status, age
from member
where status = 'BLOCKED'
  and age = 30;

explain
select *
from member
where status = 'BLOCKED'
  and age = 30;

/*
 * ORDER BY + LIMIT에서 인덱스 활용 확인
 *
 * 인덱스:
 * (status, age)
 *
 * 1.
 * WHERE status = 'BLOCKED'
 * ORDER BY age
 * LIMIT 100
 *
 * 결과:
 * key = idx_member_status_age
 * Extra = Using index condition
 *
 * status를 조건으로 범위를 좁힌 뒤
 * age는 인덱스 내부에서 이미 정렬되어 있으므로
 * 별도의 filesort 없이 앞의 100건을 읽을 수 있다.
 *
 *
 * 2.
 * WHERE status = 'BLOCKED'
 * ORDER BY created_at
 * LIMIT 100
 *
 * 결과:
 * key = idx_member_status_age
 * Extra = Using index condition; Using filesort
 *
 * 조건 검색에는 인덱스를 사용하지만
 * created_at은 현재 인덱스 정렬 순서에 포함되어 있지 않다.
 *
 * 따라서 결과를 created_at 기준으로
 * 별도로 정렬해야 한다.
 *
 * 핵심:
 *
 * ORDER BY가 인덱스 순서와 맞으면
 * 별도 정렬을 피할 수 있다.
 *
 * 하지만
 * ORDER BY 컬럼이 인덱스 순서와 맞지 않으면
 * Using filesort가 발생할 수 있다.
 *
 * LIMIT가 있으면
 * 인덱스를 타면서 정렬된 앞쪽 일부만 읽고 끝낼 수 있어
 * 인덱스 사용의 이점이 더 커질 수 있다.
 */

explain
select *
from member
where status= 'BLOCKED'
order by age
    limit 100;

explain
select *
from member
where status= 'BLOCKED'
order by created_at
    limit 100;