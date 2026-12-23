# ISSUE-007: 정렬 조건 하나(sort=title,asc)가 쉼표로 쪼개짐

**상태**: resolved · **등록/해결**: 2026-12-22

## 증상
`GET /api/grids/posts/data?sort=title,asc` → 400 `GRID_INVALID_SORT`, detail `sort field=asc`.
`sort=author,desc&sort=id,asc` (2개)는 정상.
## 원인 분석
`@RequestParam List<String> sort` 는 값이 하나일 때 Spring 의 String→Collection 변환이 **쉼표로 분리**해서 `["title","asc"]` 를 만든다.
값이 여러 개면 각각 원소가 되어 분리되지 않는다.
## 해결 방법
`GridApiController#data` 가 `@RequestParam MultiValueMap` 의 `sort` 원본 값을 그대로 사용.
## 재발 방지
`GridApiControllerTest#정렬_하나도_쉼표로_쪼개지지_않는다`. 쉼표가 들어가는 값을 List 로 받을 때 같은 함정 주의.
