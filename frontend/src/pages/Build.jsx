import { useEffect, useState } from 'react'
import { Link, Navigate, useParams } from 'react-router'
import { describe, difference, Issues, Item, KINDS, MissingParts, Pill, PURCHASE_CLOSED, won } from '../parts.jsx'
import { BudgetLeft, Meter, PageHead, Thumb } from '../Demo.jsx'
import { Rulers } from './Check.jsx'
import { SaveDeck } from '../decks.jsx'
import PriceHistory from '../PriceHistory.jsx'
import { request } from '../request.js'
import './Build.css'

const LEVELS = { GOOD: '쾌적', OK: '가능', HARD: '버거움' }
const VARIANTS = { IN_BUDGET: '예산 안 최선', MEET_GOAL: '목표 맞춤' }
const BRANDS = { NVIDIA: '엔비디아', AMD: 'AMD' }
const REQUIREMENTS = { RAM: '램', VRAM: '그래픽카드 메모리', DECODER: '10비트 4:2:2 영상 재생' }

// 만 원으로 어림한다. 5천 원보다 작은 차이는 "약 0만 원"이 되어서 그대로 쓴다
function aboutDifference(amount) {
  const tenThousands = Math.round(Math.abs(amount) / 10000)
  if (tenThousands === 0) return difference(amount, '더 들어요', '덜 들어요')
  return `약 ${tenThousands.toLocaleString('ko-KR')}만 원 ${amount < 0 ? '덜' : '더'} 들어요`
}

function Performance({ performance }) {
  const unit = performance.unit === 'fps' ? '프레임' : performance.unit
  const isGame = performance.purpose === 'GAME'
  const [year, month] = performance.measuredOn?.split('-').map(Number) ?? []
  return (
    <section>
      <h2>예상 성능</h2>
      {performance.level && (
        <p className="build-level">
          {performance.target != null && `목표 ${performance.target}${unit} → `}
          <strong className={`level-${performance.level.toLowerCase()}`}>{LEVELS[performance.level]}</strong>
        </p>
      )}
      {performance.value != null && (
        <p>
          {performance.value}
          {unit}
          {performance.estimated && ' (추정)'}
        </p>
      )}
      {isGame && performance.gpuFps != null && performance.cpuFps != null && (
        <p className="build-sub">
          그래픽카드 {performance.gpuFps}프레임, CPU {performance.cpuFps}프레임 중 낮은 쪽이에요
        </p>
      )}
      {performance.settings && (
        <p className="build-sub">
          {performance.settings}
          {year && ` · ${year}년 ${month}월 측정`}
        </p>
      )}
      {performance.requirements && (
        <ul className="build-requirements">
          {performance.requirements.map(({ name, needed, actual, unit: size, ok }) => (
            <li key={name}>
              <span className={`pill ${ok ? 'pill-pass' : 'pill-warn'}`}>{ok ? '충분' : '부족'}</span> {REQUIREMENTS[name]}
              {needed != null && ` ${actual}${size} (필요 ${needed}${size})`}
            </li>
          ))}
        </ul>
      )}
      {performance.notice && <p>{performance.notice}</p>}
      {performance.fix && (
        <p>
          {performance.fix.message} ({aboutDifference(performance.fix.priceDiff)})
        </p>
      )}
    </section>
  )
}

// 예산이 모자랄 때 함께 나온 두 안 (05 P25, 06 E7)
function Variants({ build }) {
  const [sibling, setSibling] = useState()

  useEffect(() => {
    const controller = new AbortController()
    request(`/builds/${build.siblingCode}`, { signal: controller.signal })
      .then(setSibling)
      .catch((error) => controller.signal.aborted || console.error(error))
    return () => controller.abort()
  }, [build.siblingCode])

  if (!sibling) return null
  const plans = [build, sibling].sort((a, b) => a.variant.localeCompare(b.variant)) // IN_BUDGET, MEET_GOAL 순서
  return (
    <nav className="build-variants" aria-label="두 가지 견적">
      {plans.map(({ code, variant, total, budget, performance }) => (
        <Link key={code} to={`/builds/${code}`} aria-current={code === build.code ? 'page' : undefined}>
          <strong>{VARIANTS[variant]}</strong>
          <span>{won(total)}</span>
          <small>
            {build.upgrade && variant === 'IN_BUDGET'
              ? '목표에는 모자라요'
              : budget != null &&
                total !== budget &&
                `예산보다 ${difference(total - budget, build.upgrade ? '더 필요해요' : '많아요', '적어요')}`}
            {performance?.level && ` · ${LEVELS[performance.level]}`}
          </small>
        </Link>
      ))}
    </nav>
  )
}

// 업그레이드에서 이 부품을 왜 바꾸는지 (04 F7)
function Reason({ ownedName, message, uncertain, alternatives }) {
  return (
    <div className="build-reason">
      <p>
        {ownedName && `지금 ${ownedName}: `}
        {message}
        {uncertain && ` (${uncertain})`}
      </p>
      {alternatives.length > 0 && (
        <>
          <p>다른 선택</p>
          <ul className="build-issues">
            {alternatives.map((part) => (
              <li key={part.partId}>
                {part.name} {won(part.amount)} ({difference(part.priceDiff, '더 들어요', '덜 들어요')})
                <br />
                <Pill verdict={part.verdictAfter} /> {part.message}
              </li>
            ))}
          </ul>
        </>
      )}
    </div>
  )
}

function Explanation({ build }) {
  const [explanation, setExplanation] = useState(build.explanation)

  useEffect(() => {
    if (build.explanation) return
    const controller = new AbortController()
    fetch(`/api/builds/${build.code}/explanation`, { method: 'POST', signal: controller.signal })
      .then((response) => (response.ok ? response.json() : { body: null }))
      .then(setExplanation)
      .catch(() => controller.signal.aborted || setExplanation({ body: null }))
    return () => controller.abort()
  }, [build])

  return (
    <p className="build-explanation" aria-live="polite">
      {explanation ? (explanation.body ?? '설명을 만들지 못했어요') : '설명을 쓰는 중이에요'}
    </p>
  )
}

function ShareButton({ code }) {
  const [shared, setShared] = useState()

  // 편집 주소를 그대로 주면 받은 사람이 견적을 고칠 수 있어서, API가 주는 읽기 전용 코드로 링크를 만든다
  async function share() {
    try {
      const response = await fetch(`/api/builds/${code}/share`, { method: 'POST' })
      if (!response.ok) throw new Error(`share ${response.status}`)
      const url = `${location.origin}/share/${(await response.json()).code}`
      const isCopied = await navigator.clipboard.writeText(url).then(
        () => true,
        () => false,
      )
      setShared({ url, message: isCopied ? '공유 링크를 복사했어요' : '아래 링크를 복사해 주세요' })
    } catch (error) {
      console.error(error)
      setShared({ message: '공유 링크를 만들지 못했어요. 잠시 뒤에 다시 눌러 주세요' })
    }
  }

  return (
    <>
      <button type="button" className="button" onClick={share}>
        공유
      </button>
      <p className="build-shared" role="status">
        {shared?.message}
        {shared?.url && <a href={shared.url}>{shared.url}</a>}
      </p>
    </>
  )
}

// 치수 눈금은 방금 간섭 확인한 견적에서만 보여 준다. 서버에 다시 물으면 확인 기록이 하나 더 남는다
function CheckedRulers({ code, revision }) {
  const check = JSON.parse(sessionStorage.getItem('check') ?? 'null')
  if (check?.code !== code || check.revision !== revision) return null
  return (
    <section className="d-plate-rulers">
      <h2>치수</h2>
      <Rulers dimensions={check.dimensions} issues={check.issues} />
    </section>
  )
}

const BANDS = {
  PASS: ['모두 맞아요', '간섭 확인을 마쳤어요. 그대로 조립할 수 있어요'],
  WARN: ['확인할 곳이 있어요', '조립은 되지만 아래 내용을 확인해 주세요'],
  FAIL: ['안 맞는 곳이 있어요', '아래 부품을 바꾸면 해결돼요'],
}

function BuildView({ code }) {
  const [build, setBuild] = useState()
  const [failure, setFailure] = useState()

  useEffect(() => {
    const controller = new AbortController()
    fetch(`/api/builds/${code}`, { signal: controller.signal })
      .then(async (response) => {
        if (response.ok) setBuild(await response.json())
        else if (response.status === 404) setFailure('견적을 찾을 수 없어요. 주소를 확인해 주세요')
        else throw new Error(`builds ${response.status}`)
      })
      .catch((error) => {
        if (controller.signal.aborted) return
        console.error(error)
        setFailure('견적을 불러오지 못했어요. 잠시 뒤에 다시 열어 주세요')
      })
    return () => controller.abort()
  }, [code])

  if (!build)
    return (
      <main>
        <Link to="/">홈으로</Link>
        <p role="status">{failure ?? '견적을 불러오는 중이에요'}</p>
      </main>
    )

  // 공유용 견적은 고칠 수 없어서 (05 P5) 보기 화면으로 보낸다
  if (build.readOnly) return <Navigate to={`/share/${code}`} replace />

  const { conditions, budget, total, issues, otherBrand, performance, purchase, upgrade } = build
  // 업그레이드면 새로 사는 부품만 보여 준다 (07 S5)
  const items = upgrade ? build.items.filter(({ owned }) => !owned) : build.items
  const kept = build.items.filter((item) => !items.includes(item))
  // 가진 부품의 성능이 추정값이라 바꿀지가 애매한 부품. 브라우저에 저장한 옛 덱에는 이 칸이 없다
  const uncertainOf = (kind) => upgrade?.uncertain?.find((each) => each.kind === kind)?.message
  const pickUrl = `/pick?build=${code}`
  const isIncomplete = purchase.reason === 'INCOMPLETE'
  // 서버는 확인 전에도 판정을 주지만, 화면은 간섭 확인을 누르기 전이면 "확인 전"으로 둔다 (05 3-1, P2)
  const isUnchecked = ['NOT_CHECKED', 'CHANGED'].includes(purchase.reason)

  return (
    <main>
      <PageHead title={build.name ?? '내 견적'} sub={conditions ? describe(conditions) : '부품끼리 맞는지, 용도에 충분한지 한 번에 보여 드려요.'}>
        <SaveDeck build={build} />
        <ShareButton code={code} />
      </PageHead>
      {build.siblingCode && <Variants build={build} />}
      {otherBrand && (
        <p className="build-brand">
          <Link className="button" to={`/builds/${otherBrand.code}`}>
            {BRANDS[otherBrand.brand]}로 보기
          </Link>
          <span className="build-sub">
            총액 {won(otherBrand.total)}
            {otherBrand.level && `, ${LEVELS[otherBrand.level]}`}
          </span>
        </p>
      )}
      {!isIncomplete && <Explanation build={build} />}

      <div className="build-columns">
        <div className="d-stack">
        {(isUnchecked || build.verdict) && (
          <section className={`d-verdict ${isUnchecked ? '' : `d-verdict-${build.verdict.toLowerCase()}`}`}>
            <h2>{isIncomplete ? '고른 부품끼리 판정' : isUnchecked ? '아직 확인 전이에요' : BANDS[build.verdict][0]}</h2>
            <p>{isIncomplete ? <Pill verdict={build.verdict} /> : isUnchecked ? '간섭 확인을 누르면 3D로 조립해 보고 맞는지 알려 드려요' : BANDS[build.verdict][1]}</p>
            <Issues issues={issues} />
          </section>
        )}
        <section className="d-card">
          <h2>{upgrade ? '바꿀 부품' : '부품'} {items.length}개</h2>
          <ul className="build-items">
            {items.map((item, index) => (
              <Item key={`${item.kind}-${index}`} item={item} pickUrl={pickUrl}>
                <Thumb kind={item.kind} />
                {item.price && <PriceHistory name={item.name} partId={item.partId} />}
                {upgrade?.replace.filter(({ kind }) => kind === item.kind).map((part) => <Reason key={part.kind} {...part} uncertain={uncertainOf(part.kind)} />)}
              </Item>
            ))}
          </ul>
          {kept.length > 0 && <p className="build-sub">그대로 쓰는 부품: {kept.map(({ kind }) => KINDS[kind] + (uncertainOf(kind) ? ` (${uncertainOf(kind)})` : '')).join(', ')}</p>}
        </section>
        </div>

        <div className="build-side">
          <div className="d-plate">
          <h2>{upgrade ? '바꿀 부품 합계' : '합계'}</h2>
          <strong className="d-big">{won(total)}</strong>
          {budget != null && <Meter total={total} budget={budget} />}
          <BudgetLeft build={build} />
          {!isUnchecked && !isIncomplete && <CheckedRulers code={code} revision={build.revision} />}
          <div className="build-actions">
            {isIncomplete ? (
              <MissingParts missing={purchase.missing} />
            ) : (
              <>
                <Link className={isUnchecked ? 'button button-primary' : 'button'} to={`/builds/${code}/check`}>
                  {purchase.reason === 'CHANGED' ? '다시 확인하기' : '간섭 확인'}
                </Link>
                {purchase.open ? (
                  <Link className="button button-primary" to={`/builds/${code}/purchase`}>
                    구매
                  </Link>
                ) : (
                  <>
                    <button type="button" className="button" disabled aria-describedby="purchase-closed">
                      구매
                    </button>
                    <p id="purchase-closed" className="build-sub">
                      {PURCHASE_CLOSED[purchase.reason]}
                    </p>
                  </>
                )}
              </>
            )}
            <Link className="button" to={pickUrl}>
              부품 바꾸기
            </Link>
          </div>
          </div>
          {performance && <div className="d-card"><Performance performance={performance} /></div>}
        </div>
      </div>
    </main>
  )
}

export default function Build() {
  const { code } = useParams()
  return <BuildView key={code} code={code} />
}
