import { useRef, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router'
import './Quote.css'

const MIN_BUDGET = 80 // 만 원 (05 P6)

// 값은 석민 DB·API 초안 3-1, 3-2의 글자와 같다
const PURPOSES = [
  ['GAME', '게임'],
  ['VIDEO', '영상 편집'],
  ['LOCAL_AI', '로컬 AI', '내 PC에서 AI를 직접 돌려요'],
]
const GAME_GROUPS = [
  ['FPS', 'FPS 대전', '카운터 스트라이크 2, 발로란트'],
  ['BATTLE_ROYALE', '배틀로얄', '배틀그라운드, 에이펙스 레전드'],
  ['MMORPG', 'MMORPG', '로스트아크, 검은사막'],
  ['AAA', '최신 대작', '몬스터 헌터 와일즈, 사이버펑크 2077'],
  ['STRATEGY', '전략·시뮬레이션', '문명 VII, 시티즈: 스카이라인 II'],
  ['LIGHT', '가벼운 온라인 게임', '롤, 피파, 메이플'],
]
const FHD = ['FHD', 'FHD', '1920×1080']
const QHD = ['QHD', 'QHD', '2560×1440']
const UHD = ['UHD', '4K', '3840×2160']
const FPS_TARGETS = [['60', '60프레임'], ['144', '144프레임'], ['240', '240프레임']]
const RAY_TRACING = [['false', '끄기'], ['true', '켜기', '빛과 그림자가 더 진짜 같지만 프레임이 내려가요']]
const VIDEO_WORKS = [['CUT', '컷 편집'], ['COLOR', '색보정']]
const RUNS_LOCALLY = [['true', '내 PC에서 직접 돌려요'], ['false', 'ChatGPT·Claude 같은 서비스만 써요']]
const AI_TASKS = [['CHAT', '대화·요약'], ['CODING', '코딩 보조'], ['ADVANCED', '고급 대화·코딩'], ['IMAGE', '이미지 생성']]

function Choices({ legend, name, options, note, onChange }) {
  return (
    <fieldset className="choices">
      <legend>{legend}</legend>
      <div className="choices-list">
        {options.map(([value, label, hint]) => (
          <label key={value}>
            <input type="radio" name={name} value={value} required onChange={onChange && (() => onChange(value))} />
            <span>
              {label}
              {hint && <small>{hint}</small>}
            </span>
          </label>
        ))}
      </div>
      {note && <p className="quote-note">{note}</p>}
    </fieldset>
  )
}

// 석민 DB·API 초안 3-2의 모양. 예산은 원 단위로 보낸다
function toRequest(form, ownedItems) {
  const purpose = form.get('purpose')
  const request = { purpose, budget: form.get('budget') ? Number(form.get('budget')) * 10000 : null, ownedItems }
  if (purpose === 'GAME') {
    const gameGroup = form.get('gameGroup')
    request.game =
      gameGroup === 'LIGHT'
        ? { gameGroup }
        : {
            gameGroup,
            resolution: form.get('gameResolution'),
            targetFps: Number(form.get('targetFps')),
            rayTracing: form.get('rayTracing') === 'true', // 최신 대작이 아니면 묻지 않아서 false
          }
  }
  if (purpose === 'VIDEO') request.video = { resolution: form.get('videoResolution'), work: form.get('videoWork') }
  if (purpose === 'LOCAL_AI') request.localAi = { runsLocally: true, task: form.get('aiTask') }
  return request
}

export default function Quote() {
  const navigate = useNavigate()
  const ownedItems = useLocation().state?.ownedItems // S4가 읽은 부품을 넘겨주면 업그레이드
  const isUpgrade = Boolean(ownedItems)
  const [purpose, setPurpose] = useState()
  const [gameGroup, setGameGroup] = useState()
  const [runsLocally, setRunsLocally] = useState()
  const [budgetError, setBudgetError] = useState(false)
  const [isSending, setIsSending] = useState(false)
  const [failure, setFailure] = useState()
  const budgetRef = useRef(null)

  const serviceOnly = purpose === 'LOCAL_AI' && runsLocally === 'false'
  const isBudgetLow = () => !isUpgrade && budgetRef.current.value !== '' && Number(budgetRef.current.value) < MIN_BUDGET

  function choosePurpose(next) {
    setPurpose(next)
    setGameGroup(undefined)
    setRunsLocally(undefined)
  }

  async function submit(event) {
    event.preventDefault()
    if (isBudgetLow()) {
      setBudgetError(true)
      budgetRef.current.focus()
      return
    }
    setIsSending(true)
    setFailure(undefined)
    try {
      const response = await fetch('/api/recommendations', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(toRequest(new FormData(event.target), ownedItems ?? [])),
      })
      if (!response.ok) throw new Error(`recommendations ${response.status}`)
      const { result, options, minimumBudget } = await response.json()
      if (result === 'IMPOSSIBLE') {
        setFailure(`이 예산으로는 만들 수 없음. ${Math.ceil(minimumBudget / 10000)}만 원부터 만들 수 있어요`)
      } else {
        // shortcut: 업그레이드의 NO_CHANGE, NO_PERFORMANCE_DATA는 문구가 없어 아래 실패 안내로 간다. S4를 만들 때 나눈다.
        navigate(`/builds/${options[0].code}`)
      }
    } catch (error) {
      console.error(error)
      setFailure('견적을 만들지 못했어요. 잠시 뒤에 다시 눌러 주세요')
    }
    setIsSending(false)
  }

  return (
    <main>
      <Link to="/">홈으로</Link>
      <h1 className="quote-title">{isUpgrade ? '바꾼 PC로 무엇을 하실 건가요?' : 'PC로 무엇을 하실 건가요?'}</h1>
      <form className="quote-form" onSubmit={submit} onChange={() => setFailure(undefined)}>
        <Choices legend="용도" name="purpose" options={PURPOSES} onChange={choosePurpose} />

        {purpose === 'GAME' && (
          <Choices
            legend="주로 하는 게임"
            name="gameGroup"
            options={GAME_GROUPS}
            onChange={setGameGroup}
            note={gameGroup === 'LIGHT' && '가벼운 게임은 입문 등급으로 맞춰요'}
          />
        )}
        {gameGroup && gameGroup !== 'LIGHT' && (
          <>
            <Choices legend="모니터 해상도" name="gameResolution" options={[FHD, QHD, UHD]} />
            <Choices
              legend="목표 프레임"
              name="targetFps"
              options={FPS_TARGETS}
              note="165Hz나 180Hz 모니터를 쓰면 144프레임을 골라 주세요"
            />
          </>
        )}
        {gameGroup === 'AAA' && <Choices legend="레이 트레이싱" name="rayTracing" options={RAY_TRACING} />}

        {purpose === 'VIDEO' && (
          <>
            <Choices legend="편집할 영상 해상도" name="videoResolution" options={[FHD, UHD]} />
            <Choices legend="주로 하는 작업" name="videoWork" options={VIDEO_WORKS} />
          </>
        )}

        {purpose === 'LOCAL_AI' && (
          <Choices
            legend="내 PC에서 직접 돌리나요?"
            name="runsLocally"
            options={RUNS_LOCALLY}
            onChange={setRunsLocally}
            note={serviceOnly && '서비스만 쓰면 PC 성능과 거의 상관없어요. 다른 용도를 골라 주세요'}
          />
        )}
        {runsLocally === 'true' && <Choices legend="하고 싶은 일" name="aiTask" options={AI_TASKS} />}

        {purpose && !serviceOnly && (
          <>
            <div className="quote-budget">
              <label htmlFor="budget">예산{isUpgrade && ' (선택)'}</label>
              <div>
                <input
                  id="budget"
                  name="budget"
                  ref={budgetRef}
                  type="number"
                  inputMode="numeric"
                  min="1"
                  step="1"
                  required={!isUpgrade}
                  aria-invalid={budgetError}
                  aria-describedby="budget-note"
                  onBlur={() => setBudgetError(isBudgetLow())}
                  onChange={() => setBudgetError(false)}
                />
                만 원
              </div>
              <p id="budget-note" className={budgetError ? 'quote-error' : 'quote-note'} aria-live="polite">
                {budgetError
                  ? '예산은 80만 원부터 넣을 수 있어요'
                  : isUpgrade
                    ? '새로 살 부품 값만 더한 금액이에요. 비워 두면 목표를 넘는 가장 싼 부품을 찾아 드려요'
                    : '예: 150만 원이면 150'}
              </p>
            </div>
            <div>
              <button type="submit" disabled={isSending}>
                {isUpgrade ? '바꿀 부품 찾기' : '견적 받기'}
              </button>
              <p className="quote-error" role="alert">
                {failure}
              </p>
            </div>
          </>
        )}
      </form>
    </main>
  )
}
