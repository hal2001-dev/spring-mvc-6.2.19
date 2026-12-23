/*
 * 화면 안의 작은 정의 예: <section data-page="memo-box" data-max-length="20">.
 * 자기 영역 안의 .js-save 만 받는다 (바깥에 같은 class 버튼이 있어도 무관).
 * 저장하면 this.emit('saved', 메모) → 바깥 정의가 'memo-box:saved' 로 받는다.
 */
BoardPage.define('memo-box', {
    elements: { input: '.memo-input', count: '.memo-count' },

    events: {
        'input .memo-input': 'count',
        'click .js-save': 'save'
    },

    actions: {
        count() {
            this.el.count.textContent = this.el.input.value.length + ' / ' + this.data.maxLength;
        },
        save() {
            var memo = this.el.input.value.trim();
            if (!memo) {
                return BoardUI.alert('메모를 입력하세요.', { type: 'warn' });
            }
            this.emit('saved', memo);
            this.el.input.value = '';
            this.run('count');
        }
    },

    ready() {
        this.run('count');
    }
});
