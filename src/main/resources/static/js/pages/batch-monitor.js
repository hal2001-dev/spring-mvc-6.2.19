/*
 * 배치 모니터링 (/batch) — <body data-page="batch-monitor" data-refresh-seconds="10">.
 * 자동 새로고침: 체크 상태는 브라우저(localStorage)에 기억, 타이머는 destroy 에서 해제.
 */
BoardPage.define('batch-monitor', {
    elements: { autoRefresh: '#autoRefresh' },

    events: {
        'change #autoRefresh': 'toggleAutoRefresh'
    },

    actions: {
        toggleAutoRefresh(event, box) {
            localStorage.setItem('batchAutoRefresh', box.checked ? 'on' : 'off');
            if (box.checked) { location.reload(); }
        }
    },

    ready() {
        var box = this.el.autoRefresh;
        box.checked = localStorage.getItem('batchAutoRefresh') === 'on';
        this.timer = setInterval(function () {
            if (box.checked) { location.reload(); }
        }, Number(this.data.refreshSeconds) * 1000);
    },

    destroy() {
        clearInterval(this.timer);
    }
});
