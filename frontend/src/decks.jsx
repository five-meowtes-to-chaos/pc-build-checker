// 시연용: 덱은 이 브라우저(localStorage)에만 저장한다
import { useRef, useState } from 'react'
import { request } from './request.js'

export const TAGS = ['게임용', '작업용', 'AI용', '사무용', '꾸미기']

export function loadDecks() {
  try {
    return JSON.parse(localStorage.getItem('decks')) ?? []
  } catch {
    return []
  }
}
export const saveDecks = (decks) => localStorage.setItem('decks', JSON.stringify(decks))

// 덱에 든 부품으로 새 견적을 만든다. 덱은 고치지 않는다
export async function openDeck(deck) {
  const build = await request('/decks', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(deck.build) })
  if (deck.isMine) sessionStorage.setItem('editing', JSON.stringify({ id: deck.id, code: build.code }))
  return build.code
}

export function Demo() {
  return <span className="d-demo">시연용</span>
}

export function SaveDeck({ build, className = 'button' }) {
  const dialog = useRef(null)
  const [message, setMessage] = useState('')
  const editing = JSON.parse(sessionStorage.getItem('editing') ?? 'null')
  const old = editing?.code === build.code ? loadDecks().find(({ id }) => id === editing.id) : undefined
  const tag = old?.tag ?? { VIDEO: '작업용', LOCAL_AI: 'AI용' }[build.conditions?.purpose] ?? '게임용'

  function submit(event) {
    event.preventDefault()
    const form = new FormData(event.target)
    const isNew = !old || event.nativeEvent.submitter?.value === 'new'
    const name = form.get('name').trim() || '이름 없는 덱'
    const deck = { id: isNew ? crypto.randomUUID() : old.id, name, tag: form.get('tag'), build }
    const decks = loadDecks()
    saveDecks(isNew ? [deck, ...decks] : decks.map((each) => (each.id === deck.id ? deck : each)))
    sessionStorage.setItem('editing', JSON.stringify({ id: deck.id, code: build.code }))
    dialog.current.close()
    setMessage(`'${name}' 덱에 저장했어요`)
  }

  return (
    <>
      <button type="button" className={className} onClick={() => { setMessage(''); dialog.current.showModal() }}>
        {old ? '덱에 저장' : '덱으로 저장'}
      </button>
      {message && <p className="d-toast" role="status">{message}</p>}
      <dialog ref={dialog} className="d-dialog" aria-label="덱으로 저장">
        <form key={old?.id} onSubmit={submit}>
          <h2>{old ? '덱 고치기' : '덱으로 저장'} <Demo /></h2>
          <label>
            이름
            <input name="name" maxLength="40" defaultValue={old?.name ?? `나의 ${tag} PC`} />
          </label>
          <fieldset className="d-chips">
            <legend>종류</legend>
            {TAGS.map((each) => (
              <label key={each}><input type="radio" name="tag" value={each} defaultChecked={each === tag} />{each}</label>
            ))}
          </fieldset>
          <div className="d-actions">
            <button type="button" className="button" onClick={() => dialog.current.close()}>취소</button>
            {old && <button className="button" value="new">새 덱으로 저장</button>}
            <button className="button button-primary" value="ok">저장</button>
          </div>
        </form>
      </dialog>
    </>
  )
}
