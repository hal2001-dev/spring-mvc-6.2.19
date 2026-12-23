# DB Schema

**상태**: active
**마지막 업데이트**: 2026-12-22
**관련 페이지**: [../components/batch-job.md](../components/batch-job.md), [../components/access-log.md](../components/access-log.md)

## 요약
PostgreSQL 16, DB/계정 `board`. 기동 시 `db/schema.sql`(CREATE … IF NOT EXISTS) → `db/data.sql`(post 가 비어 있을 때만 23건) 실행.
`db.init.enabled=false` 로 끌 수 있다. 마이그레이션 도구는 없음 — 컬럼 변경은 schema.sql 에 `ALTER … IF NOT EXISTS` 로 추가 (roadmap: Flyway).

## post
| 컬럼 | 타입 | 비고 |
|---|---|---|
| id | BIGSERIAL PK | |
| title | VARCHAR(200) NOT NULL | `PostForm @Size(max=200)` 와 일치 |
| content | TEXT NOT NULL | |
| author | VARCHAR(50) NOT NULL | |
| view_count | INTEGER DEFAULT 0 | 상세 조회마다 +1 |
| created_at, updated_at | TIMESTAMP DEFAULT now() | |
인덱스: `idx_post_created_at (created_at DESC)`

## batch_execution
| 컬럼 | 타입 | 비고 |
|---|---|---|
| id | BIGSERIAL PK | |
| job_name / description | VARCHAR(100) / VARCHAR(200) | `@BatchJob` |
| server_name, server_ip, process_id, thread_name | | 실행 위치 |
| status | VARCHAR(20) | RUNNING / SUCCESS / FAILED / ABORTED |
| start_time, end_time, duration_ms | TIMESTAMP, TIMESTAMP, BIGINT | |
| result_message | VARCHAR(500) | 반환값 |
| error_message / error_stack | VARCHAR(1000) / TEXT | cause 체인 / 스택 8000자 |
인덱스: `(job_name, start_time DESC)`, `(start_time DESC)`, `(status)`

## access_log
| 컬럼 | 타입 | 비고 |
|---|---|---|
| id | BIGSERIAL PK | |
| trace_id | VARCHAR(16) | 12자리 |
| session_id, user_id | VARCHAR(100), VARCHAR(50) | |
| client_ip, user_agent | VARCHAR(45), VARCHAR(300) | |
| server_name, server_ip, server_port | | |
| method, uri, query_string, handler_pattern`, `service_id` (서비스 ID, /actions/{서비스ID}/… 가 아니면 NULL — 2026-12-22 `ALTER … ADD COLUMN IF NOT EXISTS`), `handler_pattern | VARCHAR(10/500/1000/200) | handler_pattern 예 `/actions/post/{id}` |
| status, duration_ms | INTEGER, BIGINT | |
| start_time, end_time | TIMESTAMP | ms 정밀도 |
| error_code | VARCHAR(50) | GlobalExceptionResolver 가 처리한 코드 |
인덱스: `(start_time DESC)`, `(user_id, start_time DESC)`, `(client_ip, start_time DESC)`, `(session_id)`

## 보관
`batch-history-cleanup`(03:00), `access-log-cleanup`(03:10) 배치가 30일 이전 행 삭제.

## 출처
- `src/main/resources/db/schema.sql`, `db/data.sql`
