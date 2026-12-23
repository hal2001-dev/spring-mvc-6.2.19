# Ports

**상태**: active
**마지막 업데이트**: 2026-12-22
**관련 페이지**: [runbook.md](runbook.md), [../related-projects.md](../related-projects.md), ADR-004

## 요약
상위 `~/workspace/projects/personal/PORTS.md` 에 2026-12-22 배정. 화면과 API 가 같은 서버라 API 대역 하나만 쓴다.

| 서비스 | 포트 | 바인딩 | 비고 |
|---|---|---|---|
| 앱 (Jetty, 화면 + `/api`) | 8007 | **127.0.0.1** | `pom.xml` jetty-ee10-maven-plugin `httpConnector` |
| PostgreSQL | 5439 | **127.0.0.1** | `docker-compose.yml`, 계정 board/board (로컬 고정값) |

## 확인
```sh
lsof -iTCP:8007 -sTCP:LISTEN -P -n    # 127.0.0.1:8007
docker ps --filter name=board-postgres --format '{{.Ports}}'   # 127.0.0.1:5439->5432/tcp
```
원격 접근이 필요하면 다른 프로젝트처럼 Tailscale IP 바인딩을 검토 (데모 로그인이라 LAN 개방 금지).
