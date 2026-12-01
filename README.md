# backend-lab

백엔드 핵심 기술(Spring, JPA, QueryDSL, Redis, DB, Java 동시성/JVM)을 개념별로 재현·측정하고 테스트로 검증하는 학습·실험용 프로젝트입니다. 서비스 애플리케이션이 아니라 "Lab" 코드 모음입니다.

## Tech Stack
- Java 25, Gradle, Spring Boot 4.1.1
- Spring Web MVC, Validation, Spring Data JPA, QueryDSL 5.1.0
- MariaDB (기본 프로필), H2
- Spring Data Redis Reactive, Redisson 4.8.0
- Lombok, JUnit Platform

## 패키지별 실험 주제 (`com.lab.backend`)

### `redis/`
| 패키지 | 내용 |
|---|---|
| `sample` | String / Hash / List / Set / SortedSet |
| `cache`, `stampede` | Cache-Aside, Cache Stampede 방어(락) |
| `lock` | 분산락, Redisson 락, Watchdog 연장·갱신, 재고 차감 |
| `ratelimit` | Fixed / Sliding Window (Java 버전과 Lua 스크립트 버전) |
| `pubsub` | Pub/Sub |
| `stream` | 기본 소비 → ACK → 멱등성 → 경쟁 상태 → Pending 복구 |
| `resilience` | 커밋 후 캐시 무효화, Redis 장애 시 DB fallback |
| `cluster`, `sentinel` | Cluster / Sentinel 토폴로지 |
| `replication`, `persistence`, `memory`, `ttl`, `security`, `performance` | 학습 노트 및 실습 |

### `jpa/`
N+1 재현, 영속성 컨텍스트(1차 캐시), fetch join, bulk 연산, 낙관/비관적 락. Hibernate 통계(`generate_statistics`)로 쿼리 수를 관찰합니다.

### `querydsl/`
커스텀 리포지토리, 동적 쿼리, 페이징, DTO 프로젝션

### `database/`
데드락 재현과 재시도, 격리 수준, MVCC, 락, 인덱스, 조인, 복구 (`init.sql`)

### `spring/`
트랜잭션 전파, AOP / `@Async` 프록시, Bean 스코프, Filter vs Interceptor, ThreadLocal, 전역 예외 처리

### `java/`
- 컬렉션·스트림·parallelStream 성능 비교
- 레이스 컨디션, ConcurrentMap, ReentrantLock, Virtual Thread
- JVM: 박싱 비용, 버퍼(direct/heap), 파일 I/O, 메모리 릭, CPU-bound vs IO-bound

## 실행 방법

### 사전 준비
1. MariaDB: `localhost:3306/backend_lab` 데이터베이스를 만들고 `src/main/java/com/lab/backend/database/init.sql`로 스키마를 준비합니다. (`ddl-auto: none`)
2. Redis: 기본 포트 `6380`.
3. DB 비밀번호는 환경변수 `DB_PASSWORD`로 지정합니다. 없으면 로컬 개발용 기본값을 사용합니다.

### Redis 프로필
| 프로필 | 대상 |
|---|---|
| (기본) | standalone `localhost:6380` |
| `cluster` | `127.0.0.1:7000~7005` |
| `sentinel` | sentinel `26379~26381`, master `mymaster` |
| `redis-prod` | `REDIS_HOST` / `REDIS_PORT` (기본 `127.0.0.1:7006`) |

`src/main/resources/application-*.yml`을 참고하세요. 실습용 Redis(Memurai) 설정 파일은 `redis/` 폴더에 있습니다.

### 실행 / 테스트
```bash
./gradlew bootRun
./gradlew test
```
대부분의 통합 테스트는 DB와 Redis가 떠 있어야 통과합니다.

## 참고
학습용 프로젝트이며 운영 환경에서 쓰는 것을 전제로 하지 않습니다.
