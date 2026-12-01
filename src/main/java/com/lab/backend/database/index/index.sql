use backend_lab;

/*
 * 인덱스 없는 status 조건 조회
 *
 * EXPLAIN 결과:
 *
 * type = ALL
 * rows ≈ 300,000
 * Extra = Using where
 *
 * 의미:
 *
 * status 조건에 사용할 인덱스가 없기 때문에
 * member 테이블 전체를 스캔한다.
 *
 * 약 30만 row를 읽은 뒤
 * status = 'BLOCKED' 조건으로 필터링한다.
 *
 * 핵심:
 *
 * type = ALL
 * -> Full Table Scan
 *
 * rows
 * -> 옵티마이저가 읽을 것으로 예상하는 row 수
 *
 * Using where
 * -> 읽은 row에 WHERE 조건을 적용
 */
explain
select *
from member
where status = 'BLOCKED';

/*
 * status 단일 인덱스 추가 후 실행계획
 *
 * 결과:
 *
 * possible_keys = idx_member_status
 * key = NULL
 * type = ALL
 * rows ≈ 300,000
 *
 * 의미:
 *
 * status 조건에 사용할 수 있는 인덱스는 존재하지만,
 * 옵티마이저가 실제 실행에서는 인덱스를 선택하지 않았다.
 *
 * 이유:
 *
 * BLOCKED 데이터가 전체 데이터에서 적지 않은 비율을 차지하고,
 * SELECT * 이므로 인덱스에서 조건을 찾은 뒤
 * 실제 테이블 row까지 다시 읽어야 한다.
 *
 * 이 비용보다 Full Table Scan이 더 저렴하다고
 * 옵티마이저가 판단할 수 있다.
 *
 * 핵심:
 *
 * possible_keys
 * -> 사용할 수 있는 인덱스 후보
 *
 * key
 * -> 실제 선택된 인덱스
 *
 * 인덱스가 존재한다고 해서
 * 항상 해당 인덱스를 사용하는 것은 아니다.
 */
create index idx_member_status
    on member(status);

explain
select *
from member
where status = 'BLOCKED';



/*
 * 선택도가 높은 컬럼의 인덱스 사용 확인
 *
 * EXPLAIN 결과:
 *
 * type = ref
 * key = idx_member_name
 * rows = 1
 * Extra = Using index condition
 *
 * name 조건은 거의 한 건만 조회되기 때문에
 * 옵티마이저가 Full Table Scan보다
 * 인덱스 탐색이 훨씬 저렴하다고 판단했다.
 *
 * 핵심:
 *
 * status='BLOCKED'
 * -> 많은 row 반환
 * -> 인덱스가 있어도 Full Scan 선택 가능
 *
 * name='member-12345'
 * -> 거의 1건 반환
 * -> 인덱스 사용
 *
 * 인덱스 사용 여부는
 * "인덱스가 존재하느냐"뿐 아니라
 * 해당 조건이 얼마나 많은 데이터를 걸러내는지,
 * 즉 선택도에 영향을 받는다.
 */

-- name 인덱스 생성 전
explain
select *
from member
where name = 'member-12345';

create index idx_member_name
    on member(name);

-- name 인덱스 생성 후
explain
select *
from member
where name = 'member-12345';

