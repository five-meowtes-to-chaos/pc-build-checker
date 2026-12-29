import { useEffect, useState } from 'react'
import { PageHead } from '../Demo.jsx'
import { request } from '../request.js'
import './Accuracy.css'

// 숫자는 시험 개수 · 목표 · 측정 날짜와 같이만 보여 준다. 목표에 못 미친 지표도 숨기지 않는다 (05 P21)
const number = (value, unit) => `${value.toLocaleString('ko-KR', { maximumFractionDigits: 1 })}${unit === '%' ? '%' : unit}`

function targetOf({ target, unit, comparison }) {
  if (comparison === 'NONE') return '목표 없이 숫자만 보고해요'
  const exact = (comparison === 'AT_MOST' && target === 0) || (unit === '%' && target === 100)
  return `목표 ${number(target, unit)}${exact ? '' : comparison === 'AT_LEAST' ? ' 이상' : ' 이하'}`
}

function dayOf(measuredOn) {
  const [, month, day] = measuredOn.split('-').map(Number)
  return `${month}/${day} 측정`
}

function Result({ metric }) {
  const { value, unit, cases, caseUnit, measuredOn, passed } = metric
  const count = cases == null ? null : `${cases}${caseUnit}`
  if (value == null) {
    return (
      <p className="accuracy-line">
        <span className="accuracy-wait">측정 전</span> {targetOf(metric)}{count && ` · 시험 ${count}`}
      </p>
    )
  }
  return (
    <p className="accuracy-line">
      <b className="accuracy-value">{count && unit === '%' ? `${count} 중 ${number(value, unit)}` : number(value, unit)}</b>{' '}
      ({targetOf(metric)}{count && unit !== '%' ? `, 시험 ${count}` : ''}, {dayOf(measuredOn)})
      {passed != null && <span className={passed ? 'accuracy-pass' : 'accuracy-miss'}>{passed ? '달성' : '못 미침'}</span>}
    </p>
  )
}

function Metric({ metric }) {
  return (
    <li className="d-card accuracy-metric">
      <h3>{metric.name}</h3>
      <Result metric={metric} />
      {metric.details.map((detail) => (
        <div key={detail.key} className="accuracy-detail">
          <span>{detail.name}</span>
          <Result metric={detail} />
        </div>
      ))}
      {metric.note && <p className="build-sub">{metric.note}</p>}
    </li>
  )
}

export default function Accuracy() {
  const [result, setResult] = useState(null)
  const [failure, setFailure] = useState(null)

  useEffect(() => {
    request('/accuracy')
      .then(setResult)
      .catch((error) => {
        console.error(error)
        setFailure('결과를 불러오지 못했어요. 잠시 뒤에 다시 열어 주세요')
      })
  }, [])

  return (
    <main>
      <PageHead title="AI 정확도" sub="AI가 얼마나 정확한지 잰 결과를 그대로 보여 드려요." />
      {!result ? (
        <p role="status">{failure ?? '결과를 불러오는 중이에요'}</p>
      ) : (
        <div className="d-stack">
          {!result.measured && <div className="d-card accuracy-notice">1/14에 측정 결과를 올려요. 아래는 재는 방법과 목표예요</div>}
          <section>
            <h2 className="accuracy-title">AI 지표</h2>
            <ul className="accuracy-list">{result.metrics.map((metric) => <Metric key={metric.key} metric={metric} />)}</ul>
          </section>
          <section>
            <h2 className="accuracy-title">커뮤니티 견적과 비교</h2>
            <p className="build-sub">커뮤니티 견적 요청 글 20개의 조건을 넣어 판매처 견적, 회원 댓글과 비교해요</p>
            <ul className="accuracy-list">{result.community.map((metric) => <Metric key={metric.key} metric={metric} />)}</ul>
          </section>
        </div>
      )}
    </main>
  )
}
