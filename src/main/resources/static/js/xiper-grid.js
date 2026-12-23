/*
 * XiperGrid — 서버(grids/*.xml) 정의로 Tabulator 그리드를 만든다.
 *
 *   <div id="postGrid" data-grid="posts" data-search-form="postGridSearch"></div>
 *   XiperGrid.create(document.getElementById('postGrid'), { message: 메시지_요소 });
 *
 * 1) GET /api/grids/{id}/meta 로 컬럼 정의를 받고
 * 2) 정렬·페이징은 서버에서 (sortMode="server"면 헤더 클릭 → ?sort=field,dir)
 * 3) editable 컬럼은 더블클릭 수정 → PATCH /api/grids/{id}/rows/{key}
 *
 * 화면별 JS 에 컬럼을 다시 적지 않는다. 컬럼을 바꾸려면 XML 만 고친다.
 */
(function (global) {
    'use strict';

    /** 문구: 서버 messages 의 js.* (XiperUI.t). XiperUI 가 없으면 키 그대로. */
    function t(key, fallback) {
        return global.XiperUI ? global.XiperUI.t(key, fallback) : (fallback || key);
    }

    function lang() {
        return {
            pagination: {
                page_size: t('js.grid.pageSize'), page_title: t('js.grid.page'),
                first: t('js.grid.first'), first_title: t('js.grid.firstTitle'),
                last: t('js.grid.last'), last_title: t('js.grid.lastTitle'),
                prev: t('js.grid.prev'), prev_title: t('js.grid.prevTitle'),
                next: t('js.grid.next'), next_title: t('js.grid.nextTitle'),
                all: t('js.grid.all'),
                counter: { showing: '', of: t('js.grid.of'), rows: t('js.grid.rows'), pages: t('js.grid.pages') }
            },
            data: { loading: t('js.loading'), error: t('js.grid.loadError') }
        };
    }

    var EDITORS = { text: 'input', textarea: 'textarea', number: 'number', select: 'list', checkbox: 'tickCross', date: 'date' };

    /** 서버 JSON 호출 — XiperUI.request (CSRF 헤더·401 → 로그인·오류 응답 해석) 를 쓴다. */
    function request(method, url, body) {
        if (!global.XiperUI) {
            return Promise.reject(new Error('xiper-ui.js 가 먼저 로드되어야 합니다.'));
        }
        return global.XiperUI.request(method, url, body);
    }

    /** link="/actions/post/{id}" → 행 값으로 치환 (contextRoot 는 자동). 외부 주소는 서버가 XML 로드 때 거부한다. */
    function linkFormatter(template) {
        return function (cell) {
            var row = cell.getRow().getData();
            var a = document.createElement('a');
            a.href = global.XiperUI.contextUrl(template).replace(/\{([a-zA-Z0-9]+)}/g, function (_, f) {
                return encodeURIComponent(row[f] == null ? '' : row[f]);
            });
            a.textContent = cell.getValue() == null ? '' : cell.getValue();   // textContent → 자동 escape
            return a;
        };
    }

    function toColumn(col) {
        var c = {
            title: col.title,
            field: col.field,
            hozAlign: col.align,
            headerHozAlign: col.align,
            headerSort: col.sortable,
            visible: col.visible
        };
        if (col.width) { c.width = col.width; }
        if (col.minWidth) { c.minWidth = col.minWidth; }
        if (col.link) { c.formatter = linkFormatter(col.link); }

        var lookup = null;
        if (col.options) {
            lookup = {};
            col.options.forEach(function (o) { lookup[o.value] = o.label; });
            if (!col.link) {
                c.formatter = 'lookup';
                c.formatterParams = lookup;
            }
        }
        if (col.editable) {
            c.editor = EDITORS[col.editor] || 'input';
            if (c.editor === 'list') {
                c.editorParams = { values: lookup || {} };
            }
            if (c.editor === 'input' || c.editor === 'textarea') {
                c.editorParams = col.maxLength ? { elementAttributes: { maxlength: String(col.maxLength) } } : {};
            }
            var validators = [];
            if (col.required) { validators.push('required'); }
            if (col.maxLength) { validators.push('maxLength:' + col.maxLength); }
            if (validators.length) { c.validator = validators; }
            c.cssClass = 'grid-editable';
        }
        return c;
    }

    function searchParams(form) {
        var params = new URLSearchParams();
        if (form) {
            new FormData(form).forEach(function (value, name) {
                if (typeof value === 'string' && value.trim() !== '') {
                    params.append(name, value.trim());
                }
            });
        }
        return params;
    }

    function create(element, options) {
        options = options || {};
        var gridId = element.dataset.grid;
        var form = element.dataset.searchForm ? document.getElementById(element.dataset.searchForm) : null;
        // 지금 화면의 서비스 아래 그리드 API (/actions/{서비스ID}/api/grids/{id}) — XML service 속성과 같아야 열린다
        var base = global.XiperUI.url('/api/grids/' + encodeURIComponent(gridId));
        var messageEl = options.message;

        function show(text, isError) {
            // 공통 toast 가 있으면 저장 결과·오류는 toast 로 (메시지 영역은 비워 둠)
            if (text && global.XiperUI) {
                global.XiperUI.toast(text, { type: isError ? 'error' : 'success' });
                return;
            }
            if (!messageEl) { return; }
            messageEl.textContent = text || '';
            messageEl.classList.toggle('error', !!isError);
        }

        return request('GET', base + '/meta').then(function (meta) {
            var serverSort = meta.sortMode === 'server';
            var table = new global.Tabulator(element, {
                layout: 'fitColumns',
                locale: 'xiper',
                langs: { xiper: lang() },
                placeholder: t('js.grid.empty'),
                index: meta.rowKey,
                columns: meta.columns.map(toColumn),

                // 데이터: 서버 페이징
                ajaxURL: base + '/data',
                pagination: true,
                paginationMode: 'remote',
                paginationSize: meta.pageSize,
                paginationSizeSelector: meta.pageSizes,
                paginationCounter: 'rows',

                // 정렬: server → ORDER BY (전체 데이터), client → 받은 페이지 안에서만
                sortMode: serverSort ? 'remote' : 'local',
                initialSort: meta.defaultSort.map(function (s) { return { column: s.field, dir: s.dir }; }),
                columnHeaderSortMulti: true,

                // ajaxRequestFunc 를 직접 주면 Tabulator 는 ajaxURLGenerator 를 부르지 않는다 → 주소를 여기서 만든다.
                // ?page=1&size=10&sort=title,asc&sort=id,desc&keyword=…
                ajaxRequestFunc: function (url, config, params) {
                    var q = searchParams(form);
                    q.set('page', params.page || 1);
                    q.set('size', params.size || meta.pageSize);
                    (params.sort || []).forEach(function (s) { q.append('sort', s.field + ',' + s.dir); });
                    return request('GET', url + '?' + q.toString()).catch(function (e) { show(e.message, true); throw e; });
                },

                // 수정: 더블클릭 (한 번 클릭은 링크·선택용)
                editTriggerEvent: 'dblclick'
            });

            table.on('dataLoaded', function () { show(''); });
            table.on('validationFailed', function (cell, value, validators) {
                var v = validators[0] && validators[0].type;
                show(cell.getColumn().getDefinition().title + ': '
                    + t(v === 'required' ? 'js.grid.required' : (v === 'maxLength' ? 'js.grid.tooLong' : 'js.grid.invalid')), true);
            });
            table.on('cellEdited', function (cell) {
                var row = cell.getRow();
                var key = row.getData()[meta.rowKey];
                var change = {};
                change[cell.getField()] = cell.getValue();
                request('PATCH', base + '/rows/' + encodeURIComponent(key), change)
                    .then(function (updated) {
                        row.update(updated);              // 서버가 정한 값(수정 경과 등)으로 갱신
                        if (options.onSaved) { options.onSaved(updated); }
                        show(t('js.saved'));
                    })
                    .catch(function (e) {
                        cell.restoreOldValue();
                        var fe = e.response && e.response.fieldErrors && e.response.fieldErrors[0];
                        show(fe ? fe.message : e.message, true);
                    });
            });

            if (form) {
                form.addEventListener('submit', function (event) {
                    event.preventDefault();
                    table.setPage(1);
                });
            }
            return table;
        }).catch(function (e) {
            show(e.message, true);
            throw e;
        });
    }

    global.XiperGrid = { create: create };
})(window);
