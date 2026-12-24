/* 맞춤PC 데이터와 판정 로직 (화면 없이 돌아가는 부분)
   index.html과 check-logic.mjs가 함께 쓴다. 일반 스크립트라 file://로 열어도 읽힌다.
   제품 이름은 실제 제조사 이름이지만 가격·치수는 모두 시연용 예시 값이다. */

/* ───────── 작은 도구 ───────── */
const esc = s => String(s).replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
const won = n => n.toLocaleString('ko-KR') + '원';
const man = d => d === 0 ? '추가 비용 없음' : (d > 0 ? '+' : '-') + Math.round(Math.abs(d) / 1000) / 10 + '만 원';
const manAbs = d => Math.round(Math.abs(d) / 1000) / 10 + '만 원';

// 받침에 따라 조사 고르기 (숫자·영문은 읽는 소리 기준)
function jong(word) {
  const w = String(word).trim().replace(/\)$/, '');
  if (/mm$/i.test(w)) return 0;            // 밀리미터
  const ch = w.slice(-1), code = ch.charCodeAt(0);
  if (code >= 0xAC00 && code <= 0xD7A3) { const j = (code - 0xAC00) % 28; return j === 0 ? 0 : j === 8 ? 'r' : 1; }
  if (/[0-9]/.test(ch)) return { 0: 1, 1: 'r', 2: 0, 3: 1, 4: 0, 5: 0, 6: 1, 7: 'r', 8: 'r', 9: 0 }[ch];
  if (/[lr]/i.test(ch)) return 'r';
  if (/[mn]/i.test(ch)) return 1;
  return 0;
}
const roP = w => { const j = jong(w); return j && j !== 'r' ? '으로' : '로'; };
const eul = w => w + (jong(w) ? '을' : '를');
const eun = w => w + (jong(w) ? '은' : '는');
const iga = w => w + (jong(w) ? '이' : '가');

/* ───────── 부품 목록 ───────── */
const CAT = { cpu: 'CPU', board: '메인보드', ram: '램', gpu: '그래픽카드', cooler: 'CPU 쿨러', case: '케이스', psu: '파워', ssd: '저장장치' };
const CAT_HINT = { cpu: '계산을 맡는 두뇌', board: '모든 부품을 잇는 판', ram: '작업 공간 크기', gpu: '게임·영상 성능', cooler: 'CPU 열 식히기', case: '부품이 들어갈 집', psu: '전기 공급', ssd: '파일 저장 공간' };
const ORDER = ['cpu', 'board', 'ram', 'gpu', 'cooler', 'case', 'psu', 'ssd'];

const P = {
  cpu: {
    r5_7600:    { maker: 'AMD', name: 'AMD Ryzen 5 7600', spec: '6코어, AM5', key: '6코어', socket: 'AM5', tdp: 65, game: 0.78, work: 0.6, price: 239000 },
    r7_9700x:   { maker: 'AMD', name: 'AMD Ryzen 7 9700X', spec: '8코어, AM5', key: '8코어', socket: 'AM5', tdp: 65, game: 0.92, work: 0.9, price: 419000 },
    r7_7800x3d: { maker: 'AMD', name: 'AMD Ryzen 7 7800X3D', spec: '8코어, 게임 특화, AM5', key: '8코어', socket: 'AM5', tdp: 120, game: 1.0, work: 0.85, price: 489000 },
    r9_9900x:   { maker: 'AMD', name: 'AMD Ryzen 9 9900X', spec: '12코어, AM5', key: '12코어', socket: 'AM5', tdp: 120, game: 0.95, work: 1.15, price: 569000 },
    i5_14600k:  { maker: 'Intel', name: 'Intel Core i5-14600K', spec: '14코어, LGA1700', key: 'LGA1700', socket: 'LGA1700', tdp: 125, game: 0.86, work: 0.8, price: 329000 },
    u7_265k:    { maker: 'Intel', name: 'Intel Core Ultra 7 265K', spec: '20코어, LGA1851', key: 'LGA1851', socket: 'LGA1851', tdp: 125, game: 0.9, work: 1.05, price: 479000 },
  },
  board: {
    asus_b650:  { maker: 'ASUS', name: 'ASUS B650 ATX', spec: 'ATX, AM5, DDR5', key: 'ATX', form: 'ATX', socket: 'AM5', mem: 'DDR5', w: 305, h: 244, slots: 4, price: 229000 },
    msi_b650m:  { maker: 'MSI', name: 'MSI B650M', spec: 'mATX, AM5, DDR5', key: 'mATX', form: 'mATX', socket: 'AM5', mem: 'DDR5', w: 244, h: 244, slots: 4, price: 179000 },
    gb_b650i:   { maker: 'GIGABYTE', name: 'GIGABYTE B650I', spec: 'Mini-ITX, AM5, DDR5', key: 'Mini-ITX', form: 'ITX', socket: 'AM5', mem: 'DDR5', w: 170, h: 170, slots: 2, price: 289000 },
    asrock_z790:{ maker: 'ASRock', name: 'ASRock Z790 ATX', spec: 'ATX, LGA1700, DDR5', key: 'LGA1700', form: 'ATX', socket: 'LGA1700', mem: 'DDR5', w: 305, h: 244, slots: 4, price: 259000 },
    msi_z890:   { maker: 'MSI', name: 'MSI Z890 ATX', spec: 'ATX, LGA1851, DDR5', key: 'LGA1851', form: 'ATX', socket: 'LGA1851', mem: 'DDR5', w: 305, h: 244, slots: 4, price: 349000 },
  },
  ram: {
    sam_16:  { maker: 'Samsung', name: 'Samsung DDR5 16GB', spec: '8GB×2, 일반형, 높이 31mm', key: '16GB', gen: 'DDR5', cap: 16, h: 31, model: 'ram_lp', price: 69000 },
    sk_32:   { maker: 'SK hynix', name: 'SK hynix DDR5 32GB', spec: '16GB×2, 일반형, 높이 31mm', key: '32GB', gen: 'DDR5', cap: 32, h: 31, model: 'ram_lp', price: 129000 },
    gs_32:   { maker: 'G.SKILL', name: 'G.SKILL DDR5 32GB RGB', spec: '16GB×2, 조명, 높이 44mm', key: '높이 44mm', gen: 'DDR5', cap: 32, h: 44, model: 'ram', price: 159000 },
    tg_32w:  { maker: 'TEAMGROUP', name: 'TEAMGROUP DDR5 32GB RGB 흰색', spec: '16GB×2, 조명, 높이 44mm', key: '흰색', gen: 'DDR5', cap: 32, h: 44, model: 'ram', white: true, price: 165000 },
    sk_64:   { maker: 'SK hynix', name: 'SK hynix DDR5 64GB', spec: '32GB×2, 일반형, 높이 31mm', key: '64GB', gen: 'DDR5', cap: 64, h: 31, model: 'ram_lp', price: 249000 },
    sam_d4:  { maker: 'Samsung', name: 'Samsung DDR4 32GB', spec: '16GB×2, DDR4, 높이 31mm', key: 'DDR4', gen: 'DDR4', cap: 32, h: 31, model: 'ram_lp', price: 89000 },
  },
  gpu: {
    gb_5060ti:   { maker: 'GIGABYTE', name: 'GIGABYTE RTX 5060 Ti 2팬', chip: 'RTX 5060 Ti', spec: '길이 250mm, 두께 40mm', key: '길이 250mm', len: 250, thick: 40, h: 120, power: 180, rec: 550, vram: 16, game: 0.62, work: 0.65, model: 'gpu2', quiet: 0.6, price: 619000 },
    zt_5070:     { maker: 'ZOTAC', name: 'ZOTAC RTX 5070 2팬 소형', chip: 'RTX 5070', spec: '길이 230mm, 두께 40mm', key: '길이 230mm', len: 230, thick: 40, h: 116, power: 250, rec: 650, vram: 12, game: 0.78, work: 0.8, model: 'gpu2', quiet: 0.4, price: 829000 },
    msi_5070:    { maker: 'MSI', name: 'MSI RTX 5070 3팬', chip: 'RTX 5070', spec: '길이 300mm, 두께 40mm', key: '길이 300mm', len: 300, thick: 40, h: 126, power: 250, rec: 650, vram: 12, game: 0.78, work: 0.8, model: 'gpu', quiet: 0.7, price: 849000 },
    pny_5070:    { maker: 'PNY', name: 'PNY RTX 5070 블로워', chip: 'RTX 5070', spec: '길이 268mm, 두께 38mm, 열을 뒤로 배출', key: '블로워', len: 268, thick: 38, h: 112, power: 250, rec: 650, vram: 12, game: 0.76, work: 0.8, model: 'gpu_blower', quiet: 0.2, price: 899000 },
    i3d_5070ti:  { maker: 'INNO3D', name: 'INNO3D RTX 5070 Ti 2팬', chip: 'RTX 5070 Ti', spec: '길이 286mm, 두께 50mm', key: '길이 286mm', len: 286, thick: 50, h: 120, power: 300, rec: 750, vram: 16, game: 1.0, work: 1.0, model: 'gpu2', quiet: 0.5, price: 1150000 },
    asus_5070ti: { maker: 'ASUS', name: 'ASUS RTX 5070 Ti 3팬', chip: 'RTX 5070 Ti', spec: '길이 332mm, 두께 50mm', key: '길이 332mm', len: 332, thick: 50, h: 126, power: 300, rec: 750, vram: 16, game: 1.0, work: 1.0, model: 'gpu', quiet: 0.8, price: 1190000 },
    gb_5070ti_w: { maker: 'GIGABYTE', name: 'GIGABYTE RTX 5070 Ti 3팬 흰색', chip: 'RTX 5070 Ti', spec: '길이 340mm, 두께 60mm', key: '길이 340mm', len: 340, thick: 60, h: 130, power: 300, rec: 750, vram: 16, game: 1.0, work: 1.0, model: 'gpu', white: true, quiet: 0.85, price: 1250000 },
    gw_5080:     { maker: 'Gainward', name: 'Gainward RTX 5080 3팬', chip: 'RTX 5080', spec: '길이 340mm, 두께 60mm', key: '길이 340mm', len: 340, thick: 60, h: 126, power: 360, rec: 850, vram: 16, game: 1.22, work: 1.2, model: 'gpu', quiet: 0.75, price: 1690000 },
  },
  cooler: {
    tr_single:   { maker: 'Thermalright', name: 'Thermalright 싱글타워 공랭', spec: '높이 155mm, 열 처리 180W', key: '높이 155mm', type: 'air', h: 155, depth: 75, ramClear: 40, tdp: 180, model: 'cooler_air', quiet: 0.5, price: 39000 },
    tr_single_w: { maker: 'Thermalright', name: 'Thermalright 싱글타워 공랭 흰색', spec: '높이 155mm, 열 처리 180W', key: '흰색', type: 'air', h: 155, depth: 75, ramClear: 40, tdp: 180, model: 'cooler_air', white: true, quiet: 0.5, price: 45000 },
    nt_top:      { maker: 'Noctua', name: 'Noctua 슬림 탑플로우 공랭', spec: '높이 115mm, 열 처리 150W', key: '높이 115mm', type: 'air', h: 115, depth: 120, ramClear: 45, tdp: 150, model: 'cooler_top', quiet: 0.8, price: 89000 },
    dc_dual:     { maker: 'DeepCool', name: 'DeepCool 듀얼타워 공랭', spec: '높이 168mm, 열 처리 250W', key: '높이 168mm', type: 'air', h: 168, depth: 110, ramClear: 42, tdp: 250, model: 'cooler_dual', quiet: 0.85, price: 69000 },
    ar_280:      { maker: 'ARCTIC', name: 'ARCTIC 280mm 수랭', spec: '앞쪽 280mm 라디에이터, 열 처리 280W', key: '280mm', type: 'aio', rad: 280, h: 45, depth: 70, tdp: 280, model: 'pump', quiet: 0.75, price: 149000 },
    nz_360w:     { maker: 'NZXT', name: 'NZXT 360mm 수랭 흰색', spec: '앞쪽 360mm 라디에이터, 열 처리 320W', key: '360mm', type: 'aio', rad: 360, h: 45, depth: 70, tdp: 320, model: 'pump', white: true, quiet: 0.9, price: 219000 },
  },
  case: {
    df_mesh:    { maker: 'darkFlash', name: 'darkFlash 메쉬 미들타워', color: '검정', form: '미들타워', spec: '그래픽카드 400mm, 쿨러 170mm, 파워 200mm', key: '그래픽카드 400mm', w: 230, d: 450, h: 480, gpuMax: 400, gpuMaxRad: 340, coolerMax: 170, psuMax: 200, thickMax: 75, boards: ['ATX', 'mATX', 'ITX'], fans: 7, radMax: 360, model: 'case', quiet: 0.5, price: 89000 },
    df_mesh_w:  { maker: 'darkFlash', name: 'darkFlash 메쉬 미들타워 흰색', color: '흰색', form: '미들타워', spec: '그래픽카드 400mm, 쿨러 170mm, 파워 200mm', key: '흰색', w: 230, d: 450, h: 480, gpuMax: 400, gpuMaxRad: 340, coolerMax: 170, psuMax: 200, thickMax: 75, boards: ['ATX', 'mATX', 'ITX'], fans: 7, radMax: 360, model: 'case', white: true, quiet: 0.5, price: 95000 },
    fd_mesh:    { maker: 'Fractal Design', name: 'Fractal Design 저소음 미들타워', color: '검정', form: '미들타워', spec: '그래픽카드 410mm, 쿨러 175mm, 흡음재', key: '저소음', w: 235, d: 470, h: 490, gpuMax: 410, gpuMaxRad: 350, coolerMax: 175, psuMax: 230, thickMax: 75, boards: ['ATX', 'mATX', 'ITX'], fans: 7, radMax: 360, model: 'case', quiet: 0.9, price: 139000 },
    ll_glass:   { maker: 'Lian Li', name: 'Lian Li 어항형 미들타워', color: '검정', form: '어항형', spec: '앞·옆 유리, 그래픽카드 410mm, 쿨러 167mm', key: '어항형', w: 285, d: 450, h: 470, gpuMax: 410, gpuMaxRad: 350, coolerMax: 167, psuMax: 220, thickMax: 80, boards: ['ATX', 'mATX', 'ITX'], fans: 10, radMax: 360, model: 'case_glass', quiet: 0.6, price: 149000 },
    ll_glass_w: { maker: 'Lian Li', name: 'Lian Li 어항형 미들타워 흰색', color: '흰색', form: '어항형', spec: '앞·옆 유리, 그래픽카드 410mm, 쿨러 167mm', key: '흰색', w: 285, d: 450, h: 470, gpuMax: 410, gpuMaxRad: 350, coolerMax: 167, psuMax: 220, thickMax: 80, boards: ['ATX', 'mATX', 'ITX'], fans: 10, radMax: 360, model: 'case_glass', white: true, quiet: 0.6, price: 155000 },
    at_itx:     { maker: 'Antec', name: 'Antec 미니 ITX', color: '검정', form: '미니 ITX', spec: '그래픽카드 322mm, 쿨러 135mm, 파워 150mm', key: '그래픽카드 322mm', w: 270, d: 355, h: 330, gpuMax: 322, gpuMaxRad: 290, coolerMax: 135, psuMax: 150, thickMax: 60, boards: ['ITX'], fans: 3, radMax: 240, model: 'case_itx', quiet: 0.4, price: 79000 },
    at_itx_w:   { maker: 'Antec', name: 'Antec 미니 ITX 흰색', color: '흰색', form: '미니 ITX', spec: '그래픽카드 322mm, 쿨러 135mm, 파워 150mm', key: '흰색', w: 270, d: 355, h: 330, gpuMax: 322, gpuMaxRad: 290, coolerMax: 135, psuMax: 150, thickMax: 60, boards: ['ITX'], fans: 3, radMax: 240, model: 'case_itx', white: true, quiet: 0.4, price: 85000 },
  },
  psu: {
    mc_650:   { maker: 'Micronics', name: 'Micronics 650W', spec: '80+ 브론즈, 길이 140mm', key: '650W', watt: 650, len: 140, price: 79000 },
    ss_750:   { maker: 'Seasonic', name: 'Seasonic 750W', spec: '80+ 골드, 길이 140mm', key: '750W', watt: 750, len: 140, price: 109000 },
    cs_750w:  { maker: 'Corsair', name: 'Corsair 750W 흰색', spec: '80+ 골드, 길이 140mm', key: '흰색', watt: 750, len: 140, white: true, price: 119000 },
    cs_850:   { maker: 'Corsair', name: 'Corsair 850W', spec: '80+ 골드, 길이 140mm', key: '850W', watt: 850, len: 140, price: 139000 },
    ss_1000:  { maker: 'Seasonic', name: 'Seasonic 1000W', spec: '80+ 골드, 길이 180mm', key: '길이 180mm', watt: 1000, len: 180, price: 189000 },
  },
  ssd: {
    wd_500:   { maker: 'WD', name: 'WD NVMe 500GB', spec: 'Gen4, M.2', key: '500GB', cap: 500, price: 69000 },
    sam_1t:   { maker: 'Samsung', name: 'Samsung NVMe 1TB', spec: 'Gen4, M.2', key: '1TB', cap: 1000, price: 109000 },
    sk_2t:    { maker: 'SK hynix', name: 'SK hynix NVMe 2TB', spec: 'Gen4, M.2', key: '2TB', cap: 2000, price: 189000 },
  },
};
// 3D 틀 이름 (부품마다 형태가 다르다)
const modelOf = (cat, id) => P[cat][id].model || { cpu: 'cpu', board: 'board', psu: 'psu', ssd: 'ssd' }[cat];
const MONITORS = { FHD: { name: 'LG 24형 FHD 165Hz 모니터', price: 189000 }, QHD: { name: 'Dell 27형 QHD 180Hz 모니터', price: 329000 }, '4K': { name: 'Samsung 27형 4K 144Hz 모니터', price: 589000 } };

const PRESETS = {
  pass:   { cpu: 'r7_7800x3d', board: 'asus_b650', ram: 'sk_32', gpu: 'asus_5070ti', cooler: 'tr_single', case: 'df_mesh', psu: 'ss_750', ssd: 'sam_1t' },
  cooler: { cpu: 'r7_7800x3d', board: 'gb_b650i',  ram: 'sk_32', gpu: 'msi_5070',    cooler: 'dc_dual',   case: 'at_itx',  psu: 'ss_750', ssd: 'sam_1t' },
  gpu:    { cpu: 'r7_7800x3d', board: 'asus_b650', ram: 'sk_32', gpu: 'gw_5080',     cooler: 'ar_280',    case: 'df_mesh', psu: 'cs_850', ssd: 'wd_500' },
  psu:    { cpu: 'r7_7800x3d', board: 'asus_b650', ram: 'sk_32', gpu: 'asus_5070ti', cooler: 'tr_single', case: 'df_mesh', psu: 'mc_650', ssd: 'sam_1t' },
  multi:  { cpu: 'r7_7800x3d', board: 'gb_b650i',  ram: 'sk_32', gpu: 'asus_5070ti', cooler: 'dc_dual',   case: 'at_itx',  psu: 'ss_750', ssd: 'sam_1t' },
};
const PRESET_NAMES = { pass: '모두 맞는 조합', cooler: '쿨러가 옆판에 걸림', gpu: '그래픽카드가 수랭에 빠듯', psu: '파워 부족' };

const BUNDLES = {
  fps:   { name: 'FPS 대전', games: ['카운터 스트라이크 2', '발로란트', '오버워치 2', '레인보우 식스 시즈'], cpu: 420, gpu: 380 },
  br:    { name: '배틀로얄', games: ['배틀그라운드', '에이펙스 레전드', '포트나이트', '콜 오브 듀티: 워존'], cpu: 210, gpu: 224 },
  mmo:   { name: 'MMORPG', games: ['로스트아크', '아이온 2', '검은사막', '파이널 판타지 XIV'], cpu: 150, gpu: 230 },
  aaa:   { name: '최신 대작', games: ['몬스터 헌터 와일즈', '엘든 링', '사이버펑크 2077', '호그와트 레거시'], cpu: 150, gpu: 130 },
  sim:   { name: '전략·시뮬레이션', games: ['문명 VII', '시티즈: 스카이라인 II', '발더스 게이트 3', '스타크래프트 II'], cpu: 110, gpu: 210 },
  light: { name: '가벼운 온라인 게임', games: ['롤', '피파', '메이플'], light: true },
};
const RES = { FHD: 1, QHD: 0.68, '4K': 0.38 };
const AI_TASKS = { chat: { name: '대화·요약', vram: 8 }, code: { name: '코딩 보조', vram: 12 }, adv: { name: '고급 대화·코딩', vram: 24 }, image: { name: '이미지 생성', vram: 12 } };
const OTHER = [
  { id: 'fps240', label: 'FPS 대전, QHD 240프레임', pu: { kind: 'game', bundle: 'fps', res: 'QHD', fps: 240, rt: false } },
  { id: 'aaa4k', label: '최신 대작, 4K 60프레임', pu: { kind: 'game', bundle: 'aaa', res: '4K', fps: 60, rt: false } },
  { id: 'aaart', label: '최신 대작, QHD 60프레임, 레이 트레이싱', pu: { kind: 'game', bundle: 'aaa', res: 'QHD', fps: 60, rt: true } },
  { id: 'v4k', label: '영상 편집, 4K 색보정', pu: { kind: 'video', vres: '4K', vwork: 'color' } },
  { id: 'aicode', label: '로컬 AI, 코딩 보조', pu: { kind: 'ai', aiMode: 'local', aiTask: 'code' } },
  { id: 'aiadv', label: '로컬 AI, 고급 대화·코딩', pu: { kind: 'ai', aiMode: 'local', aiTask: 'adv' } },
  { id: 'aiimg', label: '로컬 AI, 이미지 생성', pu: { kind: 'ai', aiMode: 'local', aiTask: 'image' } },
];

/* ───────── 상태 ───────── */
const state = {
  purpose: { kind: 'game', bundle: 'br', res: 'QHD', fps: 144, rt: false, vres: '4K', vwork: 'color', aiMode: 'local', aiTask: 'code', budget: 2500000, monitor: false },
  build: { ...PRESETS.pass },
  preset: 'pass',
  checked: null,      // 안 맞는 곳 없이 조립 미리보기를 마친 견적의 서명
  other: 'aaa4k',
  videoDelta: 0,
  shared: null,
  open: null,
  caseFilter: { color: 'all', form: 'all' },
  prio: 'value',      // 맞춤 추천 기준
};
const sig = b => ORDER.map(c => b[c]).join('|');
const total = (b, pu = state.purpose) => ORDER.reduce((s, c) => s + P[c][b[c]].price, 0) + (pu.monitor ? monitorFor(pu).price : 0);
function monitorFor(pu) {
  if (pu.kind === 'game' && !BUNDLES[pu.bundle].light) return MONITORS[pu.res];
  return MONITORS[pu.kind === 'video' && pu.vres === '4K' ? '4K' : 'QHD'];
}

/* ───────── 치수 배치: 3D 장면과 판정이 같은 숫자를 쓴다 (단위 mm) ───────── */
// 좌표: x = 보드에서 옆판 쪽(+), y = 위, z = 앞(+)/뒤(-). 케이스 바닥 가운데가 원점.
function geom(b) {
  const c = P.case[b.case], bd = P.board[b.board];
  const t = 4, W = c.w, D = c.d, H = c.h;
  const panelIn = W / 2 - t;                 // 옆판 안쪽 면
  const bs = panelIn - c.coolerMax;          // 보드 표면: 허용 쿨러 높이만큼 옆판에서 떨어짐
  const bh = bd.w, bw = bd.h;                // 보드 세로(높이)와 가로(깊이). ATX 305 x 244
  const ky = bh / 305, kz = bw / 244;
  const top = H - 16, bcy = top - bh / 2, bcz = -D / 2 + 14 + bw / 2;
  const sock = { y: bcy + 80 * ky, z: bcz - 30 * kz };
  const ramY = Math.min(bcy + 60 * ky, top - 133 / 2 - 4);
  const ramZ = i => bcz + 35 * kz + 8 * i;
  const slotY = bcy - 25 * ky;
  return { c, bd, t, W, D, H, panelIn, bs, bh, bw, top, bcy, bcz, sock, ramY, ramZ, slotY, rearIn: -D / 2 + t, frontIn: D / 2 - t };
}

/* ───────── 판정: 맞음 / 빠듯함(여유 5mm 미만) / 안 맞음 ───────── */
const RANK = { pass: 0, warn: 1, fail: 2 };
const STW = { pass: '맞음', warn: '빠듯함', fail: '안 맞음' };
function evaluate(b, withFix = true) {
  const cpu = P.cpu[b.cpu], bd = P.board[b.board], ram = P.ram[b.ram], gpu = P.gpu[b.gpu],
        co = P.cooler[b.cooler], c = P.case[b.case], psu = P.psu[b.psu], ssd = P.ssd[b.ssd];
  const g = geom(b), items = [];
  const add = (key, label, row, status, detail, cats, extra = {}) => items.push({ key, label, row, status, detail, cats, ...extra });
  const fit = (v, max) => { const m = max - v; return { m, status: m < 0 ? 'fail' : m < 5 ? 'warn' : 'pass' }; };

  add('socket', 'CPU 소켓', 'cpu', cpu.socket === bd.socket ? 'pass' : 'fail',
    cpu.socket === bd.socket ? `${cpu.socket} 소켓이 맞아요` : `CPU는 ${cpu.socket}, 메인보드는 ${bd.socket}예요`, ['board', 'cpu']);
  add('mem', '램 규격', 'ram', bd.mem === ram.gen ? 'pass' : 'fail',
    bd.mem === ram.gen ? `${ram.gen}가 맞아요` : `메인보드는 ${bd.mem}, 램은 ${ram.gen}예요`, ['ram', 'board']);
  const formOk = c.boards.includes(bd.form);
  add('form', '메인보드 크기', 'board', formOk ? 'pass' : 'fail',
    formOk ? `${bd.key} 보드가 ${c.form} 케이스에 들어가요` : `${c.form} 케이스에 ${bd.key} 보드가 안 들어가요`, ['board', 'case']);

  const draw = cpu.tdp + gpu.power + 80;
  let ps = 'pass', pd = `예상 ${draw}W, 파워 ${psu.watt}W, 권장 ${gpu.rec}W`;
  if (psu.watt < gpu.rec) { ps = 'fail'; pd = `그래픽카드 권장 ${gpu.rec}W, 지금 ${psu.watt}W`; }
  else if (draw / psu.watt > 0.8) { ps = 'warn'; pd = `예상 ${draw}W, 파워 용량의 ${Math.round(draw / psu.watt * 100)}%`; }
  add('power', '전력', 'psu', ps, pd, ['psu'], { draw, watt: psu.watt, rec: gpu.rec });

  const th = co.tdp >= cpu.tdp * 1.2 ? 'pass' : co.tdp >= cpu.tdp ? 'warn' : 'fail';
  add('thermal', '열 처리', 'cooler', th, `쿨러 ${co.tdp}W, CPU 발열 ${cpu.tdp}W`, ['cooler']);

  const rad = co.type === 'aio' && c.radMax >= co.rad;
  const allowed = co.type === 'aio' ? c.gpuMaxRad : c.gpuMax;
  const gl = fit(gpu.len, allowed);
  add('gpuLen', '그래픽카드 길이', 'gpu', gl.status, gl.m < 0 ? `${gpu.len}mm, 케이스는 ${allowed}mm까지` : `${gpu.len}mm, 케이스는 ${allowed}mm까지, 여유 ${gl.m}mm`,
    ['case', 'gpu', 'cooler'], { v: gpu.len, max: allowed, over: -gl.m, margin: gl.m });
  const tk = fit(gpu.thick, c.thickMax);
  add('gpuThick', '그래픽카드 두께', 'gpu', tk.status, tk.m < 0 ? `${gpu.thick}mm, 케이스는 ${c.thickMax}mm까지` : `${gpu.thick}mm, 케이스는 ${c.thickMax}mm까지`,
    ['gpu', 'case'], { over: -tk.m });
  const cable = Math.round(g.panelIn - (g.bs + 3 + gpu.h));
  add('gpuCable', '전원선 꽂을 공간', 'gpu', cable < 35 ? 'warn' : 'pass',
    cable < 35 ? `옆판까지 ${cable}mm라 전원선이 빠듯해요` : `옆판까지 ${cable}mm`, ['case', 'gpu'], { margin: cable });

  const ch = fit(co.h, c.coolerMax);
  add('coolerH', '쿨러 높이', 'cooler', ch.status, ch.m < 0 ? `${co.h}mm, 케이스는 ${c.coolerMax}mm까지` : `${co.h}mm, 케이스는 ${c.coolerMax}mm까지, 여유 ${ch.m}mm`,
    ['cooler', 'case'], { v: co.h, max: c.coolerMax, over: -ch.m, margin: ch.m });

  const idx = bd.slots === 4 ? [1, 3] : [0, 1];
  const planHit = co.type === 'air' && idx.some(i => Math.abs(g.ramZ(i) - g.sock.z) < co.depth / 2 + 3.5);
  const under = co.ramClear ?? 40;
  const cr = !planHit ? 'pass' : ram.h <= under - 5 ? 'pass' : ram.h <= under ? 'warn' : 'fail';
  add('coolerRam', '쿨러 밑 램 높이', 'ram', cr, planHit ? `램 ${ram.h}mm, 쿨러 밑 공간 ${under}mm` : '쿨러와 램이 겹치지 않아요', ['ram', 'cooler']);

  const pl = fit(psu.len, c.psuMax);
  add('psuLen', '파워 길이', 'psu', pl.status, pl.m < 0 ? `${psu.len}mm, 케이스는 ${c.psuMax}mm까지` : `${psu.len}mm, 케이스는 ${c.psuMax}mm까지`,
    ['psu', 'case'], { v: psu.len, max: c.psuMax, over: -pl.m, margin: pl.m });

  let rs = 'pass', rd = '수랭이 아니라 앞쪽 공간을 그대로 써요';
  if (co.type === 'aio' && !rad) { rs = 'fail'; rd = c.radMax ? `이 케이스는 ${c.radMax}mm 라디에이터까지만 달려요` : '이 케이스는 수랭 라디에이터를 달 수 없어요'; }
  else if (rad) { rs = gl.status === 'pass' ? 'pass' : 'warn'; rd = `라디에이터 때문에 그래픽카드 공간이 ${c.gpuMax}mm → ${c.gpuMaxRad}mm`; }
  add('radFront', '수랭 라디에이터 자리', 'cooler', rs, rd, ['cooler', 'case', 'gpu']);

  const left = c.fans - 1 - (rad ? co.rad / 120 | 0 : 0);
  add('fans', '팬 추가 자리', 'case', left > 0 ? 'pass' : 'warn', `${Math.max(left, 0)}자리 남아요`, ['case']);

  let bl = 'pass', bdt = '부품끼리 급이 맞아요', bc = ['ssd'];
  if (gpu.game >= 1.2 && ssd.cap < 1000) { bl = 'warn'; bdt = '상위 그래픽카드에 저장 공간이 작아요'; bc = ['ssd']; }
  else if (gpu.game >= 1.2 && cpu.game < 0.8) { bl = 'warn'; bdt = 'CPU가 그래픽카드를 못 따라가요'; bc = ['cpu']; }
  else if (gpu.game >= 1.0 && ram.cap < 32) { bl = 'warn'; bdt = '그래픽카드에 비해 램이 작아요'; bc = ['ram']; }
  add('balance', '부품 급 맞추기', bc[0], bl, bdt, bc);

  if (withFix) items.forEach(it => { if (it.status !== 'pass') it.fix = findFix(b, it); });
  return items;
}
const count = items => items.reduce((a, i) => (a[i.status]++, a), { pass: 0, warn: 0, fail: 0 });
const worst = list => list.reduce((w, i) => RANK[i.status] > RANK[w] ? i.status : w, 'pass');

// 부품 하나만 바꿔서 이 항목을 해결하는 가장 싼 후보
function findFix(b, item) {
  const base = count(evaluate(b, false));
  for (const cat of item.cats) {
    let best = null;
    for (const [id, p] of Object.entries(P[cat])) {
      if (id === b[cat] || p.custom) continue;
      const b2 = { ...b, [cat]: id }, it2 = evaluate(b2, false), s = count(it2);
      if (it2.find(x => x.key === item.key).status !== 'pass') continue;
      if (item.status === 'fail' ? s.fail >= base.fail : (s.fail > base.fail || s.fail + s.warn >= base.fail + base.warn)) continue;
      const diff = p.price - P[cat][b[cat]].price;
      if (!best || diff < best.diff) best = { swaps: [[cat, id]], diff, p, cat };
    }
    if (best) { const nm = best.p.name.includes(best.p.key) ? best.p.name : `${best.p.name}(${best.p.key})`; return { ...best, text: `${eul(CAT[best.cat])} ${nm}${roP(nm)} 바꾸면 해결, ${man(best.diff)}` }; }
  }
  return null;
}

/* ───────── 성능 (쾌적 / 가능 / 버거움) ───────── */
const verdictOf = r => r >= 1 ? '쾌적' : r >= 0.75 ? '가능' : '버거움';
const VCLS = { '쾌적': 'pass', '가능': 'warn', '버거움': 'fail' };
function perf(b, pu = state.purpose) {
  const cpu = P.cpu[b.cpu], gpu = P.gpu[b.gpu], ram = P.ram[b.ram];
  if (pu.kind === 'game') {
    const bu = BUNDLES[pu.bundle];
    if (bu.light) return { kind: 'game', light: true, verdict: '쾌적', pct: 1, title: bu.name };
    const cpuF = Math.round(bu.cpu * cpu.game);
    const gpuF = Math.round(bu.gpu * gpu.game * RES[pu.res] * (pu.rt ? 0.62 : 1));
    const avg = Math.min(cpuF, gpuF);
    return { kind: 'game', cpuF, gpuF, avg, target: pu.fps, pct: avg / pu.fps, verdict: verdictOf(avg / pu.fps), bottleneck: gpuF <= cpuF ? 'gpu' : 'cpu',
      title: `${bu.name}, ${pu.res} ${pu.fps}프레임${pu.rt ? ', 레이 트레이싱 켬' : ''}` };
  }
  if (pu.kind === 'video') {
    const need = { 'FHD-cut': 0.5, 'FHD-color': 0.7, '4K-cut': 0.8, '4K-color': 1.0 }[pu.vres + '-' + pu.vwork];
    const score = cpu.work * 0.6 + gpu.work * 0.4 + (ram.cap >= 64 ? 0.08 : 0);
    const label = `${pu.vres} ${pu.vwork === 'cut' ? '컷 편집' : '색보정'}`;
    return { kind: 'video', score, need, pct: score / need, verdict: verdictOf(score / need), label, title: `영상 편집, ${label}` };
  }
  if (pu.aiMode === 'service') return { kind: 'ai', service: true, verdict: null, pct: 1, title: '서비스형 AI 사용' };
  const T = AI_TASKS[pu.aiTask];
  return { kind: 'ai', vram: gpu.vram, need: T.vram, pct: gpu.vram / (T.vram * 1.25), label: T.name,
    verdict: gpu.vram >= T.vram * 1.25 ? '쾌적' : gpu.vram >= T.vram ? '가능' : '버거움', title: `로컬 AI, ${T.name}` };
}
const psuFor = rec => Object.entries(P.psu).filter(([, q]) => q.watt >= rec).sort((a, z) => a[1].price - z[1].price)[0][0];
// 쾌적까지 올리는 가장 싼 업그레이드 (그래픽카드를 올리면 파워도 함께)
function upgradeFor(b, pu) {
  let best = null;
  const baseFail = count(evaluate(b, false)).fail;
  for (const cat of ['gpu', 'cpu', 'ram']) for (const [id, p] of Object.entries(P[cat])) {
    if (id === b[cat]) continue;
    const swaps = [[cat, id]];
    const b2 = { ...b, [cat]: id };
    if (cat === 'cpu' && P.board[b2.board].socket !== p.socket) continue;
    if (cat === 'gpu' && P.psu[b2.psu].watt < p.rec) { b2.psu = psuFor(p.rec); swaps.push(['psu', b2.psu]); }
    if (count(evaluate(b2, false)).fail > baseFail) continue;
    if (perf(b2, pu).verdict !== '쾌적') continue;
    const diff = total(b2, pu) - total(b, pu);
    if (!best || diff < best.diff) best = { swaps, diff };
  }
  if (!best) return null;
  const names = best.swaps.map(([c, id]) => `${eul(CAT[c])} ${P[c][id].name}${roP(P[c][id].name)}`).join(', ');
  return { ...best, text: `${names} 바꾸면 쾌적, ${man(best.diff)}` };
}

/* ───────── 견적 고르기 ───────── */
function cheapestCase(b, pick = () => true) {
  let best = null;
  for (const [id, c] of Object.entries(P.case)) {
    if (c.custom || !pick(c)) continue;
    if (evaluate({ ...b, case: id }, false).some(i => i.status === 'fail')) continue;
    if (!best || c.price < P.case[best].price) best = id;
  }
  return best;
}
const boardFor = (socket, form) => Object.entries(P.board).filter(([, x]) => x.socket === socket && (!form || x.form === form)).sort((a, z) => a[1].price - z[1].price)[0]?.[0];

/* 맞춤 추천: 용도·예산과 고른 기준(가성비 / 성능 / 조용함 / 작은 크기 / 흰색)으로 조합을 만든다 */
const PRIOS = {
  value: { name: '가성비', desc: '목표 성능을 가장 싸게', why: '같은 목표를 가장 싸게 맞췄어요' },
  perf:  { name: '성능 우선', desc: '예산 안에서 가장 빠르게', why: '예산 안에서 성능이 가장 높은 조합이에요' },
  quiet: { name: '조용하게', desc: '큰 쿨러, 저소음 케이스', why: '큰 쿨러와 저소음 케이스로 소음을 줄였어요' },
  small: { name: '작게', desc: '책상 위에 두는 미니 ITX', why: '미니 ITX 케이스로 책상 위에 둘 수 있어요' },
};
function candidates(pu, prio = 'value') {
  const out = [];
  const needRam = pu.kind === 'ai' && pu.aiTask === 'adv' ? 64 : pu.kind === 'video' ? 64 : 32;
  for (const cpu of Object.keys(P.cpu)) for (const gpu of Object.keys(P.gpu)) {
    const C = P.cpu[cpu], G = P.gpu[gpu];
    if (prio === 'small' && C.socket !== 'AM5') continue;
    const form = prio === 'small' ? 'ITX' : null;
    const board = boardFor(C.socket, form) || boardFor(C.socket);
    if (!board) continue;
    const ram = needRam >= 64 ? 'sk_64' : 'sk_32';
    let cooler;
    if (prio === 'small') cooler = 'nt_top';
    else if (prio === 'quiet') cooler = C.tdp > 150 ? 'ar_280' : 'dc_dual';
    else if (prio === 'perf') cooler = C.tdp >= 120 ? 'dc_dual' : 'tr_single';
    else cooler = 'tr_single';
    const psu = psuFor(G.rec);
    const b = { cpu, board, ram, gpu, cooler, case: 'df_mesh', psu, ssd: pu.kind === 'video' ? 'sk_2t' : 'sam_1t' };
    const pickCase = prio === 'small' ? c => c.form === '미니 ITX' : prio === 'quiet' ? c => c.quiet >= 0.9 : () => true;
    b.case = cheapestCase(b, pickCase) || cheapestCase(b);
    if (!b.case) continue;
    if (evaluate(b, false).some(i => i.status === 'fail')) continue;
    out.push({ b, total: total(b, pu), pf: perf(b, pu) });
  }
  return out;
}
const meets = pf => pf.verdict === '쾌적' || pf.service;
function scoreOf(x, pu, prio) {
  const over = Math.max(0, x.total - pu.budget) / pu.budget;
  const p = Math.min(x.pf.pct, 1.3);
  let s = Math.min(p, 1) * 100 - over * 240;
  if (prio === 'value') s -= x.total / pu.budget * 18;
  if (prio === 'perf') s += p * 40 + (P.cpu[x.b.cpu].game + P.gpu[x.b.gpu].game) * 15 - x.total / pu.budget * 4;
  if (prio === 'quiet') s += (P.cooler[x.b.cooler].quiet + P.case[x.b.case].quiet + P.gpu[x.b.gpu].quiet) * 10 - x.total / pu.budget * 8;
  if (prio === 'small') s -= x.total / pu.budget * 12;
  return s;
}
function tailor(pu = state.purpose, prio = state.prio) {
  const all = candidates(pu, prio);
  if (!all.length) return null;
  return all.map(x => ({ ...x, score: scoreOf(x, pu, prio) })).sort((a, z) => z.score - a.score)[0];
}
function recommend() { return (tailor(state.purpose, 'value') || { b: { ...PRESETS.pass } }).b; }
function bestWithin(all, budget) {
  return all.filter(x => x.total <= budget).sort((a, z) => Math.min(z.pf.pct, 1) - Math.min(a.pf.pct, 1) || a.total - z.total)[0];
}

/* ───────── 덱: 이름 붙인 부품 조합. 링크 하나로 공유한다 ───────── */
const DECK_TAGS = ['게임용', '작업용', 'AI용', '사무용', '꾸미기'];
const DECK_SEEDS = [
  { id: 'seed-bg', name: '배그 QHD 144 게임용', tag: '게임용', b: { ...PRESETS.pass } },
  { id: 'seed-4k', name: '4K 영상 편집 작업용', tag: '작업용', b: { cpu: 'r9_9900x', board: 'asus_b650', ram: 'sk_64', gpu: 'asus_5070ti', cooler: 'ar_280', case: 'fd_mesh', psu: 'cs_850', ssd: 'sk_2t' } },
  { id: 'seed-ai', name: '로컬 AI 입문', tag: 'AI용', b: { cpu: 'r7_9700x', board: 'asus_b650', ram: 'sk_64', gpu: 'gb_5060ti', cooler: 'tr_single', case: 'df_mesh', psu: 'ss_750', ssd: 'sam_1t' } },
  { id: 'seed-white', name: '작고 하얀 ITX', tag: '꾸미기', b: { cpu: 'r7_9700x', board: 'gb_b650i', ram: 'tg_32w', gpu: 'zt_5070', cooler: 'nt_top', case: 'at_itx_w', psu: 'cs_750w', ssd: 'sam_1t' } },
];
const validBuild = b => b && ORDER.every(c => P[c][b[c]]);
function encodeDeck(d) {
  const json = JSON.stringify({ n: d.name, t: d.tag, b: ORDER.map(c => d.b[c]).join('|') });
  return btoa(unescape(encodeURIComponent(json))).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}
function decodeDeck(code) {
  try {
    const j = JSON.parse(decodeURIComponent(escape(atob(code.replace(/-/g, '+').replace(/_/g, '/')))));
    const ids = j.b.split('|'), b = Object.fromEntries(ORDER.map((c, i) => [c, ids[i]]));
    return validBuild(b) ? { name: String(j.n || '공유받은 조합').slice(0, 40), tag: DECK_TAGS.includes(j.t) ? j.t : '게임용', b } : null;
  } catch { return null; }
}
