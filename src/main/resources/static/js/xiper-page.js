/*
 * BoardPage — 화면 스크립트 틀. 화면의 JS 를 "정의 · 생성 · 이벤트 · 액션" 으로 한 파일에 모은다.
 * 사용법 전체: 위키 components/page-script.md
 *
 * ── 화면(또는 화면 일부) 정의 ─────────────────────────────────────────────
 *   <body data-page="order-admin" th:data-order-id="${id}">        ← 영역 + 서버 값(data-*)
 *     <div data-component="grid" data-name="orders" data-grid="orders"></div>
 *     <section data-page="address-search">…</section>              ← 화면 안의 다른 정의 (자기 영역만 담당)
 *   <script th:src="@{/js/pages/order-admin.js}"></script>
 *
 *   BoardPage.define('order-admin', {
 *       elements: { total: '#total' },                       // 1. 정의: 이름 → 선택자 (this.el.total)
 *       create(page) { return { bar: BoardUI.progress(…) }; },// 2. 생성: 코드로 만드는 컴포넌트 (data-component 는 자동)
 *       events: {                                             // 3. 이벤트 → 액션
 *           'click #btnSave': 'save',                         //    DOM 이벤트: '이벤트 선택자'
 *           'submit #search': 'search',                       //    submit 은 기본 동작(이동)을 자동으로 막음
 *           'rowClick @orders': 'showItems',                  //    컴포넌트 이벤트: '이벤트 @컴포넌트이름'
 *           'address:selected': 'fillAddress'                 //    하위 정의가 보낸 이벤트: '이름:이벤트'
 *       },
 *       actions: {                                            // 4. 액션 (this = page)
 *           async save(event, target) { … }                   //    Promise → 끝날 때까지 버튼 잠금, 실패 → 오류 창
 *       },
 *       ready(page) { … },                                    // 5. (선택) 준비 완료
 *       destroy(page) { … }                                   // 6. (선택) 정리 (타이머 해제 등)
 *   });
 *
 * ── 사용자 정의 컴포넌트 ─────────────────────────────────────────────────
 *   BoardPage.component('file-upload', {
 *       create(el, options, ctx) {          // options = data-* (문자열), ctx.emit(이벤트, 값), ctx.t(키)
 *           …; return { files() {…} };      // 반환값 = 화면에서 쓰는 기능 (this.components.attach.files())
 *       },
 *       destroy(instance, el) { … }
 *   });
 *   <div data-component="file-upload" data-name="attach" data-max="3">…</div>
 *
 * ── page 객체 (액션·create·ready 의 this) ────────────────────────────────
 *   name, root, el.이름, data(data-* 값), components.이름, $(선택자), $$(선택자),
 *   t(키, 기본값, 인자…), run('액션', 인자…), emit('이벤트', 값)  ← 상위 정의로 '이름:이벤트' 전달
 *
 * ── 규칙 ────────────────────────────────────────────────────────────────
 *   - 선택자·이벤트는 자기 영역(root) 안에서만 찾는다. 안쪽 data-page 영역은 그 정의 몫이라 제외된다.
 *   - 동적으로 넣은 HTML 은 BoardPage.mount(요소) / 없앨 때 BoardPage.unmount(요소). 레이어 팝업은 자동.
 *   - 이름 오타(없는 액션·컴포넌트 종류)는 시작할 때 바로 오류. 없는 요소는 경고.
 */
(function (global) {
    'use strict';

    var doc = global.document;
    var EVENT_PREFIX = 'boardpage:';          // 컴포넌트·정의 사이 이벤트의 DOM 이벤트 이름 앞부분
    var definitions = {};
    var componentTypes = {};
    var instances = new Map();                 // root 요소 → page

    // ===================================================================== 등록

    function define(name, definition) {
        if (definitions[name]) {
            throw new Error('BoardPage: 화면 정의 중복 ' + name);
        }
        definitions[name] = definition;
        if (doc.readyState !== 'loading') {
            mount(doc.documentElement);        // DOM 준비 뒤 실린 스크립트도 바로 시작
        }
    }

    function component(type, spec) {
        if (componentTypes[type]) {
            throw new Error('BoardPage: 컴포넌트 종류 중복 ' + type);
        }
        if (!spec || typeof spec.create !== 'function') {
            throw new Error('BoardPage: 컴포넌트 ' + type + ' 에 create(el, options, ctx) 필요');
        }
        componentTypes[type] = spec;
    }

    // ===================================================================== 영역 도구

    /** 요소가 속한 정의 영역 (가장 가까운 data-page). */
    function ownerOf(el) {
        return el && el.closest ? el.closest('[data-page]') : null;
    }

    /** root 안에서 selector 에 맞고, 안쪽 다른 정의 영역에 속하지 않는 요소들. */
    function scoped(root, selector) {
        var list = Array.prototype.slice.call(root.querySelectorAll(selector));
        if (root.matches && root.matches(selector)) { list.unshift(root); }
        // 가장 가까운 data-page 가 root 인 요소만 (안쪽 정의 영역의 요소·안쪽 정의 root 자체는 제외)
        return list.filter(function (el) { return el === root || ownerOf(el) === root; });
    }

    function options(el) {
        var o = Object.assign({}, el.dataset);
        delete o.component;
        delete o.name;
        return o;
    }

    // ===================================================================== 시작

    function mount(container) {
        var roots = [];
        if (container.matches && container.matches('[data-page]')) { roots.push(container); }
        Array.prototype.push.apply(roots, container.querySelectorAll('[data-page]'));
        // 바깥 정의부터 시작 (안쪽이 보내는 이벤트를 바깥이 받을 수 있게)
        roots.forEach(function (root) {
            var name = root.dataset.page;
            if (instances.has(root) || !definitions[name]) { return; }
            var started;
            try {
                started = start(root, name, definitions[name]);
            } catch (e) {
                // 정의 오류(없는 액션·컴포넌트 종류 등)는 개발자 실수 → 콘솔에 크게, 다른 정의는 계속 시작
                if (global.console) { console.error('BoardPage[' + name + '] 시작 실패', e); }
                started = Promise.reject(e);
            }
            started.catch(function () { /* 위에서 보고함 */ });
            instances.set(root, started);
        });
    }

    function unmount(container) {
        Array.from(instances.keys()).forEach(function (root) {
            if (container === root || container.contains(root)) {
                stop(root);
            }
        });
    }

    function start(root, name, def) {
        var listeners = [];
        var page = {
            name: name,
            root: root,
            el: {},
            data: options(root),
            components: {},
            $: function (selector) { return scoped(root, selector)[0] || null; },
            $$: function (selector) { return scoped(root, selector); },
            t: function () {
                return global.BoardUI ? global.BoardUI.t.apply(null, arguments) : (arguments[1] || arguments[0]);
            },
            run: function (actionName) {
                return invoke(actionName, null, Array.prototype.slice.call(arguments, 1));
            },
            /** 상위 정의로 이벤트 보내기: 상위 events 에서 '{이 정의 이름}:{이벤트}' 로 받는다. */
            emit: function (eventName, detail) {
                var parent = root.parentElement;
                if (!parent) { return; }
                parent.dispatchEvent(new CustomEvent(EVENT_PREFIX + name + ':' + eventName, {
                    bubbles: true, detail: { source: root, value: detail }
                }));
            },
            _listeners: listeners,
            _def: def,
            _componentSpecs: []
        };
        delete page.data.page;

        var actions = def.actions || {};

        function warn(message) {
            if (global.console) { console.warn('BoardPage[' + name + ']: ' + message); }
        }

        function report(e) {
            if (global.console) { console.error('BoardPage[' + name + ']', e); }
            if (global.BoardUI && e && e.status !== 401 && !e.alerted) {
                e.alerted = true;
                global.BoardUI.errorAlert(e);
            }
        }

        /** 액션 실행: Promise 면 버튼 잠금, 실패하면 오류 창 (BoardUI.ajax 가 이미 띄웠으면 생략). */
        function invoke(actionName, lockTarget, args) {
            var fn = actions[actionName];
            if (typeof fn !== 'function') {
                throw new Error('BoardPage[' + name + ']: 액션 없음 ' + actionName);
            }
            var lock = lockTarget && lockTarget.closest ? lockTarget.closest('button, input[type=submit]') : null;
            if (lock && lock.dataset.pageBusy === 'true') {
                return Promise.resolve();       // 처리 중 또 누름 → 무시 (중복 저장 방지)
            }
            var result;
            try {
                result = fn.apply(page, args);
            } catch (e) {
                report(e);
                return Promise.reject(e);
            }
            if (!result || typeof result.then !== 'function') {
                return Promise.resolve(result);
            }
            if (lock) {
                lock.dataset.pageBusy = 'true';
                lock.setAttribute('aria-busy', 'true');
                lock.disabled = true;
            }
            return result.catch(function (e) {
                report(e);
                throw e;
            }).finally(function () {
                if (lock) {
                    delete lock.dataset.pageBusy;
                    lock.removeAttribute('aria-busy');
                    lock.disabled = false;
                }
            });
        }
        page._invoke = invoke;

        function listen(type, handler, capture) {
            root.addEventListener(type, handler, capture);
            listeners.push([type, handler, capture]);
        }

        // ---- 1. 정의
        Object.keys(def.elements || {}).forEach(function (key) {
            page.el[key] = page.$(def.elements[key]);
            if (!page.el[key]) { warn('요소 없음 ' + key + ' = ' + def.elements[key]); }
        });

        // ---- 3. 이벤트 (생성 전에 연결 — 컴포넌트가 만들어지자마자 보내는 이벤트도 받게)
        Object.keys(def.events || {}).forEach(function (key) {
            var actionName = def.events[key];
            if (typeof actions[actionName] !== 'function') {
                throw new Error('BoardPage[' + name + ']: 이벤트 "' + key + '" 의 액션 없음 ' + actionName);
            }
            var space = key.indexOf(' ');
            var type = space < 0 ? key : key.slice(0, space);
            var selector = space < 0 ? null : key.slice(space + 1).trim();

            if (space < 0 && type.indexOf(':') > 0) {
                // 하위 정의 이벤트: 'address-search:selected'
                listen(EVENT_PREFIX + type, function (event) {
                    event.stopPropagation();
                    invoke(actionName, null, [event.detail.value, event]).catch(function () { /* 처리됨 */ });
                });
                return;
            }
            if (selector && selector.charAt(0) === '@') {
                // 컴포넌트 이벤트: 'select @category'
                var componentName = selector.slice(1);
                listen(EVENT_PREFIX + 'component:' + type, function (event) {
                    if (event.detail.name !== componentName || ownerOf(event.target) !== root) { return; }
                    invoke(actionName, null, [event.detail.value, event]).catch(function () { /* 처리됨 */ });
                });
                return;
            }
            // DOM 이벤트. focus/blur 는 버블링되지 않으므로 캡처 단계에서
            var capture = type === 'focus' || type === 'blur';
            listen(type, function (event) {
                var target = selector ? event.target.closest && event.target.closest(selector) : root;
                if (!target || !root.contains(target) || (target !== root && ownerOf(target) !== root)) { return; }
                if (type === 'submit') { event.preventDefault(); }
                invoke(actionName, event.target, [event, target]).catch(function () { /* 처리됨 */ });
            }, capture);
        });

        // ---- 2. 생성: data-component 자동 + create() 결과
        var waits = [];
        scoped(root, '[data-component]').forEach(function (el) {
            if (el === root) { return; }
            var type = el.dataset.component;
            var spec = componentTypes[type];
            var cname = el.dataset.name || el.id;
            if (!spec) {
                throw new Error('BoardPage[' + name + ']: 등록되지 않은 컴포넌트 종류 ' + type
                    + ' (BoardPage.component 로 등록했는지, 스크립트를 불렀는지 확인)');
            }
            if (!cname) {
                throw new Error('BoardPage[' + name + ']: data-component="' + type + '" 에 data-name 필요');
            }
            if (page.components[cname]) {
                throw new Error('BoardPage[' + name + ']: 컴포넌트 이름 중복 ' + cname);
            }
            var ctx = {
                name: cname,
                page: page,
                t: page.t,
                emit: function (eventName, value) {
                    el.dispatchEvent(new CustomEvent(EVENT_PREFIX + 'component:' + eventName, {
                        bubbles: true, detail: { name: cname, value: value }
                    }));
                }
            };
            var created = spec.create(el, options(el), ctx);
            page.components[cname] = created;
            page._componentSpecs.push({ spec: spec, el: el, name: cname });
            waits.push(Promise.resolve(created).then(function (v) { page.components[cname] = v; }));
        });

        return Promise.all(waits)
            .then(function () { return def.create ? def.create.call(page, page) : null; })
            .then(function (made) {
                var extra = made || {};
                return Promise.all(Object.keys(extra).map(function (k) {
                    if (page.components[k]) { throw new Error('BoardPage[' + name + ']: 컴포넌트 이름 중복 ' + k); }
                    return Promise.resolve(extra[k]).then(function (v) { page.components[k] = v; });
                }));
            })
            .then(function () {
                if (def.ready) { def.ready.call(page, page); }
                root.dataset.pageReady = 'true';
                return page;
            })
            .catch(function (e) {
                report(e);
                throw e;
            });
    }

    function stop(root) {
        var started = instances.get(root);
        instances.delete(root);
        Promise.resolve(started).then(function (page) {
            if (!page) { return; }
            if (page._def.destroy) { page._def.destroy.call(page, page); }
            page._componentSpecs.forEach(function (c) {
                if (c.spec.destroy) { c.spec.destroy(page.components[c.name], c.el); }
            });
            page._listeners.forEach(function (l) { root.removeEventListener(l[0], l[1], l[2]); });
            delete root.dataset.pageReady;
        }, function () { /* 시작 실패한 정의는 정리할 것 없음 */ });
    }

    // ===================================================================== 기본 컴포넌트

    function bool(v) { return v === 'true' || v === ''; }

    /**
     * grid: <div data-component="grid" data-name="posts" data-grid="posts" data-search-form="formId">
     * 이벤트: rowClick(행 데이터), saved(수정 후 행), loaded
     * 공개 기능: Tabulator 인스턴스 그대로 (setPage, getData …)
     */
    component('grid', {
        create: function (el, o, ctx) {
            if (!global.BoardGrid) {
                throw new Error('grid 컴포넌트: /js/xiper-grid.js 와 Tabulator 를 먼저 불러야 합니다.');
            }
            return global.BoardGrid.create(el, { onSaved: function (row) { ctx.emit('saved', row); } })
                .then(function (table) {
                    table.on('rowClick', function (e, row) { ctx.emit('rowClick', row.getData()); });
                    table.on('dataLoaded', function () { ctx.emit('loaded'); });
                    return table;
                });
        },
        destroy: function (table) { if (table && table.destroy) { table.destroy(); } }
    });

    /**
     * tree: <div data-component="tree" data-name="menu" data-url="/api/…" data-checkable="true" data-expand-all="true">
     * 이벤트: select(노드), check(체크된 노드 목록)
     */
    component('tree', {
        create: function (el, o, ctx) {
            var tree = global.BoardUI.tree(el, {
                url: o.url,
                checkable: bool(o.checkable),
                expandAll: bool(o.expandAll),
                onSelect: function (node) { ctx.emit('select', node); },
                onCheck: function (nodes) { ctx.emit('check', nodes); }
            });
            return tree.ready.then(function () { return tree; });
        }
    });

    /** progress: <div data-component="progress" data-name="bar"> — 공개 기능: set/indeterminate/done/fail */
    component('progress', {
        create: function (el) { return global.BoardUI.progress(el); }
    });

    // ===================================================================== 시작 시점

    doc.addEventListener('DOMContentLoaded', function () {
        mount(doc.documentElement);
        // 스크립트를 안 불러서 시작 못 한 정의 알림
        Array.prototype.forEach.call(doc.querySelectorAll('[data-page]'), function (root) {
            if (!definitions[root.dataset.page] && global.console) {
                console.warn('BoardPage: 정의 없음 "' + root.dataset.page + '" — /js/pages/' + root.dataset.page
                    + '.js 를 불렀는지 확인');
            }
        });
    });

    global.BoardPage = {
        define: define,
        component: component,
        mount: mount,
        unmount: unmount,
        /** 요소의 page 객체 Promise (테스트·디버깅용). BoardPage.of(document.body).then(p => p.components) */
        of: function (root) { return instances.get(root) || Promise.resolve(null); }
    };
})(window);
