/*
 * Block Nested Loop Hash (BNLH)
 *
 * 조건:
 * join_cache_level = 3
 *
 * child.parent_id 인덱스를 IGNORE INDEX로 제외했다.
 *
 * 실행계획:
 *
 * join_child:
 * type = ALL
 * rows ≈ 146,110
 *
 * join_parent:
 * type = hash_index
 * Extra = Using join buffer (flat, BNLH join)
 *
 * 의미:
 *
 * 일반 Nested Loop처럼
 * outer row마다 inner table을 반복 탐색하는 대신,
 *
 * JOIN buffer에 데이터를 저장하고
 * JOIN key 기반 hash 구조를 만들어
 * 매칭 row를 빠르게 찾는다.
 *
 * #hash#... 는 실제 테이블에 생성된 영구 인덱스가 아니라
 * JOIN 실행 중 사용되는 hash 접근 구조다.
 *
 * 핵심:
 *
 * Nested Loop + Index Lookup
 * -> 기존 B-Tree 인덱스를 반복 조회
 *
 * BNLH
 * -> Join Buffer + Hash를 이용해 매칭
 *
 * JOIN 인덱스가 없거나
 * 많은 데이터를 읽어야 하는 상황에서
 * hash 기반 join이 유리할 수 있다.
 */

select @@join_cache_level;
select @@optimizer_switch;

explain
select
    p.id,
    c.id
from join_parent p
         join join_child c
              on c.parent_id = p.id;

set session join_cache_level = 3;
select @@join_cache_level;

explain
select
    p.id,
    c.id
from join_parent p
         join join_child c ignore index (idx_join_child_parent_id)
on c.parent_id = p.id;


/*
 * Index Nested Loop vs BNLH 실제 실행 비교
 *
 * Index Nested Loop:
 *
 * r_total_time_ms ≈ 18.56 ms
 *
 * parent:
 * r_rows = 1000
 *
 * child:
 * r_loops = 1000
 * r_rows ≈ 150
 * pages_accessed = 2206
 *
 * 실행 흐름:
 *
 * parent 1000건
 * -> 각 parent.id마다 child.parent_id 인덱스 lookup
 * -> 평균 약 150건 조회
 *
 *
 * BNLH:
 *
 * r_total_time_ms ≈ 27.14 ms
 *
 * child:
 * Full Scan
 * r_rows = 150000
 * pages_accessed = 476
 *
 * join_type = BNLH
 * buffer_size = 256KiB
 *
 *
 * 결과:
 *
 * Index Nested Loop ≈ 18.56 ms
 * BNLH              ≈ 27.14 ms
 *
 * 현재 데이터에서는 Index Nested Loop가 더 빠르다.
 *
 * BNLH는 페이지 접근 수는 더 적었지만,
 * join buffer 구성, hash lookup, row unpack 등의
 * 추가 CPU/메모리 작업이 발생한다.
 *
 * 핵심:
 *
 * Hash Join이 항상 더 빠른 것은 아니다.
 *
 * 적절한 JOIN 인덱스가 존재한다면
 * Nested Loop + Index Lookup이 매우 효율적일 수 있다.
 *
 * Hash 계열 JOIN은
 * JOIN 인덱스가 없거나 많은 데이터를 스캔해야 할 때
 * 상대적으로 유리해질 수 있다.
 */

set session join_cache_level = 2;

analyze format=json
select
    p.id,
    c.id
from join_parent p
         join join_child c
              on c.parent_id = p.id;

set session join_cache_level = 3;

analyze format=json
select
    p.id,
    c.id
from join_parent p
         join join_child c ignore index(idx_join_child_parent_id)
on c.parent_id = p.id;

/*
 * Nested Loop + PK Lookup vs BNLH
 *
 * join_cache_level = 1:
 *
 * child:
 * Full Scan
 * r_rows = 150,000
 *
 * parent:
 * type = eq_ref
 * PRIMARY KEY lookup
 * r_loops = 150,000
 *
 * total ≈ 30.44 ms
 *
 *
 * join_cache_level = 3:
 *
 * child:
 * Full Scan
 * r_rows = 150,000
 *
 * parent:
 * hash_index
 * BNLH
 * buffer_size = 256KiB
 * r_loops = 15
 *
 * total ≈ 27.06 ms
 *
 *
 * 결과:
 *
 * PK Nested Loop ≈ 30.44 ms
 * BNLH           ≈ 27.06 ms
 *
 * BNLH가 반복되는 parent lookup을
 * join buffer + hash lookup으로 줄여 약간 더 빨랐다.
 *
 * 하지만 parent가 1000건으로 작고
 * PK lookup 자체가 매우 빠르기 때문에
 * 차이는 크지 않았다.
 *
 * 핵심:
 *
 * Hash Join의 장점은
 * 반복되는 inner table lookup을 줄이는 데 있다.
 *
 * 하지만 기존 index lookup이 충분히 싸다면
 * Hash Join의 우위가 크지 않을 수도 있다.
 */

set session join_cache_level = 1;
analyze format=json
select
    p.id,
    c.id
from join_parent p
         join join_child c ignore index(idx_join_child_parent_id)
on c.parent_id = p.id;

set session join_cache_level = 3;
analyze format=json
select
    p.id,
    c.id
from join_parent p
         join join_child c ignore index(idx_join_child_parent_id)
on c.parent_id = p.id;

/*
 * BNL vs BNLH
 *
 * 조건:
 * 양쪽 JOIN 인덱스를 모두 사용하지 못하게 함.
 *
 * BNL:
 * join_type = BNL
 * buffer_size = 8KiB
 * r_total_time_ms ≈ 3632 ms
 * r_effective_rows = 150000
 *
 * BNLH:
 * join_type = BNLH
 * buffer_size = 33KiB
 * r_total_time_ms ≈ 27 ms
 * r_effective_rows = 150
 *
 * 결과:
 *
 * BNL은 parent row마다
 * child의 많은 row를 반복 비교해야 한다.
 *
 * BNLH는 JOIN key를 hash 구조로 만들어
 * 해당 key와 매칭되는 후보 row를 빠르게 찾는다.
 *
 * 따라서 JOIN 인덱스가 없는 상황에서는
 * hash 기반 JOIN이 반복 비교 비용을 크게 줄일 수 있다.
 *
 * 핵심:
 *
 * BNL
 * -> block 단위 Nested Loop
 * -> 많은 row 비교 발생
 *
 * BNLH
 * -> block + hash
 * -> JOIN key 기준 hash lookup
 *
 * 이번 실험에서는
 * 약 3632ms -> 약 27ms로 크게 개선됐다.
 */

set session join_cache_level = 1;
analyze format=json
select
    p.id,
    c.id
from join_parent p ignore index (primary, idx_join_parent_name)
join join_child c ignore index (idx_join_child_parent_id)
on c.parent_id = p.id;

set session join_cache_level = 3;
analyze format=json
select
    p.id,
    c.id
from join_parent p ignore index (primary, idx_join_parent_name)
join join_child c ignore index (idx_join_child_parent_id)
on c.parent_id = p.id;

/*
 * BNLH와 join_buffer_size
 *
 * 기본 join_buffer_size:
 * 262144 bytes = 256KiB
 *
 * 8KiB 설정:
 *
 * buffer_size = 8KiB
 * child r_loops = 3
 * pages_accessed = 1428
 * total ≈ 57.56 ms
 *
 * parent 데이터를 한 번에 buffer에 담지 못해
 * child 150,000건을 여러 번 스캔했다.
 *
 *
 * 1MiB 설정:
 *
 * 실제 buffer_size = 33KiB
 * child r_loops = 1
 * pages_accessed = 476
 * total ≈ 26.61 ms
 *
 * parent 1000건을 한 block에 담을 수 있어
 * child를 한 번만 스캔했다.
 *
 *
 * 왜 1MiB를 설정했는데 33KiB만 사용했는가?
 *
 * optimize_join_buffer_size=on 상태이기 때문에
 * MariaDB가 설정된 최대 크기를 무조건 할당하지 않고
 * 실제 JOIN에 필요한 크기로 buffer를 조정했다.
 *
 *
 * 핵심:
 *
 * join buffer가 너무 작으면
 * inner table을 여러 번 스캔할 수 있다.
 *
 * 충분히 크면
 * block 수가 줄면서 반복 스캔 비용이 감소한다.
 *
 * 하지만 무조건 크게 설정하는 것이 정답은 아니다.
 * 동시 JOIN이 많으면 전체 메모리 사용량이 커질 수 있다.
 */

select @@join_buffer_size;
set session join_cache_level = 3;
set session join_buffer_size = 8192;

analyze format=json
select
    p.id,
    c.id
from join_parent p ignore index (primary, idx_join_parent_name)
join join_child c ignore index (idx_join_child_parent_id)
on c.parent_id = p.id;

set session join_buffer_size = 1048576;
analyze format=json
select
    p.id,
    c.id
from join_parent p ignore index (primary, idx_join_parent_name)
join join_child c ignore index (idx_join_child_parent_id)
on c.parent_id = p.id;


| 용어 | 범위 |
|---|---|
| Nested Loop Join | 대부분 RDBMS 공통 개념 |
| Hash Join | 대부분 주요 RDBMS 공통 개념 |
| Outer / Inner Table | JOIN 알고리즘 공통 개념 |
| B-Tree Lookup | 일반적인 인덱스 접근 개념 |
| Full Scan | 대부분 RDBMS 공통 개념 |
| Cardinality / Selectivity / Skew | 옵티마이저 전반 공통 개념 |
| Histogram / Column Statistics | 대부분 주요 RDBMS에 존재 |
| Cost | 비용 기반 옵티마이저 공통 개념 |
| **BNL** | DB 구현별 명칭/지원 차이 큼 |
| **BNLH** | 특히 MariaDB에서 보는 구현/명칭 |
| **join_cache_level** | **MariaDB 전용** |
| **join_cache_hashed** | **MariaDB 전용** |
| **join_buffer_size** | MariaDB/MySQL 계열 설정명 |
| **hash_index / hash_ALL** | MariaDB 실행계획 표현 |
| **rows / r_rows / r_loops** | 특히 MariaDB `ANALYZE` 출력 표현 |
| **eq_ref / ref / ALL** | MariaDB/MySQL 계열 `EXPLAIN` 접근 타입 표현 |