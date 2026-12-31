import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { Demo, loadDecks, openDeck, saveDecks, TAGS } from '../decks.jsx'
import { PageHead, Thumb } from '../Demo.jsx'
import { TEAM_DECKS } from '../demos.js'
import { Pill, won } from '../parts.jsx'
import { request } from '../request.js'

export default function Decks() {
  const navigate = useNavigate()
  const [tab, setTab] = useState('전체')
  const [mine, setMine] = useState(loadDecks)
  const [seeds, setSeeds] = useState([])
  const [message, setMessage] = useState('')

  useEffect(() => {
    // 하나가 안 열려도 나머지는 보인다
    Promise.allSettled(TEAM_DECKS.map(async (deck) => ({ ...deck, id: deck.code, build: await request(`/builds/${deck.code}`) }))).then((results) => {
      results.filter(({ status }) => status === 'rejected').forEach(({ reason }) => console.error(reason))
      setSeeds(results.filter(({ status }) => status === 'fulfilled').map(({ value }) => value))
    })
  }, [])

  const run = (work) => work().catch((error) => {
    console.error(error)
    setMessage('덱을 열지 못했어요. 잠시 뒤에 다시 눌러 주세요')
  })
  const share = async (deck) => {
    const url = `${location.origin}/share/${deck.code}`
    setMessage(await navigator.clipboard.writeText(url).then(() => '덱 링크를 복사했어요', () => `이 링크를 복사해 주세요: ${url}`))
  }
  const remove = (deck) => {
    if (!confirm(`'${deck.name}' 덱을 지울까요?`)) return
    const left = loadDecks().filter(({ id }) => id !== deck.id)
    saveDecks(left)
    setMine(left)
    setMessage('덱을 지웠어요')
  }

  const show = (decks, isMine) =>
    decks.filter(({ tag }) => tab === '전체' || tag === tab).map((deck) => {
      const nameOf = (kind) => deck.build.items.find((item) => item.kind === kind)?.name ?? '고르지 않음'
      return (
        <article key={deck.id} className="d-card d-deck">
          <div className="d-deck-pictures">{['CASE', 'GPU', 'COOLER'].map((kind) => <Thumb key={kind} kind={kind} />)}</div>
          <p className="d-between"><strong>{deck.name}</strong><span className="d-tag">{deck.tag}</span></p>
          <p>{nameOf('GPU')}<br />{nameOf('CPU')}</p>
          <p className="d-between"><b>{won(deck.build.total)}</b>{deck.build.verdict && <Pill verdict={deck.build.verdict} />}</p>
          <div className="d-actions">
            {isMine ? (
              <button type="button" className="button button-primary" onClick={() => run(async () => navigate(`/pick?build=${await openDeck({ ...deck, isMine })}`))}>조립 화면에서 열기</button>
            ) : (
              <Link className="button button-primary" to={`/share/${deck.code}`}>덱 보기</Link>
            )}
            <button type="button" className="button" onClick={() => run(() => share(deck))}>링크 복사</button>
            {isMine && <button type="button" className="button" onClick={() => remove(deck)}>삭제</button>}
          </div>
        </article>
      )
    })
  const mineShown = show(mine, true)
  const seedsShown = show(seeds, false)
  const code = sessionStorage.getItem('build')
  return (
    <main>
      <PageHead title={<>내 덱 <Demo /></>} sub="덱은 이름을 붙여 저장한 부품 조합이에요. 목록은 이 브라우저에만 저장돼요.">
        <Link className="button button-primary" to={code ? `/builds/${code}` : '/quote'}>{code ? '내 견적에서 덱 저장하기' : '추천 받고 덱 만들기'}</Link>
      </PageHead>
      <div className="d-chips" role="group" aria-label="덱 종류">
        {['전체', ...TAGS].map((each) => <button key={each} type="button" aria-pressed={each === tab} onClick={() => setTab(each)}>{each}</button>)}
      </div>
      <p role="status">{message}</p>
      <h2>내가 저장한 덱</h2>
      <div className="d-decks">{mineShown.length ? mineShown : <p className="d-empty">{mine.length ? '이 종류로 저장한 덱이 없어요' : '아직 저장한 덱이 없어요. 3D 조립이나 내 견적에서 덱으로 저장해 보세요'}</p>}</div>
      <h2>예시 덱</h2>
      <div className="d-decks">{seedsShown.length ? seedsShown : <p className="d-empty">이 종류의 예시 덱은 없어요</p>}</div>
    </main>
  )
}
