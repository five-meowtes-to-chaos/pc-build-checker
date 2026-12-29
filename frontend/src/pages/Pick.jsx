import { useEffect, useRef, useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { Thumb } from '../Demo.jsx'
import { SaveDeck } from '../decks.jsx'
import Stage3D from '../Stage3D.jsx'
import { Credits, Rulers } from './Check.jsx'
import './Check.css'
import { Issues, KINDS, MissingParts, Pill, PriceNotes, won } from '../parts.jsx'
import { request } from '../request.js'
import './Build.css'
import './Pick.css'

const FRONTS = { MESH: '앞면 메시', SOLID: '앞면 막힘', GLASS: '앞면 유리' }
// 05 P23
const CASE_SIZES = [
  ['gpuMaxMm', '그래픽카드 최대 길이', 100, 600],
  ['coolerMaxMm', '쿨러 최대 높이', 30, 300],
  ['psuMaxMm', '파워 최대 길이', 100, 400],
]

export function CustomCase({ hasLiquidCooler, disabled, onPick }) {
  const [errors, setErrors] = useState({})

  function submit(event) {
    event.preventDefault()
    const form = new FormData(event.target)
    const found = {}
    const customSpec = { maxBoard: form.get('maxBoard') }
    for (const [name, , min, max] of CASE_SIZES) {
      const value = Number(form.get(name))
      if (!form.get(name)) found[name] = '숫자를 넣어 주세요'
      else if (value < min || value > max) found[name] = `mm로 넣어 주세요 (${min}~${max})`
      customSpec[name] = value
    }
    setErrors(found)
    const [firstError] = Object.keys(found)
    if (firstError) return event.target.elements[firstError].focus()
    if (hasLiquidCooler) customSpec.radTopFans = form.get('radTopFans') ? Number(form.get('radTopFans')) : null
    onPick({ customName: '내 케이스', customSpec, quantity: 1, owned: true })
  }

  return (
    <details className="pick-custom">
      <summary>목록에 없는 케이스예요</summary>
      <form noValidate onSubmit={submit}>
        <label>
          들어가는 가장 큰 보드
          <select name="maxBoard">
            <option>ATX</option>
            <option>M-ATX</option>
          </select>
        </label>
        {CASE_SIZES.map(([name, label]) => (
          <label key={name}>
            {label} (mm)
            <input name={name} type="number" inputMode="decimal" step="any" aria-invalid={Boolean(errors[name])} />
            {errors[name] && <span className="pick-error">{errors[name]}</span>}
          </label>
        ))}
        {hasLiquidCooler && (
          <label>
            윗면에 들어가는 라디에이터
            <select name="radTopFans">
              <option value="">모름</option>
              <option value="0">안 들어가요</option>
              <option value="2">240mm까지</option>
              <option value="3">360mm까지</option>
            </select>
          </label>
        )}
        <button type="submit" className="button" disabled={disabled}>
          이 케이스로 고르기
        </button>
      </form>
    </details>
  )
}

function PartList({ kind, build, disabled, onPick }) {
  const [parts, setParts] = useState()
  const [isFailed, setIsFailed] = useState(false)
  const [search, setSearch] = useState('')
  const [isOwned, setIsOwned] = useState(false)
  const code = build?.code
  const picked = build?.items.filter((item) => item.kind === kind).map((item) => item.partId) ?? []

  // 다른 부품이 바뀌면 이 목록의 판정도 바뀌어서 revision이 오를 때마다 다시 받는다
  useEffect(() => {
    const controller = new AbortController()
    const query = new URLSearchParams({ kind, sort: 'price', ...(code && { build: code }), ...(isOwned && { owned: true }) })
    request(`/parts?${query}`, { signal: controller.signal })
      .then((body) => {
        setParts(body.parts)
        setIsFailed(false)
      })
      .catch((error) => {
        if (controller.signal.aborted) return
        console.error(error)
        setIsFailed(true)
      })
    return () => controller.abort()
  }, [kind, code, build?.revision, isOwned])

  if (isFailed) return <p className="pick-error">부품을 불러오지 못했어요. 잠시 뒤에 다시 열어 주세요</p>
  if (!parts) return <p role="status">부품을 불러오는 중이에요</p>

  const words = search.toLowerCase().split(/\s+/)
  // 가격이 없는 부품은 팔지 않는 가진 부품용이다
  const shown = parts.filter(
    ({ name, price }) => (isOwned || price) && words.every((word) => name.toLowerCase().includes(word)),
  )

  return (
    <div className="pick-panel">
      <div className="pick-tools">
        <input
          type="search"
          aria-label={`${KINDS[kind]} 이름으로 찾기`}
          placeholder="이름으로 찾기"
          value={search}
          onChange={(event) => setSearch(event.target.value)}
        />
        <label>
          <input type="checkbox" checked={isOwned} onChange={(event) => setIsOwned(event.target.checked)} />
          이미 가지고 있어요 (총액에서 빼요)
        </label>
      </div>
      {shown.length === 0 && <p>찾는 부품이 없어요</p>}
      <ul className="build-items">
        {shown.map((part) => (
          <li key={part.partId} className="pick-part">
            <div>
              {part.name} {part.verdictInBuild && <Pill verdict={part.verdictInBuild} />}
              {FRONTS[part.spec?.frontType] && <small>{FRONTS[part.spec.frontType]}</small>}
            </div>
            <div className="build-price">
              {part.price && (
                <>
                  {won(part.price.amount)}
                  <PriceNotes price={part.price} />
                  {part.price.soldOut && <small>품절</small>}
                </>
              )}
            </div>
            <button
              type="button"
              className="button"
              disabled={disabled}
              aria-label={`${part.name} 고르기`}
              onClick={() => onPick({ partId: part.partId, quantity: 1, owned: isOwned, assumed: false })}
            >
              {picked.includes(part.partId) ? '고름' : '고르기'}
            </button>
          </li>
        ))}
      </ul>
      {kind === 'CASE' && (
        <CustomCase
          hasLiquidCooler={build?.items.some((item) => item.coolerType === 'LIQUID')}
          disabled={disabled}
          onPick={onPick}
        />
      )}
    </div>
  )
}

// shortcut: 종류마다 하나씩만 고른다. 저장장치 여러 개는 필요해지면 더한다
export default function Pick() {
  const [searchParams, setSearchParams] = useSearchParams()
  const code = searchParams.get('build')
  const [build, setBuild] = useState()
  const [openKind, setOpenKind] = useState(code ? null : 'CPU')
  const [isSaving, setIsSaving] = useState(false)
  const [failure, setFailure] = useState()
  const headers = useRef({})
  const [dimensions, setDimensions] = useState({})
  useEffect(() => {
    if (!build) return
    dispatchEvent(new Event('build-changed'))
    request(`/builds/${build.code}/dimensions`).then(setDimensions, console.error)
  }, [build])

  const isLoaded = !code || build?.code === code
  useEffect(() => {
    if (isLoaded) return
    const controller = new AbortController()
    request(`/builds/${code}`, { signal: controller.signal })
      .then(setBuild)
      .catch((error) => {
        if (controller.signal.aborted) return
        console.error(error)
        setFailure('견적을 불러오지 못했어요. 잠시 뒤에 다시 열어 주세요')
      })
    return () => controller.abort()
  }, [code, isLoaded])

  async function pick(kind, item) {
    setIsSaving(true)
    setFailure(undefined)
    try {
      // 들어오기만 해도 빈 견적이 쌓이지 않게, 첫 부품을 고를 때 견적을 만든다
      const target = code ?? (await request('/builds', { method: 'POST' })).code
      const next = await request(`/builds/${target}/items/${kind}`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ items: [item] }),
      })
      setBuild(next)
      if (!code) setSearchParams({ build: target }, { replace: true })
      const nextKind = next.purchase.missing[0] ?? null
      setOpenKind(nextKind)
      headers.current[nextKind ?? kind].focus()
    } catch (error) {
      console.error(error)
      setFailure('부품을 고르지 못했어요. 잠시 뒤에 다시 눌러 주세요')
    }
    setIsSaving(false)
  }

  if (!isLoaded)
    return (
      <main>
        <Link to="/">홈으로</Link>
        <p role="status">{failure ?? '견적을 불러오는 중이에요'}</p>
      </main>
    )

  const picked = build?.items.map(({ kind }) => kind) ?? []
  const isFull = build?.purchase.missing.length === 0
  return (
    <main className="check d-pick">
      <aside className="check-side">
        <header className="check-head">
          <div>
            <h1>3D 조립</h1>
            <p>부품을 고르면 오른쪽 케이스에 바로 들어가요</p>
          </div>
        </header>
        <div className="check-scroll">
          {Object.entries(KINDS).map(([kind, label]) => {
            const items = build?.items.filter((item) => item.kind === kind) ?? []
            const isOpen = openKind === kind
            const bad = build?.issues.find((issue) => issue.kinds?.includes(kind))
            return (
              <div key={kind}>
                <button type="button" className="d-slot" aria-expanded={isOpen} ref={(node) => { headers.current[kind] = node }} onClick={() => setOpenKind(isOpen ? null : kind)}>
                  <Thumb kind={kind} />
                  <span className="check-part">
                    <small>{label}</small>
                    <span>{items.map((item) => item.name ?? item.customName ?? '모름').join(', ') || '고르지 않음'}</span>
                  </span>
                  {bad ? <Pill verdict={bad.verdict} /> : items.length > 0 && <span className="check-dot" />}
                </button>
                {isOpen && <PartList kind={kind} build={build} disabled={isSaving} onPick={(item) => pick(kind, item)} />}
              </div>
            )
          })}
          <Credits />
        </div>
        <footer className="check-foot">
          <p>합계 <strong>{won(build?.total ?? 0)}</strong></p>
          {isFull ? (
            <>
              <Link to={`/builds/${build.code}/check`}>간섭 확인</Link>
              <Link className="check-foot-main" to={`/builds/${build.code}`}>견적 보기</Link>
            </>
          ) : (
            <span className="d-missing">{build ? <MissingParts missing={build.purchase.missing} /> : '부품을 하나씩 골라 주세요'}</span>
          )}
        </footer>
      </aside>
      <Stage3D dimensions={dimensions} issues={build?.issues.map((issue) => ({ step: 'POWER_ON', ...issue }))} kinds={picked} covered={352}>
        {({ isPanelShown, togglePanel, aim }) => (
          <>
            {(build?.verdict || failure) && (
              <section className="check-fitbox">
                {build?.verdict && <h2>{{ PASS: isFull ? '모두 맞아요' : '고른 부품끼리는 맞아요', WARN: '확인할 곳이 있어요', FAIL: '안 맞는 곳이 있어요' }[build.verdict]} <Pill verdict={build.verdict} /></h2>}
                {build && <Rulers dimensions={dimensions} issues={build.issues} />}
                {build && <Issues issues={build.issues} />}
                {failure && <p className="pick-error" role="alert">{failure}</p>}
              </section>
            )}
            <div className="check-tools">
              <button type="button" className="button check-small" onClick={togglePanel}>{isPanelShown ? '옆판 열기' : '옆판 닫기'}</button>
              <button type="button" className="button check-small" onClick={aim}>시점 처음으로</button>
              {isFull && <SaveDeck build={build} className="button check-small" />}
              {isFull && <Link className="button button-primary check-small" to={`/builds/${build.code}/check`}>조립 재생</Link>}
            </div>
          </>
        )}
      </Stage3D>
    </main>
  )
}
