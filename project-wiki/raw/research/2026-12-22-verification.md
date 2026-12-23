# 실측·검증 기록 (2026-12-22)

실행 중인 서버(127.0.0.1:8007, Jetty 12.0.42) + PostgreSQL 16(127.0.0.1:5439)에 curl·psql 로 확인한 결과.

## 게시판 CRUD
- `/` → 302 `/posts`. 목록 23건·10건/페이지, 3페이지 3건. "게시글 2" 검색 5건, `%` 검색 0건(와일드카드 이스케이프).
- 등록 `<b>제목</b>` → 상세에서 `&lt;b&gt;` 로 escape. 조회수 상세 1회당 +1.
- PUT/DELETE(form `_method`) 302, 삭제 후 404, `/posts/abc` 400.
- **발견**: 리다이렉트 URL 에 `;jsessionid=` 가 붙음 → 세션 추적 COOKIE 전용으로 수정 (ISSUE-001).

## 배치 (cron 을 */15s, 5/10s 로 덮어써서 확인)
- post-statistics 8~27ms SUCCESS, external-sync-demo 855~1495ms, fail-rate 0.5 에서 FAILED 기록:
  `IllegalStateException: 주문 데이터 동기화 실패 ← ConnectException: Connection refused: partner-api.example.com:443`
- 스레드 batch-1~4 (풀 4), server_name `iminhoui-MacStudio.local`, pid 기록.
- 가짜 RUNNING 행 삽입 후 재기동 → `ABORTED`, end_time 채움, 경고 로그 1건.
- **발견**: server_ip 가 `192.168.158.0`(Docker/VM bridge107) → 기본 경로 IP 우선으로 수정 후 `192.168.0.71`(en1) (ISSUE-003).

## 예외 처리
- `/posts/9999` → 404 HTML, 사용자 메시지·POST_NOT_FOUND·12자리 traceId·detail 표시.
- form 등록 "광고" → 400, `'광고' 은(는) 게시글에 사용할 수 없는 단어입니다.`, "입력 화면으로 돌아가기".
- JSON: `/api/posts/9999` 404, 검증 실패 fieldErrors 2개, 금지어 400, PATCH 405 + `Allow: GET, PUT, DELETE`,
  `/api/nothing` 404 NOT_FOUND, `Accept: application/json` + `/posts/abc` → JSON 400.
- traceId `4ecc67b63332` 가 서버 로그(MDC)·access_log 양쪽에서 같은 요청으로 검색됨.

## 접속 로그
- 요청마다 start/end(ms 단위), duration, user_id, client_ip, server_ip:port, handler_pattern(`/posts/{id}`),
  status, error_code 기록. 로그아웃 요청도 user_id 유지.

## 로그인 인터셉터
- 미로그인: `/` `/posts?page=2` `/batch` → 302 `/login?redirect=...`, POST → redirect=/posts,
  `/api/posts` → 401 LOGIN_REQUIRED JSON, `/css/style.css` 200.
- 로그인 후 원래 주소(`/posts?page=2`)로 이동, `redirect=//evil.com` → `/posts`.

## XSS / JSON
- API 로 `<script>alert(1)</script><img src=x onerror=alert(2)>` 저장 → JSON 응답은 원문,
  `Content-Type: application/json`, **`X-Content-Type-Options` 없음**.
- 같은 글을 목록·상세에서 보면 모두 `&lt;script&gt;` escape. 오류 JSON detail 에 입력값이 그대로 반영됨.

## 공통 폼 컴포넌트
- **발견 1**: `~{fragments/form :: input(...)}` 가 th:fragment="input" 뿐 아니라 파일의 모든 `<input>` 요소를 선택 →
  radio 조각의 `opt.value` 가 null 로 평가되어 500 (ISSUE-004). 조각 이름을 textField 등으로 변경.
- **발견 2**: th:replace 파라미터의 `${@codes.get('REGION')}` → "Instantiation of new objects and access to static classes
  or parameters is forbidden in this context" (Thymeleaf 3.1 제한식). 같은 이유로 `${param.x}` 도 실패 (ISSUE-005).
  → `codeGroup='REGION'` 을 넘기고 조각 안에서 조회.
- 렌더링: `@NotBlank` → required + `*`, `@Size(max=20)` → maxlength=20, `@Min(1) @Max(150)` → min/max,
  checkbox 그룹은 `_interests` hidden 마커 생성, select 옵션 7개(빈 선택지 + 6).
- 빈 제출 → 오류 7개. 이메일 형식·숫자 칸 "abc"(typeMismatch → "숫자를 입력하세요.")·미래 날짜·조작된 코드값(MARS, HACK) 거부.
  정상 제출 → 값·선택 상태 유지, 결과 표시.
