import { PageHead } from '../Demo.jsx'
import { useEffect, useRef, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router'
import { PartPicker, SpecForm } from '../ownedParts.jsx'
import { KINDS } from '../parts.jsx'
import { request } from '../request.js'
import './Build.css'
import './Pick.css'
import './Upgrade.css'

const SHOTS = [
  {
    name: 'systemInfo',
    title: '시스템 정보',
    how: 'Win + R을 누르고 msinfo32를 입력하면 나오는 첫 화면이에요',
  },
  {
    name: 'taskManager',
    title: '작업 관리자 성능 탭',
    how: 'Ctrl + Shift + Esc를 누르고 성능에서 GPU를 고른 화면이에요. GPU가 여러 개면 그래픽카드 이름이 나온 쪽을 골라 주세요',
  },
]
const READ_KINDS = ['CPU', 'BOARD', 'RAM', 'GPU'] // 스크린샷에 나오는 네 가지

function Upload() {
  const navigate = useNavigate()
  const [isReading, setIsReading] = useState(false)
  const [isFailed, setIsFailed] = useState(false)
  const reading = useRef(null)

  useEffect(() => () => reading.current?.abort(), [])

  async function submit(event) {
    event.preventDefault()
    const controller = new AbortController()
    reading.current = controller
    setIsReading(true)
    setIsFailed(false)
    try {
      const body = new FormData(event.target)
      const result = await request('/owned-parts/read', { method: 'POST', body, signal: controller.signal })
      // 뒤로 가도 읽은 부품이 남게 주소 기록에 넣는다. 사진은 넣지 않는다
      navigate('/upgrade', { state: { result, fixes: {} } })
    } catch (error) {
      if (controller.signal.aborted) return
      console.error(error)
      setIsFailed(true)
      setIsReading(false)
    }
  }

  return (
    <main className="upgrade">
      <PageHead title="업그레이드" sub="지금 쓰는 PC의 스크린샷 2장을 올려 주세요" />
      <div className="upgrade-notice">
        <p>우리는 읽고 바로 지워요. 사진은 Google Gemini로 보내지고, Google이 서비스 개선에 쓸 수 있어요</p>
        <Link to="/pick">싫으면 직접 고르기</Link>
      </div>
      <form className="upgrade-form" onSubmit={submit}>
        <p>
          <strong>올리기 전 사용자 이름을 가려 주세요</strong>
        </p>
        {SHOTS.map(({ name, title, how }) => (
          <div key={name} className="upgrade-shot">
            <label htmlFor={name}>{title}</label>
            <p id={`${name}-how`}>{how}</p>
            <input id={name} name={name} type="file" accept="image/*" required aria-describedby={`${name}-how`} />
          </div>
        ))}
        <button type="submit" className="button button-primary" disabled={isReading}>
          부품 읽기
        </button>
        <div role="status">
          {isReading && <p>스크린샷을 읽는 중이에요</p>}
          {isFailed && (
            <p className="pick-error">
              스크린샷을 읽지 못했어요 <Link to="/pick">직접 고르기</Link>
            </p>
          )}
        </div>
      </form>
    </main>
  )
}

// 하나도 읽지 못해 여기서 끝나는 경우. next만 보고 나눈다 (s4-screenshot-flow 0절)
function Stopped({ message, next }) {
  return (
    <main className="upgrade">
      <h1 className="upgrade-stopped">{message}</h1>
      <div className="upgrade-actions">
        {next === 'RETAKE' && (
          <Link className="button button-primary" to="/upgrade">
            다시 올리기
          </Link>
        )}
        {next !== 'STOP' && (
          <Link className="button" to="/pick">
            직접 고르기
          </Link>
        )}
        <Link className="button" to="/">
          홈으로
        </Link>
      </div>
    </main>
  )
}

function PartRow({ kind, item, notice, onFix }) {
  const [isOpen, setIsOpen] = useState(false)
  const toggle = useRef(null)
  const isListed = kind === 'CPU' || kind === 'GPU' // 보드와 램은 목록과 맞추지 않는다 (석민 초안 3-9)

  function fix(value) {
    onFix(value)
    setIsOpen(false)
    toggle.current.focus()
  }

  return (
    <li>
      <div className="upgrade-part">
        <span className="build-kind">{KINDS[kind]}</span>
        <div>
          {kind === 'RAM' && item.customSpec
            ? [`${item.customSpec.totalGb}GB`, item.customSpec.ramType].filter(Boolean).join(' · ')
            : (item.name ?? item.customName ?? '읽지 못함')}
          {notice && <p className="upgrade-warn">{notice.message}</p>}
        </div>
        <button
          type="button"
          className="button"
          ref={toggle}
          aria-expanded={isOpen}
          aria-label={`${KINDS[kind]} 고치기`}
          onClick={() => setIsOpen(!isOpen)}
        >
          {isOpen ? '닫기' : '고치기'}
        </button>
      </div>
      {isOpen && (
        <div className="pick-panel">
          {isListed ? (
            <PartPicker kind={kind} item={item} isSpecOpen={notice?.next === 'ENTER_SPEC'} onPick={fix} />
          ) : (
            <SpecForm kind={kind} item={item} onPick={fix} />
          )}
        </div>
      )}
    </li>
  )
}

// 읽은 결과를 견적 요청(3-2)의 ownedItems 모양으로 바꾼다. 화면에만 쓰는 name은 보낼 때 뺀다
function toItem(kind, part, fix) {
  const base = { kind, quantity: 1, owned: true }
  if (fix) return { ...base, ...fix, ...(fix.partId && { assumed: false }) }
  switch (part?.match) {
    case 'FOUND':
      return { ...base, ...part.candidates[0], assumed: false }
    case 'PICK_PRODUCT': // 칩셋만 안다. 제품은 필요할 때 서버가 되묻는다 (P10)
      return { ...base, partId: part.candidates[0].partId, name: part.readText, assumed: true }
    case 'SPEC_FOUND':
    case 'NOT_IN_LIST':
      return { ...base, customName: part.readText, customSpec: part.spec ?? {} }
    case 'INTEGRATED':
      return { kind, name: part.readText, integrated: true }
    default:
      return { kind, unknown: true }
  }
}

function Confirm({ result, fixes }) {
  const navigate = useNavigate()

  const items = READ_KINDS.map((kind) => toItem(kind, result.parts.find((part) => part.kind === kind), fixes[kind]))
  // 램 종류는 CPU·보드로 정한 값이라, 둘 중 하나를 고치면 서버가 다시 정하게 비운다 (P12)
  const ram = items.find(({ kind }) => kind === 'RAM')
  if ((fixes.CPU || fixes.BOARD) && !fixes.RAM && ram.customSpec) ram.customSpec = { ...ram.customSpec, ramType: null }

  function noticeOf(kind) {
    const notice = result.notices.find((each) => each.kind === kind)
    // 목록에 없는 CPU와 그래픽카드는 규격만 넣어서는 성능을 판정할 수 없어 안내를 남긴다 (P11)
    const isStillUnknown = notice?.code === 'NOT_IN_LIST' && !fixes[kind]?.partId && (kind === 'CPU' || kind === 'GPU')
    return fixes[kind] && !isStillUnknown ? undefined : notice
  }

  function next() {
    // 내장 그래픽만 있으면 그래픽카드를 보내지 않는다 (석민 초안 3-9)
    const ownedItems = items.filter(({ integrated }) => !integrated).map(({ name, ...item }) => item)
    // 제품을 나중에 물을 때 고를 목록 (P10)
    const gpu = fixes.GPU ? undefined : result.parts.find(({ match }) => match === 'PICK_PRODUCT')
    navigate('/quote', { state: { ownedItems, candidates: gpu?.candidates } })
  }

  return (
    <main className="upgrade">
      <Link to="/">홈으로</Link>
      <h1 className="build-title">읽은 부품이 맞나요?</h1>
      <p className="build-sub">다르면 고쳐 주세요</p>
      <ul className="build-items upgrade-parts">
        {items.map((item) => (
          <PartRow
            key={item.kind}
            kind={item.kind}
            item={item}
            notice={noticeOf(item.kind)}
            onFix={(fix) =>
              navigate('/upgrade', { replace: true, state: { result, fixes: { ...fixes, [item.kind]: fix } } })
            }
          />
        ))}
      </ul>
      <div className="upgrade-actions">
        <button type="button" className="button button-primary" onClick={next}>
          맞아요, 다음으로
        </button>
        <Link className="button" to="/upgrade">
          다시 올리기
        </Link>
      </div>
    </main>
  )
}

export default function Upgrade() {
  const { state } = useLocation()
  if (!state?.result) return <Upload />
  if (state.result.parts.length === 0) return <Stopped {...state.result.notices[0]} />
  return <Confirm {...state} />
}
