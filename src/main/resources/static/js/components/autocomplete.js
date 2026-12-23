/*
 * 자동완성 입력칸: 검색어를 치면 서버에서 찾아 목록으로 보이고, 고르면 값(value)을 hidden 으로 담는다.
 *   <div data-component="autocomplete" data-name="owner" data-source="users"
 *        data-columns="userName,deptName" data-field="ownerId" data-label="담당자"></div>
 *
 * data-source      검색 대상 = 서버 AutocompleteSource 의 id (필수)
 * data-columns     목록에 보일 항목과 순서 (쉼표). 없으면 전부. 제목은 messages 의 autocomplete.{source}.{항목}
 * data-field       form 으로 보낼 이름 (hidden). 없으면 보내지 않음
 * data-value/-text 처음 값과 보일 글자 (수정 화면)
 * data-label(화면 읽기용 이름) data-input-id(<label for>) data-placeholder data-min-length(1) data-limit(10) data-required="true"
 *
 * 이벤트: change(고른 항목 {value, text, fields} 또는 null)   공개 기능: value(), item(), set(value, text), clear(), focus()
 * 목록에서 고르지 않은 글자는 값이 아니다 — 입력칸이 오류 상태가 되어 form 이 제출되지 않는다.
 */
(function () {
    'use strict';

    var DELAY = 250;            // 입력이 멈춘 뒤 검색까지 (ms)
    var sequence = 0;           // 요소 id 용

    function make(tag, className, text) {
        var node = document.createElement(tag);
        if (className) { node.className = className; }
        if (text != null) { node.textContent = text; }
        return node;
    }

    XiperPage.component('autocomplete', {
        create: function (el, options, ctx) {
            if (!options.source) { throw new Error('autocomplete[' + ctx.name + ']: data-source 필요'); }
            var t = ctx.t;
            var id = 'autocomplete-' + (++sequence);
            var url = XiperUI.url('/api/autocomplete/' + encodeURIComponent(options.source));
            var minLength = Number(options.minLength) || 1;
            var selected = null;
            var items = [];
            var active = -1;
            var timer = null;
            var request = 0;        // 늦게 온 이전 검색 결과를 버리기 위한 번호

            el.classList.add('autocomplete');
            el.textContent = '';
            var input = make('input', 'autocomplete-input');
            input.type = 'text';
            input.autocomplete = 'off';
            input.maxLength = 100;
            input.id = options.inputId || id + '-input';
            input.placeholder = options.placeholder || '';
            input.required = options.required === 'true';
            if (options.label) { input.setAttribute('aria-label', options.label); }
            input.setAttribute('role', 'combobox');
            input.setAttribute('aria-autocomplete', 'list');
            input.setAttribute('aria-expanded', 'false');
            input.setAttribute('aria-controls', id + '-list');
            var hidden = make('input');
            hidden.type = 'hidden';
            if (options.field) { hidden.name = options.field; }
            var panel = make('div', 'autocomplete-panel');
            panel.hidden = true;
            var head = make('div', 'autocomplete-row autocomplete-head');
            head.setAttribute('aria-hidden', 'true');
            var list = make('div', 'autocomplete-list');
            list.id = id + '-list';
            list.setAttribute('role', 'listbox');
            list.setAttribute('aria-label', options.label || options.placeholder || options.source);
            var note = make('div', 'autocomplete-note');
            note.setAttribute('role', 'status');
            [head, list, note].forEach(function (n) { panel.appendChild(n); });
            [input, hidden, panel].forEach(function (n) { el.appendChild(n); });

            function select(item, silent) {
                var changed = (selected && selected.value) !== (item && item.value);
                selected = item;
                hidden.value = item ? item.value : '';
                if (item) { input.value = item.text; }
                input.setCustomValidity(!item && input.value.trim() ? t('js.autocomplete.pick') : '');
                if (changed && !silent) { ctx.emit('change', item); }
            }

            function open() {
                panel.hidden = false;
                input.setAttribute('aria-expanded', 'true');
            }

            /** 목록을 닫고 진행 중인 검색도 버린다. */
            function close() {
                clearTimeout(timer);
                request++;
                panel.hidden = true;
                items = [];
                activate(-1);
                input.setAttribute('aria-expanded', 'false');
            }

            function activate(index) {
                active = index;
                Array.prototype.forEach.call(list.children, function (row, i) {
                    row.setAttribute('aria-selected', String(i === index));
                });
                if (index >= 0) {
                    input.setAttribute('aria-activedescendant', list.children[index].id);
                    list.children[index].scrollIntoView({ block: 'nearest' });
                } else {
                    input.removeAttribute('aria-activedescendant');
                }
            }

            function show(result) {
                items = result.items;
                panel.style.setProperty('--autocomplete-columns', result.columns.length);
                head.textContent = '';
                head.hidden = !items.length || result.columns.length < 2;
                result.columns.forEach(function (c) { head.appendChild(make('span', null, c.label)); });
                list.textContent = '';
                items.forEach(function (item, i) {
                    var row = make('div', 'autocomplete-row autocomplete-option');
                    row.id = id + '-' + i;
                    row.setAttribute('role', 'option');
                    result.columns.forEach(function (c) {
                        var value = item.fields[c.field];
                        var cell = make('span', null, value == null ? '' : String(value));
                        cell.title = cell.textContent;
                        row.appendChild(cell);
                    });
                    row.addEventListener('click', function () { select(item); close(); });
                    list.appendChild(row);
                });
                activate(-1);
                note.textContent = !items.length ? t('js.autocomplete.empty')
                    : result.more ? t('js.autocomplete.more', null, items.length) : t('js.autocomplete.count', null, items.length);
                open();
            }

            function search() {
                var keyword = input.value.trim();
                if (keyword.length < minLength) { close(); return; }
                var mine = ++request;
                var query = '?q=' + encodeURIComponent(keyword) + '&limit=' + (Number(options.limit) || 10)
                    + '&fields=' + encodeURIComponent((options.columns || '').replace(/\s/g, ''));
                XiperUI.ajax('GET', url + query, undefined, { loader: false, errorAlert: false }).then(function (result) {
                    if (mine === request) { show(result); }
                }, function (e) {
                    if (mine !== request) { return; }
                    show({ columns: [], items: [], more: false });
                    note.textContent = e.message;
                });
            }

            input.addEventListener('input', function () {
                select(null);           // 글자를 고치면 이전 선택은 무효
                clearTimeout(timer);
                timer = setTimeout(search, DELAY);
            });
            input.addEventListener('keydown', function (e) {
                if (e.isComposing || e.keyCode === 229) { return; }      // 한글 조합 중의 Enter·화살표
                var opened = !panel.hidden;
                if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
                    e.preventDefault();
                    if (!opened) { if (!selected) { search(); } return; }
                    if (items.length) {
                        var step = e.key === 'ArrowDown' ? 1 : -1;
                        activate(active < 0 ? (step > 0 ? 0 : items.length - 1) : (active + step + items.length) % items.length);
                    }
                } else if (e.key === 'Enter' && opened) {
                    e.preventDefault();         // 목록이 열려 있으면 form 제출이 아니라 선택
                    if (active >= 0) { select(items[active]); close(); }
                } else if (e.key === 'Escape' && opened) {
                    e.preventDefault();         // 레이어 팝업 안이면 팝업은 그대로 두고 목록만
                    e.stopPropagation();
                    close();
                }
            });
            input.addEventListener('blur', close);
            panel.addEventListener('mousedown', function (e) { e.preventDefault(); });   // 누르는 동안 입력칸 초점 유지

            var api = {
                value: function () { return selected ? selected.value : null; },
                item: function () { return selected; },
                /** 코드로 값 넣기 (change 이벤트 없음). */
                set: function (value, text) {
                    close();
                    select({ value: String(value), text: text == null ? String(value) : text, fields: {} }, true);
                },
                clear: function () {
                    close();
                    input.value = '';
                    select(null, true);
                },
                focus: function () { input.focus(); },
                _close: close
            };
            if (options.value) { api.set(options.value, options.text); }
            return api;
        },
        destroy: function (instance) { instance._close(); }
    });
})();
