# 폼 컴포넌트 (fragments/form.html)

**상태**: active
**마지막 업데이트**: 2026-12-22
**관련 페이지**: [common-code.md](common-code.md), [exception.md](exception.md), [../onboarding/new-screen.md](../onboarding/new-screen.md), [../troubleshooting/common.md](../troubleshooting/common.md)

## 요약
입력 요소를 화면마다 직접 쓰지 않고 Thymeleaf 조각(fragment)으로 호출한다. 라벨, 필수 표시(*), 값 바인딩,
선택 상태 유지, 오류 메시지·오류 스타일, 도움말, `aria-*` 속성이 모든 화면에서 똑같이 나온다.
**필수 여부·글자 수·숫자 범위는 폼 클래스의 Bean Validation 어노테이션에서 자동으로 읽는다** (`FormMetadata`).
견본 화면: `/actions/sample-form` (`templates/samples/form.html`).

## 빠른 시작

```java
// 1) 폼 클래스: 검증 규칙은 여기에만
public class MemberForm {
    @NotBlank(message = "이름을 입력하세요.")
    @Size(max = 20, message = "이름은 20자 이하로 입력하세요.")
    private String name;

    @NotBlank(message = "지역을 선택하세요.")
    private String region;

    @NotEmpty(message = "관심 분야를 하나 이상 선택하세요.")
    private List<String> interests = new ArrayList<>();   // checkbox 그룹은 List, 초기값 빈 목록

    @AssertTrue(message = "약관에 동의해야 합니다.")
    private boolean agree;                               // 단일 checkbox 는 boolean
    // getter/setter
}
```

```html
<!-- 2) 템플릿: form 에 th:object 필수 -->
<form th:object="${form}" th:action="@{/members}" method="post" class="form">
    <div th:replace="~{fragments/form :: globalErrors}"></div>

    <div th:replace="~{fragments/form :: textField(field='name', label='이름')}"></div>
    <div th:replace="~{fragments/form :: selectBox(field='region', label='지역', codeGroup='REGION')}"></div>
    <div th:replace="~{fragments/form :: checkboxGroup(field='interests', label='관심 분야', codeGroup='INTEREST')}"></div>
    <div th:replace="~{fragments/form :: checkBox(field='agree', label='약관 동의', text='이용 약관에 동의합니다.')}"></div>

    <div class="actions"><button type="submit" class="btn primary">저장</button></div>
</form>
```

```java
// 3) 컨트롤러: 실패하면 같은 화면을 다시 그린다 (값·오류가 자동으로 표시됨)
@PostMapping
public String save(@Valid @ModelAttribute("form") MemberForm form, BindingResult bindingResult) {
    if (bindingResult.hasErrors()) {
        return "members/form";
    }
    ...
    return "redirect:/members";   // 성공 시 PRG
}
```

결과 (`name` 필드):
```html
<div class="form-row">
  <label class="form-label" for="name"><span>이름</span><span class="req" title="필수">*</span></label>
  <input class="form-control" type="text" maxlength="20" aria-invalid="false" required="required" id="name" name="name" value="">
</div>
```

## 조각 목록과 파라미터

호출: `~{fragments/form :: 조각이름(파라미터=값, ...)}`. 파라미터는 **이름으로** 넘기고, 생략하면 null(기본값 적용).

### 모든 조각 공통

| 파라미터 | 필수 | 설명 |
|---|---|---|
| `field` | ✔ | 폼 객체의 필드명 (`th:object` 기준). 중첩 경로(`a.b`)는 미지원 |
| `label` | ✔ | 라벨 문구 |
| `help` | | 입력칸 아래 회색 도움말. `aria-describedby` 로 연결 |
| `required` | | `true`/`false` 로 강제. 생략하면 어노테이션으로 판단 |

### 조각별

| 조각 | 대상 필드 타입 | 추가 파라미터 | 비고 |
|---|---|---|---|
| `textField` | String, Integer, Long, LocalDate | `type`(text·email·number·date·password·tel, 기본 text), `placeholder`, `maxlength`, `readonly` | number 는 `@Min/@Max` → min/max, date 는 `@DateTimeFormat(iso = DATE)` 필요 |
| `textArea` | String | `rows`(기본 6), `placeholder`, `maxlength` | |
| `selectBox` | String | `codeGroup` 또는 `options`, `placeholder`(빈 선택지 문구, 기본 "선택하세요") | 빈 선택지 value="" |
| `radioGroup` | String | `codeGroup` 또는 `options` | `<fieldset>` + `<legend>` |
| `checkboxGroup` | `List<String>` | `codeGroup` 또는 `options` | 하나도 안 고르면 빈 목록 (hidden `_필드` 마커) |
| `checkBox` | boolean | `text`(체크박스 옆 문구, 기본 label) | 동의·수신 여부 |
| `globalErrors` | – | 없음 | 필드에 속하지 않는 오류(`bindingResult.reject(...)`) 표시 |

선택지: `codeGroup='REGION'`(공통코드 그룹 이름) 또는 `options=${목록}`(List&lt;CodeItem&gt;, 컨트롤러가 모델로 넘긴 것).
둘 다 주면 `options` 우선.

## 어노테이션 → 화면 속성 (FormMetadata)

| 폼 클래스 | 화면 |
|---|---|
| `@NotNull`, `@NotBlank`, `@NotEmpty`, `@AssertTrue` | `required` 속성 + 라벨 옆 빨간 `*` |
| `@Size(max = N)` | `maxlength="N"` |
| `@Min(N)` / `@Max(N)` | `min="N"` / `max="N"` (number) |
| `message = "..."` | 서버 검증 실패 시 오류 문구 |
| 형식 변환 실패(숫자 칸에 문자 등) | `messages.properties` 의 `typeMismatch.*` 문구 ("숫자를 입력하세요.") |

브라우저 검증(required 등)은 편의일 뿐이다. **서버 검증(`@Valid`)이 항상 기준**이고, 견본 화면의
"브라우저 검증 끄기" 체크로 서버 검증 결과를 확인할 수 있다.

## 동작 규칙
- 값 바인딩·선택 상태 유지: `th:field` 가 처리. 검증 실패로 화면을 다시 그리면 입력값·선택이 그대로 남는다.
- 오류: `#fields.hasErrors(field)` 면 행에 `has-error`, 입력칸에 `invalid` 클래스, `aria-invalid="true"`,
  오류 문구는 `{field}-error` id 로 `aria-describedby` 연결.
- id: input/select/textarea 는 필드명, radio/checkbox 는 `필드명1, 필드명2 …` (Thymeleaf 자동).
- 스타일: `static/css/style.css` 의 "공통 폼 컴포넌트" 절 (`.form`, `.form-row`, `.form-grid`(2열), `.form-control` …).
  두 칸씩 놓으려면 `<div class="form-grid">` 로 감싼다.

## 주의 (하지 말 것)
1. **조각 이름을 HTML 태그 이름(input, select, textarea, label …)으로 짓지 않는다.**
   `~{파일 :: input}` 은 th:fragment="input" 뿐 아니라 파일 안의 모든 `<input>` 요소를 선택해서 엉뚱한 조각이 같이 렌더링된다 → 500. ([ISSUE-004](../issues/resolved/ISSUE-004.md))
2. **th:replace 파라미터에 `@빈`·`param` 을 쓰지 않는다.** `options=${@codes.get('REGION')}` 은
   "access to static classes or parameters is forbidden" 오류 (Thymeleaf 3.1). `codeGroup='REGION'` 을 쓰거나
   컨트롤러에서 목록을 모델에 넣고 `options=${regions}`. ([ISSUE-005](../issues/resolved/ISSUE-005.md))
3. `th:object` 없는 form 안에서 호출하지 않는다 (`*{...}` 기준 객체가 없음). 로그인처럼 폼 객체가 없는 간단한 화면은
   `.form-row`/`.form-label`/`.form-control` 클래스만 써서 직접 마크업한다 (`templates/login.html`).
4. select·radio·checkbox 값은 화면에서 조작할 수 있다. **서버에서 공통코드에 있는 값인지 다시 확인**한다
   ([common-code.md](common-code.md#값-검증)).
5. checkbox 그룹 필드는 `new ArrayList<>()` 로 초기화한다 (null 이면 결과 처리에서 NPE).

## 확장 방법 (새 조각 추가)
1. `fragments/form.html` 에 `th:fragment="이름"` 추가. 이름은 태그명과 겹치지 않는 camelCase.
2. 맨 위 요소에 공통 `th:with` 를 그대로 복사:
   `target=*{#root}, req=${required ?: @formMeta.required(target, field)}, err=${#fields.hasErrors(field)}`
   (`*{#root}` = 현재 th:object 객체)
3. 라벨·도움말·오류 마크업은 기존 조각과 같은 클래스를 쓴다.
4. 파일 맨 위 주석의 파라미터 목록, 이 문서의 표, `samples/form.html` 견본에 함께 추가.

## 구현 위치 / 테스트
- `src/main/resources/templates/fragments/form.html` — 조각
- `src/main/java/com/example/board/common/form/FormMetadata.java` — 어노테이션 → 속성 (빈 이름 `formMeta`)
- `src/main/resources/messages.properties` — typeMismatch 문구 (`RootConfig#messageSource`)
- 사용 예: `templates/posts/form.html`(게시글), `templates/samples/form.html`(전 종류)
- 테스트: `FormMetadataTest` (필수·maxlength·min/max 판정). 렌더링은 실서버 확인 (`raw/research/2026-12-22-verification.md`)
