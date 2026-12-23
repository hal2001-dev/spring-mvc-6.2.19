/*
 * UI 컴포넌트 견본 화면 (/samples/ui) — templates/samples/ui.html, <body data-page="samples-ui">.
 * 정의 → 생성 → 이벤트 → 액션 순서. 이벤트 표(events)만 보면 이 화면에서 일어나는 일이 다 보인다.
 */
XiperPage.define('samples-ui', {

    // 1. 정의: 화면 요소
    elements: {
        confirmResult: '#confirmResult',
        pickResult: '#pickResult',
        inlinePopup: '#inlinePopup',
        inlineMemo: '#inlineMemo',
        treeResult: '#treeResult',
        userResult: '#userResult',
        attachResult: '#attachResult',
        memoResult: '#memoResult'
    },

    // 2. 생성: data-component(tree "sample", progress "task", file-upload "attach")는 자동 생성.
    //    여기서는 코드로 만들 것만 (없으면 생략 가능)
    create() {
        return {};
    },

    // 3. 이벤트 → 액션
    events: {
        'click [data-toast]': 'showToast',
        'click #btnAlert': 'showAlert',
        'click #btnConfirm': 'confirmDelete',
        'click #btnServerError': 'serverError',

        'click #btnPickPost': 'pickPost',
        'click #btnInlinePopup': 'openInlinePopup',
        'click #inlineSave': 'saveInlineMemo',

        'click #btnSlow': 'slowRequest',
        'click #btnParallel': 'parallelRequests',
        'click #btnFast': 'fastRequest',

        'click #btnTask': 'runTask',
        'click #btnTaskFail': 'runFailingTask',
        'click #btnLocal': 'localProgress',

        'select @sample': 'showNode',            // 트리 컴포넌트 이벤트
        'click #treeExpand': 'expandTree',
        'click #treeCollapse': 'collapseTree',
        'click #treeChecked': 'showChecked',

        'change @user': 'showUser',              // 자동완성에서 고름 (지우면 null)
        'change @attach': 'showAttach',          // 사용자 정의 컴포넌트 이벤트
        'memo-box:saved': 'showMemo',            // 안쪽 정의(memo-box)가 보낸 이벤트
        'click .js-save': 'outerSave'            // 같은 class 가 memo-box 안에도 있지만 이 영역 것만 받는다
    },

    // 4. 액션
    actions: {
        // ---- Toast
        showToast(event, button) {
            var type = button.dataset.toast;
            XiperUI.toast({
                success: '저장되었습니다.', info: '새 글이 3건 있습니다.', warn: '입력하지 않은 항목이 있습니다.',
                error: '저장하지 못했습니다.\n잠시 후 다시 시도해 주세요.'
            }[type], { type: type });
        },

        // ---- 메시지
        async showAlert() {
            await XiperUI.alert('처리가 완료되었습니다.\n목록에서 확인하세요.');
            XiperUI.toast('알림 닫힘', { type: 'info' });
        },
        async confirmDelete() {
            var ok = await XiperUI.confirm('정말 삭제할까요?\n삭제하면 되돌릴 수 없습니다.', { okText: '삭제', danger: true });
            this.el.confirmResult.textContent = ok ? '→ 삭제를 눌렀습니다.' : '→ 취소했습니다.';
        },
        serverError() {
            // 없는 작업 조회 → 404. XiperUI.ajax 가 서버 메시지 + 추적 ID 로 메시지 창 (XiperPage 는 중복으로 띄우지 않음)
            return XiperUI.ajax('GET', XiperUI.url('/api/tasks/no-such-task'));
        },

        // ---- 레이어 팝업
        async pickPost() {
            var post = await XiperUI.popup({ title: '게시글 선택', url: XiperUI.url('/popup/posts'), width: 720 }).result;
            if (post) {
                this.el.pickResult.textContent = '선택한 게시글: #' + post.id + ' ' + post.title;
                XiperUI.toast('#' + post.id + ' 선택');
            }
        },
        async openInlinePopup() {
            this.inlinePopup = XiperUI.popup({ title: '메모', content: this.el.inlinePopup, width: 420 });
            var memo = await this.inlinePopup.result;
            this.inlinePopup = null;
            if (memo) { XiperUI.toast('메모 저장: ' + memo); }
        },
        saveInlineMemo() {
            var memo = this.el.inlineMemo.value.trim();
            if (!memo) { return XiperUI.alert('메모를 입력하세요.', { type: 'warn' }); }
            this.inlinePopup.close(memo);
        },

        // ---- Ajax 로딩
        async slowRequest() {
            var r = await XiperUI.ajax('GET', XiperUI.url('/api/slow?ms=' + this.data.slowMs), undefined, { loader: '느린 요청 처리 중…' });
            XiperUI.toast(r.waitedMs + 'ms 응답');
        },
        async parallelRequests() {
            await Promise.all([800, 1600, 2400].map(function (ms) { return XiperUI.ajax('GET', XiperUI.url('/api/slow?ms=' + ms)); }));
            XiperUI.toast('3개 모두 완료');
        },
        async fastRequest() {
            await XiperUI.ajax('GET', XiperUI.url('/api/slow?ms=100'));
            XiperUI.toast('빠른 응답 (로딩 표시 없음)', { type: 'info' });
        },

        // ---- 진행률 (data-component="progress" data-name="task")
        runTask() { return this.run('startTask', false); },
        runFailingTask() { return this.run('startTask', true); },
        async startTask(fail) {
            var bar = this.components.task;
            bar.indeterminate('작업 요청 중…');
            var r = await XiperUI.ajax('POST', XiperUI.url('/api/tasks?fail=' + fail), undefined, { loader: false });
            try {
                var s = await XiperUI.pollProgress(bar, XiperUI.url('/api/tasks/' + r.id), 400);
                XiperUI.toast(s.message);
            } catch (e) {
                XiperUI.toast(e.message, { type: 'error' });   // 작업 실패는 진행률 막대 + toast 로 (오류 창 대신)
            }
        },
        localProgress() {
            var bar = this.components.task;
            var p = 0;
            return new Promise(function (resolve) {        // Promise 반환 → 끝날 때까지 버튼 잠금
                var timer = setInterval(function () {
                    p += 10;
                    if (p >= 100) { clearInterval(timer); bar.done('파일 3개 업로드 완료'); resolve(); return; }
                    bar.set(p, '업로드 중');
                }, 150);
            });
        },

        // ---- 트리 (data-component="tree" data-name="sample")
        showNode(node) {
            this.el.treeResult.textContent = '선택: ' + node.label + ' (id=' + node.id
                + (node.data ? ', code=' + node.data.code : '') + ')';
        },
        expandTree() { this.components.sample.expandAll(); },
        collapseTree() { this.components.sample.collapseAll(); },
        showChecked() {
            var names = this.components.sample.getChecked().map(function (n) { return n.label; });
            return XiperUI.alert(names.length ? names.join(', ') : '체크된 항목이 없습니다.', { title: '체크된 항목' });
        },

        // ---- 자동완성 (data-component="autocomplete" data-name="user")
        showUser(user) {
            this.el.userResult.textContent = user ? '선택: ' + user.text + ' (' + user.value + ', ' + user.fields.deptName + ')' : '선택: 없음';
        },

        // ---- 사용자 정의 컴포넌트 · 안쪽 정의
        showAttach(info) {
            this.el.attachResult.textContent = '첨부: ' + info.count + '개' + (info.count ? ' (' + info.names.join(', ') + ')' : '');
        },
        showMemo(memo) {
            this.el.memoResult.textContent = '메모: ' + memo;
            XiperUI.toast('memo-box → samples-ui: ' + memo, { type: 'info' });
        },
        outerSave() {
            XiperUI.toast('바깥 영역의 저장 버튼', { type: 'info' });
        }
    }
});
