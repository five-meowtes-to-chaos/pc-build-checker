import { Link } from 'react-router'
import Stage3D from '../Stage3D.jsx'
import { Credits } from './Check.jsx'
import './Check.css'

const SAMPLE = {
  CASE: { heightMm: 480, gpuMaxMm: 400, coolerMaxMm: 170, psuMaxMm: 200 },
  GPU: { lengthMm: 332, thickMm: 50, heightMm: 126 },
  COOLER: { type: 'AIR', widthMm: 125, depthMm: 92, heightMm: 155 },
}
const ALL = ['CPU', 'BOARD', 'RAM', 'PSU', 'COOLER', 'CASE', 'GPU']
const STEPS = [
  ['추천 받기', '용도와 예산을 고르면 맞는 조합을 골라 드려요', '/quote'],
  ['3D 조립', '부품을 케이스에 넣어 보고 걸리는 곳을 mm로 봐요', '/pick'],
  ['내 견적', '가격과 판정, 예상 성능을 한 번에 봐요', '/quote'],
  ['사러 가기', '부품만 사거나, 조립까지 맡길 수 있어요', '/quote'],
]

export default function Home() {
  return (
    <main className="d-home">
      <div className="d-hero">
        <div>
          <h1>
            고른 부품이
            <br />
            케이스에 들어가는지
            <br />
            사기 전에 보여 드려요
          </h1>
          <p>부품을 3D 케이스에 직접 넣어 보고, 걸리는 곳은 mm로 알려 드려요. 용도와 예산만 알려 주시면 맞는 조합도 골라 드려요.</p>
          <div className="d-actions">
            <Link className="button button-primary" to="/quote">추천 받기</Link>
            <Link className="button" to="/pick">3D로 조립하기</Link>
            <Link className="button" to="/upgrade">업그레이드</Link>
          </div>
        </div>
        <div className="d-hero-stage">
          <Stage3D dimensions={SAMPLE} kinds={ALL} />
          <div className="d-hero-tag">
            <p className="d-between"><b>모두 맞는 조합</b><span className="pill pill-pass">통과</span></p>
            <p className="d-between"><span>그래픽카드 길이</span><span>332 / 400mm</span></p>
            <small>예시 조합이에요</small>
          </div>
        </div>
      </div>
      <section className="d-band">
        <h2>네 단계면 끝나요</h2>
        <ol>
          {STEPS.map(([title, text, to], index) => (
            <li key={title}>
              <Link to={to}>
                <span>{index + 1}</span>
                <strong>{title}</strong>
                {text}
              </Link>
            </li>
          ))}
        </ol>
        <Link to="/accuracy">AI 정확도</Link>
        <Credits />
      </section>
    </main>
  )
}
