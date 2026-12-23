# 공통코드 (CodeService, `@codes`)

**상태**: active
**마지막 업데이트**: 2026-12-22
**관련 페이지**: [form.md](form.md), [../roadmap.md](../roadmap.md)

## 요약
select·radio·checkbox 의 선택지와 "코드값 → 이름" 변환을 한곳에서 관리한다. 템플릿에서는 빈 이름 `@codes` 로,
Java 에서는 `CodeService` 주입으로 쓴다. 지금은 코드에 고정된 목록이며, 공통코드 테이블로 옮기는 것이 다음 단계다 (roadmap).

## 빠른 시작

```html
<!-- 폼 컴포넌트: 그룹 이름만 -->
<div th:replace="~{fragments/form :: selectBox(field='region', label='지역', codeGroup='REGION')}"></div>

<!-- 상세/목록에서 이름 표시 -->
<td th:text="${@codes.label('REGION', member.region)}">서울</td>

<!-- 직접 반복 -->
<option th:each="c : ${@codes.get('GENDER')}" th:value="${c.value}" th:text="${c.label}"></option>
```

```java
// 서버 측 값 검증 (화면 조작 방지)
if (!codes.contains("REGION", form.getRegion())) {
    bindingResult.rejectValue("region", "code.invalid", "올바른 값을 선택하세요.");
}
```

## API

| 메서드 | 반환 | 설명 |
|---|---|---|
| `get(group)` | `List<CodeItem>` | 그룹의 선택지 (정렬 순서 유지). **없는 그룹이면 IllegalArgumentException** — 오타를 바로 발견하기 위함 |
| `contains(group, value)` | boolean | 값이 그룹에 있는지. null 이면 false |
| `label(group, value)` | String | 코드값 → 이름. 없으면 코드값 그대로 |

`CodeItem(String value, String label)` — record.

## 등록된 그룹

| 그룹 | 값 → 이름 |
|---|---|
| `REGION` | SEOUL 서울, BUSAN 부산, DAEGU 대구, INCHEON 인천, GWANGJU 광주, ETC 기타 |
| `GENDER` | M 남성, F 여성, N 선택 안 함 |
| `INTEREST` | JAVA Java, SPRING Spring, DB 데이터베이스, FRONT 프런트엔드, INFRA 인프라 |

## 값 검증
select·radio·checkbox 값은 브라우저 개발자 도구로 바꿀 수 있다. 저장 전에 반드시 `contains` 로 확인한다.
견본 구현: `SampleFormController#rejectUnknownCode` — 다른 오류가 없는 필드만 검사해서 메시지가 겹치지 않게 한다.
실측: `region=MARS`, `interests=HACK` → "올바른 값을 선택하세요." (`raw/research/2026-12-22-verification.md`)

## 주의
- th:replace 파라미터에 `${@codes.get(...)}` 를 쓰지 않는다 (Thymeleaf 3.1 제한식 오류). `codeGroup='...'` 사용. ([ISSUE-005](../issues/resolved/ISSUE-005.md))
- 코드값을 화면 문구로 직접 쓰지 않는다. 항상 `label()` 로 변환.

## 확장 방법
- 그룹 추가: `CodeService` 생성자에 `groups.put("그룹", List.of(new CodeItem("값", "이름"), ...))`. 이 문서 표에 추가.
- DB 로 전환: 공통코드 테이블(그룹·코드·이름·정렬순서·사용여부)을 만들고 `get()` 이 캐시에서 읽도록 바꾼다.
  메서드 시그니처를 유지하면 화면·컨트롤러는 그대로다.

## 구현 위치 / 테스트
- `src/main/java/com/example/board/common/code/{CodeService,CodeItem}.java` (빈 이름 `codes`, Root 컨텍스트)
- 테스트: `FormMetadataTest#공통코드`
