/*
 * 첨부 파일 표: 순번 · 파일명(누르면 다운로드) · 사이즈. 편집 모드면 업로드 · 순서 변경 · 삭제 중 권한이 있는 것.
 *   <div data-component="attachment" data-name="files" data-ref-id="23" data-readonly="true"></div>
 *   (템플릿에서는 fragments/attachment :: box(refId, readonly))
 *
 * 서버: /actions/{지금 화면의 서비스 ID}/api/files/{refId} — 그 서비스의 AttachmentOwner 빈 필요
 * 이벤트: change(파일 목록)   공개 기능: files(), reload()
 * 순서 변경: ▲▼ 버튼(키보드 가능) 또는 행 끌어 놓기. 모든 변경은 바로 저장된다.
 */
XiperPage.component('attachment', {
    create: function (el, options, ctx) {
        var base = XiperUI.url('/api/files/' + encodeURIComponent(options.refId));
        var readonly = options.readonly === 'true';
        var t = ctx.t;
        var state = { files: [], maxCount: 0, maxSize: 0, extensions: [], actions: [] };
        var busy = false;
        var dragged = null;             // 끌고 있는 파일 id

        // ------------------------------------------------------------ 화면 만들기 (문자열은 모두 textContent)
        function make(tag, className, text) {
            var node = document.createElement(tag);
            if (className) { node.className = className; }
            if (text != null) { node.textContent = text; }
            return node;
        }

        function button(className, text, label, action) {
            var b = make('button', className, text);
            b.type = 'button';           // 폼 안에 있어도 제출하지 않게
            if (label) { b.setAttribute('aria-label', label); b.title = label; }
            b.addEventListener('click', action);
            return b;
        }

        el.classList.add('attachment');
        el.textContent = '';
        var bar = make('div', 'attachment-bar');
        var input = make('input');
        input.type = 'file';
        input.multiple = true;
        input.hidden = true;
        input.addEventListener('change', function () {
            var picked = Array.prototype.slice.call(input.files);
            input.value = '';            // 같은 파일을 다시 골라도 change 가 나게
            upload(picked);
        });
        var addButton = button('btn', t('js.attach.add'), null, function () { input.click(); });
        var hint = make('span', 'attachment-hint');
        bar.appendChild(addButton);
        bar.appendChild(input);
        bar.appendChild(hint);
        var note = make('p', 'form-help', t('js.attach.savedNow'));
        if (!readonly) {
            el.appendChild(note);
            el.appendChild(bar);
        }
        var table = make('table', 'board compact attachment-table');
        var head = table.appendChild(make('thead')).appendChild(make('tr'));
        var body = table.appendChild(make('tbody'));
        el.appendChild(table);
        var status = make('p', 'attachment-status');   // 화면 읽기 프로그램에도 결과를 알림
        status.setAttribute('role', 'status');
        el.appendChild(status);

        /** 서버가 허용한 동작만 보인다 (AttachmentOwner.allows). readonly 화면은 허용돼도 조회만. */
        function can(action) {
            return !readonly && state.actions.indexOf(action) >= 0;
        }

        function renderHead() {
            var columns = [['js.attach.no', 'col-seq'], ['js.attach.name', 'col-name'], ['js.attach.size', 'col-size']];
            if (can('REORDER')) { columns.push(['js.attach.order', 'col-order']); }
            if (can('DELETE')) { columns.push(['js.attach.delete', 'col-delete']); }
            head.textContent = '';
            columns.forEach(function (c) {
                var th = make('th', c[1], t(c[0]));
                th.scope = 'col';
                head.appendChild(th);
            });
            return columns.length;
        }

        function sizeText(bytes) {
            if (bytes < 1024) { return bytes + ' B'; }
            var kb = bytes / 1024;
            var text = kb < 1024 ? kb.toFixed(1) + ' KB' : (kb / 1024).toFixed(1) + ' MB';
            return text.replace('.0 ', ' ');
        }

        /** 확장자 → 아이콘 색 종류 (xiper-ui.css 의 data-kind). 없는 확장자는 회색. */
        var KINDS = {
            pdf: 'pdf', doc: 'word', docx: 'word', hwp: 'hangul', hwpx: 'hangul', xls: 'sheet', xlsx: 'sheet', csv: 'sheet',
            ppt: 'slide', pptx: 'slide', zip: 'archive', jpg: 'image', jpeg: 'image', png: 'image', gif: 'image'
        };

        function extension(name) {
            var dot = name.lastIndexOf('.');
            return dot < 0 ? '' : name.slice(dot + 1).toLowerCase();
        }

        /** 글자는 CSS(attr)로 그린다 — 파일명에 이미 확장자가 있어 화면 읽기·복사에는 넣지 않는다. */
        function icon(name) {
            var ext = extension(name);
            var node = make('span', 'attachment-icon');
            node.dataset.ext = ext.slice(0, 4).toUpperCase();
            node.dataset.kind = Object.prototype.hasOwnProperty.call(KINDS, ext) ? KINDS[ext] : 'etc';
            node.setAttribute('aria-hidden', 'true');
            return node;
        }

        function render() {
            var columnCount = renderHead();
            body.textContent = '';
            state.files.forEach(function (f, i) {
                var tr = make('tr');
                tr.dataset.id = f.id;
                tr.appendChild(make('td', 'col-seq', String(i + 1)));
                var link = make('a', null, f.fileName);
                link.href = base + '/' + f.id;
                var nameCell = tr.appendChild(make('td', 'title col-name'));
                nameCell.appendChild(icon(f.fileName));
                nameCell.appendChild(link);
                tr.appendChild(make('td', 'col-size', sizeText(f.fileSize)));
                if (can('REORDER')) {
                    var order = tr.appendChild(make('td', 'col-order'));
                    var up = button('attachment-move', '▲', t('js.attach.up', null, f.fileName), function () { move(i, i - 1, 'up'); });
                    var down = button('attachment-move', '▼', t('js.attach.down', null, f.fileName), function () { move(i, i + 1, 'down'); });
                    up.dataset.move = 'up';
                    down.dataset.move = 'down';
                    up.disabled = busy || i === 0;
                    down.disabled = busy || i === state.files.length - 1;
                    order.appendChild(up);
                    order.appendChild(down);
                    draggable(tr, i);
                }
                if (can('DELETE')) {
                    var del = button('btn danger attachment-delete', t('js.attach.delete'),
                        t('js.attach.deleteOne', null, f.fileName), function () { remove(f); });
                    del.disabled = busy;
                    tr.appendChild(make('td', 'col-delete')).appendChild(del);
                }
                body.appendChild(tr);
            });
            if (!state.files.length) {
                var td = make('td', 'empty', t('js.attach.empty'));
                td.colSpan = columnCount;
                body.appendChild(make('tr')).appendChild(td);
            }
            note.hidden = !(can('ADD') || can('REORDER') || can('DELETE'));
            bar.hidden = !can('ADD');
            addButton.disabled = busy || state.files.length >= state.maxCount;
            hint.textContent = t('js.attach.hint', null, state.files.length, state.maxCount, sizeText(state.maxSize));
            input.accept = state.extensions.map(function (e) { return '.' + e; }).join(',');
        }

        function draggable(tr, index) {
            tr.draggable = !busy;
            tr.addEventListener('dragstart', function (e) {
                dragged = Number(tr.dataset.id);
                e.dataTransfer.effectAllowed = 'move';
                e.dataTransfer.setData('text/plain', '');   // Firefox 는 값이 있어야 끌기가 시작된다
                tr.classList.add('dragging');
            });
            tr.addEventListener('dragend', function () {
                dragged = null;
                tr.classList.remove('dragging');
            });
            tr.addEventListener('dragover', function (e) {
                if (dragged === null) { return; }           // 다른 표의 행이나 바탕화면 파일
                e.preventDefault();
                tr.classList.add('drop-target');
            });
            tr.addEventListener('dragleave', function () { tr.classList.remove('drop-target'); });
            tr.addEventListener('drop', function (e) {
                tr.classList.remove('drop-target');
                if (dragged === null) { return; }
                e.preventDefault();
                var from = state.files.findIndex(function (f) { return f.id === dragged; });
                dragged = null;
                if (from !== index) { move(from, index); }
            });
        }

        // ------------------------------------------------------------ 서버 호출 (한 번에 하나씩)
        function apply(list) {
            state = list;
            ctx.emit('change', state.files);
        }

        function run(work) {
            if (busy) { return Promise.resolve(); }
            busy = true;
            render();
            return work().finally(function () {
                busy = false;
                render();
            });
        }

        function load() {
            return XiperUI.ajax('GET', base, undefined, { loader: false }).then(function (list) {
                state = list;
                render();
            });
        }

        /** 실패(다른 사람이 바꿈 등)하면 서버의 지금 목록으로 다시 맞춘다. 오류 창은 ajax 가 이미 띄웠다. */
        function resync() {
            return load().catch(function () { /* 오류 창 표시됨 */ });
        }

        /** 올리기 전에 알 수 있는 문제. 서버도 같은 검사를 한다. */
        function problem(file) {
            if (state.extensions.indexOf(extension(file.name)) < 0) { return t('js.attach.badType', null, file.name); }
            if (file.size === 0) { return t('js.attach.emptyFile', null, file.name); }
            if (file.size > state.maxSize) { return t('js.attach.tooLarge', null, file.name, sizeText(state.maxSize)); }
            return null;
        }

        function upload(picked) {
            if (!picked.length) { return Promise.resolve(); }
            if (state.files.length + picked.length > state.maxCount) {
                XiperUI.toast(t('js.attach.tooMany', null, state.maxCount), { type: 'warn' });
                return Promise.resolve();
            }
            var good = picked.filter(function (f) {
                var message = problem(f);
                if (message) { XiperUI.toast(message, { type: 'warn' }); }
                return !message;
            });
            if (!good.length) { return Promise.resolve(); }
            return run(function () {
                // 고른 순서대로 하나씩: 순번이 고른 순서와 같고, 중간에 실패해도 앞의 파일은 남는다
                return good.reduce(function (before, file, i) {
                    return before.then(function () {
                        status.textContent = t('js.attach.uploading', null, i + 1, good.length, file.name);
                        var form = new FormData();
                        form.append('file', file);
                        return XiperUI.ajax('POST', base, form).then(apply);
                    });
                }, Promise.resolve()).then(function () {
                    status.textContent = t('js.attach.uploaded', null, good.length);
                }, function () {
                    status.textContent = '';
                    return resync();
                });
            });
        }

        function move(from, to, focus) {
            var files = state.files.slice();
            var moved = files.splice(from, 1)[0];
            files.splice(to, 0, moved);
            return run(function () {
                return XiperUI.ajax('PUT', base + '/order', { ids: files.map(function (f) { return f.id; }) })
                    .then(function (list) {
                        apply(list);
                        status.textContent = t('js.attach.moved', null, moved.fileName, to + 1);
                    }, resync);
            }).then(function () {
                if (!focus) { return; }
                // 표를 다시 그려 사라진 초점을 옮긴 행으로 (끝에 닿았으면 반대쪽 버튼)
                var row = body.querySelector('tr[data-id="' + moved.id + '"]');
                var target = row && (row.querySelector('[data-move=' + focus + ']:not(:disabled)')
                    || row.querySelector('[data-move]:not(:disabled)'));
                if (target) { target.focus(); }
            });
        }

        function remove(file) {
            return XiperUI.confirm(t('js.attach.confirmDelete', null, file.fileName), { danger: true }).then(function (ok) {
                if (!ok) { return; }
                return run(function () {
                    return XiperUI.ajax('DELETE', base + '/' + file.id).then(function (list) {
                        apply(list);
                        status.textContent = t('js.attach.deleted', null, file.fileName);
                    }, resync);
                });
            });
        }

        var api = {
            files: function () { return state.files.slice(); },
            reload: load
        };
        render();
        return resync().then(function () { return api; });
    }
});

/* 첨부 표만 있는 영역의 정의. fragments/attachment :: box 가 쓴다. */
XiperPage.define('attachment-box', {});
