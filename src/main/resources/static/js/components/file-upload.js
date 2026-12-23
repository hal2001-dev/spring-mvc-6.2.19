/*
 * 사용자 정의 컴포넌트 예: 첨부파일 선택.
 *   <div data-component="file-upload" data-name="attach" data-max="3">
 *       <input type="file" multiple> <ul class="file-list"></ul>
 *   </div>
 * 이벤트: change({count, names})   공개 기능: files(), clear()
 * 화면에서: events { 'change @attach': '액션' },  this.components.attach.files()
 */
BoardPage.component('file-upload', {
    create: function (el, options, ctx) {
        var max = Number(options.max || 5);
        var input = el.querySelector('input[type=file]');
        var list = el.querySelector('.file-list');

        function render() {
            list.textContent = '';
            Array.prototype.forEach.call(input.files, function (f) {
                var li = document.createElement('li');
                li.textContent = f.name + ' (' + Math.ceil(f.size / 1024) + ' KB)';   // textContent → escape
                list.appendChild(li);
            });
        }

        function onChange() {
            if (input.files.length > max) {
                BoardUI.toast(ctx.t('js.file.tooMany', '파일은 {0}개까지 선택할 수 있습니다.', max), { type: 'warn' });
                input.value = '';
            }
            render();
            ctx.emit('change', {
                count: input.files.length,
                names: Array.prototype.map.call(input.files, function (f) { return f.name; })
            });
        }
        input.addEventListener('change', onChange);

        return {
            files: function () { return Array.prototype.slice.call(input.files); },
            clear: function () { input.value = ''; render(); ctx.emit('change', { count: 0, names: [] }); },
            _onChange: onChange
        };
    },
    destroy: function (instance, el) {
        el.querySelector('input[type=file]').removeEventListener('change', instance._onChange);
    }
});
