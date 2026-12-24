// 판정 계산 점검: `node check-logic.mjs`
// app/core.js(화면 없는 판정 코드)를 그대로 읽어 시연 조합 결과가 맞는지 본다.
import { readFileSync } from 'node:fs';
import vm from 'node:vm';
import assert from 'node:assert/strict';

const code = readFileSync(new URL('./app/core.js', import.meta.url), 'utf8');
const ctx = vm.createContext({ btoa, atob, escape, unescape, encodeURIComponent, decodeURIComponent });
vm.runInContext(code + '\nthis.L = { P, PRESETS, ORDER, evaluate, perf, recommend, tailor, count, total, state, findFix, encodeDeck, decodeDeck, DECK_SEEDS, PRIOS, modelOf };', ctx);
const L = ctx.L;

const fails = b => L.evaluate(b).filter(i => i.status === 'fail');
const keys = b => fails(b).map(i => i.key).sort().join(',');

// 시연 조합: 걸리는 곳이 기획대로인지
assert.equal(keys(L.PRESETS.pass), '');
assert.equal(keys(L.PRESETS.cooler), 'coolerH');
assert.equal(keys(L.PRESETS.gpu), '');                       // 340mm vs 340mm: 여유 0 → 빠듯함
assert.equal(L.evaluate(L.PRESETS.gpu).find(i => i.key === 'gpuLen').status, 'warn');
assert.equal(keys(L.PRESETS.psu), 'power');
assert.equal(keys(L.PRESETS.multi), 'coolerH,gpuLen');
// 안 맞음·빠듯함마다 고칠 부품이 있어야 한다
for (const [n, b] of Object.entries(L.PRESETS)) for (const it of L.evaluate(b)) if (it.status !== 'pass') assert.ok(it.fix, `${n}/${it.key} 고칠 부품 없음`);

// 모든 부품에 3D 틀이 있다
for (const cat of L.ORDER) for (const id of Object.keys(L.P[cat])) assert.ok(L.modelOf(cat, id), `${cat}/${id} 3D 틀 없음`);

// 맞춤 추천: 기준마다 안 맞는 곳 없는 조합을 낸다
for (const prio of Object.keys(L.PRIOS)) {
  const r = L.tailor(L.state.purpose, prio);
  assert.ok(r, `${prio} 추천 없음`);
  assert.equal(fails(r.b).length, 0, `${prio} 추천에 안 맞는 곳`);
  if (prio === 'small') assert.equal(L.P.case[r.b.case].form, '미니 ITX');
  console.log(`추천 ${L.PRIOS[prio].name.padEnd(5)} ${r.total.toLocaleString()}원  ${r.pf.verdict} ${r.pf.avg ?? ''}  ${L.P.gpu[r.b.gpu].name} / ${L.P.case[r.b.case].name}`);
}

// 덱 링크: 넣은 그대로 돌아온다
for (const d of L.DECK_SEEDS) {
  const back = L.decodeDeck(L.encodeDeck(d));
  assert.deepEqual({ ...back.b }, { ...d.b }); assert.equal(back.name, d.name);
  assert.equal(fails(d.b).length, 0, `${d.name}에 안 맞는 곳`);
}
assert.equal(L.decodeDeck('망가진코드'), null);

for (const [n, b] of Object.entries(L.PRESETS)) {
  const it = L.evaluate(b), c = L.count(it);
  console.log(`${n.padEnd(7)} 안 맞음 ${c.fail} 빠듯함 ${c.warn}  ${it.filter(i => i.status !== 'pass').map(i => `${i.label}: ${i.fix.text}`).join(' / ')}`);
}
console.log(`추천 견적 ${L.total(L.recommend()).toLocaleString()}원, 성능 ${L.perf(L.recommend()).verdict}`);
console.log('모든 점검 통과');
