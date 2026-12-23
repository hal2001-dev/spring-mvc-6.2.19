# 새 화면 만들기 (따라하기)

**상태**: active
**마지막 업데이트**: 2026-12-23
**관련 페이지**: [../components/README.md](../components/README.md), [../components/form.md](../components/form.md), [../components/exception.md](../components/exception.md)

## 요약
"회원(member)" 목록·등록 화면을 예로, 공통 컴포넌트만 써서 새 기능을 추가하는 순서. 게시판(`post`) 코드가 완성된 예다.

새 업무는 `com.example.xiper.member` 아래에 `controller` / `service` / `mapper` / `domain` 을 만든다. 스캔 설정은 고치지 않아도 된다 ([code-map.md](../architecture/code-map.md)).

## 1. 테이블 — `db/schema.sql`
```sql
CREATE TABLE IF NOT EXISTS member (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(20) NOT NULL,
    region VARCHAR(20) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT now()
);
```
→ [data/schema.md](../data/schema.md) 에 표 추가.

## 2. 도메인·폼 — `member/domain/`
```java
public record Member(Long id, String name, String region, LocalDateTime createdAt) { }   // 조회용 (컬럼 자동 매핑)

public class MemberForm {                                                                 // 입력용 (검증 규칙은 여기만)
    @NotBlank(message = "이름을 입력하세요.") @Size(max = 20, message = "이름은 20자 이하로 입력하세요.")
    private String name;
    @NotBlank(message = "지역을 선택하세요.")
    private String region;
    // getter/setter
}
```

## 3. 오류 코드 — `common/exception/ErrorCode`
```java
MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "회원 정보를 찾을 수 없습니다."),
```

## 4. Mapper — `member/mapper/MemberMapper` + `resources/mapper/MemberMapper.xml` (MyBatis)
```java
@Mapper
public interface MemberMapper {
    Optional<Member> findById(@Param("id") long id);
    default long insert(MemberForm form) {
        GeneratedKey key = new GeneratedKey();
        insertRow(form, key);
        return key.getId();
    }
    int insertRow(@Param("form") MemberForm form, @Param("key") GeneratedKey key);
}
```
```xml
<mapper namespace="com.example.xiper.member.mapper.MemberMapper">
    <select id="findById" resultType="Member">
        SELECT id, name, region, created_at FROM member WHERE id = #{id}
    </select>
    <insert id="insertRow" useGeneratedKeys="true" keyProperty="key.id" keyColumn="id">
        INSERT INTO member (name, region) VALUES (#{form.name}, #{form.region})
    </insert>
</mapper>
```
목록·검색(`<where><if>`, LIKE 이스케이프 `SqlLike`)과 규칙(`#{}` 만, `@Param` 필수)은 [mybatis.md](../components/mybatis.md).
`MapperXmlTest` 의 Mapper 목록에 새 Mapper 를 추가하면 XML 누락을 빌드에서 잡는다.

## 5. 서비스 — 업무 규칙과 예외
```java
@Service
@Transactional(readOnly = true)
public class MemberService {
    private final MemberMapper repository;
    private final CodeService codes;
    // 생성자

    public Member get(long id) {
        return repository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND, "member id=" + id + " 없음"));
    }

    @Transactional
    public long create(MemberForm form) {
        if (!codes.contains("REGION", form.getRegion())) {          // 화면 조작 방지
            throw new BusinessException(ErrorCode.INVALID_INPUT, "올바른 지역을 선택하세요.", "region=" + form.getRegion());
        }
        return repository.insert(form);
    }
}
```

## 6. 컨트롤러 — 주소는 `/actions/{서비스ID}` ([service-url.md](../components/service-url.md)) — `member/controller/MemberController`
```java
@Controller
@ServiceId("member")
@RequestMapping("/actions/member")
public class MemberController {
    private final MemberService service;
    // 생성자

    @GetMapping("/new")
    public String createForm(Model model) {
        model.addAttribute("form", new MemberForm());
        return "members/form";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("form") MemberForm form, BindingResult bindingResult,
                         RedirectAttributes redirect) {
        if (bindingResult.hasErrors()) {
            return "members/form";                      // 값·오류 그대로 다시 표시
        }
        long id = service.create(form);                 // 업무 오류는 리졸버가 오류 화면으로
        redirect.addFlashAttribute("message", "등록되었습니다.");
        return "redirect:/actions/member/" + id;               // PRG
    }
}
```
로그인은 인터셉터가 이미 검사한다. 공개 화면이면 [login-interceptor.md](../components/login-interceptor.md#공개-화면-추가-로그인-없이-열기).

## 7. 템플릿 — `templates/members/form.html`
```html
<!DOCTYPE html>
<html lang="ko" xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{fragments/common :: head('회원 등록')}"></head>
<body>
<header th:replace="~{fragments/common :: header}"></header>
<main class="container">
    <h1>회원 등록</h1>
    <form th:object="${form}" th:action="@{/actions/member}" method="post" class="form">
        <div th:replace="~{fragments/form :: globalErrors}"></div>
        <div th:replace="~{fragments/form :: textField(field='name', label='이름')}"></div>
        <div th:replace="~{fragments/form :: selectBox(field='region', label='지역', codeGroup='REGION')}"></div>
        <div class="actions">
            <a th:href="@{/actions/member}" class="btn">취소</a>
            <button type="submit" class="btn primary">등록</button>
        </div>
    </form>
</main>
</body>
</html>
```

### 화면 JS 가 필요하면 — `static/js/pages/members-form.js`
템플릿 `<body data-page="members-form">` + body 끝 `<script th:src="@{/js/pages/members-form.js}"></script>`.
`onclick`·인라인 `<script>` 는 CSP 로 막힌다.
```js
XiperPage.define('members-form', {
    elements: { name: '[name=name]' },
    events: { 'click #btnCheckName': 'checkName' },
    actions: {
        async checkName() {
            const r = await XiperUI.ajax('GET', '/actions/member/api/members/exists?name=' + encodeURIComponent(this.el.name.value));
            XiperUI.toast(r.exists ? this.t('js.member.exists') : this.t('js.member.available'));
        }
    }
});
```
→ [components/page-script.md](../components/page-script.md)

## 8. JSON API 도 필요하면
`@RestController @RequestMapping("/actions/member/api/members")` 에서 같은 서비스를 호출하고 `@Valid @RequestBody MemberForm`.
오류는 자동으로 JSON. ([exception.md](../components/exception.md))

### 첨부 파일이 필요하면
`AttachmentOwner` 구현 하나 + 템플릿에 `fragments/attachment :: box` 한 줄 + 삭제 메서드에서 `deleteAll` ([attachment.md](../components/attachment.md)).

### 검색해서 고르는 입력칸이 필요하면
`data-component="autocomplete" data-source="users" data-columns="…"`. 다른 대상은 `AutocompleteSource` 구현 하나 ([autocomplete.md](../components/autocomplete.md)).

## 9. 테스트
- 컨트롤러: `MockMvcBuilders.standaloneSetup(new MemberController(service)).setHandlerExceptionResolvers(new GlobalExceptionResolver(mapper, true))`
  — `PostControllerTest` 를 복사해서 시작.
- 서비스: Mockito 로 저장소 mock — `PostServiceTest`.

## 10. 문서
- [features/requirements.md](../features/requirements.md) 행, [api/endpoints.md](../api/endpoints.md), [data/schema.md](../data/schema.md), `log.md`.

## 체크리스트
- [ ] 검증 규칙은 폼 클래스에만 있고, 템플릿에 required/maxlength 를 직접 쓰지 않았다
- [ ] 사용자 메시지는 ErrorCode/어노테이션에 있고, 컨트롤러에서 try-catch 로 문자열을 만들지 않았다
- [ ] 코드값은 서버에서 다시 검증했다
- [ ] 화면 문구는 messages 키 (`#{…}`), ko·en 두 파일 함께 ([i18n.md](../components/i18n.md))
- [ ] 컨트롤러 `@ServiceId("…")` + `/actions/{서비스ID}`, messages 에 `service.{서비스ID}` 이름, JS 주소는 `XiperUI.url()`
- [ ] form 은 `th:action` (CSRF 토큰 자동), 화면 JS 는 `pages/*.js` ([security.md](../components/security.md))
- [ ] `th:utext` 를 쓰지 않았다
- [ ] 첨부를 쓰면 `AttachmentOwner#allows` 가 화면과 같은 권한 규칙을 쓰고, 대상 삭제 때 `deleteAll` 을 부른다
- [ ] 등록·수정·삭제 후 redirect (PRG)
