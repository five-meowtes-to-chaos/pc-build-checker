// 시연용: 덱 목록은 이 브라우저(localStorage)에만 저장한다. 덱마다 저장할 때 만든 공유 사본의 주소(code)가 있다
import { useRef, useState } from 'react'
import { request } from './request.js'

export const TAGS = ['게임용', '작업용', 'AI용', '사무용', '꾸미기']

export function loadDecks() {
  try {
    // 주소 없이 저장한 옛 덱은 서버에서 열 수 없어서 뺀다
    return (JSON.parse(localStorage.getItem('decks')) ?? []).filter(({ code }) => code)
  } catch {
    return []
  }
}
export const saveDecks = (decks) => localStorage.setItem('decks', JSON.stringify(decks))

// 공유 사본으로 새 견적을 만든다. 사본은 고칠 수 없어서 덱은 바뀌지 않는다
export async function openDeck(deck) {
  const build = await request(`/builds/${deck.code}/copy`, { method: 'POST' })
  if (deck.isMine) sessionStorage.setItem('editing', JSON.stringify({ id: deck.id, code: build.code }))
  return build.code
}

export function Demo() {
  return <span className="d-demo">시연용</span>
}

export function SaveDeck({ build, className = 'button' }) {
  const dialog = useRef(null)
  const [message, setMessage] = useState('')
  const [isSaving, setIsSaving] = useState(false)
  const editing = JSON.parse(sessionStorage.getItem('editing') ?? 'null')
  const old = editing?.code === build.code ? loadDecks().find(({ id }) => id === editing.id) : undefined
  const tag = old?.tag ?? { VIDEO: '작업용', LOCAL_AI: 'AI용' }[build.conditions?.purpose] ?? '게임용'

  async function submit(event) {
    event.preventDefault()
    const form = new FormData(event.target)
    const isNew = !old || event.nativeEvent.submitter?.value === 'new'
    const name = form.get('name').trim() || '이름 없는 덱'
    setIsSaving(true)
    try {
      const { code } = await request(`/builds/${build.code}/share`, { method: 'POST' })
      // 카드에 보이는 부품과 총액도 공유 사본의 것을 쓴다. 다른 탭에서 견적을 바꿨으면 화면의 build는 옛것이다
      const deck = { id: isNew ? crypto.randomUUID() : old.id, name, tag: form.get('tag'), code, build: await request(`/builds/${code}`) }
      const decks = loadDecks()
      saveDecks(isNew ? [deck, ...decks] : decks.map((each) => (each.id === deck.id ? deck : each)))
      sessionStorage.setItem('editing', JSON.stringify({ id: deck.id, code: build.code }))
      setMessage(`'${name}' 덱에 저장했어요`)
    } catch (error) {
      console.error(error)
      setMessage('덱을 저장하지 못했어요. 잠시 뒤에 다시 눌러 주세요')
    }
    setIsSaving(false)
    dialog.current?.close()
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
            {old && <button className="button" value="new" disabled={isSaving}>새 덱으로 저장</button>}
            <button className="button button-primary" value="ok" disabled={isSaving}>저장</button>
          </div>
        </form>
      </dialog>
    </>
  )
}
