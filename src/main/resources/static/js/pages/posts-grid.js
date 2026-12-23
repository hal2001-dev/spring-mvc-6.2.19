/*
 * 게시글 그리드 (/grids/posts) — templates/grids/posts.html, <body data-page="posts-grid">.
 * 그리드 자체(컬럼·정렬·페이징·수정)는 서버 grids/posts.xml + data-component="grid" 가 처리한다.
 * 이 파일은 화면 고유의 동작만: 행 선택 표시, 저장 후 상태 표시.
 */
XiperPage.define('posts-grid', {
    elements: { status: '#postGridStatus' },

    events: {
        'rowClick @posts': 'showSelected',   // 그리드 행 클릭 (컴포넌트 이벤트)
        'saved @posts': 'showSaved'          // 셀 수정 저장 성공
    },

    actions: {
        showSelected(row) {
            this.el.status.textContent = '#' + row.id + ' ' + row.title;
        },
        showSaved(row) {
            this.el.status.textContent = '#' + row.id + ' ' + this.t('js.saved');
        }
    }
});
