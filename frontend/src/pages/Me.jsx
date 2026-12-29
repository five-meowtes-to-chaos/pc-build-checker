import { useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { Demo, loadDecks, openDeck, saveDecks } from '../decks.jsx'
import { PageHead } from '../Demo.jsx'
import { request } from '../request.js'

const PRESETS = [
  ['k7Qm2XwP9a', '모두 맞는 조합', (code) => `/builds/${code}/check`],
  ['n7Hw2CvT9q', '그래픽카드가 안 맞는 조합', (code) => `/builds/${code}/check`],
  ['f3Xb7KtP5z', '부품을 덜 고른 조합', (code) => `/pick?build=${code}`],
]

export default function Me() {
  const navigate = useNavigate()
  const [count, setCount] = useState(() => loadDecks().length)
  const [failure, setFailure] = useState('')
  const code = sessionStorage.getItem('build')

  async function open(sample, urlOf) {
    try {
      navigate(urlOf(await openDeck({ build: await request(`/demos/${sample}`) })))
    } catch (error) {
      console.error(error)
      setFailure('시연 조합을 열지 못했어요. 잠시 뒤에 다시 눌러 주세요')
    }
  }
  function clear() {
    if (!confirm('이 브라우저에 저장한 덱을 모두 지울까요?')) return
    saveDecks([])
    setCount(0)
  }

  return (
    <main>
      <PageHead title={<>마이페이지 <Demo /></>} sub="시연 조합과 저장한 덱을 여기서 열어요." />
      <div className="d-stack">
        <section className="d-card">
          <h2>시연 조합 바로 열기</h2>
          <p className="build-sub">발표 때 안 맞는 상황을 바로 보여 줄 수 있어요. 지금 내 견적이 이 조합으로 바뀌어요</p>
          <div className="d-actions">{PRESETS.map(([sample, name, urlOf]) => <button key={sample} type="button" className="button" onClick={() => open(sample, urlOf)}>{name}</button>)}</div>
          {failure && <p role="alert">{failure}</p>}
        </section>
        <section className="d-card">
          <h2>저장한 것</h2>
          <div className="d-actions">
            <Link className="button" to="/decks">내 덱 {count}개</Link>
            {code && <Link className="button" to={`/builds/${code}`}>내 견적</Link>}
            {count > 0 && <button type="button" className="button" onClick={clear}>덱 모두 지우기</button>}
          </div>
        </section>
      </div>
    </main>
  )
}
