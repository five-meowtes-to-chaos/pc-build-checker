import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router'
import { AI_TASKS, GAME_GROUPS, PURPOSES, UHD, VIDEO_WORKS } from '../options.js'
import './Build.css'

const KINDS = {
  CPU: 'CPU',
  BOARD: '메인보드',
  RAM: '램',
  STORAGE: '저장장치',
  PSU: '파워',
  COOLER: '쿨러',
  CASE: '케이스',
  GPU: '그래픽카드',
}
const VERDICTS = { PASS: '통과', WARN: '주의', FAIL: '불가' }
const LEVELS = { GOOD: '쾌적', OK: '가능', HARD: '버거움' }
const TRENDS = { LOW: '싼 편', HIGH: '비싼 편' }
const PURCHASE_CLOSED = {
  NOT_CHECKED: '간섭 확인을 먼저 해 주세요',
  CHANGED: '부품이 바뀌었어요. 간섭 확인을 다시 해 주세요',
  FAIL: '안 맞는 부품이 있어서 구매할 수 없어요',
}

const won = (amount) => `${amount.toLocaleString('ko-KR')}원`
const difference = (amount, more, less) => (amount < 0 ? `${won(-amount)} ${less}` : `${won(amount)} ${more}`)
const labelOf = (options, value) => options.find(([key]) => key === value)?.[1]
const resolutionOf = (value) => (value === 'UHD' ? UHD[1] : value)

function describe({ purpose, game, video, localAi }) {
  const details = {
    GAME: () => [
      labelOf(GAME_GROUPS, game.gameGroup),
      resolutionOf(game.resolution),
      game.targetFps && `${game.targetFps}프레임`,
      game.rayTracing && '레이 트레이싱',
    ],
    VIDEO: () => [resolutionOf(video.resolution), labelOf(VIDEO_WORKS, video.work)],
    LOCAL_AI: () => [labelOf(AI_TASKS, localAi.task)],
  }[purpose]()
  return [labelOf(PURPOSES, purpose), ...details].filter(Boolean).join(' · ')
}

function Pill({ verdict }) {
  return <span className={`pill pill-${verdict.toLowerCase()}`}>{VERDICTS[verdict]}</span>
}

function Item({ item, pickUrl }) {
  const { price, substitute } = item
  const [, month, day] = price?.date.split('-').map(Number) ?? []
  return (
    <li className="build-item">
      <span className="build-kind">{KINDS[item.kind]}</span>
      <div>
        {item.name ?? item.customName ?? '모름'}
        {item.quantity > 1 && ` × ${item.quantity}`}
        {price?.soldOut && (
          <p className="build-soldout">
            {substitute ? (
              <>
                품절, 대체품 {substitute.name} ({difference(substitute.priceDiff, '더 들어요', '덜 들어요')})
              </>
            ) : (
              <>
                품절, 대체품이 없어요. 다른 부품을 골라 주세요 <Link to={pickUrl}>부품 바꾸기</Link>
              </>
            )}
          </p>
        )}
      </div>
      <div className="build-price">
        {price ? won(price.amount) : '가진 부품'}
        {price?.stale && (
          <small>
            {month}/{day} 기준
          </small>
        )}
        {TRENDS[price?.trend] && <small>{TRENDS[price.trend]}</small>}
      </div>
    </li>
  )
}

function Issue({ issue }) {
  return (
    <li>
      <Pill verdict={issue.verdict} /> {issue.message}
      {issue.fixes?.length > 0 && (
        <ul className="build-fixes">
          {issue.fixes.map((fix) => (
            <li key={fix.partId}>
              {KINDS[fix.kind]} → {fix.name}: {VERDICTS[fix.verdictAfter]},{' '}
              {difference(fix.priceDiff, '더 들어요', '덜 들어요')}
            </li>
          ))}
        </ul>
      )}
    </li>
  )
}

function Performance({ performance }) {
  const unit = performance.unit === 'fps' ? '프레임' : performance.unit
  const isGame = performance.purpose === 'GAME'
  const [year, month, day] = performance.measuredOn?.split('-').map(Number) ?? []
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
          {year && ` · ${year}년 ${month}월 ${day}일 측정`}
        </p>
      )}
      {performance.notice && <p>{performance.notice}</p>}
    </section>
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

  const { conditions, budget, total, issues, performance, purchase } = build
  const pickUrl = `/pick?build=${code}`
  const isIncomplete = purchase.reason === 'INCOMPLETE'
  // 서버는 확인 전에도 판정을 주지만, 화면은 간섭 확인을 누르기 전이면 "확인 전"으로 둔다 (05 3-1, P2)
  const isUnchecked = ['NOT_CHECKED', 'CHANGED'].includes(purchase.reason)

  return (
    <main>
      <Link to="/">홈으로</Link>
      <h1 className="build-title">{build.name ?? '내 견적'}</h1>
      {conditions && <p className="build-sub">{describe(conditions)}</p>}
      {!isIncomplete && <Explanation build={build} />}

      <div className="build-columns">
        <section>
          <h2>부품</h2>
          <ul className="build-items">
            {build.items.map((item, index) => (
              <Item key={`${item.kind}-${index}`} item={item} pickUrl={pickUrl} />
            ))}
          </ul>
          <p className="build-total">
            총액 <strong>{won(total)}</strong>
          </p>
          {budget != null && (
            <p className="build-sub build-budget">
              예산 {won(budget)}
              {total !== budget && `보다 ${difference(total - budget, '많아요', '적어요')}`}
            </p>
          )}
        </section>

        <div className="build-side">
          {(isUnchecked || build.verdict) && (
            <section>
              <h2>판정</h2>
              {isUnchecked ? <span className="pill">확인 전</span> : <Pill verdict={build.verdict} />}
              {issues.length > 0 && (
                <ul className="build-issues">
                  {issues.map((issue) => (
                    <Issue key={issue.check} issue={issue} />
                  ))}
                </ul>
              )}
            </section>
          )}

          {conditions?.game?.gameGroup === 'LIGHT' ? (
            <section>
              <h2>예상 성능</h2>
              <p>가벼운 게임은 입문 등급으로 맞춰요</p>
            </section>
          ) : (
            performance && <Performance performance={performance} />
          )}

          <div className="build-actions">
            {isIncomplete ? (
              <p>
                {purchase.missing.map((kind) => KINDS[kind]).join(', ')}
                {purchase.missing.at(-1) === 'RAM' ? '을' : '를'} 골라 주세요
              </p>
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
            <ShareButton code={code} />
          </div>
        </div>
      </div>
    </main>
  )
}

// shortcut: 두 안 나란히, 업그레이드 후보, 가격 1년 차트는 가짜 응답이 오면 더한다
export default function Build() {
  const { code } = useParams()
  return <BuildView key={code} code={code} />
}
