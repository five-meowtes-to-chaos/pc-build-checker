import { useEffect, useRef, useState } from 'react'
import { Link, Navigate, useParams } from 'react-router'
import { difference, KINDS, Pill, VERDICTS, won } from '../parts.jsx'
import { request } from '../request.js'
import './Build.css'
import './Check.css'

// 화면 구성은 design-draft의 "3D 조립"을 따른다: 왼쪽 부품 목록과 합계, 3D 위에 판정 상자, 아래 안내 막대
const PLAY_MS = 18000 // 07 S6 "약 18초"
const STEPS = [
  ['CASE', '케이스를 놓아요'],
  ['BOARD', '메인보드를 고정해요'],
  ['CPU', 'CPU를 소켓에 올려요'],
  ['RAM', '램을 꽂아요'],
  ['RADIATOR', '윗면에 라디에이터를 달아요'],
  ['COOLER', 'CPU 쿨러를 올려요'],
  ['GPU', '그래픽카드를 꽂아요'],
  ['PSU', '파워를 아래 칸에 넣어요'],
  ['SIDE_PANEL', '옆판을 닫아요'],
  ['POWER_ON', '전원을 연결해요'],
]
// 눈금으로 보여 줄 치수: 이름, 검사, 부품 치수, 케이스 최대 치수
const RULERS = [
  ['쿨러 높이', 'COOLER_HEIGHT', ({ COOLER }) => COOLER?.heightMm, ({ CASE }) => CASE?.coolerMaxMm],
  ['그래픽카드 길이', 'GPU_LENGTH', ({ GPU }) => GPU?.lengthMm, ({ CASE }) => CASE?.gpuMaxMm],
  ['파워 길이', 'PSU_LENGTH', ({ PSU }) => PSU?.lengthMm, ({ CASE }) => CASE?.psuMaxMm],
]
const TITLES = { PASS: '모두 맞아요', WARN: '확인할 곳이 있어요', FAIL: '안 맞는 곳이 있어요' }
const FITBOX_PX = 352 // Check.css의 판정 상자 폭 + 양옆 16px
// 모양을 만든 사람 (CC BY 4.0은 출처를 적어야 쓸 수 있다)
const CREDITS = [
  ['케이스', 'SzaBa', 'https://sketchfab.com/3d-models/corsair-4000d-pc-case-bc15e007d6634579bc0e8ffdf238e665'],
  ['두 칸 케이스', 'Maayan080', 'https://sketchfab.com/3d-models/thermalright-a70-vision-black-pc-case-bea57f3622f544c197ad487b0d109030'],
  ['메인보드', 'Igor.Jop', 'https://sketchfab.com/3d-models/x570-prime-motherboard-hq-pbr-25b3659935774b1e9d73d8954be065d8'],
  ['덮개가 큰 메인보드', 'Maayan080', 'https://sketchfab.com/3d-models/sapphire-pure-b850a-wifi-7-atx-motherboard-728756801088450dae3322e9ae2ab67c'],
  ['3팬 그래픽카드', 'M E U', 'https://sketchfab.com/3d-models/msi-geforce-rtx-3080-gaming-x-trio-now-free-e5356746dcec48f9868164bb9674ab9a'],
  ['2팬 그래픽카드', 'wanderer', 'https://sketchfab.com/3d-models/rtx-3060-ti-eagle-1586908000f24cf1b65454f8d3999504'],
  ['회색 3팬 그래픽카드', 'Rafiq Redzuan', 'https://sketchfab.com/3d-models/gigabyte-rtx-4060-gaming-oc-678061e3fa9745af8e32c26437344e47'],
  ['흰색 3팬 그래픽카드', 'DavidWorks', 'https://sketchfab.com/3d-models/gigabyte-aero-rtx-4090-dcb1a4a03f1d43c7946697d44baccf04'],
]

const stepsOf = ({ dimensions }) => STEPS.filter(([step]) => step !== 'RADIATOR' || dimensions.COOLER?.type === 'LIQUID')

function verdictOf(kind, issues) {
  const found = issues.filter(({ kinds }) => kinds?.includes(kind)).map(({ verdict }) => verdict)
  return ['FAIL', 'WARN'].find((verdict) => found.includes(verdict)) ?? 'PASS'
}

export function Credits() {
  return (
    <details className="check-credits">
      <summary>3D 모델 출처</summary>
      <ul>
        {CREDITS.map(([what, who, url]) => (
          <li key={what}>
            {what}: <a href={url}>{who}</a>
          </li>
        ))}
      </ul>
      <p>
        <a href="https://creativecommons.org/licenses/by/4.0/deed.ko">CC BY 4.0</a>. 크기를 맞추고 로고를 지웠고, 일부는 겉면 그림을 새로 그렸어요
      </p>
    </details>
  )
}

function Parts({ code, build, issues, pictures }) {
  return (
    <aside className="check-side">
      <header className="check-head">
        <div>
          <h1>간섭 확인</h1>
          <p>고른 부품을 케이스에 넣어 봐요</p>
        </div>
        <Link className="button check-small" to={`/builds/${code}`}>
          닫기
        </Link>
      </header>
      <div className="check-scroll">
        <ul className="check-parts">
          {build?.items.map((item, index) => {
            const verdict = issues && verdictOf(item.kind, issues)
            return (
              <li key={`${item.kind}-${index}`}>
                <span className="check-picture">{pictures?.[item.kind] && <img src={pictures[item.kind]} alt="" />}</span>
                <span className="check-part">
                  <small>{KINDS[item.kind]}</small>
                  <span>{item.name ?? item.customName ?? '모름'}</span>
                </span>
                {verdict === 'PASS' && <span className="check-dot" role="img" aria-label={VERDICTS.PASS} />}
                {verdict && verdict !== 'PASS' && <Pill verdict={verdict} />}
              </li>
            )
          })}
        </ul>
        <Credits />
      </div>
      {build && (
        <footer className="check-foot">
          <p>
            {build.upgrade ? '바꿀 부품 합계' : '합계'} <strong>{won(build.total)}</strong>
          </p>
          <Link to={`/pick?build=${code}`}>부품 바꾸기</Link>
          <Link className="check-foot-main" to={`/builds/${code}`}>
            견적 보기
          </Link>
        </footer>
      )}
    </aside>
  )
}

export function Rulers({ dimensions, issues }) {
  const rows = RULERS.map(([label, check, actualOf, limitOf]) => ({
    label,
    actual: actualOf(dimensions),
    limit: limitOf(dimensions),
    verdict: issues.find((issue) => issue.check === check)?.verdict ?? 'PASS',
  })).filter(({ actual, limit }) => actual != null && limit != null)
  return rows.map(({ label, actual, limit, verdict }) => (
    <div key={label} className="check-ruler">
      <span>{label}</span>
      <span>
        <strong>{actual}</strong> / {limit}mm
      </span>
      <div className="check-ruler-bar">
        <i className={`check-ruler-${verdict.toLowerCase()}`} style={{ width: `${Math.min(100, (actual / limit) * 100)}%` }} />
      </div>
    </div>
  ))
}

function FitBox({ check, onSwap, isSwapping, swapFailure }) {
  return (
    <section className="check-fitbox">
      <h2>
        {TITLES[check.verdict]} <Pill verdict={check.verdict} />
      </h2>
      <Rulers dimensions={check.dimensions} issues={check.issues} />
      {check.issues.map((issue, index) => (
        <div key={`${issue.check}-${index}`} className={`check-issue check-issue-${issue.verdict.toLowerCase()}`}>
          <strong>{issue.message}</strong>
          {issue.fixes.map((fix) => (
            <div key={`${fix.partId}-${fix.added}`} className="check-fix">
              <span>
                {KINDS[fix.kind]} → {fix.name}
                <small>
                  {difference(fix.priceDiff, '더 들어요', '덜 들어요')} · 바꾸면 {VERDICTS[fix.verdictAfter]}
                </small>
              </span>
              <button type="button" className="button check-small" disabled={isSwapping} onClick={() => onSwap(fix)} aria-label={`${fix.name} ${fix.added ? '추가' : '바꾸기'}`}>
                {fix.added ? '추가' : '바꾸기'}
              </button>
            </div>
          ))}
        </div>
      ))}
      {swapFailure && <p role="alert">{swapFailure}</p>}
    </section>
  )
}

function Summary({ check }) {
  if (check.verdict === 'FAIL') return check.issues.find(({ verdict }) => verdict === 'FAIL').message
  if (check.verdict === 'WARN') return `불가는 없어요. 주의 ${check.issues.length}개를 확인해 주세요`
  return '모두 들어가요. 그대로 조립할 수 있어요'
}

// 판정은 재생 전에 끝나 있다. 재생하든 건너뛰든 3D가 안 뜨든 같은 결과를 보여 준다 (04 F3, 05 P24)
function CheckRun({ code, onSwap, isSwapping, swapFailure }) {
  const stage = useRef(null)
  const scene = useRef(null)
  const isSkipped = useRef(false)
  const [check, setCheck] = useState()
  const [build, setBuild] = useState()
  const [failure, setFailure] = useState()
  const [step, setStep] = useState()
  const [isDone, setIsDone] = useState(false)
  const [is3dFailed, setIs3dFailed] = useState(false)
  const [pictures, setPictures] = useState()
  const [isPanelShown, setIsPanelShown] = useState(false)

  useEffect(() => {
    const controller = new AbortController()
    const { signal } = controller
    Promise.all([request(`/builds/${code}/check`, { method: 'POST', signal }), request(`/builds/${code}`, { signal })])
      .then(([checked, loaded]) => {
        setCheck(checked)
        sessionStorage.setItem('check', JSON.stringify(checked)) // 내 견적의 치수 눈금이 쓴다
        setBuild(loaded)
      })
      .catch((error) => {
        if (signal.aborted) return
        console.error(error)
        setFailure(error.status ?? 'ERROR')
      })
    return () => controller.abort()
  }, [code])

  useEffect(() => {
    if (!check) return
    let isClosed = false
    let opened
    async function open() {
      const { openScene } = await import('../scene.js')
      if (isClosed) return
      const steps = stepsOf(check).map(([name]) => name)
      opened = await openScene(stage.current, check, steps, FITBOX_PX)
      if (isClosed) return opened.close()
      scene.current = opened
      setPictures(opened.pictures)
      setIsPanelShown([null, 'SIDE_PANEL', 'POWER_ON'].includes(check.stopAt))
      if (isSkipped.current) return opened.finish() // 3D를 준비하는 동안 건너뛰었다
      if (await opened.play(PLAY_MS / steps.length, setStep)) setIsDone(true)
    }
    open().catch((error) => {
      if (isClosed) return
      console.error(error)
      setIs3dFailed(true)
      setIsDone(true)
    })
    return () => {
      isClosed = true
      scene.current = null
      opened?.close()
    }
  }, [check])

  function skip() {
    isSkipped.current = true
    scene.current?.finish()
    setIsDone(true)
  }

  async function replay() {
    setStep(undefined)
    setIsDone(false)
    setIsPanelShown([null, 'SIDE_PANEL', 'POWER_ON'].includes(check.stopAt))
    if (await scene.current.play(PLAY_MS / stepsOf(check).length, setStep)) setIsDone(true)
  }

  function togglePanel() {
    scene.current.showPanel(!isPanelShown)
    setIsPanelShown(!isPanelShown)
  }

  if (failure === 409) return <Navigate to={`/builds/${code}`} replace /> // 덜 고른 견적 (05 P26)
  if (failure)
    return (
      <main>
        <Link to={failure === 404 ? '/' : `/builds/${code}`}>{failure === 404 ? '홈으로' : '견적 화면으로'}</Link>
        <p role="status">
          {failure === 404 ? '견적을 찾을 수 없어요. 주소를 확인해 주세요' : '간섭을 확인하지 못했어요. 잠시 뒤에 다시 열어 주세요'}
        </p>
      </main>
    )

  const steps = check ? stepsOf(check) : []
  const current = steps.findIndex(([name]) => name === step)
  return (
    <main className="check">
      <Parts code={code} build={build} issues={isDone ? check.issues : undefined} pictures={pictures} />
      <div className="check-stage">
        <div ref={stage} className="check-canvas" />
        {is3dFailed ? (
          <p className="check-message">3D를 불러오지 못해 결과만 보여 드려요</p>
        ) : (
          !pictures && <p className="check-message">3D를 준비하는 중이에요</p>
        )}
        {isDone && <FitBox check={check} onSwap={onSwap} isSwapping={isSwapping} swapFailure={swapFailure} />}
        {isDone && pictures && (
          <div className="check-tools">
            <button type="button" className="button check-small" onClick={togglePanel}>
              {isPanelShown ? '옆판 열기' : '옆판 닫기'}
            </button>
            <button type="button" className="button check-small" onClick={() => scene.current.aim()}>
              시점 처음으로
            </button>
            <button type="button" className="button button-primary check-small" onClick={replay}>
              조립 다시 보기
            </button>
          </div>
        )}
        {check && (
          <div className={`check-caption ${isDone ? `check-caption-${check.verdict.toLowerCase()}` : ''}`}>
            <span role="status">
              {isDone ? <Summary check={check} /> : current >= 0 && `${current + 1}/${steps.length} ${steps[current][1]}`}
            </span>
            {!isDone && (
              <button type="button" onClick={skip}>
                결과 바로 보기
              </button>
            )}
          </div>
        )}
      </div>
    </main>
  )
}

export default function Check() {
  const { code } = useParams()
  const [run, setRun] = useState(0)
  const [isSwapping, setIsSwapping] = useState(false)
  const [swapFailure, setSwapFailure] = useState()

  // 바꾸고 다시 확인한다 (07 S6). 저장장치를 더할 때는 지금 것도 함께 보낸다 (API 초안 3-5)
  async function swap({ kind, partId, added }) {
    setIsSwapping(true)
    setSwapFailure(undefined)
    try {
      const kept = added ? (await request(`/builds/${code}`)).items.filter((item) => item.kind === kind) : []
      const items = [...kept, { partId, quantity: 1, owned: false, assumed: false }]
      await request(`/builds/${code}/items/${kind}`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ items }),
      })
      setRun((count) => count + 1)
    } catch (error) {
      console.error(error)
      setSwapFailure('부품을 바꾸지 못했어요. 잠시 뒤에 다시 눌러 주세요')
    } finally {
      setIsSwapping(false)
    }
  }

  return <CheckRun key={`${code}-${run}`} code={code} onSwap={swap} isSwapping={isSwapping} swapFailure={swapFailure} />
}
