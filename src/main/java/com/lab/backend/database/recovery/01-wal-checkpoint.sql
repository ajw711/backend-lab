/*
 * WAL + Checkpoint
 *
 * UPDATE 전:
 *
 * Log sequence number = 216366654
 * Log flushed up to   = 216366654
 * Pages flushed up to = 216366284
 * Last checkpoint at  = 216366268
 * Modified db pages   = 5
 *
 * UPDATE + COMMIT 후:
 *
 * Log sequence number = 216366983
 * Log flushed up to   = 216366983
 * Pages flushed up to = 216366284
 * Last checkpoint at  = 216366268
 * Modified db pages   = 9
 *
 * 결과:
 *
 * UPDATE로 Redo Log가 생성되면서 LSN이 증가했다.
 *
 * innodb_flush_log_at_trx_commit = 1이므로
 * COMMIT 시 Redo Log도 최신 LSN까지 flush되었다.
 *
 * 반면 Pages flushed up to와
 * Last checkpoint at은 즉시 증가하지 않았다.
 *
 * 즉 Redo Log는 먼저 안전하게 기록되지만,
 * Dirty Page의 데이터 파일 반영은 나중에 이루어질 수 있다.
 *
 * 핵심:
 *
 * WAL(Write-Ahead Logging)
 * = 데이터 페이지보다 복구용 로그를 먼저 기록한다.
 *
 * Checkpoint
 * = 데이터 페이지 반영이 어디까지 진행되었는지 나타내는
 *   복구 기준점이다.
 */


SHOW VARIABLES LIKE 'innodb_flush_log_at_trx_commit';
SHOW VARIABLES LIKE 'innodb_log_file_size';
SHOW VARIABLES LIKE 'innodb_log_files_in_group';

SHOW ENGINE INNODB STATUS;

START TRANSACTION;

UPDATE mvcc_account
SET balance = balance + 100
WHERE id = 1;

COMMIT;

SHOW ENGINE INNODB STATUS;


     /*
 * Checkpoint 지연 확인
 *
 * 여러 UPDATE + COMMIT 전:
 *
 * Log sequence number = 216366983
 * Log flushed up to   = 216366983
 * Pages flushed up to = 216366284
 * Last checkpoint at  = 216366268
 * Modified db pages   = 9
 *
 * 여러 UPDATE + COMMIT 후:
 *
 * Log sequence number = 216368957
 * Log flushed up to   = 216368957
 * Pages flushed up to = 216366284
 * Last checkpoint at  = 216366268
 * Modified db pages   = 18
 *
 * 결과:
 *
 * Redo LSN은 계속 증가하고 COMMIT에 따라 flush되었지만,
 * Dirty Page의 데이터 파일 flush와 Checkpoint는
 * 즉시 진행되지 않았다.
 *
 * 핵심:
 *
 * Checkpoint는 COMMIT마다 발생하는 것이 아니다.
 *
 * InnoDB는 Dirty Page 상태, checkpoint age,
 * I/O 상황 등의 조건에 따라 background flush를 수행하고
 * Checkpoint를 점진적으로 앞으로 이동시킨다.
 */

SHOW ENGINE INNODB STATUS;

START TRANSACTION;

UPDATE mvcc_account
SET balance = balance + 1
WHERE id = 1;

COMMIT;

UPDATE mvcc_account
SET balance = balance + 1
WHERE id = 1;

UPDATE mvcc_account
SET balance = balance + 1
WHERE id = 1;

UPDATE mvcc_account
SET balance = balance + 1
WHERE id = 1;

UPDATE mvcc_account
SET balance = balance + 1
WHERE id = 1;

UPDATE mvcc_account
SET balance = balance + 1
WHERE id = 1;

COMMIT;

SHOW ENGINE INNODB STATUS;


     /*
 * Checkpoint Flush 실험
 *
 * 초기 상태:
 *
 * Log sequence number = 216368957
 * Log flushed up to   = 216368957
 * Pages flushed up to = 216366284
 * Last checkpoint at  = 216366268
 * Modified db pages   = 18
 *
 * innodb_max_dirty_pages_pct = 0 으로 설정해
 * Dirty Page flush를 적극적으로 유도했다.
 *
 * 결과:
 *
 * Innodb_buffer_pool_pages_dirty
 * 18 -> 0
 *
 * Pages flushed up to
 * 216366284 -> 216369059
 *
 * Last checkpoint at
 * 216366268 -> 216369008
 *
 * Modified db pages
 * 18 -> 0
 *
 * 의미:
 *
 * Dirty Page가 실제 데이터 파일로 flush되면서
 * Pages flushed up to가 앞으로 이동했다.
 *
 * Checkpoint도 함께 전진하면서
 * crash recovery 시 다시 적용해야 할
 * Redo 범위가 줄어든다.
 *
 * 핵심:
 *
 * Redo Log는 먼저 기록된다.
 * Dirty Page는 나중에 flush될 수 있다.
 * Checkpoint는 flush 진행 상태를 따라 전진한다.
 */

SHOW ENGINE INNODB STATUS;

SHOW VARIABLES LIKE 'innodb_max_dirty_pages_pct';
SHOW GLOBAL STATUS LIKE 'Innodb_buffer_pool_pages_dirty';

SET GLOBAL innodb_max_dirty_pages_pct = 0;


SHOW GLOBAL STATUS LIKE 'Innodb_buffer_pool_pages_dirty';

SHOW ENGINE INNODB STATUS;


SET GLOBAL innodb_max_dirty_pages_pct = 99.999;

SHOW VARIABLES LIKE 'innodb_max_dirty_pages_pct';