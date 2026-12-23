# 처음 설정

**상태**: active
**마지막 업데이트**: 2026-12-22
**관련 페이지**: [new-screen.md](new-screen.md), [../deployment/runbook.md](../deployment/runbook.md)

## 필요한 것
- JDK 17 이상 (소스·바이트코드는 17. JDK 21/25 로 빌드해도 됨)
- Maven 3.9+
- Docker (PostgreSQL 16)

## 순서
```sh
cd ~/workspace/projects/personal/spring-mvc.6.2.19
docker compose up -d --wait
mvn test
mvn jetty:run
```
1. http://127.0.0.1:8007 → 로그인 화면 → 아무 ID (예: `hong`) 로 로그인
2. 게시판 → 글쓰기 / 수정 / 삭제, "광고" 를 넣어 업무 오류 화면 확인
3. 상단 메뉴: 배치 모니터링, 접속 모니터링, 폼 견본
4. 이 위키: wiki-viewer(3003) 실행 중이면 [열기](http://localhost:3003/?project=spring-mvc.6.2.19&path=wiki/index.md)

## 먼저 읽을 것
1. [components/README.md](../components/README.md) — 공통 컴포넌트 목록
2. [new-screen.md](new-screen.md) — 새 화면 만들기 따라하기
3. [architecture/request-flow.md](../architecture/request-flow.md) — 요청이 지나는 순서
