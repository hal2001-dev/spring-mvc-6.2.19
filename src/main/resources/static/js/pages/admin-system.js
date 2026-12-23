/*
 * 시스템 정보 (/admin/system) — templates/admin/system.html, <body data-page="admin-system">.
 * 탭 전환(주소 #해시 기억, ← → 키), 표 검색, "번역 누락만"·"파일 값이 아닌 것만" 필터.
 */
XiperPage.define('admin-system', {

    elements: {
        onlyMissing: '#onlyMissing',
        onlyOverridden: '#onlyOverridden',
        empty: '#filterEmpty'
    },

    events: {
        'click [data-tab]': 'selectTab',
        'keydown [role=tab]': 'moveTab',
        'input .sysinfo-filter': 'filter',
        'change #onlyMissing': 'filter',
        'change #onlyOverridden': 'filter'
    },

    actions: {
        selectTab(event, tab) {
            this.run('show', tab.dataset.tab, true);
        },

        moveTab(event, tab) {
            if (event.key !== 'ArrowRight' && event.key !== 'ArrowLeft') { return; }
            var tabs = this.$$('[role=tab]');
            var i = tabs.indexOf(tab) + (event.key === 'ArrowRight' ? 1 : -1);
            var next = tabs[(i + tabs.length) % tabs.length];
            next.focus();
            this.run('show', next.dataset.tab, true);
        },

        show(name, remember) {
            this.$$('[role=tab]').forEach(function (t) {
                var on = t.dataset.tab === name;
                t.setAttribute('aria-selected', String(on));
                t.tabIndex = on ? 0 : -1;
            });
            this.$$('[data-panel]').forEach(function (p) { p.hidden = p.dataset.panel !== name; });
            if (remember) { history.replaceState(null, '', '#' + name); }
            this.run('filter');
        },

        /** 보이는 탭의 표를 검색어·체크박스로 거른다 (서버에서 받은 표를 숨기기만, 값은 textContent 로 비교). */
        filter() {
            var panel = this.$$('[data-panel]').filter(function (p) { return !p.hidden; })[0];
            if (!panel) { return; }
            var onlyMissing = this.el.onlyMissing.checked;
            var onlyOverridden = this.el.onlyOverridden.checked;
            var shown = 0, total = 0;
            panel.querySelectorAll('table[data-table]').forEach(function (table) {
                var input = panel.querySelector('[data-filter="' + table.dataset.table + '"]');
                var q = input ? input.value.trim().toLowerCase() : '';
                table.querySelectorAll('tbody tr').forEach(function (tr) {
                    var ok = (!q || tr.textContent.toLowerCase().indexOf(q) >= 0)
                        && (!onlyMissing || table.dataset.table !== 'messages' || tr.dataset.missing === 'true')
                        && (!onlyOverridden || table.dataset.table !== 'config' || tr.dataset.overridden === 'true');
                    tr.hidden = !ok;
                    total++;
                    if (ok) { shown++; }
                });
            });
            this.el.empty.hidden = total === 0 || shown > 0;
        }
    },

    ready() {
        var name = location.hash.slice(1);
        this.run('show', this.$('[data-tab="' + name + '"]') ? name : 'server', false);
    }
});
