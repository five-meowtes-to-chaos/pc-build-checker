import { readdirSync, readFileSync } from 'node:fs'
import { json, text } from 'node:stream/consumers'
import { setTimeout as wait } from 'node:timers/promises'
import { PRESETS, TEAM_DECKS } from '../src/demos.js'

// shortcut: npm run dev:mock에서만 가짜로 답한다. 덱과 시연 조합까지 서버로 옮겨 가고 시연 주소가 필요 없어지면 mocks/를 지운다.
const read = (name) => JSON.parse(readFileSync(new URL(`./${name}.json`, import.meta.url)))
const files = readdirSync(new URL('.', import.meta.url)).filter((name) => name.startsWith('build-'))
const samples = new Map(files.map((name) => [read(name.slice(0, -5)).code, name.slice(0, -5)]))
const builds = new Map() // 부품을 바꾼 견적

// 그래픽카드를 바꾸면 예상 성능이 올라가는 영상 편집 견적 (performance.fix)
const video = read('build-video')
const small = read('parts').find(({ partId }) => partId === 95)
builds.set('v2Gx6RpC4w', {
  ...video,
  code: 'v2Gx6RpC4w',
  variant: null,
  total: video.total - 732000,
  items: video.items.map((item) => (item.kind === 'GPU' ? { ...item, partId: 95, name: small.name, price: { ...item.price, amount: small.amount } } : item)),
  performance: {
    ...video.performance,
    level: 'OK',
    requirements: video.performance.requirements.map((each) => (each.name === 'VRAM' ? { ...each, actual: 8, ok: false } : each)),
    fix: { message: '메모리 12GB 이상인 RTX 50 그래픽카드로 바꾸면 예상 성능이 올라가요', priceDiff: 732000 },
  },
})

// 팀 덱과 시연 조합의 공유 사본. src/demos.js에 적은 순서대로 짝을 맞춘다. 부품을 덜 고른 조합(5)만 간섭 확인 전이다
const sharedSamples = ['build-basic', 'build-light-game', 'build-video', 'build-basic', 'build-fail', 'build-incomplete']
;[...TEAM_DECKS, ...PRESETS].forEach(({ code }, index) => {
  const build = read(sharedSamples[index])
  builds.set(code, {
    ...build,
    code,
    readOnly: true,
    siblingCode: null,
    otherBrand: null,
    shared: { date: '2026-12-24', total: build.total, checked: index !== 5 },
    purchase: { ...build.purchase, open: false, reason: 'SHARED' },
  })
})

const priceOf = (amount) => ({ amount, date: '2026-12-24', stale: false, trend: 'NORMAL', soldOut: false })

// 진짜 판정이 아니다. 338mm 그래픽카드와 그보다 짧은 케이스를 같이 고르면 불가가 되는 것만 흉내 낸다
function judge(items) {
  const pcCase = items.find(({ kind }) => kind === 'CASE')
  const limit = pcCase?.customSpec?.gpuMaxMm ?? { 47: 300 }[pcCase?.partId] ?? 400
  if (!pcCase || limit >= 338 || !items.some(({ partId }) => partId === 181)) return []
  const over = 338 - limit
  return [
    {
      check: 'GPU_LENGTH',
      verdict: 'FAIL',
      step: 'GPU',
      kinds: ['GPU', 'CASE'],
      actual: 338,
      limit,
      over,
      unit: 'mm',
      message: `그래픽카드가 케이스보다 ${over}mm 길어요`,
      fixes: [
        { kind: 'GPU', partId: 161, name: 'GAINWARD 지포스 RTX 5070 파이썬 III D7 12GB', priceDiff: -63000, verdictAfter: 'PASS' },
      ],
    },
  ]
}

function verdictOf(items) {
  if (items.length < 2) return null
  return judge(items).length > 0 ? 'FAIL' : 'PASS'
}

// 간섭 확인 (API 초안 3-5). 판정은 견적에 있는 것을 그대로 쓰고, 3D가 쓸 치수를 붙인다. dimensions.json에 없는 부품은 치수를 모르는 것으로 둔다
function check(build) {
  if (build.readOnly) return { status: 409, error: 'READ_ONLY' }
  if (build.purchase.reason === 'INCOMPLETE') return { status: 409, error: 'INCOMPLETE' }
  const { code, revision, verdict, issues } = build
  const dimensions = dimensionsOf(build)
  const isFail = verdict === 'FAIL'
  builds.set(code, { ...build, purchase: { ...build.purchase, open: !isFail, reason: isFail ? 'FAIL' : null } })
  const stopAt = issues.find((issue) => issue.verdict === 'FAIL')?.step ?? null
  return { code, revision, verdict, stopAt, issues: issues.map((issue) => ({ step: 'POWER_ON', ...issue })), dimensions }
}

// 간섭 확인을 누르기 전에도 3D를 그리려고 쓴다
function dimensionsOf(build) {
  const sizes = read('dimensions')
  return Object.fromEntries(
    build.items
      .filter(({ kind }) => !['CPU', 'STORAGE'].includes(kind))
      .map(({ kind, partId, customSpec, coolerType }) => [
        kind,
        { ...(kind === 'COOLER' && { type: coolerType ?? null }), ...(sizes[partId] ?? customSpec) },
      ]),
  )
}

// 간섭 확인을 마쳐 구매가 열린 견적. S7을 바로 보려고 쓴다
function checkedBuild() {
  const basic = read('build-basic')
  const items = basic.items.map((item) =>
    item.kind === 'PSU' ? { kind: 'PSU', partId: null, name: null, unknown: true, quantity: 1, owned: true, assumed: false, price: null } : item,
  )
  const message = '파워 용량을 몰라 확인하지 못했어요'
  return {
    ...basic,
    code: 'checked',
    items,
    total: basic.total - 80000,
    verdict: 'WARN',
    issues: [{ check: 'DATA_MISSING', verdict: 'WARN', message, fixes: [] }],
    purchase: { open: true, reason: null, missing: [], unchecked: [message] },
  }
}

function purchase({ items, total, verdict, issues }, route) {
  if (route === 'ASSEMBLY') return { route, partsTotal: total, fee: 5000, feeBasis: '조립 확정 건당 5,000원', check: { verdict, issues } }
  const malls = items
    .filter(({ price }) => price)
    .map(({ partId, price }) => ({
      partId,
      productUrl: 'https://www.danawa.com/',
      offers: [
        { mallName: '예시 쇼핑몰 A', amount: price.amount, shippingFee: 0 },
        { mallName: '예시 쇼핑몰 B', amount: price.amount + 3000, shippingFee: null },
      ],
    }))
  return { route, partsTotal: total, fee: Math.round(total * 0.03), feeBasis: '판매액의 3%', malls }
}

// 어떤 부품을 바꾸는지는 흉내 내지 않고, 용도마다 다른 질문을 준다. 답이 온 것은 다시 묻지 않는다
function questionsOf(purpose, owned) {
  const itemOf = (kind) => owned.find((item) => item.kind === kind)
  const missing = (kind, name) =>
    !itemOf(kind) && { code: 'NOT_IN_SCREENSHOT', kind, message: `${name} 스크린샷에 나오지 않아요. 알면 골라 주세요`, next: 'PICK_PART' }
  const gpu = itemOf('GPU')
  return {
    GAME: () => [missing('PSU', '파워는'), missing('CASE', '케이스는')],
    VIDEO: () => [
      missing('COOLER', '쿨러는'),
      !itemOf('RAM')?.customSpec?.ramType && { code: 'ASK_RAM_TYPE', kind: 'RAM', message: '램 종류를 골라 주세요', next: 'ASK_RAM_TYPE' },
    ],
    LOCAL_AI: () => [
      gpu?.assumed && !gpu.unknown && { code: 'PICK_PRODUCT', kind: 'GPU', message: '내 제품을 골라 주세요. 모르면 가장 긴 제품으로 확인해요', next: 'PICK_PRODUCT' },
      !itemOf('BOARD')?.customSpec?.formFactor && { code: 'ASK_BOARD_SIZE', kind: 'BOARD', message: '보드 크기를 골라 주세요', next: 'ASK_BOARD_SIZE' },
    ],
  }[purpose]().filter(Boolean)
}

// 보낸 부품으로 계산하지 않는다. 정해 둔 견적 중 하나를 고르고, 견적의 용도는 늘 게임이다
function upgrade({ purpose, budget, game, ownedItems }) {
  const hasGpu = ownedItems.some(({ kind }) => kind === 'GPU')
  if (hasGpu && game?.gameGroup === 'LIGHT') return read('recommendation-no-change')
  // 목록에 없는 CPU·그래픽카드는 성능 자료가 없다 (P11)
  if (ownedItems.some(({ kind, partId }) => (kind === 'CPU' || kind === 'GPU') && !partId)) return { result: 'NO_PERFORMANCE_DATA', options: [], minimumBudget: null }
  const questions = questionsOf(purpose, ownedItems)
  if (questions.length > 0) return { result: 'NEED_INFO', options: [], minimumBudget: null, questions }
  if (!hasGpu) return read('recommendation-upgrade-no-gpu')
  if (purpose === 'VIDEO') return read('recommendation-upgrade-cpu')
  return read(budget !== null && budget < 1400000 ? 'recommendation-upgrade-low-budget' : 'recommendation-upgrade-ok')
}

function recommend(request) {
  const { purpose, budget, game, ownedItems } = request
  if (ownedItems.length > 0) return upgrade(request)
  const only = purpose === 'VIDEO' ? 'build-video' : game?.gameGroup === 'LIGHT' && 'build-light-game'
  if (budget !== null && budget < 1100000) return read('recommendation-impossible')
  if (only) {
    const { code, total } = read(only)
    return { result: 'OK', options: [{ variant: 'ENOUGH', code, total, diffFromBudget: budget && total - budget, upgrade: null }], minimumBudget: null }
  }
  return read(budget !== null && budget < 2803000 ? 'recommendation-low-budget' : 'recommendation-ok')
}

function getBuild(code) {
  if (code === 'checked' && !builds.has(code)) return checkedBuild()
  return builds.get(code) ?? { ...read(samples.get(code) ?? 'build-basic'), code }
}

function putItems(build, kind, sent) {
  const parts = read('parts')
  const order = ['CPU', 'BOARD', 'RAM', 'STORAGE', 'PSU', 'COOLER', 'CASE', 'GPU']
  const added = sent.map((item) => {
    const part = parts.find(({ partId }) => partId === item.partId)
    return { partId: null, name: null, ...item, kind, ...(part && { name: part.name }), ...(kind === 'COOLER' && { coolerType: part?.coolerType ?? null }), price: part && !item.owned ? priceOf(part.amount) : null }
  })
  const items = [...build.items.filter((item) => item.kind !== kind), ...added]
  items.sort((a, b) => order.indexOf(a.kind) - order.indexOf(b.kind))
  const missing = order.filter((name) => !items.some((item) => item.kind === name))
  return {
    ...build,
    revision: build.revision + 1,
    items,
    total: items.reduce((sum, { price }) => sum + (price?.amount ?? 0), 0),
    issues: judge(items),
    verdict: verdictOf(items),
    explanation: null,
    otherBrand: null,
    // 바꾼 부품에는 전 부품과 견준 대체안이 맞지 않는다
    upgrade: build.upgrade && { ...build.upgrade, replace: build.upgrade.replace.map((part) => (part.kind === kind ? { ...part, alternatives: [] } : part)) },
    purchase: { open: false, reason: missing.length > 0 ? 'INCOMPLETE' : 'NOT_CHECKED', missing, unchecked: [] },
  }
}

// 공유와 "이 견적으로 시작하기"는 둘 다 사본을 만든다
function copy(code, extra) {
  const build = { ...getBuild(code), code: `c${Math.random().toString(36).slice(2, 11)}`, siblingCode: null, otherBrand: null, ...extra }
  builds.set(build.code, build)
  return build
}

// 지금 가격으로 끝나는 지어낸 1년. 마지막 나흘만 진짜로 모은 것처럼 준다
function pricesOf(partId) {
  const sold = [...samples.values()].flatMap((name) => read(name).items).find((item) => item.partId === partId && item.price)
  const now = sold?.price.amount ?? read('parts').find((part) => part.partId === partId)?.amount
  if (!now) return
  const points = Array.from({ length: 366 }, (_, day) => {
    const left = 365 - day
    const wave = 0.1 * Math.sin(left / 45 + partId) - 0.1 * Math.sin(partId) + 0.015 * Math.sin(Math.floor(left / 6) * 1.7)
    return {
      date: new Date(Date.UTC(2026, 11, 24 - left)).toISOString().slice(0, 10),
      amount: Math.round((now * (1 + wave)) / 100) * 100,
      demo: left > 3,
    }
  })
  return { partId, trend: 'NORMAL', points }
}

// 그림을 읽지 않는다. 올린 파일 이름으로 어떤 경우를 볼지 고른다
function readScreenshots(form) {
  const stop = (code, next, message, device = 'DESKTOP') => ({ device, parts: [], notices: [{ code, kind: null, message, next }] })
  const found = read('owned-parts')
  const replace = (...changed) => found.parts.map((part) => changed.find(({ kind }) => kind === part.kind) ?? part)
  switch (form.match(/filename="(laptop|blurry|limit|partial|integrated)/)?.[1]) {
    case 'laptop':
      return stop('LAPTOP', 'STOP', '노트북은 부품을 바꾸기 어려워 판정 대상이 아니에요', 'LAPTOP')
    case 'blurry':
      return stop('UNREADABLE', 'RETAKE', '스크린샷을 읽지 못했어요')
    case 'limit':
      return stop('AI_LIMIT', 'PICK_PART', '스크린샷을 읽지 못했어요')
    case 'partial':
      return {
        ...found,
        parts: replace(
          { kind: 'BOARD', readText: 'DM500T7A', match: 'NOT_IN_LIST', candidates: [] },
          { kind: 'GPU', readText: null, match: 'UNREADABLE', candidates: [] },
        ),
        notices: [
          { code: 'NOT_IN_LIST', kind: 'BOARD', message: '이 부품은 아직 판정할 수 없어요', next: 'ENTER_SPEC' },
          { code: 'UNREADABLE', kind: 'GPU', message: '스크린샷을 읽지 못했어요', next: 'RETAKE' },
        ],
      }
    case 'integrated':
      return { ...found, parts: replace({ kind: 'GPU', readText: 'AMD Radeon(TM) Graphics', match: 'INTEGRATED', candidates: [] }) }
    default:
      return found
  }
}

async function answer(method, url, req) {
  const [resource, code, action, kind] = url.pathname.slice(1).split('/')
  const route = `${method} ${[resource, code && ':code', action].filter(Boolean).join('/')}`
  if (code === 'none') return
  switch (route) {
    case 'POST recommendations': {
      const recommendation = recommend(await json(req))
      for (const { code: made } of recommendation.options) builds.delete(made)
      return recommendation
    }
    case 'POST builds': {
      const blank = { ...read('build-basic'), code: `pick${Date.now().toString(36)}`.slice(0, 12), revision: 0 }
      const build = putItems({ ...blank, variant: null, conditions: null, budget: null, performance: null, upgrade: null, items: [] }, 'CPU', [])
      builds.set(build.code, build)
      return build
    }
    case 'GET builds/:code':
      return getBuild(code)
    case 'PUT builds/:code/items':
      builds.set(code, putItems(getBuild(code), kind, (await json(req)).items))
      return getBuild(code)
    case 'GET builds/:code/dimensions':
      return dimensionsOf(getBuild(code))
    case 'POST builds/:code/check':
      return check(getBuild(code))
    case 'POST builds/:code/explanation':
      return code === 'k7Qm2XwP9a' ? read('explanation') : { revision: 1, body: '예시 설명이에요. 서버가 생기면 견적에 맞는 설명이 나와요.', factOk: true }
    case 'POST builds/:code/share':
      return {
        code: copy(code, {
          readOnly: true,
          shared: { date: '2026-12-24', total: getBuild(code).total, checked: [null, 'FAIL'].includes(getBuild(code).purchase.reason) },
          purchase: { ...getBuild(code).purchase, open: false, reason: 'SHARED' },
        }).code,
      }
    case 'POST builds/:code/copy': {
      const { purchase: before } = getBuild(code)
      const reason = before.missing.length > 0 ? 'INCOMPLETE' : 'NOT_CHECKED'
      return copy(code, { revision: 1, readOnly: false, shared: null, purchase: { ...before, open: false, reason, unchecked: [] } })
    }
    case 'POST builds/:code/purchases':
      return purchase(getBuild(code), (await json(req)).route)
    // 화면 주소에 ?sample을 붙이면 측정한 뒤의 모양을 예시 숫자로 본다. 진짜 결과는 서버의 accuracy/results.json에 있다
    case 'GET accuracy':
      return read(req.headers.referer?.includes('sample') ? 'accuracy-sample' : 'accuracy')
    case 'GET parts/:code/prices':
      return pricesOf(Number(code))
    case 'POST owned-parts/:code': {
      const form = await text(req)
      await wait(1000)
      return readScreenshots(form)
    }
    case 'GET parts': {
      const wanted = url.searchParams.get('kind')
      const others = url.searchParams.has('build')
        ? getBuild(url.searchParams.get('build')).items.filter((item) => item.kind !== wanted)
        : []
      const parts = read('parts').filter((part) => part.kind === wanted && (part.amount || url.searchParams.has('owned')))
      return {
        parts: parts
          .sort((a, b) => a.amount - b.amount)
          .map(({ amount, coolerType, ...part }) => ({ ...part, price: amount && priceOf(amount), verdictInBuild: verdictOf([...others, part]) })),
      }
    }
  }
}

export default {
  name: 'mock-api',
  apply: 'serve',
  configureServer(server) {
    server.middlewares.use('/api', async (req, res) => {
      const body = await answer(req.method, new URL(req.url, 'http://mock'), req)
      res.statusCode = body ? (body.status ?? 200) : 404
      res.setHeader('Content-Type', 'application/json')
      res.end(JSON.stringify(body ?? { error: 'NOT_FOUND' }))
    })
  },
}
