# Runbook

**상태**: active
**마지막 업데이트**: 2026-12-23
**관련 페이지**: [ports.md](ports.md), [../config/files.md](../config/files.md), [../onboarding/setup.md](../onboarding/setup.md)

## 기동 / 종료
```sh
docker compose up -d --wait        # PostgreSQL
mvn jetty:run                      # http://127.0.0.1:8007  (Ctrl+C 종료, 실행 중 배치 최대 30초 대기)
```
- 템플릿(`.html`)은 캐시를 꺼 두어 `target/classes` 에 복사되면 바로 반영 (IDE 빌드 또는 `mvn resources:resources`). Java 변경은 재기동.
- 다른 프로세스가 8007 을 쓰고 있으면: `lsof -iTCP:8007 -sTCP:LISTEN -P -n` 으로 확인 후 **자기가 띄운 PID 만** 종료.

## 배치를 빨리 돌려 보기
```sh
mvn jetty:run "-Dbatch.post-statistics.cron=*/15 * * * * *" "-Dbatch.external-sync.cron=5/10 * * * * *" -Dbatch.external-sync.fail-rate=0.5
```

## 빌드 / 배포
```sh
mvn test             # 128 tests
mvn package          # target/board.war → Tomcat 10.1+ webapps/ROOT.war
```
Oracle 12c 용 WAR 는 `mvn package -Poracle` (드라이버 포함), 접속 정보는 `DB_URL`·`DB_USERNAME`·`DB_PASSWORD`.
WAR 배포 시 `context.properties` 값은 환경 변수(`DB_URL` 등)나 `-D` 로 덮어쓴다.

## DB
```sh
docker exec -it board-postgres psql -U board -d board
SELECT job_name, status, start_time, error_message FROM batch_execution ORDER BY id DESC LIMIT 10;
SELECT start_time, user_id, client_ip, method, uri, status, duration_ms FROM access_log ORDER BY id DESC LIMIT 20;
```
초기화(샘플 글 다시 넣기): `TRUNCATE post RESTART IDENTITY;` 후 재기동. 전체 삭제: `docker compose down -v`.

## 장애 조사 (사용자 "오류 났어요")
1. 오류 화면의 **추적 ID** 받기
2. `/actions/access-monitor?traceId=…&hours=168` → 사용자·시간·URL·상태·오류 코드
3. 서버 로그에서 `[추적ID]` 검색 → 같은 요청의 SQL·예외 스택
