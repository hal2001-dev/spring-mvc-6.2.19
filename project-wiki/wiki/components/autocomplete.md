# 자동완성 (검색해서 고르는 입력칸)

**상태**: active
**마지막 업데이트**: 2026-12-23
**관련 페이지**: [page-script.md](page-script.md), [service-url.md](service-url.md), [i18n.md](i18n.md), [../data/schema.md](../data/schema.md), ADR-027

## 요약
글자를 치면 서버에서 찾아 목록으로 보이고, 고르면 값을 form(hidden)에 담는다. 지금 있는 검색 대상은 **사용자**(`users`).
**무엇을 찾을지**는 서버의 `AutocompleteSource` 빈, **목록에 무엇을 보일지**는 화면의 `data-columns` 가 정한다. 견본: `/actions/sample-ui`.

## 화면에서 쓰기
```html
<div data-component="autocomplete" data-name="owner" data-source="users"
     data-columns="userName,deptName" data-field="ownerId" data-label="담당자"></div>
...
<script th:src="@{/js/components/autocomplete.js}"></script>      <!-- 화면 스크립트보다 먼저 -->
```
```js
events:  { 'change @owner': 'ownerChanged' },
actions: { ownerChanged(user) { /* {value, text, fields} 또는 null(지움) */ } }
```
| 속성 | 기본 | |
|---|---|---|
| `data-source` | 필수 | 검색 대상 id |
| `data-columns` | 전부 | **목록에 보일 항목과 순서** (쉼표). 고른 항목만 서버에서 내려온다 |
| `data-field` | 없음 | form 으로 보낼 이름. 없으면 보내지 않는다 |
| `data-value`, `data-text` | 없음 | 처음 값과 보일 글자 (수정 화면은 `th:data-value`, `th:data-text`) |
| `data-required` | false | `true` 면 비워 두고 제출할 수 없다 |
| `data-min-length` · `data-limit` | 1 · 10 | 검색을 시작할 글자 수 · 보일 건수(최대 50) |
| `data-label`, `data-placeholder`, `data-input-id` | | 화면 읽기용 이름, 안내 글, `<label for>` 용 id |

기능: `this.components.owner.value()`, `item()`, `set(value, text)`, `clear()`, `focus()`. `set`·`clear` 는 `change` 를 보내지 않는다.

`users` 의 항목: `userName`, `userId`, `deptName`, `positionName`, `email`. 이름·ID·부서로 찾는다.

## 다른 검색 대상 추가
1. 업무의 `service` 패키지에 구현 하나 (컨트롤러·JS 는 만들지 않는다). 예: `UserAutocompleteSource`
```java
@Component
public class DeptAutocompleteSource implements AutocompleteSource {
    public String id() { return "depts"; }
    public List<String> fields() { return List.of("deptName", "managerName"); }     // 화면이 고를 수 있는 항목
    public List<AutocompleteItem> search(String keyword, int limit) {                // SQL 에서 limit 만큼만
        return deptMapper.search(keyword, limit).stream()
                .map(d -> AutocompleteItem.of(d.id(), d.name())                      // 저장할 값, 입력칸에 보일 글자
                        .with("deptName", d.name()).with("managerName", d.manager()))
                .toList();
    }
}
```
2. 항목 제목을 messages 두 파일에: `autocomplete.depts.deptName=부서`
3. 화면에서 `data-source="depts"`

## 규칙
- `fields()` 에 없는 항목은 요청해도 주지 않는다 (400). 주민번호처럼 내보내면 안 되는 값은 넣지 않는다.
- 로그인한 사용자는 누구나 검색할 수 있다. 특정 화면·사용자로 제한하려면 `allows(serviceId, userId)` 를 구현한다 (403).
- 목록에서 고르지 않은 글자는 값이 아니다. 입력칸이 오류 상태가 되어 제출되지 않고, 고른 뒤 글자를 고치면 값이 지워진다.
- 브라우저의 확인은 건너뛸 수 있으므로, **받은 값이 있는지·쓸 수 있는지는 저장할 때 서버에서 다시 확인**한다.
- 검색어는 GET 주소에 있어 접속 로그에 남는다.

## 동작
- 입력이 멈추고 0.25초 뒤에 검색. 늦게 온 이전 검색 결과는 버린다.
- 키보드: ↑↓ 이동, Enter 선택(목록이 열려 있으면 form 제출 안 함), Esc 닫기. 한글 조합 중의 Enter 는 무시한다.

## API
`GET /actions/{서비스ID}/api/autocomplete/{대상}?q=홍&fields=userName,deptName&limit=10`
→ `{columns:[{field,label}], items:[{value,text,fields:{…}}], more}`

## 구현 위치 · 테스트
`common/autocomplete/*`, `static/js/components/autocomplete.js`, `user/{domain,mapper,service}`, `mapper/UserMapper.xml`
`AutocompleteApiControllerTest` 5, E2E 4항목
