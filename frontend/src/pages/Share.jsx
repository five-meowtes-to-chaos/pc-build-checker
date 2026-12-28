import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { describe, Issues, Item, Pill, won } from '../parts.jsx'
import { request } from '../request.js'
import './Build.css'
import './Share.css'

// 05 P5: 1만 원보다 작은 차이는 알리지 않는다
function PriceChange({ amount }) {
  if (Math.abs(amount) < 10000) return null
  return (
    <p>
      공유한 날보다 {Math.round(Math.abs(amount) / 10000)}만 원 {amount > 0 ? '올랐어요' : '내렸어요'}
    </p>
  )
}

function ShareView({ code }) {
  const navigate = useNavigate()
  const [build, setBuild] = useState()
  const [failure, setFailure] = useState()
  const [isStarting, setIsStarting] = useState(false)
  const [startFailure, setStartFailure] = useState()

  useEffect(() => {
    const controller = new AbortController()
    request(`/builds/${code}`, { signal: controller.signal })
      .then((loaded) => (loaded.readOnly ? setBuild(loaded) : setFailure('MISSING')))
      .catch((error) => {
        if (controller.signal.aborted) return
        console.error(error)
        setFailure(error.status === 404 ? 'MISSING' : 'ERROR')
      })
    return () => controller.abort()
  }, [code])

  async function start() {
    setIsStarting(true)
    setStartFailure(undefined)
    try {
      navigate(`/builds/${(await request(`/builds/${code}/copy`, { method: 'POST' })).code}`)
    } catch (error) {
      console.error(error)
      setStartFailure('새 견적을 만들지 못했어요. 잠시 뒤에 다시 눌러 주세요')
      setIsStarting(false)
    }
  }

  if (!build)
    return (
      <main className="share">
        <p role="status">
          {failure === 'MISSING' && '없는 견적이에요. 새로 만들어 보세요'}
          {failure === 'ERROR' && '견적을 불러오지 못했어요. 잠시 뒤에 다시 열어 주세요'}
          {!failure && '견적을 불러오는 중이에요'}
        </p>
        {failure && (
          <Link className="button" to="/">
            홈으로
          </Link>
        )}
      </main>
    )

  const { conditions, total, verdict, issues, items, shared } = build
  const [, month, day] = shared.date.split('-').map(Number)

  return (
    <main className="share">
      <Link to="/">홈으로</Link>
      <h1 className="build-title">{build.name ?? '공유받은 견적'}</h1>
      <p className="build-sub">
        {conditions && `${describe(conditions)} · `}
        {month}월 {day}일에 공유
      </p>

      <section className="share-summary" aria-label="요약">
        <p className="share-total">
          총액 <strong>{won(total)}</strong>
        </p>
        <PriceChange amount={total - shared.total} />
        {shared.checked && verdict ? (
          <p>
            <Pill verdict={verdict} /> 간섭 확인을 마친 견적이에요
          </p>
        ) : (
          <p>
            <span className="pill">확인 전</span> 간섭 확인을 하지 않은 견적이에요
          </p>
        )}
        <Issues issues={issues} />
        <button type="button" className="button button-primary" disabled={isStarting} onClick={start}>
          이 견적으로 시작하기
        </button>
        <p className="share-error" role="alert">
          {startFailure}
        </p>
      </section>

      <h2>부품</h2>
      <ul className="build-items">
        {items.map((item, index) => (
          <Item key={`${item.kind}-${index}`} item={item} />
        ))}
      </ul>
    </main>
  )
}

export default function Share() {
  const { code } = useParams()
  return <ShareView key={code} code={code} />
}
