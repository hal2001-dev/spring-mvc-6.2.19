# spring-mvc.6.2.19 — Project Wiki Schema & Operations

이 파일은 LLM 이 본 프로젝트 위키를 어떻게 구축·유지할지 정의합니다.
**모든 세션 시작 시 이 파일을 먼저 읽고, `wiki/index.md` 와 `wiki/log.md` 최근 항목을 확인하세요.**

> Inspired by [karpathy's LLM Wiki pattern](https://gist.github.com/karpathy/442a6bf555914893e9891c11519de94f)
> — 3-layer 구조: **raw/** (immutable) / **wiki/** (LLM 관리) / **CLAUDE.md** (schema).
> 형식은 형제 프로젝트(apt-map, cains-note …)의 `project-wiki/` 와 동일 → `wiki/related-projects.md`.

프로젝트: **spring-mvc.6.2.19** — Spring Boot 없이 **순수 Spring MVC 6.2.19 + Java Config** 로 만든
게시판 샘플 겸 **공통 컴포넌트 표준안**. 개발자가 새 화면을 만들 때 그대로 가져다 쓰는 것이 목적이다.
(공통 폼 컴포넌트, 공통코드, 예외 처리, 로그인 인터셉터, 배치 모니터링, 접속 모니터링)

---

## 디렉토리 구조

```
project-wiki/
├── CLAUDE.md                       ← 이 파일 (스키마)
├── raw/                            ← 원본 (절대 수정 금지)
│   ├── requirements/               ← 사용자 요구 원문
│   ├── research/                   ← 실측·검증 기록 (curl/DB 결과, 프레임워크 동작 확인)
│   ├── meetings/  issues/  reviews/
└── wiki/
    ├── index.md                    ← 전체 페이지 카탈로그 (항상 최신 유지)
    ├── log.md                      ← 작업 이력 (append-only, 최신이 위)
    ├── overview.md  roadmap.md  changelog.md
    ├── glossary.md  references.md  related-projects.md
    ├── architecture/{stack,code-map,decisions,request-flow}.md
    ├── components/                 ← ★ 개발자 참조: 공통 컴포넌트 사용법
    │   ├── README.md               ← 컴포넌트 목록·선택 가이드
    │   ├── form.md  common-code.md  exception.md  login-interceptor.md
    │   ├── batch-job.md  access-log.md  paging.md  grid.md  ui.md
    │   ├── page-script.md  security.md  i18n.md
    │   ├── mybatis.md  system-info.md  config-encryption.md  service-url.md
    ├── features/requirements.md    ← FR ↔ 구현 위치 ↔ 검증 추적표
    ├── data/schema.md
    ├── api/endpoints.md
    ├── testing/strategy.md
    ├── config/files.md             ← context.properties 키
    ├── deployment/{ports,runbook}.md
    ├── onboarding/{setup,new-screen}.md   ← new-screen: 새 화면 만들기 따라하기
    ├── troubleshooting/common.md
    ├── meetings/  reviews/
    └── issues/{open,resolved}/
```

---

## 페이지 공통 형식

```markdown
# 페이지 제목

**상태**: [active|draft|deprecated]
**마지막 업데이트**: YYYY-MM-DD
**관련 페이지**: `다른 페이지 링크`

## 요약
(2~3줄 핵심 설명)

## 본문
...

## 출처
- raw/requirements/2026-12-22-user-requests.md
```

### 컴포넌트 페이지 형식 (`wiki/components/*.md`)
개발자가 복사해서 쓰는 문서다. 아래 순서를 지킨다.
1. **요약** — 무엇을 해결하는가, 언제 쓰는가
2. **빠른 시작** — 가장 흔한 사용 예 (복사해서 바로 동작하는 코드)
3. **API / 파라미터 표** — 이름·타입·기본값·설명
4. **동작 규칙** — 자동으로 해 주는 것, 하지 않는 것
5. **주의 (하지 말 것)** — 실제로 겪은 함정. 관련 ISSUE·troubleshooting 링크
6. **확장 방법** — 새 항목 추가 절차
7. **구현 위치 / 테스트** — 파일 경로, 테스트 클래스

## 이슈 / ADR 형식
형제 프로젝트와 동일 (`ISSUE-NNN`: 증상/원인 분석/해결 방법/재발 방지,
`ADR-NNN`: 배경/선택지/결정/결과).

---

## Operations

### 1. Ingest (새 정보 추가)
1. 원본을 `raw/` 적절한 폴더에 저장 (실측은 `raw/research/YYYY-MM-DD-*.md`)
2. 관련 wiki 페이지 업데이트 또는 신규 생성
3. `wiki/index.md` 갱신
4. `wiki/log.md` 에 항목 추가:
   ```
   ## [YYYY-MM-DD] ingest | 제목
   - 영향받은 페이지: xxx.md, yyy.md
   - 주요 변경: 한 줄 요약
   ```
5. `wiki/overview.md` 진행 상황 업데이트

### 2. Query
`wiki/index.md` 먼저 → 관련 페이지 → 답변 + 출처. 새 인사이트면 페이지로 저장 제안.

### 3. 구현 기록 (구현과 동시에 수행)
기능 하나를 구현·변경할 때마다 같은 작업 단위 안에서:
1. `features/requirements.md` 해당 FR 행의 **상태·구현 위치·검증** 갱신
2. **공통 컴포넌트를 바꿨으면 `components/*.md` 필수** — 파라미터 표·예제가 실제 코드와 같아야 한다
3. 스키마 변경 → `data/schema.md` + `changelog.md`, URL 추가 → `api/endpoints.md`
4. 설정 키 추가 → `config/files.md` + `src/main/resources/context.properties` 주석
5. 설계를 바꿨으면 `architecture/decisions.md` ADR 추가
6. `log.md` 항목 추가 (무엇을 왜 했고 무엇이 실패했는지, 검증 결과 포함)

### 4. Issue 등록 / 해결
- 등록: `raw/issues/` → `wiki/issues/open/ISSUE-NNN.md` → 반복 가능하면 `troubleshooting/common.md`
- 해결: `open/` → `resolved/` 이동 + 재발 방지 (컴포넌트 문서 "주의" 절에도 반영)

### 5. Lint — `"wiki lint 해줘"`
- [ ] overview.md 진행 상황 / roadmap 상태가 최신인가
- [ ] components/*.md 의 파라미터·예제가 실제 코드와 일치하는가
      (`fragments/form.html` 의 th:fragment 이름·파라미터, `ErrorCode` 목록, `CodeService` 그룹)
- [ ] features/requirements.md 의 구현 위치가 실제 파일과 일치하는가
- [ ] data/schema.md 가 `src/main/resources/db/schema.sql` 과 일치하는가
- [ ] config/files.md 키가 `context.properties` 와 일치하는가
- [ ] 상위 PORTS.md 의 spring-mvc.6.2.19 행과 deployment/ports.md 가 일치하는가
- [ ] 바인딩: 8007·5439 가 `0.0.0.0` 으로 열려 있지 않은가 (`lsof -iTCP:8007 -sTCP:LISTEN -P -n`)
- [ ] `mvn test` 통과 수가 testing/strategy.md 와 일치하는가
- [ ] 끊어진 링크 / 고아 페이지는 없는가 (wiki-viewer 에서 빨간 링크 확인)
- [ ] glossary.md 에 없는 새 용어가 본문에 등장하지 않는가

---

## 도메인 특화 규칙

### 공통 컴포넌트 변경 시
- 컴포넌트는 여러 화면이 공유한다. 파라미터 이름을 바꾸거나 없애면 **모든 호출부를 함께 수정**하고
  `components/*.md` 와 `changelog.md` 에 "호환성 깨짐" 으로 남긴다.
- Thymeleaf 조각 이름은 HTML 태그 이름(input, select, textarea …)으로 짓지 않는다 (ISSUE-004).
- 그리드 XML 속성을 추가하면 `grid.xsd` → `GridDefinitionLoader` → `GridService.GridMeta` → `board-grid.js` → `components/grid.md` 속성표 순으로 함께 고친다.
- `board-ui.js` · `board-grid.js` · `board-page.js` 를 고치면 `e2e/ui-e2e.mjs` 를 실행해 PASS 를 확인하고 결과를 log.md 에 남긴다 (단위 테스트로는 화면 JS 를 못 잡는다 — ISSUE-008).

### 보안
- 출력 escape(`th:text`)가 XSS 방어의 기본이다. `th:utext` 를 쓰려면 ADR 을 남긴다 (ADR-010).
- 오류 상세(`error.include-detail`)는 운영에서 false.
- 그리드 정렬 SQL 에는 `GridSort.column()`(XML 값)만 쓴다. 사용자 입력을 ORDER BY 에 이어 붙이지 않는다.
- URL 은 `{contextRoot}/actions/{서비스ID}/…` (서비스 = 화면, JSON 은 `/actions/{서비스ID}/api/…`). 컨트롤러 `@ServiceId` 필수 — 어기면 기동 실패. 화면 JS 주소는 `BoardUI.url()`. 권한은 `ServiceAuthorizer` 구현으로.
- MyBatis: 값은 `#{}` 만, `${}` 는 그리드 정렬 컬럼에만. Mapper 를 추가하면 `MapperXmlTest` 목록에도 추가. SQL DEBUG 로그(바인딩 값)는 운영 INFO.
- 비밀 설정은 `ENC(...)` 또는 환경 변수. 마스터 비밀번호·평문 비밀번호를 파일·위키·로그에 적지 않는다.
- 시스템 정보 화면에 항목을 추가할 때는 허용 목록 원칙 (환경 변수·시스템 속성 전체·JVM 인자 금지), 비밀 키는 이름에 password/secret/token/key.
- 화면 JS 는 `static/js/pages/*.js` (BoardPage) 로만 쓴다. 템플릿에 `onclick`·인라인 `<script>` 금지 (CSP). 문구는 messages 키 (ko·en 동시).
- 화면 JS 는 `textContent` 로 출력한다. `innerHTML` 은 BoardUI 팝업의 같은 사이트 서버 조각에만 쓴다.
- 데모 로그인(비밀번호 없음)은 샘플 전용. 실제 인증은 roadmap 참고.

### 다른 프로젝트 참조 규칙
- wiki-viewer 는 프로젝트 밖 상대경로(`../../other/…`)를 깨진 링크로 처리한다.
  다른 프로젝트 페이지는 **뷰어 딥링크** `http://localhost:3003/?project=<p>&path=<path>` +
  **파일 경로**(백틱) 를 함께 적는다. 목록은 `wiki/related-projects.md` 한 곳에서 관리.
- 포트는 상위 `~/workspace/projects/personal/PORTS.md` 가 단일 진실 공급원. 변경 시 그 파일 먼저.

---

## 진행 상태 레이블

`todo` · `in-progress` · `done` · `blocked` · `experimental` · `deprecated` · `needs-review`

## 세션 시작 루틴
1. 이 파일 읽기 → 2. `wiki/log.md` 최근 5개 → 3. `wiki/issues/open/` →
4. `wiki/overview.md` 현재 상태 → 5. 사용자에게 브리핑 후 작업 시작
