# Endpoints

**상태**: active
**마지막 업데이트**: 2026-12-22
**관련 페이지**: [../components/exception.md](../components/exception.md), [../components/login-interceptor.md](../components/login-interceptor.md)

## 요약
**URL 규칙: `{contextRoot}/actions/{서비스ID}/…`** — 서비스 = 화면 하나, 그 화면의 JSON 은 `/actions/{서비스ID}/api/…` ([components/service-url.md](../components/service-url.md)).
서비스가 아닌 주소는 `/`, `/login`, `/logout`, `/api/csrf`, 정적 파일뿐. 모든 URL 은 `/login`·정적 파일을 빼고 로그인이 필요하다.

| 서비스 ID | 화면 | 주소 |
|---|---|---|
| `post` | 게시판 (목록·상세·글쓰기·수정) | `/actions/post/**`, JSON `/actions/post/api/posts/**` |
| `post-grid` | 게시글 그리드 | `/actions/post-grid`, JSON `/actions/post-grid/api/grids/posts/**` |
| `batch-monitor` | 배치 모니터링 | `/actions/batch-monitor` |
| `access-monitor` | 접속 모니터링 | `/actions/access-monitor` |
| `system-info` | 시스템 정보 (관리자) | `/actions/system-info` |
| `sample-form` | 폼 견본 | `/actions/sample-form` |
| `sample-ui` | UI 견본 (+ 팝업·트리·진행률 API) | `/actions/sample-ui/**` | 오류 형식은 [exception.md](../components/exception.md).

## 화면
| 메서드 | URL | 기능 |
|---|---|---|
| GET | `/` | → `/actions/post` |
| GET | `/actions/post?page=&keyword=` | 목록 (10건, 제목·내용 검색) |
| GET | `/actions/post/new` · POST `/actions/post` | 글쓰기 · 등록 (PRG) |
| GET | `/actions/post/{id}` | 상세 (조회수 +1) |
| GET | `/actions/post/{id}/edit` · PUT `/actions/post/{id}` | 수정 폼 · 수정 (form `_method=put`) |
| DELETE | `/actions/post/{id}` | 삭제 (form `_method=delete`) |
| GET/POST | `/login` (`?redirect=`) · POST `/logout` | 데모 로그인 · 로그아웃 |
| GET | `/actions/batch-monitor?job=&status=&page=` | 배치 모니터링 |
| GET | `/actions/access-monitor?hours=&userId=&clientIp=&uri=&traceId=&sessionId=&statusClass=&minDurationMs=&page=` | 접속 모니터링 |
| GET/POST | `/actions/sample-form` | 폼 컴포넌트 견본 |
| GET | `/actions/post-grid` | 그리드 견본 |
| GET | `/actions/sample-ui` | UI 컴포넌트 견본 |
| GET | `/actions/sample-ui/popup/posts?keyword=` | 레이어 팝업 조각 (HTML 일부) |

## JSON API (`PostApiController`)
| 메서드 | URL | 요청 | 응답 |
|---|---|---|---|
| GET | `/actions/post/api/posts?page=&keyword=` | | `{"content":[Post…],"page":1,"size":10,"totalCount":23}` |
| GET | `/actions/post/api/posts/{id}` | | Post (조회수 증가 없음) |
| POST | `/actions/post/api/posts` | `{"title","author","content"}` | 201 + `Location`, Post |
| PUT | `/actions/post/api/posts/{id}` | 같음 | Post |
| DELETE | `/actions/post/api/posts/{id}` | | 204 |

Post: `{"id":1,"title":"…","content":"…","author":"…","viewCount":0,"createdAt":"2026-12-22T10:00:00","updatedAt":"…"}`
오류 예: 404 `POST_NOT_FOUND`, 400 `INVALID_INPUT`(fieldErrors), 400 `POST_FORBIDDEN_WORD`, 401 `LOGIN_REQUIRED`, 405(+Allow).

```sh
# 로그인은 CSRF 토큰 필요 (components/security.md 의 curl 예)
curl -b c.txt -H 'Content-Type: application/json' -d '{"title":"t","author":"a","content":"c"}' localhost:8007/actions/post/api/posts
```

## 그리드 API (`GridApiController`) — [components/grid.md](../components/grid.md)
`{서비스ID}` = 그리드 XML 의 `service` 속성 (posts → `post-grid`). 다르면 404 `GRID_NOT_FOUND`.
| 메서드 | URL | 설명 |
|---|---|---|
| GET | `/actions/{서비스ID}/api/grids/{id}/meta` | XML 컬럼 정의 → JSON |
| GET | `/actions/{서비스ID}/api/grids/{id}/data?page=&size=&sort=field,dir&sort=…&검색조건…` | `{data, page, size, totalCount, totalPages, last_page, last_row}` |
| PATCH | `/actions/{서비스ID}/api/grids/{id}/rows/{key}` | `{"field": 값}` editable 컬럼만 → 수정 후 행 |

## 첨부 파일 API (`AttachmentApiController`) — [components/attachment.md](../components/attachment.md)
`{서비스ID}` 에 `AttachmentOwner` 구현이 있어야 한다 (지금은 `post`). 없으면 404.
| 메서드 | URL | 설명 |
|---|---|---|
| GET, POST | `/actions/{서비스ID}/api/files/{refId}` | 목록 · 업로드(multipart `file`) |
| PUT | `/actions/{서비스ID}/api/files/{refId}/order` | 순서 변경 `{"ids":[…]}` |
| GET, DELETE | `/actions/{서비스ID}/api/files/{refId}/{id}` | 다운로드 · 삭제 |

## 자동완성 API (`AutocompleteApiController`) — [components/autocomplete.md](../components/autocomplete.md)
| 메서드 | URL | 설명 |
|---|---|---|
| GET | `/actions/{서비스ID}/api/autocomplete/{대상}?q=&fields=&limit=` | 검색. 대상은 `AutocompleteSource` id (지금은 `users`) |

## UI 견본 API (`SampleUiController`) — [components/ui.md](../components/ui.md)
| 메서드 | URL | 설명 |
|---|---|---|
| GET | `/actions/sample-ui/api/tree?parentId=` | TreeNode 목록 (parentId 없으면 최상위) |
| POST | `/actions/sample-ui/api/tasks?fail=` | 데모 작업 시작 → `{id}` |
| GET | `/actions/sample-ui/api/tasks/{id}` | `{percent, status, message}` (본인 작업만) |
| GET | `/actions/sample-ui/api/slow?ms=` | 지정 시간 뒤 응답 (최대 3초, 로딩 확인용) |

## 보안 · 다국어
| 메서드 | URL | 설명 |
|---|---|---|
| GET | `/api/csrf` | 현재 세션 CSRF 토큰 `{headerName, parameterName, token}` (API 클라이언트용, [security](../components/security.md)) |
| (모든 화면) | `?lang=ko` / `?lang=en` | 언어 변경 + 쿠키 `lang` 1년 ([i18n](../components/i18n.md)) |

상태 변경 요청(POST·PUT·PATCH·DELETE)은 모두 `X-CSRF-TOKEN` 헤더 또는 `_csrf` 파라미터 필요 (없으면 403 `CSRF_INVALID`).

## 관리자
| 메서드 | URL | 설명 |
|---|---|---|
| GET | `/actions/system-info` (`#server` `#config` `#messages` `#codes` `#grids`) | 시스템 정보 (관리자, 읽기 전용). 비관리자 403, `sysinfo.enabled=false` 면 404 ([system-info](../components/system-info.md)) |
