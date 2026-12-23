# UI 컴포넌트 — Toast · 메시지 · 레이어 팝업 · Ajax 로딩 · 진행률 · 트리

**상태**: active
**마지막 업데이트**: 2026-12-23
**관련 페이지**: [grid.md](grid.md), [exception.md](exception.md), [form.md](form.md), ADR-014

## 요약
`static/js/xiper-ui.js` (의존 라이브러리 없음, 약 700줄) + `static/css/xiper-ui.css`.
`fragments/common :: head` 가 **모든 화면에 로드**하므로 화면에서는 `XiperUI.xxx()` 를 바로 호출한다.
견본: `/actions/sample-ui` (메뉴 "UI 견본") — 모든 기능을 눌러 볼 수 있다.

| 기능 | 함수 | 반환 |
|---|---|---|
| Toast | `XiperUI.toast(text, {type, duration})` | `{close()}` |
| 메시지 | `XiperUI.alert(text, opts)` / `XiperUI.confirm(text, opts)` / `XiperUI.errorAlert(error)` | `Promise<void>` / `Promise<boolean>` |
| 레이어 팝업 | `XiperUI.popup({title, url \| content, width})` | `{element, close(v), result: Promise}` |
| Ajax + 로딩 | `XiperUI.ajax(method, url, body, {loader, errorAlert})` | `Promise<JSON>` |
| 전체 로딩 | `XiperUI.loader.show(text)` / `hide()` / `wrap(promise, text)` | |
| 진행률 | `XiperUI.progress(el)` → `set(p, text)` `indeterminate(text)` `done(text)` `fail(text)` / `XiperUI.pollProgress(bar, url)` | `Promise` |
| 트리 | `XiperUI.tree(el, {url \| data, checkable, onSelect, onCheck})` | `{reload, getChecked, getSelected, find, expandAll, collapseAll, ready}` |

## 공통 규칙
- 넣는 문자열은 모두 `textContent` → **자동 escape**. 서버 메시지·사용자 입력을 그대로 넘겨도 된다.
- HTML 이 들어가는 길은 **팝업 `url`(같은 사이트 서버 조각)** 하나뿐. 외부 주소·`//host` 는 거부.
- 메시지·팝업은 브라우저 표준 `<dialog>` (`showModal`) → 포커스 가두기, **Esc 닫기**, 배경 클릭 차단, 스크린리더 지원.
- 서버 오류 응답(ErrorResponse) 형식을 그대로 이해한다: `message`, `fieldErrors`, `traceId`.

---

## Toast

```js
XiperUI.toast('저장되었습니다.');                                  // success, 3초
XiperUI.toast('새 글이 3건 있습니다.', { type: 'info' });
XiperUI.toast('입력하지 않은 항목이 있습니다.', { type: 'warn' });
XiperUI.toast('저장하지 못했습니다.\n다시 시도해 주세요.', { type: 'error' });  // 6초, role=alert
XiperUI.toast('업로드 중…', { type: 'info', duration: 0 }).close;  // 0 = 직접 닫을 때까지
```
- 오른쪽 위에 쌓임, 마우스를 올리면 사라지지 않음, `\n` 줄바꿈.
- **언제**: 결과 알림(저장됨, 복사됨). 사용자가 꼭 읽고 결정해야 하면 toast 대신 `alert`/`confirm`.

## 메시지 (alert / confirm)

```js
await XiperUI.alert('처리가 완료되었습니다.');
await XiperUI.alert('필수 항목을 입력하세요.', { title: '확인', type: 'warn' });

if (await XiperUI.confirm('정말 삭제할까요?\n되돌릴 수 없습니다.', { okText: '삭제', danger: true })) {
    await XiperUI.ajax('DELETE', '/actions/post/api/posts/' + id);
    XiperUI.toast('삭제되었습니다.');
}
```
| 옵션 | 기본 |
|---|---|
| `title` | alert "알림", confirm "확인" |
| `type` | alert `info`, confirm `warn` (`error` 도 있음) — 상단 색 |
| `okText` / `cancelText` | "확인" / "취소" |
| `danger` | confirm 의 확인 버튼을 빨간색 |
| `detail` | 작은 글씨 보조 문구 (alert) |

- confirm 의 **기본 포커스는 "취소"** (Enter 연타로 삭제되는 사고 방지). Esc → false.
- `window.alert/confirm` 대신 이것을 쓴다 (화면이 멈추지 않고, 모양·문구 통일).

### 서버 오류를 메시지로 — `errorAlert`
```js
XiperUI.ajax('POST', '/actions/post/api/posts', form, { errorAlert: false })
    .catch(e => XiperUI.errorAlert(e));      // ajax 기본값이면 자동으로 이렇게 된다
```
서버 `message` + `fieldErrors` 목록 + **추적 ID** 를 보여 준다 → 사용자가 추적 ID 를 알려 주면
`/actions/access-monitor?traceId=` 로 바로 찾는다 ([access-log.md](access-log.md)).

## 레이어 팝업

### A. 서버 조각 (권장 — 검색·선택 팝업)
```js
const picked = await XiperUI.popup({ title: '게시글 선택', url: '/actions/sample-ui/popup/posts', width: 720 }).result;
if (picked) { console.log(picked.id, picked.title); }      // 닫기·Esc 면 undefined
```
컨트롤러는 **조각만** 돌려준다:
```java
@GetMapping("/actions/sample-ui/popup/posts")
public String postPicker(@RequestParam(defaultValue = "") String keyword, Model model) {
    model.addAttribute("result", postService.getPage(1, keyword));
    return "samples/popup-posts :: content";       // th:fragment="content"
}
```
조각은 **data 속성**으로 동작 (조각 안 `<script>` 는 실행되지 않음):
```html
<div th:fragment="content">
    <form data-popup-reload>                       <!-- 제출 → 같은 url + 입력값으로 내용 다시 불러오기 -->
        <input type="search" name="keyword" th:value="${keyword}"><button class="btn">검색</button>
    </form>
    <tr th:each="post : ${result.content}">
        <td th:text="${post.title}"></td>
        <td><button type="button" class="btn primary" data-popup-value
                    th:data-value-id="${post.id}" th:data-value-title="${post.title}">선택</button></td>
    </tr>
    <button type="button" class="btn" data-popup-close>닫기</button>
</div>
```
| 속성 | 동작 |
|---|---|
| `data-popup-value` + `data-value-이름="…"` | 누르면 `{이름: 값, …}` 객체로 닫힘 (`data-value-id` → `id`). 값은 **문자열** |
| `data-popup-value="문자열"` | 그 문자열로 닫힘 |
| `data-popup-close` | 값 없이 닫힘 |
| `form[data-popup-reload]` | 팝업 안 검색·페이지 이동 |

### B. 화면에 숨겨 둔 영역
```html
<div id="memoPopup" hidden>
    <input id="memo"> <button type="button" class="btn" data-popup-close>취소</button>
    <button type="button" class="btn primary" id="memoSave">저장</button>
</div>
```
```js
const p = XiperUI.popup({ title: '메모', content: document.getElementById('memoPopup'), width: 420 });
document.getElementById('memoSave').onclick = () => p.close(document.getElementById('memo').value);
const memo = await p.result;      // 닫히면 영역은 원래 자리로 돌아가고 다시 hidden
```
화면의 이벤트·폼 컴포넌트가 그대로 동작한다. 같은 영역을 동시에 두 번 열지 말 것.

- 팝업 위에 팝업/메시지를 띄워도 된다 (`<dialog>` 가 쌓임).
- 배경 클릭으로는 닫히지 않는다 (입력 중 실수 방지). ×·Esc·버튼으로만.

## Ajax + 로딩

```js
const page = await XiperUI.ajax('GET', '/actions/post/api/posts?page=1');                 // 로딩 표시 + 오류 시 메시지 창
await XiperUI.ajax('PUT', '/actions/post/api/posts/3', { title, author, content }, { loader: '저장 중…' });
await XiperUI.ajax('GET', '/api/x', undefined, { loader: false, errorAlert: false });   // 둘 다 끄기
await XiperUI.ajax('POST', url, formData);   // FormData 면 multipart 로 전송 (첨부는 attachment 컴포넌트 사용)
```
| 동작 | |
|---|---|
| 헤더 | `Accept: application/json`, `X-Requested-With: XMLHttpRequest` (→ 서버가 JSON 오류로 응답, [exception.md](exception.md)) |
| body | 객체를 JSON 으로 |
| 로딩 | **300ms 이상** 걸릴 때만 표시 (깜빡임 방지). 동시 요청은 개수를 세서 **마지막이 끝날 때** 사라짐 |
| 401 | 로그인 화면으로 (돌아올 주소 포함) |
| 실패 | `errorAlert` 후 reject — `catch` 에서 `e.status`, `e.response`(ErrorResponse) 사용 |
| 네트워크 끊김 | "서버에 연결할 수 없습니다…" |
| 주소 | 사이트 내부 경로만 (`/…`) |

직접 fetch 를 쓰는 기존 코드는 `XiperUI.loader.wrap(fetch(...), '불러오는 중…')` 으로 로딩만 붙일 수 있다.
영역 안 작은 로딩(팝업 본문·트리 하위)은 컴포넌트가 알아서 표시한다.

## 진행률

### 브라우저에서 아는 진행 (업로드 등)
```js
const bar = XiperUI.progress(document.getElementById('progress'));   // <div id="progress"></div>
bar.set(40, '업로드 중');        // "업로드 중 · 40%"
bar.indeterminate('준비 중…');   // 끝을 모를 때 (움직이는 막대)
bar.done('완료');  bar.fail('실패');
```

### 서버 작업 진행 — `TaskProgressRegistry` + `pollProgress`
서버:
```java
String id = tasks.start(loginUser, "시작");              // 작업 등록 → id 를 화면에 반환
// 작업 중 (다른 스레드): tasks.update(id, 40, "2/5 처리 중");  끝: tasks.done(id, "5건 완료") / tasks.fail(id, "원인")

@GetMapping("/api/xxx/tasks/{id}") @ResponseBody
public TaskProgress task(@PathVariable String id, HttpSession s) {
    return tasks.get(id, loginUser);                     // 다른 사용자의 id 는 404
}
```
화면:
```js
const { id } = await XiperUI.ajax('POST', '/api/xxx/tasks', undefined, { loader: false });
await XiperUI.pollProgress(bar, '/api/xxx/tasks/' + id, 500);   // DONE → resolve, FAILED → reject
```
응답 형식 `{percent, status: RUNNING|DONE|FAILED, message}`. 견본 `SampleUiController#startTask` 는 스레드를 붙잡지 않고
`TaskScheduler` 로 다음 단계를 예약한다.
> 메모리 저장이라 **서버가 여러 대**면 DB/Redis 로 교체해야 한다 (roadmap). 10분 지난 항목은 자동 정리.

## 트리

```js
const tree = XiperUI.tree(document.getElementById('menuTree'), {
    url: '/actions/sample-ui/api/tree',          // 최상위: GET url, 하위(지연 로딩): GET url?parentId={id}
    checkable: true,                   // 체크박스 (부모↔자식 연쇄, 부분 체크 표시)
    onSelect: node => console.log(node.id, node.label, node.data),
    onCheck: checked => console.log(checked.map(n => n.id))
});
await tree.ready;
tree.getChecked();  tree.getSelected();  tree.find('M1');  tree.expandAll();  tree.collapseAll();  tree.reload();
```
데이터를 직접 넣을 수도 있다: `XiperUI.tree(el, { data: [ {id, label, children:[…]} ] })`.

### 노드 형식 — 서버 `common/tree/TreeNode`
```json
{ "id": "M1", "label": "게시판", "leaf": false, "children": [ { "id": "M11", "label": "목록", "leaf": true } ] }
{ "id": "CODE:REGION", "label": "지역", "leaf": false }            ← children 없음 = 펼칠 때 서버에서
{ "id": "CODE:REGION:SEOUL", "label": "서울", "leaf": true, "data": { "code": "SEOUL" } }
```
```java
TreeNode.leaf(id, label, data);   TreeNode.lazy(id, label);   TreeNode.branch(id, label, children);

// DB 계층 테이블(메뉴·조직·카테고리)을 한 번에 읽었을 때: (id, parentId, label) 평면 목록 → 트리
List<TreeNode> tree = TreeNode.build(rows, Menu::id, Menu::parentId, Menu::name);
// 입력 순서 = 형제 순서 (ORDER BY sort_order). 부모가 목록에 없으면 최상위. 자기 참조 순환은 오류.
```
- 작은 트리(메뉴 수십~수백 개)는 `build` 로 한 번에, 큰 트리(조직 수천 개)는 `lazy` + `parentId` 로 단계별.
- 키보드: ↑↓ 이동, → 펼치기/첫 자식, ← 접기/부모, Home/End, Space 체크, Enter 선택 (WAI-ARIA treeview).
- 지연 로딩 노드의 부모를 체크하면 **아직 안 펼친 자식은 getChecked 에 없다** → 서버에서는 부모 id 로 처리.

## 주의
1. 이 컴포넌트들은 화면 편의 기능이다. **권한·검증은 항상 서버에서** (팝업 선택값·트리 체크값도 서버에서 다시 확인).
2. 팝업 조각에 `th:utext` 금지 — innerHTML 로 들어가므로 escape 가 깨지면 그대로 실행된다.
3. `XiperUI.request/ajax` 는 상태 변경 요청에 `X-CSRF-TOKEN` 을 자동으로 붙인다 ([security.md](security.md)). 화면에서 이 함수들을 부르는 코드는 화면 스크립트(XiperPage) 의 액션에 둔다 ([page-script.md](page-script.md)). 트리·진행률은 `data-component="tree|progress"` 로도 만든다.
4. 큰 기능(드래그 정렬 트리, 수천 노드 가상 스크롤)이 필요하면 라이브러리 검토: 트리는 Tabulator `dataTree`(그리드형) 또는 jsTree(jQuery 필요).

## 출처
- 코드: `static/js/xiper-ui.js`, `static/css/xiper-ui.css`, `common/tree/TreeNode`, `common/task/*`, `sample/controller/SampleUiController`, `templates/samples/ui.html`, `samples/popup-posts.html`
- 테스트: `TreeNodeTest` 2, `TaskProgressRegistryTest` 2, 브라우저 E2E `e2e/ui-e2e.mjs` (21 항목 PASS, 2026-12-22)

## 주소 만들기 (2026-12-22)
화면 JS 의 서버 주소는 `XiperUI.url('/api/…')` (지금 화면 서비스, contextRoot 포함), 다른 서비스는 `XiperUI.url('/…', '서비스ID')`, 서비스 아닌 주소는 `XiperUI.contextUrl('/login')` — [service-url.md](service-url.md).
