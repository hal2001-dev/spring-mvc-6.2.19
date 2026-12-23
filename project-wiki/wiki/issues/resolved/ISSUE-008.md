# ISSUE-008: 그리드 정렬·페이지·검색 파라미터가 서버로 전송되지 않음

**상태**: resolved · **등록/해결**: 2026-12-22

## 증상
헤더 정렬·페이지 버튼·검색을 해도 요청이 항상 `GET /api/grids/posts/data` (파라미터 없음) → 1페이지 기본 정렬만 보임.
단위 테스트·curl 검증은 모두 통과 (서버는 정상) — **브라우저 E2E 에서 발견**.
## 원인 분석
Tabulator 6 은 `ajaxRequestFunc` 를 직접 지정하면 기본 로더를 쓰지 않으므로 `ajaxURLGenerator` 도 호출되지 않는다.
`ajaxRequestFunc(url, config, params)` 의 url 은 파라미터 없는 원래 주소.
## 해결 방법
`board-grid.js` 에서 `ajaxURLGenerator` 를 없애고 `ajaxRequestFunc` 안에서 `params.page/size/sort` + 검색 폼 값으로 주소 조립.
## 재발 방지
`e2e/ui-e2e.mjs` 가 요청 URL 의 `sort=`, `page=2`, `keyword=` 를 검사. 화면 JS 변경 후에는 E2E 실행.
