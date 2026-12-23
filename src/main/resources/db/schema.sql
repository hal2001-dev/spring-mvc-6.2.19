CREATE TABLE IF NOT EXISTS post (
    id          BIGSERIAL    PRIMARY KEY,
    title       VARCHAR(200) NOT NULL,
    content     TEXT         NOT NULL,
    author      VARCHAR(50)  NOT NULL,
    view_count  INTEGER      NOT NULL DEFAULT 0,
    created_at  TIMESTAMP    NOT NULL DEFAULT now(),
    updated_at  TIMESTAMP    NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_post_created_at ON post (created_at DESC);

-- 배치 실행 이력 (BatchMonitorAspect 가 기록)
CREATE TABLE IF NOT EXISTS batch_execution (
    id             BIGSERIAL     PRIMARY KEY,
    job_name       VARCHAR(100)  NOT NULL,
    description    VARCHAR(200),
    class_name     VARCHAR(255),             -- 패키지 포함
    method_name    VARCHAR(100),
    server_name    VARCHAR(100)  NOT NULL,
    server_ip      VARCHAR(45),
    process_id     BIGINT,
    thread_name    VARCHAR(100),
    status         VARCHAR(20)   NOT NULL,   -- RUNNING / SUCCESS / FAILED / ABORTED
    start_time     TIMESTAMP     NOT NULL,
    end_time       TIMESTAMP,
    duration_ms    BIGINT,
    result_message VARCHAR(500),
    error_message  VARCHAR(1000),
    error_stack    TEXT
);

-- 기존 DB 에 클래스·메서드 추가 (2026-12-23). 이전 기록은 NULL
ALTER TABLE batch_execution ADD COLUMN IF NOT EXISTS class_name VARCHAR(255);
ALTER TABLE batch_execution ADD COLUMN IF NOT EXISTS method_name VARCHAR(100);
CREATE INDEX IF NOT EXISTS idx_batch_execution_job_start ON batch_execution (job_name, start_time DESC);
CREATE INDEX IF NOT EXISTS idx_batch_execution_start ON batch_execution (start_time DESC);
CREATE INDEX IF NOT EXISTS idx_batch_execution_status ON batch_execution (status);

-- 사용자 접속(요청) 로그 (AccessLogFilter 가 기록)
CREATE TABLE IF NOT EXISTS access_log (
    id              BIGSERIAL     PRIMARY KEY,
    trace_id        VARCHAR(16)   NOT NULL,
    session_id      VARCHAR(100),
    user_id         VARCHAR(50),
    client_ip       VARCHAR(45)   NOT NULL,
    user_agent      VARCHAR(300),
    server_name     VARCHAR(100)  NOT NULL,
    server_ip       VARCHAR(45),
    server_port     INTEGER,
    method          VARCHAR(10)   NOT NULL,
    uri             VARCHAR(500)  NOT NULL,
    query_string    VARCHAR(1000),
    handler_pattern VARCHAR(200),
    service_id      VARCHAR(50),             -- /actions/{서비스ID}/… 의 서비스 ID (그 밖의 주소는 NULL)
    status          INTEGER       NOT NULL,
    duration_ms     BIGINT        NOT NULL,
    start_time      TIMESTAMP     NOT NULL,
    end_time        TIMESTAMP     NOT NULL,
    error_code      VARCHAR(50)
);

CREATE INDEX IF NOT EXISTS idx_access_log_start ON access_log (start_time DESC);
CREATE INDEX IF NOT EXISTS idx_access_log_user ON access_log (user_id, start_time DESC);
CREATE INDEX IF NOT EXISTS idx_access_log_client_ip ON access_log (client_ip, start_time DESC);
CREATE INDEX IF NOT EXISTS idx_access_log_session ON access_log (session_id);
-- 기존 DB 에 service_id 추가 (2026-12-22 URL 규칙 /actions/{서비스ID}). schema.sql 은 IF NOT EXISTS 방식이라 컬럼 추가는 ALTER 로
ALTER TABLE access_log ADD COLUMN IF NOT EXISTS service_id VARCHAR(50);
CREATE INDEX IF NOT EXISTS idx_access_log_service ON access_log (service_id, start_time DESC);

-- 첨부 파일 정보 (본문은 디스크 file.upload-dir). service_id + ref_id = 파일이 달린 대상 (예: post + 게시글 id)
CREATE TABLE IF NOT EXISTS attachment (
    id          BIGSERIAL    PRIMARY KEY,
    service_id  VARCHAR(50)  NOT NULL,
    ref_id      BIGINT       NOT NULL,
    file_name   VARCHAR(200) NOT NULL,
    file_size   BIGINT       NOT NULL,
    stored_path VARCHAR(200) NOT NULL,
    sort_order  INTEGER      NOT NULL,
    created_by  VARCHAR(50),
    created_at  TIMESTAMP    NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_attachment_ref ON attachment (service_id, ref_id, sort_order);

-- 사용자 (자동완성 검색 대상). 로그인과는 아직 연결되지 않음. user 는 예약어라 app_user
CREATE TABLE IF NOT EXISTS app_user (
    user_id       VARCHAR(50)  PRIMARY KEY,
    user_name     VARCHAR(50)  NOT NULL,
    dept_name     VARCHAR(100),
    position_name VARCHAR(50),
    email         VARCHAR(200),
    use_yn        CHAR(1)      DEFAULT 'Y' NOT NULL
);
