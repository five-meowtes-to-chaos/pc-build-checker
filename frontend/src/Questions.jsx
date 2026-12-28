import { useEffect, useRef, useState } from 'react'
import { PartPicker } from './ownedParts.jsx'
import { KINDS } from './parts.jsx'
import './pages/Build.css'
import './pages/Pick.css'
import './pages/Upgrade.css'

// 고르기만 하면 되는 질문. 답은 그 부품의 규격 한 칸이 된다
const CHOICES = {
  ASK_RAM_TYPE: { kind: 'RAM', key: 'ramType', options: ['DDR4', 'DDR5'] },
  ASK_BOARD_SIZE: { kind: 'BOARD', key: 'formFactor', options: ['ATX', 'M-ATX', 'M-ITX'] },
}
const UNKNOWN = { unknown: true, name: '모름' }

// 답을 견적 요청(석민 초안 3-2)의 ownedItems에 더한다. 화면에만 쓰는 name은 뺀다
function addAnswer(items, { kind: asked, next }, { name, ...answer }) {
  const kind = CHOICES[next]?.kind ?? asked
  const others = items.filter((item) => item.kind !== kind)
  const known = items.find((item) => item.kind === kind && !item.unknown)
  const blank = { kind, quantity: 1, owned: true }
  if (CHOICES[next]) {
    const base = known ?? { ...blank, customName: `내 ${KINDS[kind]}` }
    return [...others, { ...base, customSpec: { ...base.customSpec, ...answer } }]
  }
  if (answer.unknown) return [...others, { ...(next === 'PICK_PRODUCT' ? known : undefined), kind, unknown: true }]
  return [...others, { ...blank, ...answer, ...(answer.partId && { assumed: false }) }]
}

function Question({ question: { kind, message, next }, candidates, answer, onAnswer }) {
  const heading = useRef(null)
  const choice = CHOICES[next]

  function choose(value) {
    onAnswer(value)
    heading.current.focus()
  }

  return (
    <section className="question">
      <h2 ref={heading} tabIndex={-1}>
        {message}
      </h2>
      {answer ? (
        <div className="upgrade-actions">
          <strong>{answer.name ?? answer.customName}</strong>
          <button type="button" className="button" aria-label={`${message} 다시 고르기`} onClick={() => choose(undefined)}>
            다시 고르기
          </button>
        </div>
      ) : (
        <>
          {choice ? (
            <div className="upgrade-actions">
              {choice.options.map((option) => (
                <button
                  key={option}
                  type="button"
                  className="button"
                  onClick={() => choose({ [choice.key]: option, name: option })}
                >
                  {option}
                </button>
              ))}
            </div>
          ) : (
            <>
              <button type="button" className="button" aria-label={`${KINDS[kind]} 몰라요`} onClick={() => choose(UNKNOWN)}>
                몰라요
              </button>
              <div className="pick-panel">
                {next === 'PICK_PRODUCT' && candidates ? (
                  <ul className="build-items upgrade-list">
                    {candidates.map(({ partId, name }) => (
                      <li key={partId} className="pick-part">
                        <span>{name}</span>
                        <button
                          type="button"
                          className="button"
                          aria-label={`${name} 고르기`}
                          onClick={() => choose({ partId, name })}
                        >
                          고르기
                        </button>
                      </li>
                    ))}
                  </ul>
                ) : (
                  <PartPicker kind={kind} onPick={choose} />
                )}
              </div>
            </>
          )}
        </>
      )}
    </section>
  )
}

// 서버가 준 질문을 준 순서대로 모두 보여 준다. 무엇을 물을지는 화면에서 판단하지 않는다
export default function Questions({ questions, candidates, ownedItems, isSending, failure, onSubmit, onBack }) {
  const [answers, setAnswers] = useState({})
  const title = useRef(null)
  const isDone = questions.every((_, index) => answers[index])

  useEffect(() => title.current.focus(), [])

  return (
    <>
      <h1 className="quote-title" ref={title} tabIndex={-1}>
        몇 가지만 더 알려 주세요
      </h1>
      {questions.map((question, index) => (
        <Question
          key={`${question.code}-${question.kind}`}
          question={question}
          candidates={candidates}
          answer={answers[index]}
          onAnswer={(answer) => setAnswers({ ...answers, [index]: answer })}
        />
      ))}
      <div className="upgrade-actions">
        <button
          type="button"
          className="button button-primary"
          disabled={!isDone || isSending}
          onClick={() =>
            onSubmit(questions.reduce((items, question, index) => addAnswer(items, question, answers[index]), ownedItems))
          }
        >
          바꿀 부품 찾기
        </button>
        <button type="button" className="button" onClick={onBack}>
          목표 다시 고르기
        </button>
      </div>
      <p className="quote-error" role="alert">
        {failure}
      </p>
    </>
  )
}
