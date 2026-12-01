/*
 * SHOW INDEX를 통한 Cardinality 확인
 *
 * PRIMARY(id)
 * Cardinality ≈ 298,717
 *
 * id는 거의 모든 값이 고유하므로
 * 전체 row 수와 비슷한 Cardinality를 가진다.
 *
 *
 * idx_member_name(name)
 * Cardinality ≈ 298,717
 *
 * name 역시 거의 유니크하기 때문에
 * 높은 Cardinality를 가진다.
 *
 *
 * idx_member_status(status)
 * Cardinality = 2
 *
 * 실제 status 값은 3종류지만
 * SHOW INDEX의 Cardinality는 정확한 COUNT(DISTINCT)가 아니라
 * 옵티마이저의 통계 기반 추정치이므로 차이가 날 수 있다.
 *
 *
 * idx_member_status_age(status, age)
 *
 * 첫 번째 컬럼 status:
 * Cardinality = 2
 *
 * 두 번째 컬럼 age:
 * Cardinality = 124
 *
 * 여기서 124는 age 단독 Cardinality가 아니다.
 *
 * 복합 인덱스에서는 해당 컬럼 위치까지의
 * 인덱스 prefix 조합 Cardinality를 의미한다.
 *
 * 즉:
 *
 * (status)
 * -> distinct status 수 추정
 *
 * (status, age)
 * -> distinct (status, age) 조합 수 추정
 *
 * 실제 데이터:
 *
 * status = 3종류
 * age = 41종류
 *
 * 최대 조합:
 * 3 × 41 = 123
 *
 * 통계 추정값:
 * 124
 *
 * 거의 비슷한 값이 나온다.
 *
 * 핵심:
 *
 * SHOW INDEX Cardinality는 정확한 값이 아니라 추정치다.
 *
 * 복합 인덱스에서는
 * 각 컬럼 단독 Cardinality가 아니라
 * 해당 위치까지의 prefix Cardinality를 나타낸다.
 */
select status, count(*)
from member
group by status;

select age, count(*)
from member
group by age;

SHOW INDEX FROM member;


/*
 * ANALYZE TABLE 이후 Cardinality 확인
 *
 * 실행:
 * ANALYZE TABLE member;
 *
 * 결과:
 * status Cardinality = 2
 * (status, age) prefix Cardinality = 124
 *
 * 실제 데이터와 정확히 일치하지는 않았다.
 *
 * 의미:
 *
 * ANALYZE TABLE은
 * 옵티마이저가 사용하는 통계 정보를 갱신한다.
 *
 * 하지만 SHOW INDEX의 Cardinality는
 * 정확한 COUNT(DISTINCT)가 아니라
 * 통계 기반 추정값이므로
 * 실제 값과 차이가 날 수 있다.
 *
 * 핵심:
 *
 * ANALYZE TABLE
 * -> 통계 갱신
 *
 * Cardinality
 * -> 정확한 실데이터 값이 아니라 추정치
 */

show index from member;

analyze table member;

show index from member;