import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router'
import { Demo } from '../decks.jsx'
import { BudgetLeft, Meter, PageHead, Tiles } from '../Demo.jsx'
import { AI_TASKS, FHD, FPS_TARGETS, GAME_GROUPS, PURPOSES, QHD, RAY_TRACING, RUNS_LOCALLY, UHD, VIDEO_WORKS } from '../options.js'
import { describe, won } from '../parts.jsx'
import { request } from '../request.js'
import { Choices, toRequest } from './Quote.jsx'
import './Build.css'

const LEVELS = { GOOD: ['쾌적', 'pass'], OK: ['가능', 'warn'], HARD: ['버거움', 'fail'] }
const PRIORITIES = [
  ['VALUE', '가성비', '목표 성능을 가장 싸게'],
  ['PERFORMANCE', '성능 우선', '예산 안에서 가장 빠르게'],
  ['QUIET', '조용하게', '큰 쿨러, 저소음 케이스'],
  ['SMALL', '작게', '책상 위에 두는 미니 ITX'],
]
const VARIANTS = { IN_BUDGET: '예산 안 최선', MEET_GOAL: '목표 맞춤' }

function Result({ options }) {
  const [code, setCode] = useState(options[0].code)
  const [build, setBuild] = useState()
  useEffect(() => {
    let isOld = false
    request(`/builds/${code}`).then((loaded) => isOld || setBuild(loaded), console.error)
    return () => {
      isOld = true
    }
  }, [code])
  if (!build) return <p role="status">조합을 만드는 중이에요</p>
  const { performance, conditions, budget, total } = build
  const level = LEVELS[performance?.level]
  return (
    <section className="d-result">
      <div className="d-plate">
        {options.length > 1 && (
          <div className="d-variants">
            {options.map((option) => (
              <button key={option.code} type="button" aria-pressed={option.code === code} onClick={() => setCode(option.code)}>
                {VARIANTS[option.variant]}
              </button>
            ))}
          </div>
        )}
        <div className="d-between">
          <div>
            <h2>추천 조합은 이거예요</h2>
            <p>{conditions && describe(conditions)}</p>
          </div>
          <strong className="d-big">{won(total)}</strong>
        </div>
        {budget != null && <Meter total={total} budget={budget} />}
        <BudgetLeft build={build} />
        {level && (
          <p>
            <span className={`pill pill-${level[1]}`}>{level[0]}</span>
            {performance.value != null && ` 예상 ${performance.value}${performance.unit === 'fps' ? '프레임' : performance.unit}`}
          </p>
        )}
      </div>
      <Tiles items={build.items} />
      <div className="d-actions">
        <Link className="button button-primary" to={`/pick?build=${code}`}>이 조합으로 3D 조립</Link>
        <Link className="button" to={`/builds/${code}`}>내 견적 보기</Link>
      </div>
    </section>
  )
}

// 서버가 부를 때마다 견적을 저장해서, 버튼을 눌렀을 때만 부른다
export default function Recommend() {
  const turn = useRef(0)
  const [purpose, setPurpose] = useState('GAME')
  const [gameGroup, setGameGroup] = useState('BATTLE_ROYALE')
  const [runsLocally, setRunsLocally] = useState('true')
  const [budget, setBudget] = useState(300)
  const [result, setResult] = useState()
  const [isSending, setIsSending] = useState(false)
  const isServiceOnly = purpose === 'LOCAL_AI' && runsLocally === 'false'

  // 조건이 바뀌면 앞 결과를 지운다. 아직 오는 중인 답도 turn이 달라져 버려진다
  function clearResult() {
    turn.current += 1
    setResult(undefined)
    setIsSending(false)
  }

  async function recommend(event) {
    event.preventDefault()
    const mine = ++turn.current
    setResult(undefined)
    setIsSending(true)
    let found
    try {
      const body = toRequest(new FormData(event.target), [])
      const answer = await request('/recommendations', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) })
      found = answer.result === 'IMPOSSIBLE' ? { message: `이 예산으로는 만들 수 없음. ${Math.ceil(answer.minimumBudget / 10000)}만 원부터 만들 수 있어요` } : { options: answer.options }
    } catch (error) {
      console.error(error)
      found = { message: '견적을 만들지 못했어요. 잠시 뒤에 다시 눌러 주세요' }
    }
    if (turn.current !== mine) return
    setResult(found)
    setIsSending(false)
  }

  const guide = isServiceOnly
    ? '서비스만 쓰면 PC 성능과 거의 상관없어요. 다른 용도를 골라 주세요'
    : isSending
      ? '조합을 만드는 중이에요'
      : '조건을 고르고 추천 받기를 눌러 주세요'

  return (
    <main>
      <PageHead title="추천 받기" sub="용도와 예산을 고르고 추천 받기를 누르면 맞는 조합을 골라 드려요." />
      <section className="d-card d-form d-kinds d-priorities">
        <Choices legend={<>무엇을 가장 중요하게 볼까요 <Demo /></>} name="priority" options={PRIORITIES} chosen="VALUE" />
        <p className="build-sub">시연용이라 고른 기준은 아직 추천 결과에 반영되지 않아요</p>
      </section>
      <div className="d-rec">
        <form className="d-card quote-form d-form" onSubmit={recommend} onChange={clearResult}>
          <div className="d-kinds">
            <Choices legend="무엇을 하실 건가요" name="purpose" options={PURPOSES} chosen="GAME" onChange={setPurpose} />
          </div>
          {purpose === 'GAME' && <Choices legend="자주 하는 게임" name="gameGroup" options={GAME_GROUPS} chosen={gameGroup} onChange={setGameGroup} />}
          {purpose === 'GAME' && gameGroup === 'LIGHT' && <p className="quote-note">가벼운 게임은 입문 등급으로 맞춰요</p>}
          {purpose === 'GAME' && gameGroup !== 'LIGHT' && (
            <>
              <Choices legend="모니터 해상도" name="gameResolution" options={[FHD, QHD, UHD]} chosen="QHD" />
              <Choices legend="목표 프레임" name="targetFps" options={FPS_TARGETS} chosen="144" />
            </>
          )}
          {purpose === 'GAME' && gameGroup === 'AAA' && <Choices legend="레이 트레이싱" name="rayTracing" options={RAY_TRACING} chosen="false" />}
          {purpose === 'VIDEO' && (
            <>
              <Choices legend="편집할 영상 해상도" name="videoResolution" options={[FHD, UHD]} chosen="UHD" />
              <Choices legend="주로 하는 작업" name="videoWork" options={VIDEO_WORKS} chosen="CUT" />
            </>
          )}
          {purpose === 'LOCAL_AI' && <Choices legend="내 PC에서 직접 돌리나요?" name="runsLocally" options={RUNS_LOCALLY} chosen={runsLocally} onChange={setRunsLocally} />}
          {purpose === 'LOCAL_AI' && !isServiceOnly && <Choices legend="하고 싶은 일" name="aiTask" options={AI_TASKS} chosen="CHAT" />}
          <label className="d-budget">
            예산
            <strong>{won(budget * 10000)}</strong>
            <input type="range" name="budget" min="80" max="600" step="10" value={budget} onChange={(event) => setBudget(Number(event.target.value))} />
          </label>
          <button type="submit" className="button button-primary" disabled={isSending || isServiceOnly}>
            추천 받기
          </button>
        </form>
        <div className="d-card d-result-card" aria-live="polite">
          {result?.options ? <Result options={result.options} /> : <p>{result?.message ?? guide}</p>}
        </div>
      </div>
    </main>
  )
}
