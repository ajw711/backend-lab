/*
 * Crash Recovery
 *
 * 현재 상태:
 *
 * Log sequence number = 216369059
 * Log flushed up to   = 216369059
 * Pages flushed up to = 216369059
 * Last checkpoint at  = 216369008
 * Modified db pages   = 0
 *
 * 현재는 Dirty Page가 없고
 * Data Page도 최신 Redo 위치까지 flush된 상태다.
 *
 * Crash 발생 시:
 *
 * 1. Checkpoint 이후 Redo를 확인한다.
 * 2. COMMIT 완료된 변경 중
 *    Data Page에 반영되지 않은 변경을 Redo로 복구한다.
 * 3. COMMIT되지 않은 트랜잭션은 Undo를 이용해 rollback한다.
 *
 * 핵심:
 *
 * Redo
 * = 커밋된 변경을 복구
 *
 * Undo
 * = 미완료 트랜잭션을 취소
 *
 * Checkpoint
 * = 복구 시작 범위를 줄임
 */


SHOW ENGINE INNODB STATUS;
     
-- InnoDB
-- =====================================
-- 2026-11-09 09:38:41 0x483c INNODB MONITOR OUTPUT
-- =====================================
-- Per second averages calculated from the last 5 seconds
-- -----------------
-- BACKGROUND THREAD
-- -----------------
-- srv_master_thread loops: 0 srv_active, 192085 srv_idle
-- srv_master_thread log flush and writes: 192082
-- ----------
-- SEMAPHORES
-- ----------
-- ------------------------
-- LATEST DETECTED DEADLOCK
-- ------------------------
-- 2026-11-05 10:52:59 0x80a8
-- *** (1) TRANSACTION:
-- TRANSACTION 3535, ACTIVE 0 sec starting index read
-- mysql tables in use 1, locked 1
-- LOCK WAIT 3 lock struct(s), heap size 1120, 2 row lock(s)
-- MariaDB thread id 66, OS thread handle 32936, query id 531 localhost 127.0.0.1 root Statistics
-- select da1_0.id,da1_0.balance from deadlock_account da1_0 where da1_0.id=2 for update
--     *** WAITING FOR THIS LOCK TO BE GRANTED:
-- RECORD LOCKS space id 428 page no 3 n bits 320 index PRIMARY of table `backend_lab`.`deadlock_account` trx id 3535 lock_mode X locks rec but not gap waiting
-- Record lock, heap no 3 PHYSICAL RECORD: n_fields 4; compact format; info bits 0
--  0: len 8; hex 8000000000000002; asc         ;;
-- 1: len 6; hex 000000000dcc; asc       ;;
-- 2: len 7; hex 6b000000310136; asc k   1 6;;
-- 3: len 4; hex 80000384; asc     ;;
--
-- *** CONFLICTING WITH:
-- RECORD LOCKS space id 428 page no 3 n bits 320 index PRIMARY of table `backend_lab`.`deadlock_account` trx id 3536 lock_mode X locks rec but not gap
-- Record lock, heap no 3 PHYSICAL RECORD: n_fields 4; compact format; info bits 0
--  0: len 8; hex 8000000000000002; asc         ;;
-- 1: len 6; hex 000000000dcc; asc       ;;
-- 2: len 7; hex 6b000000310136; asc k   1 6;;
-- 3: len 4; hex 80000384; asc     ;;
--
--
-- *** (2) TRANSACTION:
-- TRANSACTION 3536, ACTIVE 0 sec starting index read
-- mysql tables in use 1, locked 1
-- LOCK WAIT 3 lock struct(s), heap size 1120, 2 row lock(s)
-- MariaDB thread id 65, OS thread handle 35856, query id 530 localhost 127.0.0.1 root Statistics
-- select da1_0.id,da1_0.balance from deadlock_account da1_0 where da1_0.id=1 for update
--     *** WAITING FOR THIS LOCK TO BE GRANTED:
-- RECORD LOCKS space id 428 page no 3 n bits 320 index PRIMARY of table `backend_lab`.`deadlock_account` trx id 3536 lock_mode X locks rec but not gap waiting
-- Record lock, heap no 2 PHYSICAL RECORD: n_fields 4; compact format; info bits 0
--  0: len 8; hex 8000000000000001; asc         ;;
-- 1: len 6; hex 000000000dcc; asc       ;;
-- 2: len 7; hex 6b000000310110; asc k   1  ;;
-- 3: len 4; hex 800002bc; asc     ;;
--
-- *** CONFLICTING WITH:
-- RECORD LOCKS space id 428 page no 3 n bits 320 index PRIMARY of table `backend_lab`.`deadlock_account` trx id 3535 lock_mode X locks rec but not gap
-- Record lock, heap no 2 PHYSICAL RECORD: n_fields 4; compact format; info bits 0
--  0: len 8; hex 8000000000000001; asc         ;;
-- 1: len 6; hex 000000000dcc; asc       ;;
-- 2: len 7; hex 6b000000310110; asc k   1  ;;
-- 3: len 4; hex 800002bc; asc     ;;
--
-- *** WE ROLL BACK TRANSACTION (1)
-- ------------
-- TRANSACTIONS
-- ------------
-- Trx id counter 3581
-- Purge done for trx's n:o < 3581 undo n:o < 0 state: running but idle
-- History list length 0
-- LIST OF TRANSACTIONS FOR EACH SESSION:
-- ---TRANSACTION (00000223FF011580), not started
-- 0 lock struct(s), heap size 1120, 0 row lock(s)
-- ---TRANSACTION (00000223FF010B00), not started
-- 0 lock struct(s), heap size 1120, 0 row lock(s)
-- --------
-- FILE I/O
-- --------
-- Pending flushes (fsync): 0
-- 8131 OS file reads, 132 OS file writes, 192 OS fsyncs
-- 0.00 reads/s, 0 avg bytes/read, 0.00 writes/s, 0.00 fsyncs/s
-- ---
-- LOG
-- ---
-- Log sequence number 216369059
-- Log flushed up to   216369059
-- Pages flushed up to 216369059
-- Last checkpoint at  216369008
-- ----------------------
-- BUFFER POOL AND MEMORY
-- ----------------------
-- Total large memory allocated 569376768
-- Dictionary memory allocated 3582456
-- Buffer pool size   32384
-- Free buffers       24117
-- Database pages     8267
-- Old database pages 3032
-- Modified db pages  0
-- Percent of dirty pages(LRU & free pages): 0.000
-- Max dirty pages percent: 99.999
-- Pending reads 0
-- Pending writes: LRU 0, flush list 0
-- Pages made young 128, not young 0
-- 0.00 youngs/s, 0.00 non-youngs/s
-- Pages read 8112, created 161, written 130
-- 0.00 reads/s, 0.00 creates/s, 0.00 writes/s
-- No buffer pool page gets since the last printout
-- Pages read ahead 0.00/s, evicted without access 0.00/s, Random read ahead 0.00/s
-- LRU len: 8267, unzip_LRU len: 0
-- I/O sum[0]:cur[0], unzip sum[0]:cur[0]
-- --------------
-- ROW OPERATIONS
-- --------------
-- 0 read views open inside InnoDB
-- state: sleeping
-- ----------------------------
-- END OF INNODB MONITOR OUTPUT
-- ============================
