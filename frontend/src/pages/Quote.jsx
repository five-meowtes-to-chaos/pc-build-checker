import { useRef, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router'
import { AI_TASKS, FHD, FPS_TARGETS, GAME_GROUPS, PURPOSES, QHD, RAY_TRACING, RUNS_LOCALLY, UHD, VIDEO_WORKS } from '../options.js'
import { PageHead } from '../Demo.jsx'
import Recommend from './Recommend.jsx'
import { KINDS } from '../parts.jsx'
import Questions from '../Questions.jsx'
import './Quote.css'

const MIN_BUDGET = 80 // 만 원 (05 P6)

export function Choices({ legend, name, options, note, chosen, onChange }) {
  return (
    <fieldset className="choices">
      <legend>{legend}</legend>
      <div className="choices-list">
        {options.map(([value, label, hint]) => (
          <label key={value}>
            <input type="radio" name={name} value={value} required defaultChecked={value === chosen} onChange={onChange && (() => onChange(value))} />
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
export function toRequest(form, ownedItems) {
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
  return useLocation().state?.ownedItems ? <Goal /> : <Recommend />
}

function Goal() {
  const navigate = useNavigate()
  const { ownedItems, candidates } = useLocation().state ?? {} // S4가 읽은 부품을 넘겨주면 업그레이드
  const isUpgrade = Boolean(ownedItems)
  const [purpose, setPurpose] = useState()
  const [gameGroup, setGameGroup] = useState()
  const [runsLocally, setRunsLocally] = useState()
  const [budgetError, setBudgetError] = useState(false)
  const [isSending, setIsSending] = useState(false)
  const [failure, setFailure] = useState()
  const [upgradeResult, setUpgradeResult] = useState()
  const [asked, setAsked] = useState() // 서버가 더 물은 질문과, 답을 더해 다시 보낼 요청
  const formRef = useRef(null)
  const budgetRef = useRef(null)

  const serviceOnly = purpose === 'LOCAL_AI' && runsLocally === 'false'
  const isBudgetLow = () => !isUpgrade && budgetRef.current.value !== '' && Number(budgetRef.current.value) < MIN_BUDGET

  function choosePurpose(next) {
    setPurpose(next)
    setGameGroup(undefined)
    setRunsLocally(undefined)
  }

  function clearResult() {
    setFailure(undefined)
    setUpgradeResult(undefined)
  }

  function backToGoal() {
    clearResult()
    formRef.current.querySelector('input:checked').focus()
  }

  async function submit(event) {
    event.preventDefault()
    if (isBudgetLow()) {
      setBudgetError(true)
      budgetRef.current.focus()
      return
    }
    send(toRequest(new FormData(event.target), ownedItems ?? []))
  }

  async function send(body) {
    setIsSending(true)
    clearResult()
    try {
      const response = await fetch('/api/recommendations', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(body),
      })
      if (!response.ok) throw new Error(`recommendations ${response.status}`)
      const { result, options, minimumBudget, questions, uncertain = [] } = await response.json()
      setAsked(result === 'NEED_INFO' ? { questions, body } : undefined)
      if (result === 'IMPOSSIBLE') {
        setFailure(`이 예산으로는 만들 수 없음. ${Math.ceil(minimumBudget / 10000)}만 원부터 만들 수 있어요`)
      } else if (result === 'NO_CHANGE' || result === 'NO_PERFORMANCE_DATA') {
        setUpgradeResult({ result, uncertain })
      } else if (result !== 'NEED_INFO') {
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
      {!asked && <PageHead title="업그레이드" sub={isUpgrade ? '바꾼 PC로 무엇을 하실 건가요?' : 'PC로 무엇을 하실 건가요?'} />}
      {asked && (
        <Questions
          key={JSON.stringify(asked.questions)}
          questions={asked.questions}
          candidates={candidates}
          ownedItems={asked.body.ownedItems}
          isSending={isSending}
          failure={failure}
          onSubmit={(items) => send({ ...asked.body, ownedItems: items })}
          onBack={() => setAsked(undefined)}
        />
      )}
      {/* 질문을 보는 동안에도 고른 목표가 남게 지우지 않고 숨긴다 */}
      <form className="d-card quote-form d-form" ref={formRef} hidden={Boolean(asked)} onSubmit={submit} onChange={clearResult}>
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
                    ? '새로 살 부품 값만 더한 금액이에요. 비워 두면 목표에 맞는 부품을 찾아 드려요'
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
              <div role="status">
                {upgradeResult?.result === 'NO_CHANGE' && (
                  <>
                    <p>지금은 바꿀 부품이 없어요. 쓰던 부품 그대로도 괜찮아요</p>
                    {upgradeResult.uncertain.map(({ kind, message }) => (
                      <p key={kind}>
                        {KINDS[kind]}: {message}
                      </p>
                    ))}
                    <button type="button" onClick={backToGoal}>
                      목표 다시 고르기
                    </button>
                  </>
                )}
                {upgradeResult?.result === 'NO_PERFORMANCE_DATA' && (
                  <>
                    <p>성능 자료가 없는 부품이 있어 추천하기 어려워요. 부품끼리 맞는지는 직접 골라서 확인할 수 있어요</p>
                    <Link to="/pick">직접 고르기</Link>
                  </>
                )}
              </div>
            </div>
          </>
        )}
      </form>
    </main>
  )
}
