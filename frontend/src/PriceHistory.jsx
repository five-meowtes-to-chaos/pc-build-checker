import { useEffect, useState } from 'react'
import { won } from './parts.jsx'
import { request } from './request.js'
import './PriceHistory.css'

const dayOf = (date) => {
  const [year, month, day] = date.split('-').map(Number)
  return `${year}년 ${month}월 ${day}일`
}

const monthOf = (date) => dayOf(date).replace(/ \d+일$/, '')

// 위아래 끝이 딱 떨어지는 눈금 3~4개
function ticksOf(min, max) {
  const rough = (max - min || max * 0.1) / 2
  const unit = 10 ** Math.floor(Math.log10(rough))
  const step = [1, 2, 5, 10].map((times) => times * unit).find((size) => size >= rough)
  const ticks = [Math.floor(min / step) * step]
  while (ticks.at(-1) < max || ticks.length < 2) ticks.push(ticks.at(-1) + step)
  return ticks
}

function Chart({ points }) {
  const last = points.length - 1
  const [active, setActive] = useState(last)

  const amounts = points.map(({ amount }) => amount)
  const ticks = ticksOf(Math.min(...amounts), Math.max(...amounts))
  const times = points.map(({ date }) => Date.parse(date))
  const xOf = (index) => ((times[index] - times[0]) / (times[last] - times[0])) * 100
  const yOf = (amount) => (1 - (amount - ticks[0]) / (ticks.at(-1) - ticks[0])) * 100
  const line = (from, to) =>
    points
      .slice(from, to)
      .map(({ amount }, index) => `${xOf(from + index)},${yOf(amount)}`)
      .join(' ')

  // 매일 모으기 전 구간은 앞쪽에 몰려 있다 (석민 초안 3-8)
  const firstReal = points.findIndex(({ demo }) => !demo)
  const hasDemo = points[0].demo
  const { date, amount, demo } = points[active]
  const readout = `${dayOf(date)} ${won(amount)}${demo ? ' (시연용 값)' : ''}`

  function follow(event) {
    const { left, width } = event.currentTarget.getBoundingClientRect()
    const x = ((event.clientX - left) / width) * 100
    setActive(points.reduce((best, _, index) => (Math.abs(xOf(index) - x) < Math.abs(xOf(best) - x) ? index : best), 0))
  }

  return (
    <figure className="price-chart">
      <figcaption>{readout}</figcaption>
      <div className="price-plot" onPointerDown={follow} onPointerMove={follow} onPointerLeave={() => setActive(last)}>
        {ticks.map((tick) => (
          <span key={tick} className="price-tick" style={{ top: `${yOf(tick)}%` }}>
            {(tick / 10000).toLocaleString('ko-KR')}만
          </span>
        ))}
        <svg viewBox="0 0 100 100" preserveAspectRatio="none" aria-hidden="true">
          {hasDemo && <polyline className="price-demo" points={line(0, firstReal < 0 ? undefined : firstReal + 1)} />}
          {firstReal >= 0 && <polyline className="price-real" points={line(firstReal)} />}
        </svg>
        <span className="price-cross" style={{ left: `${xOf(active)}%` }} />
        <span
          className={demo ? 'price-dot price-dot-demo' : 'price-dot'}
          style={{ left: `${xOf(active)}%`, top: `${yOf(amount)}%` }}
        />
        {/* 마우스 없이도 화살표 키로 날짜마다 읽는다 */}
        <input
          type="range"
          min="0"
          max={last}
          value={active}
          aria-label="날짜별 가격"
          aria-valuetext={readout}
          onChange={(event) => setActive(Number(event.target.value))}
        />
      </div>
      <div className="price-dates">
        <span>{monthOf(points[0].date)}</span>
        <span>{monthOf(points[last].date)}</span>
      </div>
      {hasDemo && (
        <ul className="price-legend">
          <li>시연용 값</li>
          {firstReal >= 0 && <li className="price-legend-real">매일 모은 가격</li>}
        </ul>
      )}
    </figure>
  )
}

function History({ partId }) {
  const [points, setPoints] = useState()
  const [isFailed, setIsFailed] = useState(false)

  useEffect(() => {
    const controller = new AbortController()
    request(`/parts/${partId}/prices?days=365`, { signal: controller.signal })
      .then((body) => setPoints(body.points))
      .catch((error) => {
        if (controller.signal.aborted) return
        console.error(error)
        setIsFailed(true)
      })
    return () => controller.abort()
  }, [partId])

  if (isFailed) return <p role="status">가격 흐름을 불러오지 못했어요. 잠시 뒤에 다시 펼쳐 주세요</p>
  if (!points) return <p role="status">가격 흐름을 불러오는 중이에요</p>
  if (points.length < 2) return <p>아직 모은 가격이 적어서 보여 드릴 수 없어요</p>
  return <Chart points={points} />
}

export default function PriceHistory({ name, partId }) {
  const [isOpen, setIsOpen] = useState(false)
  return (
    <details className="price-history" onToggle={(event) => setIsOpen(event.currentTarget.open)}>
      <summary aria-label={`${name} 1년 가격 보기`}>1년 가격 보기</summary>
      {isOpen && <History partId={partId} />}
    </details>
  )
}
