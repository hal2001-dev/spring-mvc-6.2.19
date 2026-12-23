// 최소 CDP 드라이버: 헤드리스 Chrome 으로 그리드·UI 견본 화면을 실제로 실행해 본다.
import { spawn } from 'node:child_process';
const CHROME = '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome';
const PORT = 9333;
const profile = process.argv[2];
const chrome = spawn(CHROME, ['--headless=new', `--remote-debugging-port=${PORT}`, `--user-data-dir=${profile}`,
  '--no-first-run', '--no-default-browser-check', '--window-size=1280,900', 'about:blank'], { stdio: 'ignore' });
const sleep = ms => new Promise(r => setTimeout(r, ms));
let ws, id = 0; const pending = new Map(); const events = [];
async function connect() {
  for (let i = 0; i < 50; i++) {
    try { const list = await (await fetch(`http://127.0.0.1:${PORT}/json/list`)).json();
      const page = list.find(t => t.type === 'page'); if (page) return page.webSocketDebuggerUrl; } catch {}
    await sleep(200);
  }
  throw new Error('chrome not ready');
}
function send(method, params = {}) {
  return new Promise((res, rej) => { const i = ++id; pending.set(i, { res, rej }); ws.send(JSON.stringify({ id: i, method, params })); });
}
async function evalJs(expr) {
  const r = await send('Runtime.evaluate', { expression: expr, awaitPromise: true, returnByValue: true });
  if (r.exceptionDetails) throw new Error('JS: ' + (r.exceptionDetails.exception?.description || r.exceptionDetails.text));
  return r.result.value;
}
async function go(url) { await send('Page.navigate', { url }); await sleep(1500); }
const results = []; const check = (name, ok, info = '') => { results.push(`${ok ? 'PASS' : 'FAIL'} ${name} ${info}`); };
try {
  ws = new WebSocket(await connect());
  await new Promise(r => ws.onopen = r);
  ws.onmessage = m => { const d = JSON.parse(m.data);
    if (d.id && pending.has(d.id)) { const p = pending.get(d.id); pending.delete(d.id); d.error ? p.rej(new Error(d.error.message)) : p.res(d.result); }
    else if (d.method === 'Runtime.consoleAPICalled' && d.params.type === 'error') events.push('console.error: ' + d.params.args.map(a => a.value ?? a.description).join(' '));
    else if (d.method === 'Log.entryAdded' && d.params.entry.level === 'error') events.push('log.error: ' + d.params.entry.text)
    else if (d.method === 'Runtime.exceptionThrown') events.push('exception: ' + d.params.exceptionDetails.exception?.description);
    else if (d.method === 'Network.requestWillBeSent' && d.params.request.url.includes('/api/')) events.push('req ' + d.params.request.method + ' ' + d.params.request.url.replace('http://127.0.0.1:8007', ''));
  };
  await send('Page.enable'); await send('Runtime.enable'); await send('Network.enable'); await send('Log.enable');
  await send('Emulation.setFocusEmulationEnabled', { enabled: true });   // 창에 초점이 없어도 focus·blur 이벤트가 나게

  // 로그인
  await go('http://127.0.0.1:8007/actions/post-grid');
  check('미로그인 → 로그인 화면', (await evalJs('location.pathname')) === '/login');
  await evalJs(`document.querySelector('input[name=userId]').value='e2e'; document.querySelector('form[action="/login"], form').submit(); true`);
  await sleep(2000);
  check('로그인 후 그리드로 복귀', (await evalJs('location.pathname')) === '/actions/post-grid');

  // ---------------- 그리드
  await sleep(1000);
  const g = await evalJs(`(() => { const rows=[...document.querySelectorAll('#postGrid .tabulator-row')];
     return { rows: rows.length, headers: [...document.querySelectorAll('#postGrid .tabulator-col-title')].map(e=>e.textContent),
       first: rows[0] && [...rows[0].querySelectorAll('.tabulator-cell')].map(c=>c.textContent),
       link: rows[0] && rows[0].querySelector('a')?.getAttribute('href'),
       pages: [...document.querySelectorAll('#postGrid .tabulator-page')].map(e=>e.textContent).join(','),
       counter: document.querySelector('#postGrid .tabulator-page-counter')?.textContent } })()`);
  check('그리드 10행 표시', g.rows === 10, JSON.stringify(g));
  check('XML 컬럼 제목', JSON.stringify(g.headers) === JSON.stringify(['번호','제목','작성자','조회수','작성일','수정 경과']), g.headers);
  check('기본 정렬 id desc', g.first && g.first[0] === '23', g.first);
  check('번호 링크', g.link === '/actions/post/23', g.link);

  // 헤더 클릭 → 서버 정렬
  events.length = 0;
  await evalJs(`document.querySelector('#postGrid .tabulator-col[tabulator-field="author"] .tabulator-col-title').click(); true`);
  await sleep(1200);
  const reqs = events.filter(e => e.startsWith('req'));
  check('헤더 클릭 → sort 파라미터로 서버 호출', reqs.some(r => /sort=author%2C(asc|desc)/.test(r)), reqs.join(' | '));

  // 페이지 이동
  events.length = 0;
  await evalJs(`[...document.querySelectorAll('#postGrid .tabulator-page')].find(b=>b.textContent==='2').click(); true`);
  await sleep(1200);
  check('2페이지 → page=2 서버 호출', events.some(e => e.includes('page=2')), events.filter(e=>e.startsWith('req')).join(' | '));

  // 검색
  events.length = 0;
  await evalJs(`document.querySelector('#postGridSearch input').value='게시글 2'; document.querySelector('#postGridSearch button').click(); true`);
  await sleep(1200);
  const searched = await evalJs(`[...document.querySelectorAll('#postGrid .tabulator-row')].length`);
  check('검색 → keyword 전송, page=1', events.some(e => e.includes('keyword=') && e.includes('page=1')), `rows=${searched} ` + events.filter(e=>e.startsWith('req')).join(' | '));

  // 셀 수정 (더블클릭 → 입력 → Enter → PATCH) — 새로 열어 기본 정렬(id desc) 상태에서
  await go('http://127.0.0.1:8007/actions/post-grid'); await sleep(800);
  events.length = 0;
  const edited = await evalJs(`(async () => {
     const cell = document.querySelector('#postGrid .tabulator-row .tabulator-cell[tabulator-field="author"]');
     cell.dispatchEvent(new MouseEvent('dblclick', {bubbles:true}));
     await new Promise(r=>setTimeout(r,200));
     const input = cell.querySelector('input'); if (!input) return 'no editor';
     input.value = '그리드수정'; input.dispatchEvent(new KeyboardEvent('keydown', {key:'Enter', keyCode:13, bubbles:true}));
     await new Promise(r=>setTimeout(r,1200));
     return { cell: cell.textContent, toast: document.querySelector('.ui-toast-text')?.textContent };
  })()`);
  check('셀 수정 → PATCH + toast', events.some(e => e.startsWith('req PATCH')) && edited.toast === '저장되었습니다.', JSON.stringify(edited));

  // 금지어 → 원래 값 복원 + 오류 toast
  events.length = 0;
  const bad = await evalJs(`(async () => {
     document.querySelectorAll('.ui-toast').forEach(t=>t.remove());
     const cell = document.querySelector('#postGrid .tabulator-row .tabulator-cell[tabulator-field="title"]');
     cell.dispatchEvent(new MouseEvent('dblclick', {bubbles:true}));
     await new Promise(r=>setTimeout(r,200));
     const input = cell.querySelector('input'); input.value = '광고';
     input.dispatchEvent(new KeyboardEvent('keydown', {key:'Enter', keyCode:13, bubbles:true}));
     await new Promise(r=>setTimeout(r,2000));
     return { cell: cell.textContent, toast: document.querySelector('.ui-toast-error .ui-toast-text')?.textContent,
              toasts: [...document.querySelectorAll('.ui-toast')].map(t=>t.className+':'+t.textContent) };
  })()`);
  check('금지어 → 값 복원 + 오류 toast', bad.cell === '샘플 게시글 23' && /광고/.test(bad.toast || ''), JSON.stringify(bad) + ' ' + events.join(' | '));
  // 되돌리기
  await evalJs(`fetch('/actions/post-grid/api/grids/posts/rows/23',{method:'PATCH',headers:{'Content-Type':'application/json','X-CSRF-TOKEN':XiperUI.csrfToken()},body:JSON.stringify({author:'김철수'})}).then(r=>r.status)`);

  // XSS: 제목에 스크립트 → 텍스트로만
  const xss = await evalJs(`(async () => {
     await fetch('/actions/post-grid/api/grids/posts/rows/22',{method:'PATCH',headers:{'Content-Type':'application/json','X-CSRF-TOKEN':XiperUI.csrfToken()},body:JSON.stringify({title:'<img src=x onerror=window.__xss=1>'})});
     document.querySelector('#postGridSearch button').click();
     await new Promise(r=>setTimeout(r,1200));
     const cell=[...document.querySelectorAll('#postGrid .tabulator-cell[tabulator-field="title"]')].find(c=>c.textContent.includes('onerror'));
     const r = { text: cell?.textContent, img: !!cell?.querySelector('img'), fired: !!window.__xss };
     await fetch('/actions/post-grid/api/grids/posts/rows/22',{method:'PATCH',headers:{'Content-Type':'application/json','X-CSRF-TOKEN':XiperUI.csrfToken()},body:JSON.stringify({title:'샘플 게시글 22'})});
     return r; })()`);
  check('그리드 XSS 텍스트 출력', xss.text && !xss.img && !xss.fired, JSON.stringify(xss));

  // ---------------- 보안: CSRF 토큰 없는 요청 거부, form 에 hidden _csrf
  const csrf = await evalJs(`(async () => {
     const r = await fetch('/actions/post-grid/api/grids/posts/rows/23',{method:'PATCH',headers:{'Content-Type':'application/json'},body:JSON.stringify({author:'x'})});
     const body = await r.json();
     const meta = !!XiperUI.csrfToken();
     return { status: r.status, code: body.code, meta }; })()`);
  check('CSRF: 토큰 없는 PATCH 403', csrf.status === 403 && csrf.code === 'CSRF_INVALID' && csrf.meta, JSON.stringify(csrf));

  // 게시글 삭제 확인: onsubmit 대신 data-confirm → XiperUI.confirm, 취소하면 제출 안 됨
  await go('http://127.0.0.1:8007/actions/post/23'); await sleep(500);
  const del = await evalJs(`(async () => {
     const form = document.querySelector('form[data-confirm]');
     const hidden = !!form.querySelector('input[name=_csrf]');
     form.querySelector('button').click(); await new Promise(r=>setTimeout(r,200));
     const d = document.querySelector('dialog.ui-message'); const text = d && d.querySelector('.ui-message-text').textContent;
     d.querySelector('.btn:not(.danger)').click(); await new Promise(r=>setTimeout(r,300));
     return { hidden, text, still: location.pathname }; })()`);
  check('삭제 확인 창(data-confirm)·취소 시 유지·form 에 _csrf', del.hidden && del.text === '삭제하시겠습니까?' && del.still === '/actions/post/23', JSON.stringify(del));

  // ---------------- 다국어
  await go('http://127.0.0.1:8007/actions/post-grid?lang=en'); await sleep(1500);
  const en = await evalJs(`({ lang: document.documentElement.lang, nav: document.querySelector('.nav a').textContent,
     h1: document.querySelector('h1').textContent,
     headers: [...document.querySelectorAll('#postGrid .tabulator-col-title')].map(e=>e.textContent),
     t: XiperUI.t('js.ok'), relative: document.querySelector('#postGrid .tabulator-cell[tabulator-field="updatedAt"]')?.textContent })`);
  check('영어: html lang·메뉴·그리드 제목(titleKey)·JS 문구·출력 변환', en.lang === 'en' && en.nav === 'Board' && en.h1 === 'Post grid'
     && en.headers.join() === 'No.,Title,Author,Views,Created,Last edited' && en.t === 'OK' && / ago|just now/.test(en.relative || ''), JSON.stringify(en));
  await go('http://127.0.0.1:8007/actions/post/new'); await sleep(500);
  // 제출하면 페이지가 바뀌므로 클릭과 결과 확인을 나눈다 (평가 중 이동하면 CDP 가 끊긴다)
  await evalJs(`document.querySelector('form.post-form').noValidate = true;
     setTimeout(() => document.querySelector('form.post-form button[type=submit]').click(), 50); true`);
  await sleep(1500);
  const enForm = await evalJs(`({ errors: [...document.querySelectorAll('.form-error')].map(e=>e.textContent),
     label: document.querySelector('label[for=title] span').textContent })`);
  check('영어 유지(쿠키)·검증 메시지', enForm.label === 'Title' && enForm.errors.includes('Please enter a title.'), JSON.stringify(enForm));
  await go('http://127.0.0.1:8007/actions/post?lang=ko'); await sleep(500);
  check('한국어로 복귀', (await evalJs(`document.querySelector('.nav a').textContent`)) === '게시판');

  // ---------------- UI 견본
  await go('http://127.0.0.1:8007/actions/sample-ui'); await sleep(800);
  const t = await evalJs(`document.querySelector('[data-toast=error]').click(); document.querySelector('.ui-toast-error')?.getAttribute('role')`);
  check('toast error role=alert', t === 'alert', t);

  const conf = await evalJs(`(async () => { const p = XiperUI.confirm('삭제?', {danger:true});
     await new Promise(r=>setTimeout(r,100));
     const d = document.querySelector('dialog.ui-message'); const open = d.open; const focused = document.activeElement.textContent;
     d.querySelector('.btn.danger').click(); return { open, focused, result: await p, left: !!document.querySelector('dialog') }; })()`);
  check('confirm: 모달 열림·기본 포커스 취소·확인 true·닫힌 뒤 제거', conf.open && conf.focused === '취소' && conf.result === true && !conf.left, JSON.stringify(conf));

  const esc = await evalJs(`(async () => { const p = XiperUI.confirm('x'); await new Promise(r=>setTimeout(r,100));
     document.querySelector('dialog').dispatchEvent(new Event('cancel')); document.querySelector('dialog').close(); return await p; })()`);
  check('confirm Esc → false', esc === false, esc);

  const errA = await evalJs(`(async () => { await XiperUI.ajax('GET', XiperUI.url('/api/posts/99999999', 'post')).catch(()=>{});
     await new Promise(r=>setTimeout(r,100)); const d=document.querySelector('dialog.ui-message-error');
     const r={ text: d?.querySelector('.ui-message-text').textContent, trace: d?.querySelector('.ui-message-detail')?.textContent }; d?.close(); return r; })()`);
  check('ajax 오류 → 서버 메시지 + 추적 ID', /게시글을 찾을 수 없습니다/.test(errA.text || '') && /추적 ID: [0-9a-f]{12}/.test(errA.trace || ''), JSON.stringify(errA));

  const pop = await evalJs(`(async () => { const h = XiperUI.popup({title:'게시글 선택', url:'/actions/sample-ui/popup/posts'});
     await new Promise(r=>setTimeout(r,800));
     const body = h.element.querySelector('.ui-popup-body'); const rows = body.querySelectorAll('tbody tr').length;
     body.querySelector('input[name=keyword]').value = '게시글 2';
     body.querySelector('form').requestSubmit(); await new Promise(r=>setTimeout(r,800));
     const after = body.querySelectorAll('tbody tr').length;
     body.querySelector('[data-popup-value]').click(); const v = await h.result; return { rows, after, v }; })()`);
  check('팝업: 서버 조각·팝업 내 검색·선택값 반환', pop.rows === 10 && pop.after > 0 && pop.after < 10 && pop.v && pop.v.id && pop.v.title, JSON.stringify(pop));

  const inl = await evalJs(`(async () => { document.getElementById('btnInlinePopup').click(); await new Promise(r=>setTimeout(r,100));
     const inDialog = !!document.querySelector('dialog #inlinePopup'); document.getElementById('inlineMemo').value='메모1';
     document.getElementById('inlineSave').click(); await new Promise(r=>setTimeout(r,100));
     const back = document.getElementById('inlinePopup'); return { inDialog, backHidden: back.hidden, parentIsCard: back.parentElement.classList.contains('ui-card') }; })()`);
  check('화면 영역 팝업 → 닫으면 원위치', inl.inDialog && inl.backHidden && inl.parentIsCard, JSON.stringify(inl));

  const ld = await evalJs(`(async () => { const p = XiperUI.ajax('GET','/actions/sample-ui/api/slow?ms=1000'); await new Promise(r=>setTimeout(r,500));
     const shown = document.querySelector('.ui-loader-overlay')?.classList.contains('ui-show'); await p;
     const hidden = !document.querySelector('.ui-loader-overlay').classList.contains('ui-show');
     await XiperUI.ajax('GET','/actions/sample-ui/api/slow?ms=50'); return { shown, hidden }; })()`);
  check('로딩: 느린 요청 표시 → 끝나면 숨김', ld.shown && ld.hidden, JSON.stringify(ld));

  const pr = await evalJs(`(async () => { const el = document.getElementById('taskProgress'); const seen = new Set();
     const mo = new MutationObserver(()=>seen.add(el.querySelector('.ui-progress-label').textContent)); mo.observe(el,{subtree:true,characterData:true,childList:true});
     document.getElementById('btnTask').click(); await new Promise(r=>setTimeout(r,4500)); mo.disconnect();
     return { seen:[...seen], done: el.classList.contains('ui-progress-done') }; })()`);
  check('진행률: 서버 폴링 → 완료', pr.done && pr.seen.some(s => /\/5 처리 중/.test(s)), JSON.stringify(pr));

  const tr = await evalJs(`(async () => { const root = document.getElementById('sampleTree');
     await new Promise(r=>setTimeout(r,300));
     const top = [...root.querySelectorAll(':scope > ul > li > .ui-tree-row .ui-tree-label')].map(e=>e.textContent);
     const code = [...root.querySelectorAll('.ui-tree-node')].find(li=>li.dataset.id==='CODE');
     code.querySelector('.ui-tree-toggle').click(); await new Promise(r=>setTimeout(r,200));
     const region = [...root.querySelectorAll('.ui-tree-node')].find(li=>li.dataset.id==='CODE:REGION');
     region.querySelector('.ui-tree-toggle').click(); await new Promise(r=>setTimeout(r,700));
     const kids = [...region.querySelectorAll('.ui-tree-label')].map(e=>e.textContent);
     region.querySelector('.ui-tree-check').click();
     const allChecked = [...region.querySelectorAll('ul .ui-tree-check')].every(c=>c.checked);
     const seoul = [...region.querySelectorAll('.ui-tree-node')][0]; seoul.querySelector('.ui-tree-check').click();
     const parentState = region.getAttribute('aria-checked'); const ind = region.querySelector('.ui-tree-check').indeterminate;
     seoul.querySelector('.ui-tree-label').click();
     seoul.dispatchEvent(new KeyboardEvent('keydown',{key:'ArrowDown',bubbles:true}));
     const focused = document.activeElement.dataset.id;
     return { top, kids, allChecked, parentState, ind, result: document.getElementById('treeResult').textContent, focused }; })()`);
  check('트리: 최상위·지연로딩·체크 연쇄·부분체크·선택·키보드',
    tr.top.join() === '메뉴,공통코드' && tr.kids.join() === '지역,서울,부산,대구,인천,광주,기타' && tr.allChecked
    && tr.parentState === 'mixed' && tr.ind && /부산/.test(tr.result) && tr.focused === 'CODE:REGION:BUSAN', JSON.stringify(tr));
  // ---------------- XiperPage: 화면 스크립트 틀
  const bp = await evalJs(`(async () => {
     const ready = { page: document.body.dataset.pageReady, memo: document.querySelector('[data-page=memo-box]').dataset.pageReady };
     // 안쪽 정의(memo-box)의 .js-save → memo-box 액션만, 바깥 정의는 'memo-box:saved' 로 받음
     document.querySelectorAll('.ui-toast').forEach(t => t.remove());
     const input = document.querySelector('.memo-input'); input.value = '메모A';
     input.dispatchEvent(new Event('input', { bubbles: true }));
     const count = document.querySelector('.memo-count').textContent;
     document.querySelector('[data-page=memo-box] .js-save').click();
     await new Promise(r => setTimeout(r, 200));
     const toasts1 = [...document.querySelectorAll('.ui-toast-text')].map(t => t.textContent);
     const memo = document.getElementById('memoResult').textContent;
     document.getElementById('outerSave').click();
     await new Promise(r => setTimeout(r, 200));
     const toasts2 = [...document.querySelectorAll('.ui-toast-text')].map(t => t.textContent);
     // 사용자 정의 컴포넌트 file-upload: 파일 2개 → change @attach
     const fi = document.querySelector('[data-name=attach] input[type=file]');
     const dt = new DataTransfer(); dt.items.add(new File(['a'], 'a.txt')); dt.items.add(new File(['bb'], 'b.txt'));
     fi.files = dt.files; fi.dispatchEvent(new Event('change', { bubbles: true }));
     const attach = document.getElementById('attachResult').textContent;
     const page = await XiperPage.of(document.body);
     const api = page.components.attach.files().length;
     const dt2 = new DataTransfer(); for (let i = 0; i < 4; i++) dt2.items.add(new File(['x'], i + '.txt'));
     fi.files = dt2.files; fi.dispatchEvent(new Event('change', { bubbles: true }));
     const over = document.getElementById('attachResult').textContent;
     const warn = !!document.querySelector('.ui-toast-warn');
     return { ready, count, memo, toasts1, toasts2, attach, api, over, warn, comps: Object.keys(page.components).sort() };
  })()`);
  check('XiperPage: 시작·안쪽 정의 범위 분리·정의 간 이벤트', bp.ready.page === 'true' && bp.ready.memo === 'true' && bp.count === '3 / 20'
     && bp.memo === '메모: 메모A' && bp.toasts1.some(t => t.startsWith('memo-box → samples-ui')) && !bp.toasts1.includes('바깥 영역의 저장 버튼')
     && bp.toasts2.includes('바깥 영역의 저장 버튼'), JSON.stringify(bp));
  check('XiperPage: 사용자 정의 컴포넌트(file-upload)·컴포넌트 이벤트·공개 기능', bp.attach === '첨부: 2개 (a.txt, b.txt)' && bp.api === 2
     && bp.over === '첨부: 0개' && bp.warn && bp.comps.join() === 'approver,attach,sample,task,user', JSON.stringify(bp));

  events.length = 0;
  const lock = await evalJs(`(async () => {
     const b = document.getElementById('btnSlow'); b.click(); await new Promise(r => setTimeout(r, 50));
     const disabled = b.disabled; b.click(); b.click();
     await new Promise(r => setTimeout(r, 2000));
     return { disabled, after: b.disabled }; })()`);
  const slowCalls = events.filter(e => e.includes('/actions/sample-ui/api/slow')).length;
  check('XiperPage: 비동기 액션 중 버튼 잠금(중복 요청 없음)', lock.disabled && !lock.after && slowCalls === 1, JSON.stringify(lock) + ' calls=' + slowCalls);

  await go('http://127.0.0.1:8007/actions/post-grid'); await sleep(1500);
  const rowClick = await evalJs(`(async () => {
     document.querySelector('#postGrid .tabulator-row .tabulator-cell[tabulator-field="author"]').click();
     await new Promise(r => setTimeout(r, 200)); return document.getElementById('postGridStatus').textContent; })()`);
  check('XiperPage: 그리드 컴포넌트 이벤트(rowClick @posts)', rowClick === '#23 샘플 게시글 23', rowClick);

  // ---------------- CSP: 모든 화면을 열어 인라인 스크립트 차단(Refused …) 이 없는지
  // ---------------- 시스템 정보 (/actions/system-info): 관리자만, 값 가리기, 탭·검색
  await go('http://127.0.0.1:8007/actions/system-info'); await sleep(300);
  const denied = await evalJs(`({ text: document.body.textContent.includes('이 화면을 볼 권한이 없습니다'),
                                   nav: !!document.querySelector('a[href="/actions/system-info"]') })`);
  check('시스템 정보: 관리자 아님(e2e) → 403, 메뉴 없음', denied.text && !denied.nav, JSON.stringify(denied));

  await go('http://127.0.0.1:8007/login'); await sleep(300);
  await evalJs(`document.querySelector('form[action="/login"] input[name=userId]').value='admin'; document.querySelector('form[action="/login"]').submit(); true`);
  await sleep(800);
  await go('http://127.0.0.1:8007/actions/system-info#config'); await sleep(500);
  const sys = await evalJs(`(async () => {
     const visible = sel => [...document.querySelectorAll(sel)].filter(tr => !tr.hidden).length;
     const r = { nav: !!document.querySelector('a[href="/actions/system-info"]'),
                 selected: document.querySelector('[role=tab][aria-selected=true]').dataset.tab,
                 serverHidden: document.querySelector('[data-panel=server]').hidden };
     const row = [...document.querySelectorAll('[data-table=config] tbody tr')].find(tr => tr.querySelector('code').textContent === 'db.password');
     r.password = row.querySelector('td:nth-child(2) span').textContent;
     const f = document.querySelector('[data-filter=config]'); f.value = 'grid.';
     f.dispatchEvent(new Event('input', { bubbles: true }));
     r.filtered = visible('[data-table=config] tbody tr');
     f.value = 'zzzz-none'; f.dispatchEvent(new Event('input', { bubbles: true }));
     r.empty = !document.getElementById('filterEmpty').hidden;
     f.value = ''; f.dispatchEvent(new Event('input', { bubbles: true }));
     document.querySelector('[data-tab=messages]').click();
     r.hash = location.hash;
     r.messages = visible('[data-table=messages] tbody tr');
     const m = document.getElementById('onlyMissing'); m.checked = true; m.dispatchEvent(new Event('change', { bubbles: true }));
     r.missing = visible('[data-table=messages] tbody tr');
     const tab = document.querySelector('[role=tab][aria-selected=true]'); tab.focus();
     tab.dispatchEvent(new KeyboardEvent('keydown', { key: 'ArrowRight', bubbles: true }));
     r.afterKey = document.querySelector('[role=tab][aria-selected=true]').dataset.tab;
     r.dbOk = document.querySelector('[data-panel=server]').textContent.includes('PostgreSQL');
     r.sqls = document.querySelectorAll('[data-table=sqls] tbody tr').length;
     return r; })()`);
  check('시스템 정보: 관리자 메뉴·#해시 탭·비밀번호 가림·검색·결과 없음 안내', sys.nav && sys.selected === 'config' && sys.serverHidden
     && sys.password === '******' && sys.filtered === 1 && sys.empty, JSON.stringify(sys));
  check('시스템 정보: 메시지 탭·번역 누락 0·키보드 탭 이동·DB·SQL 목록', sys.hash === '#messages' && sys.messages > 100
     && sys.missing === 0 && sys.afterKey === 'codes' && sys.dbOk && sys.sqls === 31, JSON.stringify(sys));

  // ---------------- 첨부 파일: 시험용 글을 만들어 쓰고 지운다
  const attachId = await evalJs(`XiperUI.request('POST', '/actions/post/api/posts', { title: '첨부 E2E', author: 'e2e', content: 'x' }).then(p => p.id)`);
  await go(`http://127.0.0.1:8007/actions/post/${attachId}/edit`);
  const att = await evalJs(`(async () => {
     const wait = async f => { for (let i = 0; i < 50; i++) { const v = f(); if (v) return v; await new Promise(r => setTimeout(r, 100)); } return f(); };
     const box = document.querySelector('.attachment'); const idle = () => !box.querySelector('.attachment-bar button').disabled;
     const rows = () => [...box.querySelectorAll('tbody tr[data-id]')].map(tr => [...tr.querySelectorAll('td')].slice(0, 3).map(td => td.textContent));
     const names = () => rows().map(r => r[1]).join('|');
     const pick = files => { const dt = new DataTransfer(); files.forEach(f => dt.items.add(f)); const i = box.querySelector('input[type=file]'); i.files = dt.files; i.dispatchEvent(new Event('change')); };
     const r = { head: [...box.querySelectorAll('th')].map(e => e.textContent), empty: box.querySelector('.empty')?.textContent };
     pick([new File(['가나다'], '보고서 1차.txt'), new File(['x'.repeat(2048)], 'b.txt'), new File(['c'], '<img src=x onerror=window.__att=1>.txt')]);
     await wait(() => rows().length === 3 && idle()); r.uploaded = rows();
     r.xss = !!window.__att || !!box.querySelector('img');
     pick([new File(['x'], 'bad.exe')]); await new Promise(z => setTimeout(z, 300));
     r.badType = document.querySelector('.ui-toast-warn')?.textContent; r.afterBad = rows().length;
     box.querySelectorAll('tbody tr')[1].querySelector('[data-move=up]').click();
     await wait(() => names().startsWith('b.txt') && idle()); r.moved = names(); r.focus = document.activeElement.dataset.move;
     const tr = box.querySelectorAll('tbody tr'); const dt = new DataTransfer(); const fire = (e, t) => e.dispatchEvent(new DragEvent(t, { bubbles: true, cancelable: true, dataTransfer: dt }));
     fire(tr[2], 'dragstart'); fire(tr[0], 'dragover'); fire(tr[0], 'drop');
     await wait(() => names().startsWith('<img') && idle()); r.dragged = names();
     box.querySelector('tbody tr .attachment-delete').click();
     (await wait(() => document.querySelector('.ui-dialog .btn.danger, .ui-dialog .ui-dialog-footer button:last-child'))).click();
     await wait(() => rows().length === 2 && idle()); r.deleted = rows();
     return r; })()`);
  check('첨부: 표 항목(순번·파일명·사이즈)·업로드·XSS 텍스트', att.head.slice(0, 3).join() === '순번,파일명,사이즈' && att.empty === '첨부 파일이 없습니다.'
     && JSON.stringify(att.uploaded.slice(0, 2)) === JSON.stringify([['1', '보고서 1차.txt', '9 B'], ['2', 'b.txt', '2 KB']]) && att.uploaded.length === 3 && !att.xss, JSON.stringify(att));
  check('첨부: 허용하지 않는 형식 안내·올리지 않음', /bad\.exe/.test(att.badType || '') && att.afterBad === 3, att.badType);
  check('첨부: 순서 변경(버튼·끌어 놓기)·초점 유지', att.moved.startsWith('b.txt|보고서') && att.focus === 'down' && att.dragged.startsWith('<img') , att.moved + ' → ' + att.dragged);
  check('첨부: 개별 삭제 후 순번 다시 매김', JSON.stringify(att.deleted.map(r => r[0] + r[1])) === JSON.stringify(['1b.txt', '2보고서 1차.txt']), JSON.stringify(att.deleted));
  const limited = await evalJs(`(async () => {
     // 서버 응답의 actions 만 바꿔 권한이 일부인 화면을 확인
     const files = (await XiperPage.of(document.querySelector('.attachment-box'))).components.files; const box = document.querySelector('.attachment');
     const real = XiperUI.ajax; const seen = [];
     for (const actions of [['READ'], ['READ', 'DELETE']]) {
       XiperUI.ajax = (...a) => real(...a).then(l => ({ ...l, actions })); await files.reload();
       seen.push([getComputedStyle(box.querySelector('.attachment-bar')).display, box.querySelectorAll('th').length, box.querySelectorAll('[data-move]').length,
                  box.querySelectorAll('.attachment-delete').length, box.querySelectorAll('tr[draggable=true]').length].join());
     }
     XiperUI.ajax = real; return seen; })()`);
  check('첨부: 허용된 동작의 버튼만 표시', limited[0] === 'none,3,0,0,0' && limited[1] === 'none,4,0,2,0', limited.join(' / '));
  await go(`http://127.0.0.1:8007/actions/post/${attachId}`);
  const view = await evalJs(`(async () => {
     const box = document.querySelector('.attachment'); const links = [...box.querySelectorAll('tbody a')];
     const res = await fetch(links[1].href);
     return { names: links.map(a => a.textContent), buttons: box.querySelectorAll('button').length, icons: [...box.querySelectorAll('.attachment-icon')].map(i => i.dataset.ext + getComputedStyle(i, '::before').content).join(), status: res.status, body: await res.text(),
              type: res.headers.get('content-type'), disposition: res.headers.get('content-disposition') }; })()`);
  check('첨부: 상세 화면은 조회·다운로드만, 순서 유지, 한글 파일명', view.names.join('|') === 'b.txt|보고서 1차.txt' && view.buttons === 0 && view.icons === 'TXT"TXT",TXT"TXT"' && view.body === '가나다'
     && view.type.startsWith('application/octet-stream') && view.disposition.includes("filename*=UTF-8''" + encodeURIComponent('보고서 1차.txt')), JSON.stringify(view));
  await evalJs(`XiperUI.request('DELETE', '/actions/post/api/posts/${attachId}').then(() => true)`);

  // ---------------- 자동완성
  await go('http://127.0.0.1:8007/actions/sample-ui');
  const ac = await evalJs(`(async () => {
     const page = await XiperPage.of(document.body); const sleep = ms => new Promise(z => setTimeout(z, ms));
     const wait = async f => { for (let i = 0; i < 50; i++) { if (f()) return f(); await sleep(50); } throw new Error('시간 초과 ' + f); };
     const box = document.querySelector('[data-name=user]'), input = box.querySelector('input'), panel = box.querySelector('.autocomplete-panel');
     const type = v => { input.focus(); input.value = v; input.dispatchEvent(new Event('input', { bubbles: true })); };
     const key = k => { const e = new KeyboardEvent('keydown', { key: k, bubbles: true, cancelable: true }); input.dispatchEvent(e); return e.defaultPrevented; };
     const rows = () => [...box.querySelectorAll('[role=option]')].map(o => [...o.children].map(c => c.textContent).join('/'));
     const result = () => document.querySelector('#userResult').textContent; const hidden = box.querySelector('input[type=hidden]');
     const r = {};
     type('홍'); await wait(() => !panel.hidden); r.rows = rows(); r.head = [...box.querySelectorAll('.autocomplete-head span')].map(e => e.textContent).join();
     r.invalid = input.validity.customError; key('ArrowDown'); key('ArrowDown'); r.active = document.getElementById(input.getAttribute('aria-activedescendant')).textContent;
     r.enter = key('Enter'); r.picked = [input.value, hidden.name, hidden.value, result(), panel.hidden, input.validity.valid].join('|');
     type('홍길'); r.edited = [hidden.value, result()].join('|'); await wait(() => !panel.hidden); key('Escape'); r.esc = panel.hidden;
     type('김'); await wait(() => rows().some(x => x.startsWith('김'))); r.kim = rows().join();
     box.querySelectorAll('[role=option]')[0].click(); r.click = hidden.value;
     type('%'); await wait(() => !panel.hidden); r.wildcard = rows().length + box.querySelector('.autocomplete-note').textContent;
     // 먼저 보낸 검색이 늦게 끝나도 마지막 검색 결과만 보인다
     const real = XiperUI.ajax; XiperUI.ajax = (m, u, ...a) => real(m, u, ...a).then(async v => { if (u.includes(encodeURIComponent('박'))) await sleep(800); return v; });
     type('박'); await sleep(350); type('최'); await sleep(1300); r.latest = rows().join(); XiperUI.ajax = real; input.blur(); r.blur = panel.hidden;
     const two = document.querySelector('[data-name=approver]'), i2 = two.querySelector('input'); r.initial = i2.value + two.querySelector('input[type=hidden]').value;
     i2.focus(); i2.value = '팀'; i2.dispatchEvent(new Event('input', { bubbles: true })); await wait(() => !two.querySelector('.autocomplete-panel').hidden);
     r.second = [two.querySelectorAll('[role=option]').length, [...two.querySelectorAll('.autocomplete-head span')].map(e => e.textContent).join(), two.querySelector('.autocomplete-note').textContent].join('|');
     return r; })()`);
  check('자동완성: 고른 항목만 표시', ac.head === '이름,부서,직위' && ac.rows.join() === '홍길동/정보시스템팀/과장,홍길동/영업1팀/대리', JSON.stringify(ac));
  check('자동완성: 키보드·마우스 선택, 고치면 값 지움, Esc', ac.invalid && ac.active === '홍길동영업1팀대리' && ac.enter
     && ac.picked === '홍길동|userId|hong2|선택: 홍길동 (hong2, 영업1팀)|true|true' && ac.edited === '|선택: 없음' && ac.esc && ac.click === 'kimms' && ac.blur, ac.picked);
  check('자동완성: 사용 안 함 제외·와일드카드는 글자·늦은 응답 버림', !ac.kim.includes('김퇴사') && ac.kim.split(',').length === 3 && ac.wildcard === '0검색 결과가 없습니다.' && ac.latest === '최민정/재무팀/차장', ac.kim + ' / ' + ac.latest);
  check('자동완성: 화면마다 다른 항목·처음 값·건수 제한', ac.initial === '박서연parksy' && /^3\|사용자 ID,이름,이메일\|3건까지/.test(ac.second), ac.second);

  events.length = 0;
  for (const path of ['/actions/system-info', '/actions/post', '/actions/post/23', '/actions/post/new', '/actions/post/23/edit', '/actions/batch-monitor', '/actions/access-monitor', '/actions/post-grid',
                      '/actions/sample-form', '/actions/sample-ui', '/actions/post/99999999']) {
    await go('http://127.0.0.1:8007' + path); await sleep(300);
  }
  const refused = events.filter(e => /Refused|Content Security Policy/i.test(e));
  check('CSP 위반 없음 (11개 화면)', refused.length === 0, refused.join(' | '));
  const back = await evalJs(`!!document.querySelector('[data-history-back]')`);
  check('오류 화면 뒤로가기 버튼(data-history-back)', back);
} catch (e) { results.push('ERROR ' + e.stack); }
finally {
  console.log(results.join('\n'));
  const errs = events.filter(e => !e.startsWith('req'));
  console.log('--- 브라우저 오류:', errs.length ? '\n' + errs.join('\n') : '없음');
  chrome.kill();
  process.exit(0);
}
