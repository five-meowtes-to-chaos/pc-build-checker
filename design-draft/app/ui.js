/* 맞춤PC 화면 코드. 데이터와 판정은 core.js, 3D는 scene3d.js.
   index.html의 모듈 스크립트가 three.js를 넘겨 startApp을 부른다. */
window.startApp = function ({ THREE, S3, OrbitControls, CSS2DRenderer, CSS2DObject }) {
  const $ = (s, el = document) => el.querySelector(s);
  const $$ = (s, el = document) => [...el.querySelectorAll(s)];
  const V = (x = 0, y = 0, z = 0) => new THREE.Vector3(x, y, z);
  const reduced = matchMedia('(prefers-reduced-motion: reduce)').matches;
  const demo = '<span class="demo">시연용 예시</span>';
  const pill = st => `<span class="pill ${st}">${STW[st]}</span>`;
  const dot = st => `<span class="dot ${st}" aria-hidden="true"></span>`;
  const short = n => Math.round(n / 10000) + '만 원';

  /* ───────── 저장 (이 브라우저에만) ───────── */
  const load = (k, d) => { try { return JSON.parse(localStorage.getItem(k)) ?? d; } catch { return d; } };
  const save = (k, v) => { try { localStorage.setItem(k, JSON.stringify(v)); } catch { /* 저장 못 해도 화면은 돈다 */ } };
  if (validBuild(load('mpc.build'))) state.build = load('mpc.build');
  const demoPreset = new URLSearchParams(location.search).get('preset');   // 발표용: ?preset=multi 처럼 시연 조합으로 시작
  if (PRESETS[demoPreset]) state.build = { ...PRESETS[demoPreset] };
  // 화면 모드: service는 실제 서비스 흐름, demo는 발표용 표시와 시연 조합을 보인다. 마이페이지에서 바꾼다
  let mode = PRESETS[demoPreset] ? 'demo' : load('mpc.mode', 'service') === 'demo' ? 'demo' : 'service';
  const setMode = m => { mode = m; save('mpc.mode', m); document.documentElement.dataset.mode = m; renderModeBar(); };
  save('mpc.mode', mode); document.documentElement.dataset.mode = mode;
  let requests = load('mpc.requests', []), cart = load('mpc.cart', []);   // 보낸 견적 요청, 살 부품 목록
  Object.assign(state.purpose, load('mpc.purpose', {}));
  if (PRIOS[load('mpc.prio')]) state.prio = load('mpc.prio');
  let myDecks = load('mpc.decks', []).filter(d => validBuild(d.b));
  const allDecks = () => [...myDecks, ...DECK_SEEDS];
  // 조립 화면에서 고치는 중인 내 덱. 저장하면 이름·종류·부품이 한 번에 이 덱에 들어간다
  let editing = myDecks.some(d => d.id === load('mpc.editing')) ? load('mpc.editing') : null;
  const setEditing = id => { editing = id; save('mpc.editing', id); };

  const statusOf = b => { const c = count(evaluate(b, false)); return c.fail ? 'fail' : c.warn ? 'warn' : 'pass'; };
  let changed = null;   // 방금 바뀐 부품 (3D에서 떨어뜨려 넣는다)
  function setBuild(b, msg, key = null) {
    state.build = { ...b }; save('mpc.build', state.build); changed = key;
    refresh(); if (msg) toast(msg);
  }
  function applySwaps(str) {
    const b = { ...state.build }; let key = null;
    str.split(',').forEach(s => { const [c, id] = s.split(':'); b[c] = id; key ??= c; });
    setBuild(b, '바꿨어요', key);
  }
  const swapAttr = swaps => swaps.map(s => s.join(':')).join(',');

  function toast(text) {
    const t = $('#toast'); t.textContent = text; t.classList.add('show');
    clearTimeout(toast.t); toast.t = setTimeout(() => t.classList.remove('show'), 2200);
  }

  /* ───────── 썸네일: 3D 장면에서 바로 찍는다 ───────── */
  let T = null, shot = null;
  const timg = (cat, id, cls = '') => `<img${cls ? ` class="${cls}"` : ''} data-thumb="${cat}|${id}" alt="">`;
  function fillThumbs(root = document) {
    if (!shot) return;
    $$('img[data-thumb]:not([src])', root).forEach(img => {
      const [c, i] = img.dataset.thumb.split('|');
      shot(c, i).then(u => { if (img.dataset.thumb === `${c}|${i}`) img.src = u; });
    });
  }
  const modelsP = S3.loadModels().then(t => { T = t; shot = S3.thumbs(T); fillThumbs(); return t; });
  modelsP.catch(e => { console.error(e); $$('.loading').forEach(el => { el.textContent = '3D 모델을 불러오지 못했어요. 인터넷 연결을 확인해 주세요'; }); });

  /* ───────── 길 찾기 ───────── */
  const RENDER = { me: renderMe, home: renderHome, recommend: renderRec, build: renderBuild, decks: renderDecks, quote: renderQuote, buy: renderBuy, shared: renderShared };
  let screen = 'home', arg = '';
  function route() {
    const h = decodeURIComponent(location.hash.slice(1));
    if (h.startsWith('deck=')) { screen = 'shared'; arg = h.slice(5); }
    else { [screen, arg = ''] = h.split('/'); if (!RENDER[screen]) screen = 'home'; }
    $$('.screen').forEach(s => s.classList.toggle('active', s.id === 's-' + screen));
    $$('#nav a').forEach(a => a.getAttribute('href') === '#' + screen ? a.setAttribute('aria-current', 'page') : a.removeAttribute('aria-current'));
    $('#nav').classList.remove('open'); $('#menu-btn').setAttribute('aria-expanded', 'false');
    if (screen !== 'build') scrollTo(0, 0);
    RENDER[screen](arg);
    renderModeBar();
    fillThumbs();
  }
  // 메뉴 이름과 같은 말을 쓴다: 추천 받기 → 3D 조립 → 내 견적 → 사러 가기
  const FLOW = [['recommend', '추천 받기'], ['build', '3D 조립'], ['quote', '내 견적'], ['buy', '사러 가기']];
  function renderModeBar() {
    const at = FLOW.findIndex(([k]) => k === screen);
    $('#modebar').className = 'modebar ' + mode;
    $('#modebar').innerHTML = mode === 'service'
      ? `<ol class="flow" aria-label="이용 단계">${FLOW.map(([k, n], i) => `<li class="${i === at ? 'now' : i < at ? 'done' : ''}"><a href="#${k}"${i === at ? ' aria-current="step"' : ''}><span class="n">${i + 1}</span><span class="t">${n}</span></a></li>`).join('')}</ol>`
      : `<b>시연 화면</b><span class="grow">가격, 쇼핑몰, 업체는 모두 예시예요</span>
         <label class="sr-only" for="demo-preset">시연 조합 열기</label>
         <select id="demo-preset"><option value="">시연 조합 열기</option>${Object.entries(PRESET_NAMES).map(([k, n]) => `<option value="${k}">${n}</option>`).join('')}</select>
         <button class="btn btn-sm" data-set-mode="service">서비스 화면으로</button>`;
  }
  function refresh() {
    const b = state.build, st = statusOf(b);
    $('#top-total').innerHTML = `${dot(st)}내 견적 <b class="num">${won(total(b))}</b>`;
    const dk = myDecks.find(x => x.id === editing);
    $('#editing').hidden = !dk;
    if (dk) $('#editing').innerHTML = `<span><b>${esc(dk.name)}</b> 덱을 고치는 중이에요. 다 고치면 덱에 저장을 누르세요</span>`;
    $$('#s-build [data-save-deck], #s-quote [data-save-deck]').forEach(x => x.textContent = dk ? '덱에 저장' : '덱으로 저장');
    RENDER[screen](screen === 'build' ? '' : arg);
    fillThumbs();
  }
  addEventListener('hashchange', route);

  /* ───────── 공통 조각 ───────── */
  function perfText(pf) {
    if (pf.light) return `${pf.title}은 어떤 조합이든 충분해요`;
    if (pf.kind === 'game') return `${pf.title} 목표에 예상 ${pf.avg}프레임`;
    if (pf.kind === 'video') return `${pf.title}에 필요한 성능의 ${Math.round(pf.pct * 100)}%`;
    if (pf.service) return '서비스형 AI는 PC 성능과 상관없어요';
    return `${pf.title}: 그래픽카드 메모리 ${pf.vram}GB, 필요 ${pf.need}GB`;
  }
  const perfPill = pf => pf.verdict ? `<span class="pill ${VCLS[pf.verdict]}">${pf.verdict}</span>` : '<span class="pill none">판정 안 함</span>';
  const RULERS = [['coolerH', '쿨러 높이'], ['gpuLen', '그래픽카드 길이'], ['psuLen', '파워 길이']];
  function rulersHTML(items) {
    const rows = RULERS.map(([k, n]) => {
      const it = items.find(i => i.key === k), over = Math.max(0, it.v - it.max), span = Math.max(it.v, it.max);
      return `<div class="ruler"><div class="ruler-head"><span>${n}</span><span class="num"><span class="v ${it.status}">${it.v}</span> / ${it.max}mm</span></div>
        <div class="ruler-bar" role="img" aria-label="${n} ${it.v}mm, 허용 ${it.max}mm, ${STW[it.status]}"><span class="ruler-fill ${it.status}" style="width:${Math.min(it.v, it.max) / span * 100}%"></span>${over ? `<span class="ruler-over" style="width:${over / span * 100}%"></span>` : ''}</div></div>`;
    });
    const pw = items.find(i => i.key === 'power');
    rows.push(`<div class="ruler"><div class="ruler-head"><span>전력</span><span class="num">예상 <span class="v ${pw.status}">${pw.draw}</span> / ${pw.watt}W</span></div>
      <div class="ruler-bar" role="img" aria-label="예상 ${pw.draw}W, 파워 ${pw.watt}W"><span class="ruler-fill ${pw.status}" style="width:${Math.min(pw.draw / pw.watt, 1) * 100}%"></span></div></div>`);
    return `<div class="rulers">${rows.join('')}</div>`;
  }
  function issuesHTML(items) {
    const bad = items.filter(i => i.status !== 'pass').sort((a, z) => RANK[z.status] - RANK[a.status]);
    if (!bad.length) return '';
    return `<div class="issues">${bad.map(it => `<div class="issue ${it.status}"><b>${esc(it.label)}: ${STW[it.status]}</b>${esc(it.detail)}
      ${it.fix ? `<div class="fix"><span>${esc(it.fix.text)}</span><button class="btn btn-sm" data-swap="${swapAttr(it.fix.swaps)}">바꾸기</button></div>` : ''}</div>`).join('')}</div>`;
  }
  function verdictTitle(c) {
    return c.fail ? `안 맞는 곳이 ${c.fail}개 있어요` : c.warn ? `들어가지만 빠듯한 곳이 ${c.warn}개 있어요` : '모두 맞아요';
  }
  const prow = (cat, id) => `<div class="prow">${timg(cat, id)}<span class="cat">${CAT[cat]}</span><span class="nm">${esc(P[cat][id].name)}</span><span class="price num">${won(P[cat][id].price)}</span></div>`;

  /* ───────── 홈 ───────── */
  let hero = null;
  function renderHome() {
    const n = ORDER.reduce((s, c) => s + Object.keys(P[c]).length, 0);
    $('#hero-facts').innerHTML = `<div><b class="num">${n}개</b>부품 목록${demo}</div><div><b class="num">${evaluate(PRESETS.pass, false).length}가지</b>맞는지 확인</div><div><b>mm 단위</b>걸리는 곳 표시</div>`;
    const b = PRESETS.pass, it = evaluate(b, false).find(i => i.key === 'gpuLen');
    $('#hero-tag').innerHTML = `<div class="row"><b>모두 맞는 조합</b>${pill('pass')}</div>
      <div class="row"><span class="sub">그래픽카드 길이</span><span class="num">${it.v} / ${it.max}mm</span></div>
      <div class="row"><span class="sub">합계</span><span class="num">${won(total(b))}</span></div>`;
    $('#home-decks').innerHTML = DECK_SEEDS.map(d => deckCard(d)).join('');
    const gl = evaluate(PRESETS.pass, false).find(i => i.key === 'gpuLen');
    $('#home-steps').innerHTML = [
      ['recommend', '추천 받기', '게임이나 작업, 예산, 중요하게 볼 기준을 고르면 맞는 조합을 바로 골라 드려요', `<span class="chip" aria-hidden="true">배틀로얄</span><span class="chip on" aria-hidden="true">가성비</span>`],
      ['build', '3D 조립', '부품을 케이스에 넣어 보고, 들어가는지 mm로 확인해요. 안 맞으면 빨갛게 보여요', `<span class="mini-ruler"><i style="width:${gl.v / gl.max * 100}%"></i></span><span class="num">${gl.margin}mm 남아요</span>`],
      ['quote', '내 견적', '14가지가 맞는지, 용도에 충분한지, 합계가 예산 안인지 한 화면에서 봐요', `${pill('pass')}<span class="num">${won(total(PRESETS.pass))}</span>`],
      ['buy', '사러 가기', '부품마다 가장 싼 쇼핑몰을 보거나, 조립 업체에 견적을 요청해요', '<span>쇼핑몰 3곳 비교</span>'],
    ].map(([h, t, p, m], i) => `<li><a href="#${h}"><span class="n">${i + 1}</span><h3>${t}</h3><p>${p}</p><div class="peek">${m}</div></a></li>`).join('');
    $('#credits').innerHTML = '3D 모델: ' + S3.CREDITS.map(c => `<a href="${c.url}" target="_blank" rel="noopener">${c.what} ${esc(c.who)}</a>`).join(', ') +
      ' (CC BY 4.0, 크기 조정, 로고 지움). 쿨러, 램, 수랭은 직접 만든 모양이에요. 치수는 제품 값이고 모양은 대표 모델이에요.';
    initHero();
  }
  async function initHero() {
    if (hero) return;
    hero = { st: S3.studio($('#hero-stage')) };
    const t = await modelsP; $('#hero-loading').remove();
    const asm = S3.build(t, PRESETS.pass);
    hero.pivot = new THREE.Group(); hero.pivot.add(asm.root); asm.root.position.set(0, 0, 0);
    hero.st.scene.add(hero.pivot); hero.pivot.rotation.y = -0.35;
    hero.st.camera.position.set(-1250, 560, 980); hero.st.camera.lookAt(0, asm.L.top / 2 - 20, 0);
    let last = performance.now();
    hero.st.renderer.setAnimationLoop(now => {
      if (screen !== 'home') { last = now; return; }
      if (!reduced) hero.pivot.rotation.y += (now - last) / 1000 * (Math.PI * 2 / 50);   // 50초에 한 바퀴
      last = now; hero.st.renderer.render(hero.st.scene, hero.st.camera);
    });
  }

  /* ───────── 덱 카드 ───────── */
  function deckCard(d, own = false) {
    const c = count(evaluate(d.b, false)), st = c.fail ? 'fail' : c.warn ? 'warn' : 'pass';
    return `<article class="deck">
      <div class="deck-imgs">${['case', 'gpu', 'cooler'].map(k => timg(k, d.b[k])).join('')}</div>
      <div class="row"><h3 class="grow">${esc(d.name)}</h3><span class="tag">${esc(d.tag)}</span></div>
      <div class="deck-meta"><span>${esc(P.gpu[d.b.gpu].chip)}, ${esc(P.cpu[d.b.cpu].name.replace(/^(AMD|Intel) /, ''))}</span><b class="num">${won(total(d.b))}</b></div>
      <div class="deck-meta"><span>${esc(P.case[d.b.case].name)}</span>${pill(st)}</div>
      <div class="actions"><button class="btn btn-sm btn-primary" data-open-deck="${d.id}">조립 화면에서 열기</button><button class="btn btn-sm" data-copy-deck="${d.id}">링크 복사</button>${own ? `<button class="btn btn-sm btn-ghost" data-edit-deck="${d.id}">고치기</button><button class="btn btn-sm btn-ghost" data-del-deck="${d.id}">삭제</button>` : ''}</div>
    </article>`;
  }
  let deckTab = '전체';
  function renderDecks() {
    $('#deck-tabs').innerHTML = ['전체', ...DECK_TAGS].map(t => `<button class="chip" role="radio" aria-checked="${t === deckTab}" data-deck-tab="${t}">${t}</button>`).join('');
    const pick = d => deckTab === '전체' || d.tag === deckTab;
    const mine = myDecks.filter(pick), seeds = DECK_SEEDS.filter(pick);
    const html = `<h2 style="grid-column:1/-1;font-size:18px">내가 저장한 덱</h2>` +
      (mine.length ? mine.map(d => deckCard(d, true)).join('') : `<div class="empty" style="grid-column:1/-1">${myDecks.length ? '이 종류로 저장한 덱이 없어요' : '아직 저장한 덱이 없어요. 3D 조립이나 내 견적에서 덱으로 저장해 보세요'}</div>`) +
      `<h2 style="grid-column:1/-1;font-size:18px;margin-top:24px">예시 덱</h2>` +
      (seeds.length ? seeds.map(d => deckCard(d)).join('') : '<div class="empty" style="grid-column:1/-1">이 종류의 예시 덱은 없어요</div>');
    $('#deck-grid').innerHTML = html;
  }
  let saveTarget = null, editId = null;
  // 고치는 중인 덱이 있고 지금 조합을 저장하면: 그 덱에 이름·종류·부품을 한 번에 덮어쓴다 (새 덱으로도 저장 가능)
  function openSave(b = state.build) {
    const dk = b === state.build && myDecks.find(x => x.id === editing);
    editId = dk ? dk.id : null; saveTarget = { ...b };
    const tag = dk ? dk.tag : state.purpose.kind === 'game' ? '게임용' : state.purpose.kind === 'video' ? '작업용' : 'AI용';
    $('#deck-title').textContent = dk ? '덱 고치기' : '덱으로 저장';
    $('#deck-as-new').hidden = !dk;
    const diff = dk ? ORDER.filter(k => dk.b[k] !== b[k]).map(k => CAT[k]) : [];
    $('#deck-note').hidden = !dk;
    if (dk) $('#deck-note').textContent = diff.length ? `바뀐 부품: ${diff.join(', ')}. 합계 ${won(total(dk.b))} → ${won(total(b))}` : '부품은 그대로예요';
    $('#deck-name').value = dk ? dk.name : `${P.gpu[b.gpu].chip} ${P.case[b.case].white ? '화이트 ' : ''}${tag}`;
    $('#deck-tag').innerHTML = DECK_TAGS.map(t => `<button type="button" class="chip" role="radio" aria-checked="${t === tag}" data-tag="${t}">${t}</button>`).join('');
    $('#deck-dialog').showModal(); $('#deck-name').select();
  }
  $('#deck-dialog').addEventListener('close', () => {
    const rv = $('#deck-dialog').returnValue;
    if (!['ok', 'new'].includes(rv) || !saveTarget) return;
    const name = $('#deck-name').value.trim() || '이름 없는 덱', tag = $('#deck-tag [aria-checked="true"]')?.dataset.tag || DECK_TAGS[0];
    if (editId && rv === 'ok') {
      myDecks = myDecks.map(x => x.id === editId ? { ...x, name, tag, b: saveTarget } : x);
      toast(`'${name}' 덱에 저장했어요`);
    } else {
      const id = 'd' + Date.now();
      myDecks = [{ id, name, tag, b: saveTarget }, ...myDecks];
      if (editId) setEditing(id);
      toast(`'${name}' 덱으로 저장했어요`);
    }
    save('mpc.decks', myDecks); saveTarget = editId = null; refresh();
    if (screen === 'decks') renderDecks(), fillThumbs();
  });
  function copyDeck(d) {
    const url = location.href.split('#')[0] + '#deck=' + encodeDeck(d);
    (navigator.clipboard?.writeText(url) ?? Promise.reject()).then(() => toast('링크를 복사했어요. 받은 사람은 같은 조합으로 시작해요'), () => prompt('이 링크를 복사해 보내세요', url));
  }

  /* ───────── 공유받은 덱 ───────── */
  function renderShared(code) {
    const d = decodeDeck(code || '');
    if (!d) { $('#shared-body').innerHTML = `<div class="empty"><h2>덱 링크가 올바르지 않아요</h2><p style="margin:8px 0 16px">링크가 잘렸을 수 있어요. 보낸 사람에게 다시 받아 주세요.</p><a class="btn btn-primary" href="#decks">예시 덱 보기</a></div>`; return; }
    const items = evaluate(d.b, false), c = count(items), st = c.fail ? 'fail' : c.warn ? 'warn' : 'pass';
    renderShared.d = d;
    $('#shared-body').innerHTML = `<div class="page-head"><div><p class="sub" style="margin:0 0 4px">공유받은 덱, ${esc(d.tag)}</p><h1>${esc(d.name)}</h1><p>가격은 오늘 기준이에요${demo}</p></div>
        <div class="actions"><button class="btn" data-save-shared>내 덱에 저장</button><button class="btn btn-primary btn-lg" data-start-shared>이 덱으로 시작하기</button></div></div>
      <div class="quote-grid"><div class="card">${ORDER.map(cat => prow(cat, d.b[cat])).join('')}</div>
      <aside><div class="card"><div class="card-title">합계</div><div class="sum"><b class="num">${won(total(d.b))}</b></div></div>
      <div class="card"><div class="card-title">부품끼리 맞는지</div><div class="row">${pill(st)}<span>${verdictTitle(c)}</span></div><div style="margin-top:16px">${rulersHTML(items)}</div></div></aside></div>`;
  }

  /* ───────── 추천 받기 ───────── */
  const KINDS = { game: ['게임', '자주 하는 게임 기준'], video: ['영상 편집', '컷 편집이나 색보정'], ai: ['로컬 AI', '내 PC에서 AI 돌리기'] };
  const chipsOf = (k, list, cur) => `<div class="chips" role="radiogroup">${list.map(([v, t]) => `<button class="chip" role="radio" aria-checked="${String(cur) === String(v)}" data-pu="${k}" data-v="${v}">${t}</button>`).join('')}</div>`;
  function renderRec() {
    const pu = state.purpose;
    let detail = '';
    if (pu.kind === 'game') detail = `
      <div class="field"><span class="field-label">자주 하는 게임</span>${chipsOf('bundle', Object.entries(BUNDLES).map(([k, x]) => [k, x.name]), pu.bundle)}<p class="muted" style="font-size:13px">${esc(BUNDLES[pu.bundle].games.join(', '))}</p></div>
      ${BUNDLES[pu.bundle].light ? '' : `<div class="field"><span class="field-label">모니터 해상도</span>${chipsOf('res', [['FHD', 'FHD'], ['QHD', 'QHD'], ['4K', '4K']], pu.res)}</div>
      <div class="field"><span class="field-label">목표 프레임<small>높을수록 부드러워요</small></span>${chipsOf('fps', [[60, '60프레임'], [144, '144프레임'], [240, '240프레임']], pu.fps)}</div>`}`;
    else if (pu.kind === 'video') detail = `
      <div class="field"><span class="field-label">영상 해상도</span>${chipsOf('vres', [['FHD', 'FHD'], ['4K', '4K']], pu.vres)}</div>
      <div class="field"><span class="field-label">주로 하는 작업</span>${chipsOf('vwork', [['cut', '컷 편집'], ['color', '색보정']], pu.vwork)}</div>`;
    else detail = `
      <div class="field"><span class="field-label">AI로 할 일</span>${chipsOf('aiTask', Object.entries(AI_TASKS).map(([k, x]) => [k, x.name]), pu.aiTask)}</div>`;
    $('#rec-form').innerHTML = `
      <div class="field"><span class="field-label">무엇을 하실 건가요</span><div class="kinds" role="radiogroup">${Object.entries(KINDS).map(([k, [t, s]]) => `<button class="kind" role="radio" aria-checked="${pu.kind === k}" data-pu="kind" data-v="${k}"><b>${t}</b><span>${s}</span></button>`).join('')}</div></div>
      ${detail}
      <div class="field"><label class="field-label" for="budget">예산</label><div class="row"><span class="budget-out num grow" id="budget-out">${won(pu.budget)}</span></div>
        <input type="range" id="budget" min="1000000" max="5000000" step="100000" value="${pu.budget}" aria-valuetext="${won(pu.budget)}"></div>
`;
    $('#rec-prio').innerHTML = `<h2>무엇을 가장 중요하게 볼까요</h2><div class="kinds prios" role="radiogroup" aria-label="추천 기준">${Object.entries(PRIOS).map(([k, x]) => `<button class="kind" role="radio" aria-checked="${state.prio === k}" data-pu="prio" data-v="${k}"><b>${x.name}</b><span>${x.desc}</span></button>`).join('')}</div>`;
    renderRecResult();
  }
  function renderRecResult() {
    const pu = state.purpose, r = tailor(pu, state.prio), el = $('#rec-result');
    if (!r) { el.innerHTML = `<div class="card empty">이 조건에 맞는 조합이 없어요. 예산을 늘리거나 기준을 바꿔 보세요.</div>`; return; }
    renderRecResult.r = r;
    const c = count(evaluate(r.b, false)), gap = pu.budget - r.total, pct = r.total / pu.budget;
    const cur = state.build, diffCats = ORDER.filter(k => r.b[k] !== cur[k]), d = r.total - total(cur);
    const cmp = !diffCats.length ? '지금 내 견적이 이 기준에서 가장 좋아요'
      : `지금 내 견적보다 <b class="num">${d <= 0 ? manAbs(-d) + ' 싸요' : manAbs(d) + ' 비싸요'}</b>. 바뀌는 부품 ${diffCats.length}개는 표시해 뒀어요`;
    el.innerHTML = `<div class="card result-card">
      <div class="plate">
        <div class="plate-row"><div><h2>최적 추천 조합은 이거예요</h2><p>${esc(PRIOS[state.prio].name)} 기준, ${esc(r.pf.title)}</p></div>
          <div class="plate-total"><b class="num">${won(r.total)}</b><span>${gap >= 0 ? `예산보다 ${manAbs(gap)} 적어요` : `예산보다 ${manAbs(-gap)} 많아요`}</span></div></div>
        <div class="meter${gap < 0 ? ' over' : ''}" role="img" aria-label="예산의 ${Math.round(pct * 100)}%"><span style="width:${Math.min(pct, 1) * 100}%"></span></div>
        <div class="plate-facts"><span>${perfPill(r.pf)}${esc(perfText(r.pf))}</span><span>${pill(c.warn ? 'warn' : 'pass')}${c.warn ? `빠듯한 곳 ${c.warn}개` : '부품끼리 14가지 모두 맞아요'}</span></div>
      </div>
      <div class="ptiles">${ORDER.map(cat => `<div class="ptile${diffCats.includes(cat) ? ' changed' : ''}">${timg(cat, r.b[cat])}<span class="grow"><span class="cat">${CAT[cat]}${diffCats.includes(cat) ? '<em>바뀜</em>' : ''}</span><span class="nm">${esc(P[cat][r.b[cat]].name)}</span></span><span class="price num">${short(P[cat][r.b[cat]].price)}</span></div>`).join('')}</div>
      <p class="compare">${PRIOS[state.prio].why}. ${cmp}${gap < 0 ? `. 이보다 싸게는 목표를 맞출 수 없어요` : ''}</p>
      <div class="actions"><button class="btn btn-primary" data-use-rec="build">이 조합으로 3D 조립</button><button class="btn" data-use-rec="quote">${diffCats.length ? '내 견적을 이 조합으로' : '내 견적 보기'}</button><button class="btn btn-ghost" data-save-rec>덱으로 저장</button></div>
      <p class="muted demo-only" style="font-size:13px;margin-top:12px">가격과 성능 수치는 모두 시연용 예시예요</p></div>`;
    fillThumbs(el);
  }

  /* ───────── 직접 조립 ───────── */
  let openCat = 'gpu';
  const bs = { marks: [], panelClosed: false, token: 0, running: false };
  function cardFit(cat, id) {
    const b = { ...state.build, [cat]: id }, bad = evaluate(b, false).filter(i => i.status !== 'pass' && i.cats.includes(cat));
    const st = worst(bad);
    return { st, it: bad.find(i => i.status === st) };
  }
  function renderSlots() {
    const b = state.build, items = evaluate(b, false);
    $('#slots').innerHTML = ORDER.map(cat => {
      const p = P[cat][b[cat]], st = worst(items.filter(i => i.row === cat)), open = cat === openCat;
      const list = !open ? '' : `<div class="slot-list" id="list-${cat}">${Object.entries(P[cat]).map(([id, q]) => {
        const on = id === b[cat], f = cardFit(cat, id), diff = q.price - p.price;
        return `<div class="pcard${on ? ' on' : ''}" draggable="true" data-drag="${cat}|${id}">${timg(cat, id, 'thumb')}
          <div><div class="mk">${esc(q.maker)}</div><div class="nm">${esc(q.name)}</div><div class="sp">${esc(q.spec)}</div>
          ${f.st !== 'pass' ? `<div class="fit ${f.st}">${dot(f.st)}${STW[f.st]}: ${esc(f.it.label)}</div>` : ''}
          <div class="bot"><span class="price num">${won(q.price)}${!on && diff ? ` <span class="muted" style="font-weight:400;font-size:12px">${diff > 0 ? '+' : '-'}${manAbs(diff)}</span>` : ''}</span>
          ${on ? '<span class="pill none">담김</span>' : `<button class="btn btn-sm" data-pick="${cat}|${id}" aria-label="${esc(q.name)} 담기">담기</button>`}</div></div></div>`;
      }).join('')}</div>`;
      return `<div class="slot${open ? ' open' : ''}"><button class="slot-btn" data-slot="${cat}" aria-expanded="${open}" aria-controls="list-${cat}">${timg(cat, b[cat])}
        <span><span class="cat">${CAT[cat]}</span><span class="nm">${esc(p.name)}</span></span>${st !== 'pass' ? pill(st) : dot('pass')}</button>${list}</div>`;
    }).join('');
    $('#build-total').textContent = won(total(b));
  }
  function renderFitbox() {
    const b = state.build, items = evaluate(b), c = count(items), pf = perf(b);
    $('#fitbox').innerHTML = `<h3>${verdictTitle(c)}</h3>
      <div class="fit-counts">${pill('pass')}<span class="num sub">${c.pass}</span>${c.warn ? pill('warn') + `<span class="num sub">${c.warn}</span>` : ''}${c.fail ? pill('fail') + `<span class="num sub">${c.fail}</span>` : ''}</div>
      ${rulersHTML(items)}${issuesHTML(items)}
      <div class="perf-line" style="margin-bottom:0">${perfPill(pf)}<span>${esc(perfText(pf))}</span></div>`;
  }
  function renderBuild(a) {
    if (a && P[a]) openCat = a;
    renderSlots(); renderFitbox();
    ensureBuild().then(() => {
      if (bs.running && !changed) return;
      rebuild3D(changed); changed = null;
      if (a === 'preview') { history.replaceState(null, '', '#build'); runPreview(); }
    });
  }
  async function ensureBuild() {
    if (bs.st) return;
    const el = $('#build-stage');
    bs.st = S3.studio(el);
    bs.labels = new CSS2DRenderer(); bs.labels.domElement.style.cssText = 'position:absolute;inset:0;pointer-events:none';
    el.appendChild(bs.labels.domElement);
    new ResizeObserver(() => bs.labels.setSize(el.clientWidth, el.clientHeight)).observe(el);
    bs.oc = new OrbitControls(bs.st.camera, bs.st.renderer.domElement);
    bs.oc.enableDamping = true; bs.oc.minDistance = 300; bs.oc.maxDistance = 2600; bs.oc.maxPolarAngle = 1.62;
    bs.st.renderer.setAnimationLoop(() => {
      if (screen !== 'build' || !bs.asm) return;
      bs.oc.update(); bs.st.renderer.render(bs.st.scene, bs.st.camera); bs.labels.render(bs.st.scene, bs.st.camera);
    });
    await modelsP; $('#build-loading')?.remove();
  }
  function aim() {
    const cam = bs.st.camera, dir = V(-1, 0.42, 0.78).normalize(), narrow = innerWidth <= 860;
    // 세로로 긴 화면에선 더 물러나고, 아래쪽 판정 상자를 피해 케이스를 위로 올린다
    const L = bs.asm.L, t = V(0, L.top * (narrow ? 0.2 : 0.48), 0), d = Math.max(L.top, L.SZ * 0.55) * 3.5 * Math.min(2, Math.max(1, 1.1 / cam.aspect));
    cam.position.copy(t).addScaledVector(dir, d);
    // 넓은 화면에선 왼쪽 판정 상자만큼 케이스를 오른쪽으로 민다
    const w = $('#build-stage').clientWidth, box = $('#fitbox').offsetWidth + 32;
    if (!narrow && w > box * 2) {
      const half = d * Math.tan(cam.fov * Math.PI / 360) * cam.aspect, shift = box / w * half * 0.8;
      const right = V().crossVectors(dir.clone().negate(), V(0, 1, 0)).normalize();
      cam.position.addScaledVector(right, -shift); t.addScaledVector(right, -shift);
    }
    bs.oc.target.copy(t); bs.oc.update();
  }
  function rebuild3D(key) {
    if (!T) return;
    stopPreview();
    const first = !bs.asm, prevCase = bs.asm && bs.asm.L.c;
    if (bs.asm) bs.st.scene.remove(bs.asm.root);
    clearMarks();
    bs.asm = S3.build(T, state.build);
    bs.asm.parts.panel.visible = bs.panelClosed;
    bs.st.scene.add(bs.asm.root);
    if (first || prevCase !== bs.asm.L.c) aim();
    const asm = bs.asm, parts = asm.parts;
    let placed = Promise.resolve();
    if (key === 'cpu' || key === 'ram') placed = swapUnderCooler(parts[key], [parts.cooler, parts.rad].filter(Boolean));
    else if (key) { const ks = key === 'cooler' ? ['cooler', 'rad'] : key === 'case' ? [] : [key]; placed = Promise.all(ks.map(k => parts[k] && dropIn(parts[k]))); }
    showMarks(evaluate(state.build, false).filter(i => i.status !== 'pass').map(i => i.key));
    // 바꾼 부품이 자리 잡으면 여유 치수선을 긋는다 (팀 예시처럼 '길이 332mm, 68mm 남아요')
    const mk = { gpu: 'gpuLen', cooler: 'coolerH', psu: 'psuLen', case: 'gpuLen' }[key];
    if (mk) placed.then(() => { if (bs.asm === asm) showMeasure(mk); });
  }
  // CPU·램은 쿨러에 가려 보이지 않으니, 실제 조립처럼 쿨러를 잠깐 빼고 넣은 뒤 되돌린다
  async function swapUnderCooler(o, covers) {
    if (!o) return;
    o.visible = false;
    const homes = covers.map(c => c.userData.home.clone());
    await tween(450, k => covers.forEach((c, i) => c.position.set(homes[i].x - 170 * k, homes[i].y + 60 * k, homes[i].z)));
    await dropIn(o);
    await tween(600, k => covers.forEach((c, i) => c.position.set(homes[i].x - 170 * (1 - k), homes[i].y + 60 * (1 - k), homes[i].z)));
  }
  // 치수선: 부품 길이(진한 선) + 남는 여유(초록 선), 끝마다 눈금
  function showMeasure(key) {
    const L = bs.asm.L, b = state.build, i = evaluate(b, false).find(x => x.key === key);
    if (!i || i.status !== 'pass') return;   // 빠듯함·안 맞음은 빨강·노랑 상자가 이미 보여 준다
    const gpu = P.gpu[b.gpu], co = P.cooler[b.cooler], psu = P.psu[b.psu];
    let a, mid, end, axis, at, name;   // axis: 'z'(앞뒤) 또는 'x'(옆판 방향), at: 선이 지나는 나머지 두 좌표
    if (key === 'gpuLen') { axis = 'z'; at = [L.gpuHome.x - gpu.h - 8, L.slotY - gpu.thick - 18]; a = L.rear; mid = L.rear + gpu.len; end = L.rear + i.max; name = `길이 ${gpu.len}mm`; }
    else if (key === 'psuLen') { axis = 'z'; at = [L.glass + 24, L.floor + 104]; a = L.rear + 4; mid = a + psu.len; end = a + i.max; name = `길이 ${psu.len}mm`; }
    else if (co.type === 'air') { axis = 'x'; at = [L.sock.y + 92, L.sock.z]; a = L.face; mid = L.face - co.h; end = L.glass; name = `높이 ${co.h}mm`; }
    else return;
    const P3 = (v, d = 0) => axis === 'z' ? V(at[0], at[1] + d, v) : V(v, at[0] + d, at[1]);
    const seg = (p, q) => { const pts = [P3(p), P3(q)]; for (const v of [p, q]) pts.push(P3(v, -7), P3(v, 7)); return pts; };
    const line = (pts, color) => { const l = new THREE.LineSegments(new THREE.BufferGeometry().setFromPoints(pts), new THREE.LineBasicMaterial({ color, depthTest: false, toneMapped: false })); l.renderOrder = 11; return l; };
    const g = new THREE.Group();
    g.add(line(seg(a, mid), 0x161a22));
    if (Math.abs(end - mid) > 1) g.add(line(seg(mid, end), 0x1d7445));
    // 옆판 방향(x) 선은 화면에서 짧게 보여 두 라벨이 겹치니 위아래로 벌린다
    const tag = (text, v, cls, d) => { const el = document.createElement('div'); el.className = 'mm-label ' + cls; el.textContent = text; const o = new CSS2DObject(el); o.position.copy(P3(v, d)); g.add(o); };
    tag(name, (a + mid) / 2, '', axis === 'x' ? 40 : 16);
    tag(`${i.margin}mm 남아요`, (mid + end) / 2, 'pass', axis === 'x' ? -24 : 16);
    bs.st.scene.add(g); bs.marks.push(g);
  }
  function tween(ms, fn, token) {
    return new Promise(res => {
      if (reduced || ms <= 0) { fn(1); return res(); }
      const t0 = performance.now();
      const tick = now => { if (token !== undefined && token !== bs.token) return res(); const p = Math.min(1, (now - t0) / ms); fn(1 - Math.pow(1 - p, 4)); p < 1 ? requestAnimationFrame(tick) : res(); };
      requestAnimationFrame(tick);
    });
  }
  // 유리 옆판 쪽(-x, 카메라 쪽)에서 케이스 안으로 미끄러져 들어와 제자리에 살짝 내려앉는다
  function dropIn(o, token) {
    const home = o.userData.home.clone(); o.visible = true;
    return tween(900, k => { const r = 1 - k; o.position.set(home.x - 160 * r, home.y + 24 * r * r, home.z + 40 * r); }, token);
  }
  // 겹친 곳: 빨간 상자 = 겹친 부피, 글자 = mm
  function markBoxes(keys) {
    const L = bs.asm.L, b = state.build, items = evaluate(b, false), it = k => items.find(i => i.key === k), out = [];
    const co = P.cooler[b.cooler], gpu = P.gpu[b.gpu], psu = P.psu[b.psu];
    const lab = (i, okText) => i.status === 'fail' ? `${i.over}mm 걸려요` : okText;
    if (keys.includes('coolerH') && co.type === 'air') {
      const i = it('coolerH'), tip = L.face - co.h, a = Math.min(tip, L.glass), z = Math.max(tip, L.glass) + (i.status === 'warn' ? 2 : 0);
      out.push({ st: i.status, min: V(a, L.sock.y - 62, L.sock.z - co.depth / 2), max: V(z, L.sock.y + 62, L.sock.z + co.depth / 2), text: lab(i, `옆판까지 ${i.margin}mm`) });
    }
    if (keys.includes('gpuLen')) {
      const i = it('gpuLen'), a = L.rear + Math.min(i.max, gpu.len), z = L.rear + Math.max(i.max, gpu.len) + (i.status === 'warn' ? 2 : 0);
      out.push({ st: i.status, min: V(L.gpuHome.x - gpu.h, L.slotY - gpu.thick, a), max: V(L.gpuHome.x, L.slotY, z), text: lab(i, `앞쪽 여유 ${i.margin}mm`) });
    }
    if (keys.includes('psuLen')) {
      const i = it('psuLen'), a = L.rear + 4 + Math.min(i.max, psu.len), z = L.rear + 4 + Math.max(i.max, psu.len) + (i.status === 'warn' ? 2 : 0);
      out.push({ st: i.status, min: V(-75, L.floor, a), max: V(75, L.floor + 90, z), text: lab(i, `여유 ${i.margin}mm`) });
    }
    return out;
  }
  function showMarks(keys) {
    clearMarks();
    for (const m of markBoxes(keys)) {
      const color = m.st === 'fail' ? 0xd93b30 : 0xe0961f;
      const size = V().subVectors(m.max, m.min), ctr = V().addVectors(m.min, m.max).multiplyScalar(0.5);
      const geo = new THREE.BoxGeometry(Math.max(size.x, 2), Math.max(size.y, 2), Math.max(size.z, 2));
      const box = new THREE.Mesh(geo, new THREE.MeshBasicMaterial({ color, transparent: true, opacity: 0.45, depthTest: false, toneMapped: false }));
      box.add(new THREE.LineSegments(new THREE.EdgesGeometry(geo), new THREE.LineBasicMaterial({ color, depthTest: false, toneMapped: false })));
      box.renderOrder = 10; box.position.copy(ctr);
      const el = document.createElement('div'); el.className = 'mm-label ' + m.st; el.textContent = m.text;
      const tag = new CSS2DObject(el); tag.position.set(0, size.y / 2 + 14, 0); box.add(tag);
      bs.st.scene.add(box); bs.marks.push(box);
    }
  }
  function clearMarks() { bs.marks.forEach(m => { m.traverse(o => o.element?.remove()); m.removeFromParent(); }); bs.marks = []; }

  /* 조립 미리보기: 부품을 순서대로 넣고, 안 맞는 곳에서 멈춘다 */
  const STEPS = [
    { k: ['case'], say: '케이스를 놓아요' },
    { k: ['board'], say: '메인보드를 고정해요', checks: ['form'] },
    { k: ['cpu'], say: 'CPU를 소켓에 올려요', checks: ['socket'] },
    { k: ['ram'], say: '램을 꽂아요', checks: ['mem'] },
    { k: ['rad'], say: '앞쪽에 수랭 라디에이터를 달아요', checks: ['radFront'], rad: true },
    { k: ['cooler'], say: 'CPU 쿨러를 올려요', checks: ['thermal', 'coolerRam', 'radFront'] },
    { k: ['gpu'], say: '그래픽카드를 꽂아요', checks: ['gpuLen', 'gpuThick', 'gpuCable'] },
    { k: ['psu'], say: '파워를 아래 칸에 넣어요', checks: ['psuLen'] },
    { k: ['panel'], say: '옆판을 닫아요', checks: ['coolerH'] },
    { k: [], say: '전원을 연결해요', checks: ['power', 'fans', 'balance'] },
  ];
  function caption(html, cls = '') { const c = $('#caption'); c.className = 'caption ' + cls; c.innerHTML = html; c.hidden = false; }
  function stopPreview() { bs.token++; bs.running = false; $('#caption').hidden = true; }
  async function runPreview() {
    if (!bs.asm) return;
    stopPreview(); const token = ++bs.token; bs.running = true;
    clearMarks(); aim();
    const parts = bs.asm.parts, items = evaluate(state.build);
    Object.values(parts).forEach(o => { o.visible = false; o.position.copy(o.userData.home); });
    const steps = STEPS.filter(s => !s.rad || parts.rad);
    for (let n = 0; n < steps.length; n++) {
      const s = steps[n];
      caption(`<span class="num">${n + 1}/${steps.length}</span><span>${s.say}</span><button class="btn" data-stop-preview>그만 보기</button>`);
      await Promise.all(s.k.map(k => parts[k] ? dropIn(parts[k], token) : null));
      await tween(reduced ? 0 : 350, () => {}, token);
      if (token !== bs.token) return;
      const bad = (s.checks || []).map(k => items.find(i => i.key === k)).filter(i => i.status === 'fail');
      if (bad.length) {
        const it = bad[0]; showMarks(bad.map(i => i.key));
        caption(`<span><b>${esc(it.label)}: 안 맞아요.</b> ${esc(it.detail)}</span>${it.fix ? `<button class="btn solid" data-swap="${swapAttr(it.fix.swaps)}">${esc(CAT[it.fix.cat])} 바꾸기</button>` : ''}<button class="btn" data-stop-preview>닫기</button>`, 'fail');
        bs.running = false; return;
      }
    }
    bs.panelClosed = true; syncPanelBtn();
    const c = count(items);
    showMarks(items.filter(i => i.status === 'warn').map(i => i.key));
    caption(`<span><b>모두 들어가요.</b> ${c.warn ? `빠듯한 곳 ${c.warn}개는 사는 데 문제없어요` : '그대로 조립할 수 있어요'}</span><a class="btn solid" href="#quote">견적 보기</a><button class="btn" data-stop-preview>닫기</button>`, 'pass');
    bs.running = false;
  }
  function syncPanelBtn() {
    $('#btn-panel').textContent = bs.panelClosed ? '옆판 열기' : '옆판 닫기';
    $('#btn-panel').setAttribute('aria-pressed', String(bs.panelClosed));
    if (bs.asm) bs.asm.parts.panel.visible = bs.panelClosed;
  }
  function pick(cat, id) {
    if (state.build[cat] === id) return;
    setBuild({ ...state.build, [cat]: id }, `${P[cat][id].name} 담았어요`, cat);
  }

  /* ───────── 내 견적 ───────── */
  // 목표 대비 성능 막대: 0~150%, 100% 자리에 목표 눈금. 게임이면 CPU·그래픽카드가 각각 낼 수 있는 프레임도 보인다
  function perfGauge(pf) {
    if (pf.light || pf.service || !pf.pct) return '';
    const bar = (label, val, pct, cls) => `<div class="gauge"><div class="ruler-head"><span>${label}</span><span class="num">${val}</span></div>
      <div class="gauge-bar"><span class="ruler-fill ${cls}" style="width:${Math.min(pct, 1.5) / 1.5 * 100}%"></span><i style="left:${100 / 1.5}%"></i></div></div>`;
    const cls = p => VCLS[verdictOf(p)];   // 판정(쾌적·가능·버거움)과 같은 기준
    const rows = [bar('목표 대비', `${Math.round(pf.pct * 100)}%`, pf.pct, cls(pf.pct))];
    if (pf.kind === 'game') rows.push(bar('CPU가 낼 수 있는 프레임', `${pf.cpuF}프레임`, pf.cpuF / pf.target, cls(pf.cpuF / pf.target)), bar('그래픽카드가 낼 수 있는 프레임', `${pf.gpuF}프레임`, pf.gpuF / pf.target, cls(pf.gpuF / pf.target)));
    if (pf.kind === 'ai') rows.push(bar('그래픽카드 메모리', `${pf.vram}GB, 필요 ${pf.need}GB`, pf.vram / (pf.need * 1.25), cls(pf.vram / (pf.need * 1.25))));
    return `<div class="gauges">${rows.join('')}<p class="gauge-note">세로 눈금이 목표예요${pf.kind === 'game' ? `. 둘 중 낮은 쪽인 ${pf.bottleneck === 'gpu' ? '그래픽카드' : 'CPU'}가 실제 프레임을 정해요` : ''}</p></div>`;
  }
  function renderQuote() {
    const b = state.build, pu = state.purpose, items = evaluate(b), c = count(items), st = c.fail ? 'fail' : c.warn ? 'warn' : 'pass', pf = perf(b);
    $('#q-verdict').innerHTML = `<div class="verdict ${st}"><h3>${verdictTitle(c)}</h3>
      <p>${c.fail ? '안 맞는 곳이 있으면 살 수 없어요. 바꾸기를 누르면 맞는 부품 중 가장 싼 것으로 바꿔요.' : `${items.length}가지를 확인했어요. ${c.warn ? '빠듯한 곳은 사는 데 문제없지만 조립할 때 조심해야 해요.' : '그대로 조립할 수 있어요.'}`}</p>${issuesHTML(items)}</div>`;
    $('#q-parts').innerHTML = `<div class="card-title">부품 ${ORDER.length}개${demo}</div>` + ORDER.map(cat => {
      const p = P[cat][b[cat]], s = worst(items.filter(i => i.row === cat));
      return `<div class="qrow">${timg(cat, b[cat], 'thumb')}<span class="cat">${CAT[cat]}</span><span><span class="nm">${esc(p.name)}</span><br><span class="sp">${esc(p.spec)}</span></span>
        <span class="pill-cell">${pill(s)}</span><span class="price num">${won(p.price)}</span><a class="btn btn-sm btn-ghost act" href="#build/${cat}">바꾸기</a></div>`;
    }).join('');
    const tot = total(b), pct = tot / pu.budget;
    $('#q-total').innerHTML = `<div class="card-title">합계</div><div class="sum"><b class="num">${won(tot)}</b>${demo}</div>
      <div class="meter${pct > 1 ? ' over' : ''}" role="img" aria-label="예산의 ${Math.round(pct * 100)}%"><span style="width:${Math.min(pct, 1) * 100}%"></span></div>
      <div class="sum-sub"><span>예산 ${short(pu.budget)}</span><span>${pct > 1 ? `${manAbs(tot - pu.budget)} 넘어요` : `${manAbs(pu.budget - tot)} 남아요`}</span></div>
      <label class="toggle"><input type="checkbox" id="q-monitor"${pu.monitor ? ' checked' : ''}>모니터도 함께 (${esc(monitorFor(pu).name)}, ${won(monitorFor(pu).price)})</label>
      <div class="plate-rulers"><div class="card-title">치수와 전력</div>${rulersHTML(items)}</div>
      <div class="actions" style="margin-top:20px"><a class="btn" href="#build/preview">3D로 확인</a><a class="btn btn-primary grow" href="#buy"${c.fail ? ' aria-disabled="true" tabindex="-1"' : ''}>사러 가기</a></div>`;
    const up = pf.verdict && pf.verdict !== '쾌적' ? upgradeFor(b, pu) : null;
    $('#q-perf').innerHTML = `<div class="card-title">용도에 충분한지</div><p class="sub" style="font-size:14px">${esc(pf.title)} <a href="#recommend" style="margin-left:4px">용도·기준 바꿔 추천 받기</a></p>
      <div class="perf-big v ${pf.verdict ? VCLS[pf.verdict] : ''}">${pf.verdict || '판정 안 함'}</div><p style="font-size:14px">${esc(perfText(pf))}</p>
      ${perfGauge(pf)}
      ${up ? `<div class="issue warn" style="margin-top:12px"><b>쾌적하게 쓰려면</b>${esc(up.text)}<div class="fix"><span></span><button class="btn btn-sm" data-swap="${swapAttr(up.swaps)}">바꾸기</button></div></div>` : ''}`;
  }

  /* ───────── 마이페이지 ───────── */
  const PRESET_NAMES = { pass: '모두 맞는 조합', cooler: '쿨러 높이가 안 맞는 조합', gpu: '그래픽카드가 빠듯한 조합', psu: '파워가 모자란 조합', multi: '여러 곳이 안 맞는 조합' };
  const MODES = { service: ['서비스 화면', '실제로 쓰는 흐름이에요. 담은 부품과 견적 요청이 이 페이지에 쌓여요'], demo: ['시연 화면', '발표용이에요. 시연 표시를 보이고, 시연 조합을 바로 열 수 있어요'] };
  const dateOf = t => new Date(t).toLocaleDateString('ko-KR', { month: 'long', day: 'numeric' });
  function renderMe() {
    const left = cart.filter(x => !x.done), leftSum = left.reduce((s, x) => s + x.price, 0);
    $('#me-body').innerHTML = `
      <section class="card"><div class="card-title">화면 모드</div>
        <div class="kinds modes" role="radiogroup" aria-label="화면 모드">${Object.entries(MODES).map(([k, [t, s]]) => `<button class="kind" role="radio" aria-checked="${mode === k}" data-set-mode="${k}"><b>${t}</b><span>${s}</span></button>`).join('')}</div></section>
      <div class="me-grid service-only">
        <section class="card"><div class="card-title">보낸 견적 요청 ${requests.length}건</div>
          ${requests.length ? requests.map(r => `<div class="req"><div><b>${esc(r.vendor)}</b><span>${dateOf(r.at)}, 부품 ${won(r.total)} + 조립비 ${won(r.fee)}</span><span>${esc(P.gpu[r.b.gpu].chip)}, ${esc(P.cpu[r.b.cpu].name)}</span></div>
            <span class="pill warn">답변 기다리는 중</span><button class="btn btn-sm btn-ghost" data-cancel-req="${r.id}">취소</button></div>`).join('') + '<p class="req-next">업체가 견적을 보내면 이 칸에서 확인할 수 있어요</p>'
            : '<div class="empty">아직 보낸 견적 요청이 없어요. 사러 가기에서 조립 업체에 견적을 요청해 보세요<div class="actions" style="justify-content:center;margin-top:12px"><a class="btn" href="#buy">사러 가기</a></div></div>'}</section>
        <section class="card"><div class="card-title">살 부품 목록 ${cart.length ? `<span class="sub">남은 ${left.length}개, ${won(leftSum)}</span>` : ''}</div>
          ${cart.length ? cart.map(x => `<label class="cart-row${x.done ? ' done' : ''}"><input type="checkbox" data-done="${x.id}"${x.done ? ' checked' : ''}>${timg(x.cat, x.id)}<span><span class="cat">${CAT[x.cat]}, ${esc(x.shop)}</span>${esc(P[x.cat][x.id].name)}</span><b class="num">${won(x.price)}</b><button class="btn btn-sm btn-ghost" data-uncart="${x.id}" aria-label="목록에서 빼기">빼기</button></label>`).join('')
            : '<div class="empty">담은 부품이 없어요. 사러 가기에서 부품을 담으면 산 것을 하나씩 체크할 수 있어요</div>'}</section>
      </div>
      <section class="card demo-only"><div class="card-title">시연 조합 바로 열기</div><p class="sub" style="font-size:14px;margin-bottom:12px">발표 때 안 맞는 상황을 바로 보여 줄 수 있어요. 지금 내 견적이 이 조합으로 바뀌어요</p>
        <div class="actions">${Object.entries(PRESET_NAMES).map(([k, n]) => `<button class="btn" data-preset="${k}">${n}</button>`).join('')}</div></section>
      <section class="card"><div class="card-title">저장한 것</div>
        <div class="me-links"><a href="#decks">내 덱 ${myDecks.length}개</a><a href="#quote">내 견적 ${won(total(state.build))}</a></div>
        <p class="sub" style="font-size:13px;margin-top:12px">모두 이 브라우저에만 저장돼요. <button class="linkish" data-reset-all>저장한 것 모두 지우기</button></p></section>`;
  }

  /* ───────── 사기 ───────── */
  const SHOPS = ['쇼핑몰 A', '쇼핑몰 B', '쇼핑몰 C'];
  const VENDORS = [
    { name: '조립 업체 A', fee: 30000, when: '2일 안에 출고', what: '부품 구매, 조립, 택배 배송' },
    { name: '조립 업체 B', fee: 25000, when: '3일 안에 출고', what: '부품 구매, 조립, 택배 배송' },
    { name: '조립 업체 C', fee: 40000, when: '당일 방문 조립', what: '서울 방문 조립, 부품은 직접 준비' },
  ];
  function renderBuy() {
    const b = state.build, c = count(evaluate(b, false));
    if (c.fail) { $('#buy-body').innerHTML = `<div class="verdict fail"><h3>안 맞는 곳이 ${c.fail}개 있어 살 수 없어요</h3><p>내 견적에서 바꾸기를 누르면 맞는 부품으로 바꿔 드려요.</p><div class="actions" style="margin-top:12px"><a class="btn btn-primary" href="#quote">견적으로 돌아가기</a></div></div>`; return; }
    let sum = 0;
    const rows = ORDER.map(cat => {
      const id = b[cat], p = P[cat][id], s = [...id].reduce((a, ch) => a + ch.charCodeAt(0), 0);
      const offers = SHOPS.map((shop, i) => ({ shop, price: p.price + [0, 2000, 5000, 9000][(s + i * 3) % 4] })).sort((x, y) => x.price - y.price);
      const k = p.price - offers[0].price; offers.forEach(o => { o.price += k; }); sum += offers[0].price;
      return `<div class="offer">${timg(cat, id)}<span><span class="cat">${CAT[cat]}</span>${esc(p.name)}<span class="shop">최저가 ${offers[0].shop}, 그다음 ${offers.slice(1).map(o => `${o.shop} ${won(o.price)}`).join(', ')}</span></span>
        <span class="num">${won(offers[0].price)}</span><button class="btn btn-sm" data-cart="${cat}|${id}|${offers[0].shop}|${offers[0].price}"><span class="demo-only">사러 가기</span><span class="service-only">${cart.some(x => x.id === id) ? '담았어요' : '목록에 담기'}</span></button></div>`;
    }).join('');
    $('#buy-body').innerHTML = `<div class="passbar">${pill('pass')}<b>이 견적은 그대로 조립할 수 있어요</b><span>${c.warn ? `빠듯함 ${c.warn}개 포함, ` : ''}합계 ${won(total(b))}</span></div>
      <div class="buy-grid"><section class="card"><div class="row" style="justify-content:space-between"><h3>부품만 사기</h3><button class="btn btn-sm service-only" data-cart-all>모두 담기</button></div><p class="sub" style="font-size:14px;margin:4px 0 8px">부품마다 가장 싼 쇼핑몰을 먼저 보여 드려요${demo}</p>${rows}</section>
      <aside class="stack"><div class="card ink buy-sum"><div class="card-title">얼마나 드나요${demo}</div>
        <div class="sum-line"><span>부품만 사면</span><b class="num">${won(sum)}</b></div>
        <div class="sum-line"><span>조립까지 맡기면</span><b class="num">${won(sum + Math.min(...VENDORS.map(v => v.fee)))}부터</b></div>
        <p>가장 싼 쇼핑몰 기준이에요. 조립비는 업체마다 달라요</p></div>
      <section class="card grow-card"><h3>조립까지 맡기기</h3><p class="sub" style="font-size:14px;margin:4px 0 8px">조립 확인 결과를 업체에 함께 보내요${demo}</p>
        ${VENDORS.map(v => `<div class="vendor"><div class="row"><b>${v.name}</b><span class="num">조립비 ${won(v.fee)}</span></div><span>${v.what}, ${v.when}</span><button class="btn btn-sm" data-vendor="${v.name}" style="justify-self:start"><span class="demo-only">견적 보내기</span><span class="service-only">${requests.some(r => r.vendor === v.name && r.sig === sig(b)) ? '요청했어요' : '견적 요청하기'}</span></button></div>`).join('')}
        <div class="req-mini service-only">${requests.length ? `보낸 견적 요청 ${requests.length}건, 업체 답변을 기다리는 중이에요 <a href="#me">마이페이지에서 보기</a>` : '요청한 견적과 담은 부품은 마이페이지에 모여요'}</div></section></aside></div>`;
  }

  /* ───────── 이벤트 ───────── */
  document.addEventListener('click', e => {
    const t = e.target.closest('button, a'); if (!t) return;
    const d = t.dataset;
    if (d.swap) applySwaps(d.swap);
    else if (d.slot) { openCat = openCat === d.slot ? null : d.slot; renderSlots(); fillThumbs($('#slots')); }
    else if (d.pick) pick(...d.pick.split('|'));
    else if (d.pu) {
      const pu = state.purpose;
      if (d.pu === 'prio') { state.prio = d.v; save('mpc.prio', d.v); }
      else pu[d.pu] = d.pu === 'fps' ? +d.v : d.v;
      save('mpc.purpose', pu);
      if (screen === 'recommend') renderRec(); else refresh();
      fillThumbs();
    }
    else if (d.useRec) { setEditing(null); setBuild(renderRecResult.r.b, '추천 조합을 담았어요'); location.hash = d.useRec; }
    else if (d.saveRec !== undefined) openSave(renderRecResult.r.b);
    else if (d.saveDeck !== undefined) openSave();
    else if (d.openDeck || d.editDeck) {
      const dk = allDecks().find(x => x.id === (d.openDeck || d.editDeck)), own = myDecks.includes(dk);
      setEditing(own ? dk.id : null);
      setBuild(dk.b, own ? `'${dk.name}' 덱을 열었어요. 고친 뒤 덱에 저장을 누르세요` : `'${dk.name}' 덱을 열었어요`); location.hash = 'build';
    }
    else if (d.copyDeck) copyDeck(allDecks().find(x => x.id === d.copyDeck));
    else if (d.delDeck) { myDecks = myDecks.filter(x => x.id !== d.delDeck); save('mpc.decks', myDecks); if (editing === d.delDeck) setEditing(null); renderDecks(); fillThumbs(); toast('덱을 지웠어요'); }
    else if (d.deckTab) { deckTab = d.deckTab; renderDecks(); fillThumbs(); }
    else if (d.tag) $$('#deck-tag .chip').forEach(c => c.setAttribute('aria-checked', String(c === t)));
    else if (d.startShared !== undefined) { setEditing(null); setBuild(renderShared.d.b, '공유받은 덱으로 시작해요'); location.hash = 'build'; }
    else if (d.saveShared !== undefined) openSave(renderShared.d.b);
    else if (d.stopPreview !== undefined) { stopPreview(); rebuild3D(); }
    else if (d.cart || d.cartAll !== undefined || d.vendor) {
      if (mode === 'demo') return toast('시연이라 이동하지 않아요');
      if (d.vendor) {
        const v = VENDORS.find(x => x.name === d.vendor), b = { ...state.build };
        if (!requests.some(r => r.vendor === v.name && r.sig === sig(b))) requests = [{ id: 'r' + Date.now(), vendor: v.name, fee: v.fee, b, sig: sig(b), total: total(b), at: Date.now() }, ...requests];
        save('mpc.requests', requests); toast(`${v.name}에 견적을 요청했어요. 마이페이지에서 볼 수 있어요`);
      } else {
        const items = d.cart ? [d.cart] : $$('[data-cart]').map(x => x.dataset.cart);
        items.forEach(s => { const [cat, id, shop, price] = s.split('|'); if (!cart.some(x => x.id === id)) cart.push({ cat, id, shop, price: +price, done: false }); });
        save('mpc.cart', cart); toast(d.cart ? '살 부품 목록에 담았어요' : `부품 ${items.length}개를 살 부품 목록에 담았어요`);
      }
      renderBuy(); fillThumbs();
    }
    else if (d.setMode) { setMode(d.setMode); if (screen === 'me') renderMe(); toast(d.setMode === 'demo' ? '시연 화면으로 바꿨어요' : '서비스 화면으로 바꿨어요'); }
    else if (d.preset) { setEditing(null); setBuild(PRESETS[d.preset], '시연 조합을 열었어요'); location.hash = 'build'; }
    else if (d.cancelReq) { requests = requests.filter(r => r.id !== d.cancelReq); save('mpc.requests', requests); renderMe(); toast('견적 요청을 취소했어요'); }
    else if (d.uncart) { cart = cart.filter(x => x.id !== d.uncart); save('mpc.cart', cart); renderMe(); fillThumbs(); }
    else if (d.resetAll !== undefined) {
      if (!confirm('이 브라우저에 저장한 덱, 견적, 견적 요청, 살 부품 목록을 모두 지울까요?')) return;
      ['mpc.build', 'mpc.decks', 'mpc.requests', 'mpc.cart', 'mpc.editing', 'mpc.purpose', 'mpc.prio'].forEach(k => localStorage.removeItem(k));
      location.hash = 'home'; location.reload();
    }
    else if (t.id === 'btn-panel') { bs.panelClosed = !bs.panelClosed; syncPanelBtn(); }
    else if (t.id === 'btn-view') { if (bs.asm) aim(); }
    else if (t.id === 'btn-preview') runPreview();
    else if (t.id === 'menu-btn') { const o = $('#nav').classList.toggle('open'); t.setAttribute('aria-expanded', String(o)); }
  });
  document.addEventListener('input', e => {
    if (e.target.id === 'budget') {
      state.purpose.budget = +e.target.value; save('mpc.purpose', state.purpose);
      $('#budget-out').textContent = won(state.purpose.budget); e.target.setAttribute('aria-valuetext', won(state.purpose.budget));
      clearTimeout(renderRecResult.t); renderRecResult.t = setTimeout(renderRecResult, 120);
    }
  });
  document.addEventListener('change', e => {
    if (e.target.dataset.done) { const x = cart.find(c => c.id === e.target.dataset.done); x.done = e.target.checked; save('mpc.cart', cart); renderMe(); fillThumbs(); }
    if (e.target.id === 'demo-preset' && PRESETS[e.target.value]) { setEditing(null); setBuild(PRESETS[e.target.value], `'${PRESET_NAMES[e.target.value]}'을 열었어요`); location.hash = 'build'; }
    if (e.target.id === 'q-monitor') { state.purpose.monitor = e.target.checked; save('mpc.purpose', state.purpose); refresh(); }
  });
  // 끌어다 놓기: 카드 → 3D 케이스
  document.addEventListener('dragstart', e => {
    const c = e.target.closest?.('[data-drag]'); if (!c) return;
    e.dataTransfer.setData('text/plain', c.dataset.drag); e.dataTransfer.effectAllowed = 'copy'; c.classList.add('dragging');
  });
  document.addEventListener('dragend', e => e.target.closest?.('[data-drag]')?.classList.remove('dragging'));
  const drop = $('#build-drop');
  drop.addEventListener('dragover', e => { e.preventDefault(); e.dataTransfer.dropEffect = 'copy'; drop.classList.add('over'); });
  drop.addEventListener('dragleave', e => { if (!drop.contains(e.relatedTarget)) drop.classList.remove('over'); });
  drop.addEventListener('drop', e => {
    e.preventDefault(); drop.classList.remove('over');
    const [cat, id] = (e.dataTransfer.getData('text/plain') || '').split('|');
    if (P[cat]?.[id]) pick(cat, id);
  });

  $('#top-total').innerHTML = `${dot(statusOf(state.build))}내 견적 <b class="num">${won(total(state.build))}</b>`;
  route();
  document.body.dataset.ready = '1';
};
