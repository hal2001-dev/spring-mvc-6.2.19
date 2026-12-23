# ISSUE-004: 폼 조각 이름이 HTML 태그명과 충돌

**상태**: resolved · **등록/해결**: 2026-12-22

## 증상
`/samples/form` 500. 로그: `Exception evaluating SpringEL expression: "opt.value" (template: "fragments/form" - line 88)` — input 만 호출해도 radio 조각에서 오류.
## 원인 분석
Thymeleaf 조각 선택자 `~{fragments/form :: input(...)}` 의 `input` 은 마크업 선택자라 `th:fragment="input"` 과 함께 **파일 안의 모든 `<input>` 요소**를 선택한다.
radio/checkbox 조각 내부 `<input>` 이 반복문 밖에서 평가되어 `opt` 가 null. select·textarea 도 같은 위험.
## 해결 방법
조각 이름 변경: textField, textArea, selectBox, radioGroup, checkboxGroup, checkBox. 파일 머리 주석에 규칙 명시.
## 재발 방지
CLAUDE.md 도메인 규칙, [components/form.md](../../components/form.md) "주의" 1번.
