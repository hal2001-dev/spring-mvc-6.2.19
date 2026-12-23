# Glossary

**상태**: active
**마지막 업데이트**: 2026-12-23

| 용어 | 뜻 |
|---|---|
| Root / Servlet 컨텍스트 | Spring 컨텍스트 2단. Root = 서비스·저장소·배치, Servlet = MVC(컨트롤러·뷰). Servlet 이 Root 를 부모로 본다 |
| Java Config | XML 대신 `@Configuration` 클래스로 빈 설정 |
| PRG | Post-Redirect-Get. 등록·수정 후 redirect 해서 새로고침 중복 제출 방지 |
| 조각 (fragment) | Thymeleaf 재사용 마크업 단위. `th:fragment` 정의, `th:replace` 로 삽입 |
| 폼 컴포넌트 | `fragments/form.html` 의 입력 요소 조각 (textField, selectBox …) |
| 공통코드 | 그룹별 코드값·이름 목록 (REGION, GENDER …). `CodeService` / `@codes` |
| FormMetadata | 폼 클래스 검증 어노테이션을 읽어 required·maxlength 를 만드는 빈 (`@formMeta`) |
| 제한식 (restricted expression) | Thymeleaf 3.1 이 조각 삽입식 등에서 빈·param·static 접근을 막는 평가 모드 |
| ErrorCode | 오류 코드·HTTP 상태·사용자 메시지 enum |
| 사용자 메시지 / detail | 화면에 보일 문장 / 로그·개발용 상세 (운영 응답에서는 숨김) |
| traceId (추적 ID) | 요청마다 만드는 12자리 ID. 서버 로그·오류 응답·접속 로그 공통 |
| MDC | SLF4J 스레드별 로그 컨텍스트. `%X{traceId}` |
| 접속 로그 | `access_log`. 요청 1건 = 1행 |
| 세션별 접속/종료 시간 | 같은 세션의 첫 요청 시작 / 마지막 요청 종료 |
| 핸들러 패턴 | 매핑된 URL 패턴 (`/actions/post/{id}`). URL 별 집계 키 |
| @BatchJob | 배치 모니터링 대상 표시 어노테이션 |
| ABORTED | 실행 중 서버가 종료되어 종료 기록이 없던 배치 (재기동 시 정리) |
| REQUIRES_NEW | 기존 트랜잭션과 별개의 새 트랜잭션. 배치 기록이 배치 롤백과 무관하게 남도록 |
| self-invocation | 같은 객체 안에서 `this.method()` 호출 → 프록시를 안 거쳐 AOP 미적용 |
| wantsJson | 요청을 JSON 으로 응답할지 판별하는 규칙 (`@RestController`, `/api/`, AJAX, Accept) |
| 오픈 리다이렉트 | 로그인 후 이동 주소로 외부 사이트를 넣는 공격. `safeRedirect` 로 차단 |
| CSRF | 다른 사이트가 사용자 브라우저로 요청을 위조하는 공격 (ISSUE-006) |
| 출력 escape | 화면에 쓸 때 `<` → `&lt;` 변환 (`th:text`). XSS 기본 방어 |
| CSP | Content-Security-Policy. 실행 가능한 스크립트 출처를 제한하는 응답 헤더. 이 프로젝트는 self + nonce |
| nonce | 요청마다 바뀌는 난수. 인라인 스크립트에 같은 값이 있어야 실행됨 |
| XiperPage | 화면 스크립트 틀. 정의·생성·이벤트·액션 ([page-script](components/page-script.md)) |
| 정의(영역) | `data-page` 가 붙은 요소와 그 `XiperPage.define` |
| 컴포넌트(XiperPage) | `data-component` 로 생성되는 부품. 기본 grid·tree·progress + 사용자 정의 |
| 메시지 키 | messages.properties 의 문구 이름 (`post.write`, `error.POST_NOT_FOUND`) |
| Mapper | MyBatis 의 SQL 호출 인터페이스 (`@Mapper`) + 같은 이름 XML ([mybatis](components/mybatis.md)) |
| `#{}` / `${}` | MyBatis 값 바인딩 / 문자열 치환. `${}` 는 서버가 정한 값에만 |
| ENC(...) | 암호화된 설정 값 ([config-encryption](components/config-encryption.md)) |
| 마스터 비밀번호 | 설정 암호화 키를 만드는 비밀번호. 환경 변수 `BOARD_CONFIG_KEY` |
| 허용 목록 | 보여 줄 항목만 골라 두는 방식 (시스템 정보 화면) |
| 서비스 ID | `/actions/{서비스ID}/…` 의 둘째 칸. 화면 하나 = 서비스 하나, 권한·로그 단위 ([service-url](components/service-url.md)) |
| ServiceAuthorizer | 서비스 권한 판단 인터페이스 (구현은 교체) |
