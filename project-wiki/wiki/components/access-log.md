# 접속 로그 · 추적 ID (AccessLogFilter)

**상태**: active
**마지막 업데이트**: 2026-12-23
**관련 페이지**: [exception.md](exception.md), [login-interceptor.md](login-interceptor.md), [../data/schema.md](../data/schema.md), [../architecture/decisions.md](../architecture/decisions.md) ADR-009

## 요약
모든 요청을 자동으로 `access_log` 에 기록한다 (개발자가 할 일 없음): **시작·종료 시간, 수행 시간, 서버 이름·IP·포트,
사용자 IP, 사용자 ID, 세션, 메서드·URL·쿼리, 핸들러 패턴, 상태 코드, 오류 코드, User-Agent, 추적 ID**.
화면: `/actions/access-monitor`.

## 추적 ID (traceId) 활용
요청마다 12자리 ID 를 만들어 세 곳에 같이 남긴다.

| 위치 | 보는 법 |
|---|---|
| 서버 로그 | `17:37:19.929 WARN [qtp-62] [4ecc67b63332] ...` — logback 패턴 `%X{traceId}` |
| 오류 화면 / 오류 JSON | "추적 ID" / `"traceId"` |
| 접속 로그 | `/actions/access-monitor?traceId=4ecc67b63332` |

사용자가 오류 화면의 추적 ID 를 알려 주면 → 접속 로그에서 요청(사용자·시간·URL)을, 서버 로그에서 같은 ID 의 SQL·오류를 찾는다.

코드에서 꺼내기: `request.getAttribute(RequestContext.TRACE_ID)` 또는 `MDC.get("traceId")`.
배치·비동기 스레드에는 없다 (요청 스레드 전용).

## 화면 `/actions/access-monitor`
- 기간: 1시간 / 6시간 / 1일 / 7일
- 요약: 요청 수, 사용자(ID) 수, IP 수, 세션 수, 평균·p95·최대 수행 시간, 4xx/5xx
- **사용자 접속(세션)별**: 접속 시간(첫 요청 시작) ~ 종료 시간(마지막 요청 종료), 요청 수, 수행 합계 — 클릭하면 그 세션의 요청만
- URL(핸들러 패턴)별 평균·최대 수행 시간, 오류 수 — 느린 순 10개
- 이력 검색: 사용자 ID, 사용자 IP, URL 포함, 추적 ID, 상태(2xx~5xx), 최소 ms, 30건/페이지. 1초 이상은 빨간색

## 동작 규칙
- 필터 순서: 인코딩 → HiddenHttpMethod → **접속 로그** (PUT/DELETE 를 실제 메서드로 기록)
- 저장은 **비동기** (스레드 2, 큐 1만 건). 큐가 차면 버리고 건수를 센다(화면 상단 경고) — DB 가 느려도 사용자 요청은 안 막힌다.
- 로그아웃처럼 처리 중 세션이 없어져도 시작 시점 사용자 ID 를 기록.
- 처리 중 예외가 필터 밖으로 나오면 상태 500 으로 기록.
- 세션별 "종료 시간"은 마지막 요청 시각이다 (세션 만료 시각이 아님). 로그인하면 세션 ID 가 바뀌므로 로그인 전/후가 다른 행으로 보인다.

## 설정 (`context.properties`)

| 키 | 기본값 | 설명 |
|---|---|---|
| `access-log.exclude-paths` | `/css/**,/favicon.ico` | 기록 제외 (Ant 패턴, 쉼표). `/js/**` 등 정적 경로 추가 시 함께 |
| `access-log.trust-forwarded-for` | false | true 면 `X-Forwarded-For` 첫 값을 사용자 IP 로. **프록시/LB 뒤에서만** (직접 노출 시 위조 가능) |
| `access-log.retention-days` | 30 | `access-log-cleanup` 배치 보관 기간 |
| `server.name` / `server.ip` | 자동 | 서버 구분. IP 자동 탐지는 기본 경로 우선 (ISSUE-003) |

## 주의
- 개인정보: 사용자 ID·IP·User-Agent 를 저장한다. 보관 기간과 열람 권한(지금은 로그인 사용자 누구나)을 운영 정책에 맞출 것.
- 비밀번호 등 민감 값이 **쿼리 문자열**에 오면 그대로 남는다 → 민감 값은 POST 본문으로 (본문은 기록하지 않음).

## 구현 위치 / 테스트
- `access/filter/AccessLogFilter.java`, `access/service/{AccessLogWriter,AccessMonitorService}.java`, `access/mapper/AccessLogMapper.java`, `access/domain/{AccessLog,AccessStats,AccessLogSearch}.java`
- 등록: `WebAppInitializer#getServletFilters` (`DelegatingFilterProxy("accessLogFilter")` → Root 컨텍스트 빈)
- `common/{RequestContext,ServerInfo}.java`, `access/controller/AccessMonitorController.java`, `templates/monitor/access.html`
- 테스트: `AccessLogFilterTest` 5개 (기록 항목·로그아웃·예외 500·제외 경로·X-Forwarded-For)

## 서비스 ID (2026-12-22)
`/actions/{서비스ID}/…` 요청은 `service_id` 컬럼에 서비스 ID 가 남는다 ([service-url.md](service-url.md)). 접속 모니터링 검색칸 "서비스 ID", 목록 "서비스" 열. 서비스별 사용량·오류 통계의 기준.
