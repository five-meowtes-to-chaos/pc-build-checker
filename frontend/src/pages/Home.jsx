import { Link } from 'react-router'
import './Home.css'

const STARTS = [
  { to: '/quote', title: '목적 견적', text: '용도와 예산만 고르면 견적을 만들어 드려요' },
  { to: '/pick', title: '직접 고르기', text: '부품을 하나씩 골라서 서로 맞는지 확인해요' },
  { to: '/upgrade', title: '업그레이드', text: '지금 쓰는 PC에서 바꿀 부품을 찾아 드려요' },
]

export default function Home() {
  return (
    <main>
      <h1>
        고른 부품이 <span className="home-nowrap">케이스에 들어가는지</span>
        <br />
        사기 전에 보여 드려요
      </h1>
      <p className="home-lead">3D로 조립해 보고, 걸리는 곳은 몇 mm인지 알려 드려요.</p>
      <ul className="home-starts">
        {STARTS.map(({ to, title, text }) => (
          <li key={to}>
            <Link to={to}>
              <strong>{title}</strong>
              {text}
            </Link>
          </li>
        ))}
      </ul>
      <Link className="home-accuracy" to="/accuracy">
        AI 정확도
      </Link>
    </main>
  )
}
