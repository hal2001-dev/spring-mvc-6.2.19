# 설정 파일

**상태**: active
**마지막 업데이트**: 2026-12-23
**관련 페이지**: [../deployment/runbook.md](../deployment/runbook.md), ADR-012

## 요약
기본 설정 파일은 **`src/main/resources/context.properties`** (`RootConfig` 의 `@PropertySource`, UTF-8).
같은 키의 **시스템 속성**(`-Ddb.url=…`) → **환경 변수**(`DB_URL`, 점·하이픈 → 밑줄 대문자) → 파일 순으로 우선한다.

## context.properties

| 키 | 기본값 | 설명 | 사용처 |
|---|---|---|---|
| `db.url` | `jdbc:postgresql://127.0.0.1:5439/board` | DB 종류도 이 값으로 정해진다. Oracle: `jdbc:oracle:thin:@//호스트:1521/서비스명` + `-Poracle` 빌드 | RootConfig |
| `db.username` / `db.password` | board / board | 로컬 고정값 | RootConfig |
| `db.pool-size` | 10 | Hikari 최대 풀 | RootConfig |
| `db.init.enabled` | true | schema.sql·data.sql 실행 | RootConfig |
| `server.name` | (비움 → 호스트명) | 배치·접속 로그 서버 이름 | ServerInfo |
| `server.ip` | (비움 → 기본 경로 IP) | | ServerInfo |
| `batch.post-statistics.cron` | `0 */5 * * * *` | | PostStatisticsJob |
| `batch.external-sync.cron` | `30 */10 * * * *` | | ExternalSyncDemoJob |
| `batch.external-sync.fail-rate` | 0.3 | 데모 실패 확률 | ExternalSyncDemoJob |
| `batch.history-cleanup.cron` | `0 0 3 * * *` | | BatchHistoryCleanupJob |
| `batch.history.retention-days` | 30 | | BatchHistoryCleanupJob |
| `error.include-detail` | true | 오류 응답 detail. **운영 false** | WebConfig → GlobalExceptionResolver |
| `access-log.exclude-paths` | `/css/**,/js/**,/vendor/**,/favicon.ico` | | AccessLogFilter |
| `access-log.trust-forwarded-for` | false | 프록시 뒤에서만 true | AccessLogFilter |
| `access-log.retention-days` | 30 | | AccessLogCleanupJob |
| `batch.access-log-cleanup.cron` | `0 10 3 * * *` | | AccessLogCleanupJob |
| `grid.reload` | true | 요청마다 grids/*.xml 다시 읽기 (개발용). **운영 false** | GridRegistry |
| `sysinfo.enabled` | true | 시스템 정보 화면. false → 404. **실제 인증 전 운영 false** | AdminAccess |
| `admin.user-ids` | admin | 시스템 정보를 볼 사용자 ID (쉼표) | AdminAccess |
| `db.statement-timeout-seconds` | (30) | MyBatis 문장 타임아웃 (파일에 없으면 기본값) | RootConfig |
| `db.fetch-size` | (500) | MyBatis fetch size | RootConfig |

**값 암호화**: 어떤 키든 `ENC(v1:…)` 로 적을 수 있다. 마스터 비밀번호는 환경 변수 `BOARD_CONFIG_KEY` — [config-encryption.md](../components/config-encryption.md).
**조회**: 실제 적용 값·출처는 `/actions/system-info#config` (비밀 값은 가림) — [system-info.md](../components/system-info.md).

## 그 밖의 설정 파일
| 파일 | 내용 |
|---|---|
| `messages.properties` | 검증·바인딩 메시지 (typeMismatch) |
| `logback.xml` | 로그 패턴(`[%X{traceId:--}]`), `com.example.xiper` DEBUG, MyBatis SQL 로그 = Mapper 로거 (`AccessLogMapper` INFO). **운영 INFO** |
| `mapper/*.xml` | MyBatis SQL ([mybatis.md](../components/mybatis.md)) |
| `pom.xml` jetty 플러그인 | 127.0.0.1:8007, contextPath `/` |
| `docker-compose.yml` | postgres:16, 127.0.0.1:5439, 볼륨 board-pgdata |
| `grids/*.xml` (+ `grid.xsd`) | 그리드 컬럼 정의 ([components/grid.md](../components/grid.md)) |

## 첨부 파일 (`context.properties`)
| 키 | 기본 | 설명 |
|---|---|---|
| `file.upload-dir` | `data/files` | 저장 폴더. 상대 경로는 실행 위치 기준 |
| `file.max-count` | 10 | 대상 하나당 개수 |
| `file.max-size-mb` | 10 | 파일 하나 크기 (최대 50, 넘으면 기동 실패) |
| `file.allowed-extensions` | pdf, doc(x), xls(x), ppt(x), hwp(x), txt, csv, zip, 이미지 | 쉼표 구분 |

## 외부 연동 (`context.properties`)
`http.{이름}.*`, `sftp.{이름}.*`, `ftp.{이름}.*` — 키 목록은 [components/external.md](../components/external.md). 기본값은 없고 예시가 주석으로 있다.

## 운영 전 체크
- [ ] `file.upload-dir` 를 절대 경로로 (백업 대상에 포함)
- [ ] `error.include-detail=false`
- [ ] `grid.reload=false`
- [ ] `db.password` 를 환경 변수로 (`DB_PASSWORD`)
- [ ] `server.name` 을 서버별로 지정
- [ ] Thymeleaf 캐시 켜기 (`WebConfig#templateResolver` `setCacheable(true)`)
- [ ] logback DEBUG 끄기
