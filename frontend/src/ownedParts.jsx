import { useEffect, useState } from 'react'
import { CustomCase } from './pages/Pick.jsx'
import { KINDS } from './parts.jsx'
import { request } from './request.js'

// S4의 고치기와 S2의 더 묻는 질문이 같이 쓰는, 가진 부품을 고르는 칸
const SOCKET = { name: 'socket', label: '소켓', options: ['AM4', 'AM5', 'LGA1151', 'LGA1151v2', 'LGA1200', 'LGA1700', 'LGA1851'] }
// 이름은 DB 칸 이름의 영어 낙타 표기 (석민 DB·API 초안 3-4)
const SPECS = {
  CPU: [SOCKET],
  BOARD: [SOCKET],
  RAM: [
    { name: 'totalGb', label: '총 용량 (GB)', required: true },
    { name: 'ramType', label: '램 종류', options: ['DDR4', 'DDR5'] },
  ],
  GPU: [
    { name: 'lengthMm', label: '길이 (mm)' },
    { name: 'heightMm', label: '높이 (mm)' },
    { name: 'thickMm', label: '두께 (mm)' },
  ],
  PSU: [
    { name: 'watt', label: '용량 (W)', required: true },
    { name: 'lengthMm', label: '길이 (mm)' },
  ],
  COOLER: [
    { name: 'coolerType', label: '종류', options: ['AIR', 'LIQUID'] },
    { name: 'tdpW', label: '식힐 수 있는 발열 (W)' },
    { name: 'heightMm', label: '높이 (mm)' },
  ],
}
const LABELS = { AIR: '공랭', LIQUID: '수랭' }

function PartSearch({ kind, onPick }) {
  const [parts, setParts] = useState()
  const [isFailed, setIsFailed] = useState(false)
  const [search, setSearch] = useState('')

  useEffect(() => {
    const controller = new AbortController()
    request(`/parts?${new URLSearchParams({ kind, sort: 'price', owned: true })}`, { signal: controller.signal })
      .then((body) => setParts(body.parts))
      .catch((error) => {
        if (controller.signal.aborted) return
        console.error(error)
        setIsFailed(true)
      })
    return () => controller.abort()
  }, [kind])

  if (isFailed) return <p className="pick-error">부품을 불러오지 못했어요. 잠시 뒤에 다시 열어 주세요</p>
  if (!parts) return <p role="status">부품을 불러오는 중이에요</p>

  const words = search.toLowerCase().split(/\s+/)
  const shown = parts.filter(({ name }) => words.every((word) => name.toLowerCase().includes(word)))
  return (
    <>
      <input
        type="search"
        aria-label={`${KINDS[kind]} 이름으로 찾기`}
        placeholder="이름으로 찾기"
        value={search}
        onChange={(event) => setSearch(event.target.value)}
      />
      {shown.length === 0 && <p>찾는 부품이 없어요</p>}
      <ul className="build-items upgrade-list">
        {shown.map(({ partId, name }) => (
          <li key={partId} className="pick-part">
            <span>{name}</span>
            <button type="button" className="button" aria-label={`${name} 고르기`} onClick={() => onPick({ partId, name })}>
              고르기
            </button>
          </li>
        ))}
      </ul>
    </>
  )
}

export function SpecForm({ kind, item, onPick }) {
  function submit(event) {
    event.preventDefault()
    const form = new FormData(event.target)
    const customSpec = {}
    for (const { name: key, options } of SPECS[kind]) {
      const value = form.get(key) || null
      customSpec[key] = options ? value : value && Number(value)
    }
    const customName = kind === 'RAM' ? `${customSpec.totalGb}GB` : form.get('customName').trim() || `내 ${KINDS[kind]}`
    onPick({ customName, customSpec })
  }

  return (
    <form className="upgrade-spec" onSubmit={submit}>
      {kind !== 'RAM' && (
        <label>
          제품 이름
          <input name="customName" defaultValue={item?.customName ?? ''} />
        </label>
      )}
      {SPECS[kind].map(({ name: key, label, options, required }) => (
        <label key={key}>
          {label}
          {options ? (
            <select name={key} defaultValue={item?.customSpec?.[key] ?? ''}>
              <option value="">모름</option>
              {options.map((option) => (
                <option key={option} value={option}>
                  {LABELS[option] ?? option}
                </option>
              ))}
            </select>
          ) : (
            <input name={key} type="number" inputMode="decimal" step="any" min="1" required={required} defaultValue={item?.customSpec?.[key] ?? ''} />
          )}
        </label>
      ))}
      <button type="submit" className="button">
        이대로 넣기
      </button>
    </form>
  )
}

export function PartPicker({ kind, item, isSpecOpen, onPick }) {
  return (
    <>
      <PartSearch kind={kind} onPick={onPick} />
      {kind === 'CASE' ? (
        <CustomCase onPick={onPick} />
      ) : (
        <details className="pick-custom" open={isSpecOpen}>
          <summary>목록에 없어요. 아는 규격만 넣을게요</summary>
          <SpecForm kind={kind} item={item} onPick={onPick} />
        </details>
      )}
    </>
  )
}
