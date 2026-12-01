/*
 * EXPLAIN과 ANALYZE 비교
 *
 * 조건:
 *
 * WHERE status = 'BLOCKED'
 *   AND age = 30
 *
 * EXPLAIN:
 * rows = 731
 *
 * ANALYZE:
 * rows = 731
 * r_rows = 731.00
 * filtered = 100.0
 * r_filtered = 100.0
 *
 * 의미:
 *
 * rows
 * -> 옵티마이저가 예상한 조회 row 수
 *
 * r_rows
 * -> 실제 실행 과정에서 읽은 row 수
 *
 * filtered
 * -> 예상 필터 통과 비율
 *
 * r_filtered
 * -> 실제 필터 통과 비율
 *
 * 이번 실행에서는
 * 예상 row 수와 실제 row 수가 거의 동일했다.
 *
 * 따라서 현재 통계 정보가
 * 해당 조건의 데이터 분포를 비교적 정확하게 반영하고 있다고 볼 수 있다.
 *
 * 핵심:
 *
 * EXPLAIN
 * -> 실행하지 않고 예상 실행계획 확인
 *
 * ANALYZE
 * -> 실제 쿼리를 실행하면서
 *    예상치와 실제 실행 통계를 함께 확인
 */

explain
select *
from member
where status = 'BLOCKED'
  and age = 30;

analyze
select *
from member
where status = 'BLOCKED'
  and age = 30;