# 화면 스크립트 (XiperPage) — 정의 · 생성 · 이벤트 · 액션

**상태**: active
**마지막 업데이트**: 2026-12-23
**관련 페이지**: [ui.md](ui.md), [grid.md](grid.md), [security.md](security.md), [i18n.md](i18n.md), ADR-017

## 요약
화면 하나의 JS 를 **파일 하나** `static/js/pages/{화면}.js` 에 **정의 → 생성 → 이벤트 → 액션** 순서로 모은다.
틀은 `static/js/xiper-page.js` (모든 화면 head 에서 로드). 템플릿에는 `onclick`·인라인 `<script>` 를 두지 않는다 (CSP 로 막힘).

- 한 화면에 **컴포넌트 여러 개** (같은 종류 여러 개도), **정의 여러 개** (화면 안의 부분 영역, 팝업 내용)
- **사용자 정의 컴포넌트**를 `XiperPage.component()` 로 등록해서 기본 컴포넌트와 똑같이 사용
- DOM 이벤트·컴포넌트 이벤트·정의 간 이벤트를 `events` **한 표**에서 액션으로 연결
- 공통 처리: 비동기 액션 중 **버튼 잠금**(중복 저장 방지), 실패 시 **오류 창**(추적 ID), 다국어 `t()`, 이름 오타는 시작 시 오류

견본: `/actions/sample-ui` (`pages/samples-ui.js`, `pages/memo-box.js`, `components/file-upload.js`), `/actions/post-grid` (`pages/posts-grid.js`).

## 1. 화면 만들기

템플릿:
```html
<body data-page="order-admin" th:data-order-id="${order.id}">      <!-- 정의 이름 + 서버 값(data-*) -->
  ...
  <div data-component="grid" data-name="orders" data-grid="orders" data-search-form="searchForm"></div>
  <div data-component="tree" data-name="category" th:data-url="@{/api/categories/tree}"></div>
  ...
<script th:src="@{/js/pages/order-admin.js}"></script>                <!-- body 끝 -->
</body>
```
그리드를 쓰면 그 앞에 Tabulator·`xiper-grid.js` 를 부른다 ([grid.md](grid.md#3-화면)).

스크립트 `static/js/pages/order-admin.js`:
```js
XiperPage.define('order-admin', {

    // 1. 정의: 이름 → 선택자. this.el.이름 (없으면 콘솔 경고)
    elements: { total: '#total', memo: '[name=memo]' },

    // 2. 생성: data-component 는 자동. 코드로 만들 것만 반환 (Promise 가능). 없으면 생략
    create(page) {
        return { bar: XiperUI.progress(page.$('#progress')) };
    },

    // 3. 이벤트 → 액션
    events: {
        'click #btnSave':      'save',          // DOM 이벤트: '이벤트 선택자'
        'submit #searchForm':  'search',        // submit 은 기본 동작(페이지 이동)을 자동으로 막음
        'input [name=memo]':   'countMemo',
        'select @category':    'filterOrders',  // 컴포넌트 이벤트: '이벤트 @컴포넌트이름'
        'rowClick @orders':    'showOrder',
        'address-search:selected': 'fillAddress'  // 안쪽 정의가 보낸 이벤트: '정의이름:이벤트'
    },

    // 4. 액션 (this = page)
    actions: {
        async save(event, button) {
            await XiperUI.ajax('PUT', '/api/orders/' + this.data.orderId, { memo: this.el.memo.value });
            XiperUI.toast(this.t('js.saved'));
        },
        search() { this.components.orders.setPage(1); },
        countMemo() { this.el.total.textContent = this.el.memo.value.length; },
        filterOrders(node) { /* 컴포넌트 이벤트는 (값, event) */ },
        showOrder(row) { /* … */ },
        fillAddress(addr) { /* … */ }
    },

    // 5. (선택) 모두 만들어진 뒤 한 번
    ready() { this.run('countMemo'); },

    // 6. (선택) 영역이 없어질 때 (팝업 닫힘 등) — 타이머·외부 리스너 해제
    destroy() { clearInterval(this.timer); }
});
```

### 액션 인자
| 이벤트 종류 | 인자 |
|---|---|
| DOM `'click #btn'` | `(event, 선택자에_맞은_요소)` |
| 컴포넌트 `'select @tree'` | `(컴포넌트가_보낸_값, event)` |
| 정의 간 `'memo-box:saved'` | `(보낸_값, event)` |
| `this.run('액션', a, b)` | `(a, b)` |

### 액션이 Promise 를 돌려주면 (async)
- 이벤트를 일으킨 **버튼을 끝날 때까지 잠근다** (`disabled`, `aria-busy`) → 저장 버튼 연타로 두 번 저장되지 않는다
- 실패하면 **오류 창**(서버 메시지·추적 ID). `XiperUI.ajax` 가 이미 띄웠으면 다시 띄우지 않는다
- 오류를 직접 처리하려면 액션 안에서 try/catch

### page 객체 (`this`)
| 속성 | 내용 |
|---|---|
| `name`, `root` | 정의 이름, 영역 요소 (`data-page` 가 붙은 요소) |
| `el.이름` | `elements` 로 찾은 요소 |
| `data` | 영역 요소의 `data-*` (`data-order-id` → `data.orderId`, 값은 문자열) |
| `components.이름` | 컴포넌트 (data-component 의 `data-name`, create() 반환 키) |
| `$(선택자)`, `$$(선택자)` | 영역 안 검색 (안쪽 정의 영역 제외) |
| `t(키, 기본값, 인자…)` | 다국어 문구 ([i18n.md](i18n.md)) |
| `run('액션', …)` | 다른 액션 호출 (잠금 제외, 오류 처리 동일) |
| `emit('이벤트', 값)` | 바깥 정의로 이벤트 → 바깥 events 의 `'이 정의 이름:이벤트'` |

## 2. 컴포넌트

### 기본 제공 (data-component)
| 종류 | 속성 | 이벤트 | `components.이름` |
|---|---|---|---|
| `grid` | `data-grid`(XML id), `data-search-form` | `rowClick`(행), `saved`(수정 후 행), `loaded` | Tabulator 인스턴스 |
| `tree` | `data-url`, `data-checkable`, `data-expand-all` | `select`(노드), `check`(체크된 노드들) | XiperUI.tree API |
| `progress` | | | `set/indeterminate/done/fail` |
모든 컴포넌트에 `data-name` 필수 (영역 안에서 유일).

### 사용자 정의 컴포넌트
`static/js/components/{종류}.js`:
```js
XiperPage.component('file-upload', {
    // el: 요소, options: data-* (문자열), ctx: { name, page, t, emit }
    create(el, options, ctx) {
        const input = el.querySelector('input[type=file]');
        const max = Number(options.max || 5);
        const onChange = () => ctx.emit('change', { count: input.files.length });
        input.addEventListener('change', onChange);
        return {                                       // 공개 기능 → this.components.attach.files()
            files: () => Array.from(input.files),
            clear: () => { input.value = ''; },
            _onChange: onChange
        };                                             // Promise 를 돌려줘도 된다 (준비될 때까지 기다림)
    },
    destroy(instance, el) {                            // 정리 (선택)
        el.querySelector('input[type=file]').removeEventListener('change', instance._onChange);
    }
});
```
```html
<div data-component="file-upload" data-name="attach" data-max="3"><input type="file" multiple><ul class="file-list"></ul></div>
<script th:src="@{/js/components/file-upload.js}"></script>     <!-- 화면 스크립트보다 먼저 -->
```
```js
events: { 'change @attach': 'showAttach' }
```
규칙: 화면에 출력은 `textContent`, 서버 호출은 `XiperUI.ajax`, 문구는 `ctx.t`. 화면 정의를 직접 건드리지 말고 `ctx.emit` 으로 알린다.

## 3. 정의 여러 개 (화면 안의 부분 영역)
```html
<body data-page="member-form">
  <section data-page="address-search">…<button class="js-save">…</button></section>
  <button class="js-save">저장</button>
</body>
```
- 각 `data-page` 영역마다 정의가 하나씩 시작된다. 같은 정의를 여러 번 둬도 각각 따로 동작
- 선택자·이벤트·컴포넌트는 **자기 영역 안, 안쪽 정의 영역 제외** → 위 예에서 두 `.js-save` 는 섞이지 않는다
- 안쪽 → 바깥: `this.emit('selected', addr)` → 바깥 `events: { 'address-search:selected': 'fillAddress' }`
- 바깥 → 안쪽: 직접 호출하지 않는다 (필요하면 안쪽을 컴포넌트로 만들어 공개 기능으로)

## 4. 동적 영역 · 레이어 팝업
- `XiperUI.popup({ url })` 로 불러온 조각 안의 `data-page`·`data-component` 는 **자동 시작**, 팝업이 닫히면 **자동 정리**(destroy)
  → 조각에는 `<script>` 대신 `data-page="post-picker"` 를 두고 `pages/post-picker.js` 를 화면에서 미리 부른다
- 직접 HTML 을 넣었다면 `XiperPage.mount(요소)`, 없앨 때 `XiperPage.unmount(요소)`

## 5. 오류를 빨리 알려 주는 것
| 실수 | 동작 |
|---|---|
| events 의 액션 이름 오타 | 시작 실패 + 콘솔 오류 (다른 정의는 계속 시작) |
| 등록 안 된 컴포넌트 종류 / data-name 없음 / 이름 중복 | 시작 실패 + 콘솔 오류 |
| elements 선택자에 맞는 요소 없음 | 콘솔 경고 |
| `data-page` 인데 스크립트를 안 부름 | 콘솔 경고 "정의 없음 … /js/pages/x.js 를 불렀는지" |
| 같은 정의·컴포넌트 이름을 두 번 등록 | 오류 |
시작이 끝나면 영역에 `data-page-ready="true"` (E2E 에서 기다릴 때 사용). 디버깅: `XiperPage.of(document.body).then(p => p.components)`.

## 6. 체크리스트 (새 화면)
- [ ] `<body data-page="화면이름">` + body 끝에 `/js/pages/화면이름.js`
- [ ] 템플릿에 `onclick`·`<script>` 없음 (CSP)
- [ ] 서버 값은 `th:data-*` → `this.data`
- [ ] 저장·삭제 액션은 `async` + `XiperUI.ajax` (잠금·CSRF·오류 창 자동)
- [ ] 문구는 `this.t('js.…')` + messages 에 키 추가 ([i18n.md](i18n.md))
- [ ] 브라우저 E2E 에 주요 동작 추가 (`e2e/ui-e2e.mjs`)

## 출처
- `static/js/xiper-page.js`, `static/js/pages/*.js`, `static/js/components/file-upload.js`
- E2E: XiperPage 4항목 (범위 분리·정의 간 이벤트, 사용자 정의 컴포넌트, 버튼 잠금, 그리드 rowClick) PASS 2026-12-22
