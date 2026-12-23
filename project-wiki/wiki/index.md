# spring-mvc.6.2.19 위키

**상태**: active
**마지막 업데이트**: 2026-12-23

Spring MVC 6.2.19(Boot 없음) + JDK 17 + PostgreSQL 게시판 샘플. 공통 컴포넌트를 갖춘 **사내 웹 표준 틀**을 목표로 한다.
처음이면 → [onboarding/setup.md](onboarding/setup.md) → [components/README.md](components/README.md) → [onboarding/new-screen.md](onboarding/new-screen.md)

## 개요
- [overview.md](overview.md) — 무엇을, 왜, 현재 상태
- [features/requirements.md](features/requirements.md) — 요구 ↔ 구현 ↔ 검증
- [roadmap.md](roadmap.md) · [changelog.md](changelog.md) · [log.md](log.md)

## 컴포넌트 (개발자 참조)
| 문서 | 내용 |
|---|---|
| [components/README.md](components/README.md) | 목록·상황별 선택·공통 규칙 |
| [components/form.md](components/form.md) | 폼 입력 요소 (textField·selectBox·checkboxGroup …) |
| [components/common-code.md](components/common-code.md) | 공통코드 `@codes` |
| [components/grid.md](components/grid.md) | **그리드** — 서버 XML 컬럼 정의, 서버 정렬·페이징, 출력 변환 Class, 셀 수정, 라이브러리 비교 |
| [components/ui.md](components/ui.md) | **UI** — toast, alert/confirm, 레이어 팝업, ajax 로딩, 진행률, 트리 |
| [components/page-script.md](components/page-script.md) | **화면 스크립트 (XiperPage)** — 정의·생성·이벤트·액션 한 파일, 컴포넌트 여러 개·사용자 정의 컴포넌트·정의 여러 개 |
| [components/attachment.md](components/attachment.md) | **첨부 파일** — 순번·파일명·사이즈 표, 업로드·순서 변경·삭제·다운로드 |
| [components/autocomplete.md](components/autocomplete.md) | **자동완성** — 사용자 검색, 다른 검색 대상 추가, 보일 항목 지정 |
| [components/external.md](components/external.md) | **외부 연동** — HTTP API 호출, SFTP·FTP 파일 송수신 |
| [components/service-url.md](components/service-url.md) | **URL 규칙 · 서비스 ID · 권한** — `/actions/{서비스ID}/…`, `@ServiceId`, `ServiceAuthorizer`, `XiperUI.url` |
| [components/mybatis.md](components/mybatis.md) | **데이터 접근 (MyBatis)** — Mapper 규칙, 동적 SQL, `#{}`/`${}`, record 매핑, SQL 로그 |
| [components/system-info.md](components/system-info.md) | **시스템 정보 화면** — 서버 환경·설정·메시지 조회, 보여 주지 않는 것, 접근 제어 |
| [components/config-encryption.md](components/config-encryption.md) | **설정 암호화** — `ENC(...)`, 마스터 비밀번호, 암호화 도구 |
| [components/security.md](components/security.md) | **보안** — CSRF 토큰, CSP·보안 헤더, 세션 쿠키, JSON escape |
| [components/i18n.md](components/i18n.md) | **다국어** — messages 키 규칙, 템플릿·검증·오류·공통코드·그리드·JS 문구 |
| [components/exception.md](components/exception.md) | 업무 오류·사용자 메시지·JSON/화면 출력 |
| [components/login-interceptor.md](components/login-interceptor.md) | 로그인 체크·공개 화면 |
| [components/batch-job.md](components/batch-job.md) | `@BatchJob` 배치 모니터링 |
| [components/access-log.md](components/access-log.md) | 접속 로그·추적 ID |
| [components/paging.md](components/paging.md) | `PageResult` 페이징 |

## 구조
- [architecture/stack.md](architecture/stack.md) — 버전·의존성
- [architecture/request-flow.md](architecture/request-flow.md) — 요청이 지나는 순서
- [architecture/code-map.md](architecture/code-map.md) — 파일 ↔ 역할
- [architecture/decisions.md](architecture/decisions.md) — ADR-001 ~ 014

## 참조
- [api/endpoints.md](api/endpoints.md) · [data/schema.md](data/schema.md) · [config/files.md](config/files.md)
- [testing/strategy.md](testing/strategy.md) — 128 단위 테스트 + 브라우저 E2E 41항목
- [deployment/ports.md](deployment/ports.md) · [deployment/runbook.md](deployment/runbook.md)
- [onboarding/setup.md](onboarding/setup.md) · [onboarding/new-screen.md](onboarding/new-screen.md)
- [troubleshooting/common.md](troubleshooting/common.md)
- [glossary.md](glossary.md) · [references.md](references.md) · [related-projects.md](related-projects.md)

## 이슈
| ID | 제목 | 상태 |
|---|---|---|
| [ISSUE-001](issues/resolved/ISSUE-001.md) | 리다이렉트 URL 에 ;jsessionid | resolved |
| [ISSUE-002](issues/resolved/ISSUE-002.md) | Root 컨텍스트가 WebConfig 스캔 | resolved |
| [ISSUE-003](issues/resolved/ISSUE-003.md) | 서버 IP 가 가상 인터페이스 주소 | resolved |
| [ISSUE-004](issues/resolved/ISSUE-004.md) | 폼 조각 이름이 HTML 태그명과 충돌 | resolved |
| [ISSUE-005](issues/resolved/ISSUE-005.md) | Thymeleaf 3.1 제한식 | resolved |
| [ISSUE-006](issues/resolved/ISSUE-006.md) | CSRF·보안 헤더 없음 | resolved |
| [ISSUE-007](issues/resolved/ISSUE-007.md) | sort=title,asc 가 쉼표로 쪼개짐 | resolved |
| [ISSUE-008](issues/resolved/ISSUE-008.md) | 그리드 파라미터 미전송 (Tabulator ajaxRequestFunc) | resolved |
