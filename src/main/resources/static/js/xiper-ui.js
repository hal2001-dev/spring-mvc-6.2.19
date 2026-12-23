/*
 * XiperUI — 공통 화면 컴포넌트 (의존 라이브러리 없음). fragments/common :: head 에서 모든 화면에 로드된다.
 *
 *   XiperUI.toast('저장되었습니다.')                         잠깐 떴다 사라지는 알림
 *   XiperUI.alert('내용') / XiperUI.confirm('삭제할까요?')    메시지 창 (Promise)
 *   XiperUI.popup({ title, url | content, width })           레이어 팝업 (Promise 로 선택값 반환)
 *   XiperUI.ajax('GET', '/api/...')                          JSON 호출 + 로딩 표시 + 공통 오류 처리
 *   XiperUI.loader.show() / hide() / wrap(promise)           전체 화면 로딩
 *   XiperUI.progress(element)                                진행률 막대
 *   XiperUI.tree(element, { url | data, checkable })         트리
 *   XiperUI.t('js.saved')                                    다국어 문구 (서버 messages 의 js.* 키)
 *
 * 선언형 (CSP 때문에 onclick·onsubmit 인라인 대신):
 *   <form data-confirm="삭제할까요?">   제출 전 XiperUI.confirm
 *   <button data-history-back>          뒤로 가기
 *
 * 규칙
 *  - 화면에 넣는 문자열은 모두 textContent (자동 escape). HTML 을 넣는 길은 popup 의 url(같은 사이트 서버 조각) 뿐이다.
 *  - 이 파일은 head 에서 바로 실행되므로 body 가 없을 때 DOM 을 만들지 않는다 (처음 쓸 때 만든다).
 */
(function (global) {
    'use strict';

    var doc = global.document;

    // ------------------------------------------------------------------ 다국어
    // fragments/common :: head 가 window.XIPER_MESSAGES = { 'js.ok': '확인', … } 를 먼저 내려 준다.
    var MESSAGES = global.XIPER_MESSAGES || {};

    /** 문구. 키가 없으면 fallback(또는 키). {0} {1} 은 args 로 치환. */
    function t(key, fallback) {
        var text = MESSAGES[key] != null ? MESSAGES[key] : (fallback != null ? fallback : key);
        var args = Array.prototype.slice.call(arguments, 2);
        return args.length ? text.replace(/\{(\d+)}/g, function (m, i) { return args[i] != null ? args[i] : m; }) : text;
    }

    /**
     * 주소 규칙: {contextRoot}/actions/{서비스ID}/... — 화면 JS 는 주소를 직접 쓰지 말고 이 함수로.
     *   XiperUI.url('/api/tasks')            → /ctx/actions/{지금 화면의 서비스 ID}/api/tasks
     *   XiperUI.url('/23', 'post')           → /ctx/actions/post/23   (다른 서비스 — 그 서비스 권한 필요)
     *   XiperUI.contextUrl('/login')         → /ctx/login             (서비스가 아닌 주소)
     * 서비스 ID·contextRoot 는 공통 head 의 <meta name="service-id">, <meta name="context-path">.
     */
    function meta(name) {
        var m = doc.querySelector('meta[name="' + name + '"]');
        return m ? m.getAttribute('content') : null;
    }

    function contextUrl(path) {
        var ctx = (meta('context-path') || '/').replace(/\/$/, '');
        return ctx + path;
    }

    function serviceId() {
        return meta('service-id') || null;
    }

    function url(rest, otherServiceId) {
        var id = otherServiceId || serviceId();
        if (!id) {
            throw new Error('XiperUI.url: 서비스 화면이 아닙니다 (/actions/{서비스ID}/… 에서만). 다른 서비스는 두 번째 인자로');
        }
        return contextUrl('/actions/' + id + (rest || ''));
    }

    /** CSRF 토큰: fragments/common :: head 의 <meta name="csrf-token">. */
    function csrfToken() {
        var meta = doc.querySelector('meta[name="csrf-token"]');
        return meta ? meta.getAttribute('content') : null;
    }

    // ------------------------------------------------------------------ 공통 도구
    function el(tag, className, text) {
        var e = doc.createElement(tag);
        if (className) { e.className = className; }
        if (text != null) { e.textContent = text; }
        return e;
    }

    function sameSitePath(url) {
        // 레이어 팝업·ajax 는 이 사이트 경로만 허용 (외부 HTML 삽입·오픈 리다이렉트 방지)
        return typeof url === 'string' && url.charAt(0) === '/' && url.charAt(1) !== '/' && url.charAt(1) !== '\\';
    }

    // ------------------------------------------------------------------ Toast
    var toastBox;

    /**
     * @param {string} text
     * @param {{type?: 'success'|'info'|'warn'|'error', duration?: number}} [options]
     *        duration 기본 3초, error 는 6초. 0 이면 닫기 버튼을 누를 때까지.
     */
    function toast(text, options) {
        options = options || {};
        var type = options.type || 'success';
        if (!toastBox) {
            toastBox = el('div', 'ui-toast-box');
            toastBox.setAttribute('aria-live', 'polite');
            doc.body.appendChild(toastBox);
        }
        var item = el('div', 'ui-toast ui-toast-' + type);
        item.setAttribute('role', type === 'error' ? 'alert' : 'status');
        item.appendChild(el('span', 'ui-toast-text', text));
        var close = el('button', 'ui-toast-close', '×');
        close.type = 'button';
        close.setAttribute('aria-label', t('js.close'));
        item.appendChild(close);
        toastBox.appendChild(item);

        var removed = false;
        function remove() {
            if (removed) { return; }
            removed = true;
            item.classList.add('ui-hide');
            setTimeout(function () { item.remove(); }, 200);
        }
        close.addEventListener('click', remove);
        var duration = options.duration != null ? options.duration : (type === 'error' ? 6000 : 3000);
        if (duration > 0) {
            var timer = setTimeout(remove, duration);
            // 마우스를 올리면 읽는 동안 사라지지 않게
            item.addEventListener('mouseenter', function () { clearTimeout(timer); });
            item.addEventListener('mouseleave', function () { timer = setTimeout(remove, 1500); });
        }
        return { close: remove };
    }

    // ------------------------------------------------------------------ Dialog 공통 (<dialog> 사용)
    /**
     * <dialog> 기반 창. showModal() 이 포커스 가두기·Esc 닫기·배경 차단을 해 준다.
     * 닫힐 때 resolve(value). Esc 로 닫으면 value = undefined.
     */
    function openDialog(className, build) {
        var dialog = el('dialog', 'ui-dialog ' + className);
        var resolveFn;
        var result = new Promise(function (resolve) { resolveFn = resolve; });
        var closed = false;
        var value;

        function close(v) {
            if (closed) { return; }
            closed = true;
            value = v;
            dialog.close();
        }
        dialog.addEventListener('close', function () {
            closed = true;
            if (global.XiperPage) { global.XiperPage.unmount(dialog); }
            dialog.remove();
            resolveFn(value);
        });
        // 배경(dialog 바깥 영역) 클릭으로 닫기는 하지 않는다 — 입력 중 실수로 닫히는 것 방지

        build(dialog, close);
        doc.body.appendChild(dialog);
        dialog.showModal();
        return { element: dialog, close: close, result: result };
    }

    function header(title, close) {
        var h = el('div', 'ui-dialog-header');
        h.appendChild(el('h2', 'ui-dialog-title', title || ''));
        var x = el('button', 'ui-dialog-x', '×');
        x.type = 'button';
        x.setAttribute('aria-label', t('js.close'));
        x.addEventListener('click', function () { close(undefined); });
        h.appendChild(x);
        return h;
    }

    // ------------------------------------------------------------------ Message (alert / confirm)
    /**
     * @param {string} text  줄바꿈(\n)은 그대로 표시
     * @param {{title?: string, type?: 'info'|'warn'|'error', detail?: string, okText?: string}} [options]
     * @returns {Promise<void>}
     */
    function alert(text, options) {
        options = options || {};
        return openDialog('ui-message ui-message-' + (options.type || 'info'), function (dialog, close) {
            dialog.setAttribute('role', 'alertdialog');
            dialog.appendChild(header(options.title || t('js.alert'), close));
            var body = el('div', 'ui-dialog-body');
            body.appendChild(el('p', 'ui-message-text', text));
            if (options.detail) {
                body.appendChild(el('p', 'ui-message-detail', options.detail));
            }
            dialog.appendChild(body);
            var foot = el('div', 'ui-dialog-footer');
            var ok = el('button', 'btn primary', options.okText || t('js.ok'));
            ok.type = 'button';
            ok.autofocus = true;
            ok.addEventListener('click', function () { close(); });
            foot.appendChild(ok);
            dialog.appendChild(foot);
        }).result;
    }

    /**
     * @returns {Promise<boolean>} 확인 true, 취소·Esc false
     */
    function confirm(text, options) {
        options = options || {};
        return openDialog('ui-message ui-message-' + (options.type || 'warn'), function (dialog, close) {
            dialog.setAttribute('role', 'alertdialog');
            dialog.appendChild(header(options.title || t('js.confirm'), close));
            var body = el('div', 'ui-dialog-body');
            body.appendChild(el('p', 'ui-message-text', text));
            dialog.appendChild(body);
            var foot = el('div', 'ui-dialog-footer');
            var cancel = el('button', 'btn', options.cancelText || t('js.cancel'));
            cancel.type = 'button';
            cancel.autofocus = true;          // 기본 포커스는 취소 (실수로 Enter → 삭제 방지)
            cancel.addEventListener('click', function () { close(false); });
            var ok = el('button', 'btn ' + (options.danger ? 'danger' : 'primary'), options.okText || t('js.ok'));
            ok.type = 'button';
            ok.addEventListener('click', function () { close(true); });
            foot.appendChild(cancel);
            foot.appendChild(ok);
            dialog.appendChild(foot);
        }).result.then(function (v) { return v === true; });
    }

    /** 서버 오류 응답(ErrorResponse) → 메시지 창. 추적 ID 를 같이 보여 줘서 문의 시 바로 찾을 수 있게. */
    function errorAlert(error) {
        var res = error && error.response;
        var detail = res && res.traceId ? t('js.traceId') + ': ' + res.traceId : null;
        var text = (res && res.message) || (error && error.message) || t('js.errorDefault');
        if (res && res.fieldErrors && res.fieldErrors.length) {
            text += '\n' + res.fieldErrors.map(function (f) { return '· ' + f.message; }).join('\n');
        }
        return alert(text, { title: t('js.error'), type: 'error', detail: detail });
    }

    // ------------------------------------------------------------------ Layer popup
    /**
     * 레이어 팝업.
     *  - url: 이 사이트의 HTML 조각 주소 (Thymeleaf 조각을 돌려주는 컨트롤러). 내부 <script> 는 실행되지 않는다.
     *  - content: Element (화면에 미리 숨겨 둔 영역 등). 닫으면 원래 자리로 돌려놓는다.
     *  - 팝업 안에서 [data-popup-value] 요소를 누르면 그 값(JSON 이면 객체)으로 닫히고 result 가 resolve.
     *    [data-popup-close] 는 값 없이 닫기.
     *
     * @param {{title: string, url?: string, content?: Element, width?: number|string}} options
     * @returns {{element: HTMLDialogElement, close: function(*=), result: Promise<*>}}
     */
    function popup(options) {
        var placeholder = null;
        var handle = openDialog('ui-popup', function (dialog, close) {
            if (options.width) {
                dialog.style.width = typeof options.width === 'number' ? options.width + 'px' : options.width;
            }
            dialog.setAttribute('aria-label', options.title || t('js.popup'));
            dialog.appendChild(header(options.title, close));
            var body = el('div', 'ui-dialog-body ui-popup-body');
            dialog.appendChild(body);

            if (options.content) {
                placeholder = doc.createComment('popup-content');
                options.content.parentNode.insertBefore(placeholder, options.content);
                options.content.hidden = false;
                body.appendChild(options.content);
            } else if (options.url) {
                if (!sameSitePath(options.url)) {
                    throw new Error('popup url 은 사이트 내부 경로만 가능: ' + options.url);
                }
                loadInto(body, options.url);
                // 팝업 안 검색·페이지 이동: form[data-popup-reload] 제출 → 같은 주소 + 입력값으로 다시 불러오기
                body.addEventListener('submit', function (event) {
                    var form = event.target.closest('form[data-popup-reload]');
                    if (!form) { return; }
                    event.preventDefault();
                    var q = new URLSearchParams(new FormData(form)).toString();
                    loadInto(body, options.url.split('?')[0] + (q ? '?' + q : ''));
                });
            }

            body.addEventListener('click', function (event) {
                var target = event.target.closest('[data-popup-value],[data-popup-close]');
                if (!target || !body.contains(target)) { return; }
                event.preventDefault();
                if (target.hasAttribute('data-popup-close')) {
                    close(undefined);
                    return;
                }
                close(popupValue(target));
            });
        });
        if (placeholder) {
            handle.result.then(function () {
                options.content.hidden = true;
                placeholder.parentNode.insertBefore(options.content, placeholder);
                placeholder.remove();
            });
        }
        if (options.onClose) {
            handle.result.then(options.onClose);
        }
        return handle;
    }

    /** 같은 사이트 HTML 조각을 영역에 넣는다. 내부 <script> 는 실행되지 않는다. */
    function loadInto(body, url) {
        body.textContent = '';
        var spin = loaderInto(body);
        return request('GET', url, undefined, { accept: 'text/html' })
            .then(function (html) {
                if (global.XiperPage) { global.XiperPage.unmount(body); }   // 다시 불러오면 이전 내용 정리
                body.innerHTML = html;      // 같은 사이트 서버 템플릿(th:text 로 escape 된 출력)만 들어온다
                // 조각 안의 data-page / data-component 시작 (조각의 <script> 는 실행되지 않으므로 이 방식으로)
                if (global.XiperPage) { global.XiperPage.mount(body); }
                var first = body.querySelector('input, select, textarea, button, a[href]');
                if (first) { first.focus(); }
            })
            .catch(function (e) {
                spin.remove();
                body.appendChild(el('p', 'ui-message-text error', e.message));
            });
    }

    /** data-value-id="1" data-value-title="…" → {id: "1", title: "…"}. 없으면 data-popup-value 문자열. */
    function popupValue(target) {
        var value = null;
        Object.keys(target.dataset).forEach(function (key) {
            if (key.indexOf('value') === 0 && key.length > 5) {
                value = value || {};
                value[key.charAt(5).toLowerCase() + key.slice(6)] = target.dataset[key];
            }
        });
        return value || target.getAttribute('data-popup-value');
    }

    // ------------------------------------------------------------------ Loader
    var overlay;
    var loadingCount = 0;
    var showTimer;

    /**
     * 전체 화면 로딩. 여러 요청이 겹쳐도 마지막 요청이 끝날 때 사라진다 (개수 세기).
     * 300ms 안에 끝나는 요청은 표시하지 않는다 (깜빡임 방지).
     */
    var loader = {
        show: function (text) {
            loadingCount++;
            if (loadingCount > 1) { return; }
            showTimer = setTimeout(function () {
                if (!overlay) {
                    overlay = el('div', 'ui-loader-overlay');
                    overlay.setAttribute('role', 'progressbar');
                    overlay.setAttribute('aria-busy', 'true');
                    overlay.appendChild(el('div', 'ui-spinner'));
                    overlay.appendChild(el('div', 'ui-loader-text'));
                    doc.body.appendChild(overlay);
                }
                overlay.querySelector('.ui-loader-text').textContent = text || t('js.processing');
                overlay.classList.add('ui-show');
            }, 300);
        },
        hide: function () {
            loadingCount = Math.max(0, loadingCount - 1);
            if (loadingCount > 0) { return; }
            clearTimeout(showTimer);
            if (overlay) { overlay.classList.remove('ui-show'); }
        },
        /** promise 가 끝날 때까지 로딩 표시. */
        wrap: function (promise, text) {
            loader.show(text);
            return Promise.resolve(promise).finally(loader.hide);
        }
    };

    /** 영역 안 로딩 표시 (팝업 본문·트리 하위 노드 등). 반환값.remove() 로 제거. */
    function loaderInto(container) {
        var box = el('div', 'ui-inline-loader');
        box.appendChild(el('span', 'ui-spinner ui-spinner-sm'));
        box.appendChild(el('span', null, t('js.loading')));
        container.appendChild(box);
        return box;
    }

    // ------------------------------------------------------------------ Ajax
    function request(method, url, body, opts) {
        opts = opts || {};
        if (!sameSitePath(url)) {
            return Promise.reject(new Error('사이트 내부 경로만 호출할 수 있습니다: ' + url));
        }
        var headers = { 'Accept': opts.accept || 'application/json', 'X-Requested-With': 'XMLHttpRequest' };
        var multipart = body instanceof FormData;      // 파일 업로드: Content-Type(boundary 포함)은 브라우저가 붙인다
        if (body !== undefined && !multipart) { headers['Content-Type'] = 'application/json'; }
        if (!/^(GET|HEAD|OPTIONS)$/i.test(method)) {
            var token = csrfToken();          // 상태를 바꾸는 요청에는 CSRF 토큰 (서버 CsrfInterceptor)
            if (token) { headers['X-CSRF-TOKEN'] = token; }
        }
        return fetch(url, {
            method: method, headers: headers, credentials: 'same-origin',
            body: body === undefined || multipart ? body : JSON.stringify(body)
        }).then(function (res) {
            return res.text().then(function (text) {
                var isJson = (res.headers.get('Content-Type') || '').indexOf('json') >= 0;
                var data = isJson && text ? JSON.parse(text) : text;
                if (res.ok) { return data; }
                if (res.status === 401) {
                    global.location.href = '/login?redirect=' + encodeURIComponent(location.pathname + location.search);
                }
                var err = new Error((isJson && data && data.message) || (t('js.requestFailed') + ' (' + res.status + ')'));
                err.status = res.status;
                err.response = isJson ? data : null;
                throw err;
            });
        }, function () {
            throw new Error(t('js.networkError'));
        });
    }

    /**
     * JSON 호출. body 가 FormData 면 파일 업로드(multipart)로 보낸다.
     * @param {{loader?: boolean|string, errorAlert?: boolean}} [options]
     *        loader 기본 true(문자열이면 안내 문구), errorAlert 기본 true(실패 시 메시지 창)
     * @returns {Promise<*>} 실패하면 reject(error) — error.response 에 서버 ErrorResponse
     */
    function ajax(method, url, body, options) {
        options = options || {};
        var p = request(method, url, body);
        if (options.loader !== false) {
            p = loader.wrap(p, typeof options.loader === 'string' ? options.loader : undefined);
        }
        if (options.errorAlert !== false) {
            p = p.catch(function (e) {
                if (e.status !== 401) { errorAlert(e); }
                e.alerted = true;          // XiperPage 가 같은 오류를 또 띄우지 않게
                throw e;
            });
        }
        return p;
    }

    // ------------------------------------------------------------------ Progress
    /**
     * 진행률 막대. element 안에 막대를 그린다.
     *   var bar = XiperUI.progress(el);  bar.set(40, '2/5 처리');  bar.done();  bar.fail('실패');
     *   bar.indeterminate('준비 중…')     끝을 모를 때
     */
    function progress(element) {
        element.classList.add('ui-progress');
        element.textContent = '';
        var track = el('div', 'ui-progress-track');
        var fill = el('div', 'ui-progress-fill');
        var label = el('div', 'ui-progress-label');
        track.setAttribute('role', 'progressbar');
        track.setAttribute('aria-valuemin', '0');
        track.setAttribute('aria-valuemax', '100');
        track.appendChild(fill);
        element.appendChild(track);
        element.appendChild(label);

        function state(name) {
            element.classList.remove('ui-progress-done', 'ui-progress-fail', 'ui-progress-indeterminate');
            if (name) { element.classList.add('ui-progress-' + name); }
        }
        var api = {
            set: function (percent, text) {
                var p = Math.max(0, Math.min(100, Math.round(percent)));
                state(null);
                fill.style.width = p + '%';
                track.setAttribute('aria-valuenow', String(p));
                label.textContent = (text ? text + ' · ' : '') + p + '%';
                return api;
            },
            indeterminate: function (text) {
                state('indeterminate');
                fill.style.width = '';
                track.removeAttribute('aria-valuenow');
                label.textContent = text || t('js.progress');
                return api;
            },
            done: function (text) {
                api.set(100, null);
                state('done');
                label.textContent = text || t('js.done');
                return api;
            },
            fail: function (text) {
                state('fail');
                label.textContent = text || t('js.failed');
                return api;
            }
        };
        return api.set(0);
    }

    /**
     * 서버 작업 진행률을 주기적으로 조회해서 막대에 표시.
     * 서버 응답 형식: { percent: 0~100, message: '...', status: 'RUNNING'|'DONE'|'FAILED' }
     * @returns {Promise<*>} DONE 이면 resolve(마지막 응답), FAILED 면 reject
     */
    function pollProgress(bar, url, intervalMs) {
        return new Promise(function (resolve, reject) {
            function tick() {
                request('GET', url).then(function (s) {
                    if (s.status === 'DONE') { bar.done(s.message); resolve(s); return; }
                    if (s.status === 'FAILED') { bar.fail(s.message); reject(new Error(s.message)); return; }
                    bar.set(s.percent, s.message);
                    setTimeout(tick, intervalMs || 500);
                }).catch(function (e) { bar.fail(e.message); reject(e); });
            }
            tick();
        });
    }

    // ------------------------------------------------------------------ Tree
    /**
     * 트리 (WAI-ARIA treeview: ↑↓ 이동, → 펼치기, ← 접기, Enter 선택, Space 체크).
     *
     * 노드: { id, label, children?: [노드], leaf?: boolean, checked?: boolean, data?: 아무 값 }
     *   children 이 없고 leaf 가 false 면 펼칠 때 url?parentId={id} 로 하위 노드를 가져온다 (지연 로딩).
     *
     * @param {Element} element
     * @param {{data?: Array, url?: string, checkable?: boolean, expandAll?: boolean,
     *          onSelect?: function(node), onCheck?: function(checkedNodes)}} options
     * @returns {{reload, getChecked, getSelected, expandAll, collapseAll, find}}
     */
    function tree(element, options) {
        options = options || {};
        var nodes = {};                // id → { node, li }
        var selected = null;
        element.classList.add('ui-tree');
        element.setAttribute('role', 'tree');
        if (options.checkable) { element.setAttribute('aria-multiselectable', 'true'); }

        function loadChildren(parentId) {
            if (!options.url) { return Promise.resolve([]); }
            var url = options.url + (parentId == null ? '' : (options.url.indexOf('?') >= 0 ? '&' : '?')
                + 'parentId=' + encodeURIComponent(parentId));
            return request('GET', url);
        }

        function render(list, ul, level) {
            list.forEach(function (node) {
                var li = el('li', 'ui-tree-node');
                li.setAttribute('role', 'treeitem');
                li.setAttribute('aria-level', String(level));
                li.tabIndex = -1;
                li.dataset.id = node.id;
                var hasChildren = !node.leaf;
                if (hasChildren) { li.setAttribute('aria-expanded', 'false'); }

                var row = el('div', 'ui-tree-row');
                row.style.paddingLeft = (level - 1) * 18 + 'px';
                var toggle = el('span', 'ui-tree-toggle');
                toggle.setAttribute('aria-hidden', 'true');
                row.appendChild(toggle);
                if (options.checkable) {
                    var cb = el('input', 'ui-tree-check');
                    cb.type = 'checkbox';
                    cb.tabIndex = -1;
                    cb.checked = !!node.checked;
                    cb.setAttribute('aria-label', node.label);
                    row.appendChild(cb);
                    li.setAttribute('aria-checked', String(!!node.checked));
                }
                row.appendChild(el('span', 'ui-tree-label', node.label));
                li.appendChild(row);
                ul.appendChild(li);
                nodes[node.id] = { node: node, li: li, loaded: Array.isArray(node.children) };

                if (Array.isArray(node.children) && node.children.length) {
                    var childUl = el('ul', 'ui-tree-group');
                    childUl.setAttribute('role', 'group');
                    childUl.hidden = true;
                    render(node.children, childUl, level + 1);
                    li.appendChild(childUl);
                }
            });
        }

        function entryOf(li) { return nodes[li.dataset.id]; }

        function expand(li, open) {
            if (!li.hasAttribute('aria-expanded')) { return Promise.resolve(); }
            var entry = entryOf(li);
            var group = li.querySelector(':scope > ul');
            if (!open) {
                li.setAttribute('aria-expanded', 'false');
                if (group) { group.hidden = true; }
                return Promise.resolve();
            }
            if (!entry.loaded) {
                entry.loaded = true;
                var spin = loaderInto(li);
                return loadChildren(entry.node.id).then(function (children) {
                    spin.remove();
                    entry.node.children = children;
                    if (!children.length) {
                        li.removeAttribute('aria-expanded');
                        return;
                    }
                    var ul = el('ul', 'ui-tree-group');
                    ul.setAttribute('role', 'group');
                    render(children, ul, Number(li.getAttribute('aria-level')) + 1);
                    li.appendChild(ul);
                    if (options.checkable && entry.node.checked) { cascade(li, true); }
                    li.setAttribute('aria-expanded', 'true');
                }).catch(function (e) {
                    spin.remove();
                    entry.loaded = false;
                    toast(e.message, { type: 'error' });
                });
            }
            li.setAttribute('aria-expanded', 'true');
            if (group) { group.hidden = false; }
            return Promise.resolve();
        }

        function select(li) {
            if (selected) { selected.removeAttribute('aria-selected'); selected.tabIndex = -1; }
            selected = li;
            li.setAttribute('aria-selected', 'true');
            li.tabIndex = 0;
            li.focus();
            if (options.onSelect) { options.onSelect(entryOf(li).node); }
        }

        function setChecked(li, checked) {
            var entry = entryOf(li);
            entry.node.checked = checked;
            li.setAttribute('aria-checked', String(checked));
            var cb = li.querySelector(':scope > .ui-tree-row > .ui-tree-check');
            if (cb) { cb.checked = checked; cb.indeterminate = false; }
        }

        /** 부모를 체크하면 자식 전체, 자식 상태에 따라 부모는 체크/부분 체크. */
        function cascade(li, checked) {
            li.querySelectorAll('.ui-tree-node').forEach(function (child) { setChecked(child, checked); });
        }

        function refreshParents(li) {
            var parentLi = li.parentElement && li.parentElement.closest('.ui-tree-node');
            while (parentLi && element.contains(parentLi)) {
                var kids = parentLi.querySelectorAll(':scope > ul > .ui-tree-node');
                var all = Array.prototype.every.call(kids, function (k) { return entryOf(k).node.checked; });
                var some = Array.prototype.some.call(kids, function (k) {
                    var cb = k.querySelector(':scope > .ui-tree-row > .ui-tree-check');
                    return entryOf(k).node.checked || (cb && cb.indeterminate);
                });
                setChecked(parentLi, all);
                var pcb = parentLi.querySelector(':scope > .ui-tree-row > .ui-tree-check');
                if (pcb) { pcb.indeterminate = !all && some; }
                parentLi.setAttribute('aria-checked', all ? 'true' : (some ? 'mixed' : 'false'));
                parentLi = parentLi.parentElement && parentLi.parentElement.closest('.ui-tree-node');
            }
        }

        function toggleCheck(li) {
            var checked = !entryOf(li).node.checked;
            setChecked(li, checked);
            cascade(li, checked);
            refreshParents(li);
            if (options.onCheck) { options.onCheck(api.getChecked()); }
        }

        function visibleItems() {
            return Array.prototype.filter.call(element.querySelectorAll('.ui-tree-node'), function (li) {
                return li.offsetParent !== null;
            });
        }

        element.addEventListener('click', function (event) {
            var li = event.target.closest('.ui-tree-node');
            if (!li || !element.contains(li)) { return; }
            if (event.target.classList.contains('ui-tree-check')) {
                // preventDefault 하면 핸들러 뒤에 브라우저가 체크 상태를 되돌린다 → 그대로 두고 상태만 맞춘다
                toggleCheck(li);
                return;
            }
            if (event.target.classList.contains('ui-tree-toggle')) {
                expand(li, li.getAttribute('aria-expanded') !== 'true');
                return;
            }
            select(li);
        });
        element.addEventListener('dblclick', function (event) {
            var li = event.target.closest('.ui-tree-node');
            if (li) { expand(li, li.getAttribute('aria-expanded') !== 'true'); }
        });
        element.addEventListener('keydown', function (event) {
            var li = doc.activeElement && doc.activeElement.closest('.ui-tree-node');
            if (!li || !element.contains(li)) { return; }
            var items = visibleItems();
            var i = items.indexOf(li);
            switch (event.key) {
                case 'ArrowDown': if (items[i + 1]) { select(items[i + 1]); } break;
                case 'ArrowUp': if (items[i - 1]) { select(items[i - 1]); } break;
                case 'ArrowRight':
                    if (li.getAttribute('aria-expanded') === 'false') { expand(li, true); }
                    else if (items[i + 1] && items[i + 1].parentElement.closest('.ui-tree-node') === li) { select(items[i + 1]); }
                    break;
                case 'ArrowLeft':
                    if (li.getAttribute('aria-expanded') === 'true') { expand(li, false); }
                    else {
                        var parent = li.parentElement.closest('.ui-tree-node');
                        if (parent && element.contains(parent)) { select(parent); }
                    }
                    break;
                case 'Home': if (items[0]) { select(items[0]); } break;
                case 'End': if (items.length) { select(items[items.length - 1]); } break;
                case ' ': if (options.checkable) { toggleCheck(li); } break;
                case 'Enter': if (options.onSelect) { options.onSelect(entryOf(li).node); } break;
                default: return;
            }
            event.preventDefault();
        });

        var api = {
            reload: function () {
                element.textContent = '';
                nodes = {};
                selected = null;
                var data = options.data ? Promise.resolve(options.data) : loadChildren(null);
                var spin = loaderInto(element);
                return data.then(function (list) {
                    spin.remove();
                    var ul = el('ul', 'ui-tree-root');
                    render(list, ul, 1);
                    element.appendChild(ul);
                    var first = element.querySelector('.ui-tree-node');
                    if (first) { first.tabIndex = 0; }      // Tab 으로 트리에 들어올 수 있게
                    if (options.expandAll) { api.expandAll(); }
                }).catch(function (e) {
                    spin.remove();
                    element.appendChild(el('p', 'ui-message-text error', e.message));
                });
            },
            /** 체크된 노드 (부모가 체크되어 있으면 아직 안 펼친 자식은 포함되지 않는다 — 부모 id 로 처리). */
            getChecked: function () {
                return Object.keys(nodes).map(function (k) { return nodes[k].node; })
                    .filter(function (n) { return n.checked; });
            },
            getSelected: function () { return selected ? entryOf(selected).node : null; },
            find: function (id) { return nodes[id] ? nodes[id].node : null; },
            /** 이미 받은 노드만 펼친다 (지연 로딩 노드를 전부 불러오지 않음). */
            expandAll: function () {
                Object.keys(nodes).forEach(function (k) { if (nodes[k].loaded) { expand(nodes[k].li, true); } });
            },
            collapseAll: function () {
                Object.keys(nodes).forEach(function (k) { expand(nodes[k].li, false); });
            }
        };
        api.ready = api.reload();
        return api;
    }

    // ------------------------------------------------------------------ 선언형 동작 (인라인 이벤트 대체)
    doc.addEventListener('submit', function (event) {
        var form = event.target;
        if (!form.matches || !form.matches('form[data-confirm]') || form.dataset.confirmed === 'true') { return; }
        event.preventDefault();
        confirm(form.getAttribute('data-confirm'), { danger: true }).then(function (ok) {
            if (ok) {
                form.dataset.confirmed = 'true';
                form.requestSubmit ? form.requestSubmit() : form.submit();
            }
        });
    });
    doc.addEventListener('click', function (event) {
        if (event.target.closest && event.target.closest('[data-history-back]')) {
            event.preventDefault();
            global.history.back();
        }
    });

    global.XiperUI = {
        url: url,
        contextUrl: contextUrl,
        serviceId: serviceId,
        t: t,
        csrfToken: csrfToken,
        toast: toast,
        alert: alert,
        confirm: confirm,
        errorAlert: errorAlert,
        popup: popup,
        loader: loader,
        ajax: ajax,
        request: request,
        progress: progress,
        pollProgress: pollProgress,
        tree: tree
    };
})(window);
