# ISSUE-005: th:replace 파라미터에서 빈 참조·param 금지 (Thymeleaf 3.1)

**상태**: resolved · **등록/해결**: 2026-12-22

## 증상
`options=${@codes.get('REGION')}`, `th:attrappend="novalidate=${param.novalidate != null} ? …"` → 500
`Instantiation of new objects and access to static classes or parameters is forbidden in this context`.
## 원인 분석
Thymeleaf 3.1 은 조각 삽입식(th:insert/replace)과 일부 속성 처리기에서 "제한 모드"로 식을 평가한다 (템플릿 주입 공격 방지): 객체 생성, static 접근, 요청 파라미터 접근 금지. 빈 참조도 걸림.
## 해결 방법
`codeGroup='REGION'` 문자열만 넘기고 조각 내부 `th:each` 에서 `@codes.get(codeGroup)` 조회. novalidate 토글은 JS 체크박스로.
## 재발 방지
[components/form.md](../../components/form.md) "주의" 2번, [common-code.md](../../components/common-code.md).
