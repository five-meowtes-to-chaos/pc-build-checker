// S3, S5, S7이 같이 쓰는 부품·판정 표시
export const KINDS = {
  CPU: 'CPU',
  BOARD: '메인보드',
  RAM: '램',
  STORAGE: '저장장치',
  PSU: '파워',
  COOLER: '쿨러',
  CASE: '케이스',
  GPU: '그래픽카드',
}
export const VERDICTS = { PASS: '통과', WARN: '주의', FAIL: '불가' }
export const PURCHASE_CLOSED = {
  NOT_CHECKED: '간섭 확인을 먼저 해 주세요',
  CHANGED: '부품이 바뀌었어요. 간섭 확인을 다시 해 주세요',
  FAIL: '안 맞는 부품이 있어서 구매할 수 없어요',
}
const TRENDS = { LOW: '싼 편', HIGH: '비싼 편' }

export const won = (amount) => `${amount.toLocaleString('ko-KR')}원`
export const difference = (amount, more, less) => (amount < 0 ? `${won(-amount)} ${less}` : `${won(amount)} ${more}`)

export function Pill({ verdict }) {
  return <span className={`pill pill-${verdict.toLowerCase()}`}>{VERDICTS[verdict]}</span>
}

function Issue({ issue }) {
  return (
    <li>
      <Pill verdict={issue.verdict} /> {issue.message}
      {issue.fixes?.length > 0 && (
        <ul className="build-fixes">
          {issue.fixes.map((fix) => (
            <li key={fix.partId}>
              {KINDS[fix.kind]} → {fix.name}: {VERDICTS[fix.verdictAfter]},{' '}
              {difference(fix.priceDiff, '더 들어요', '덜 들어요')}
            </li>
          ))}
        </ul>
      )}
    </li>
  )
}

export function Issues({ issues }) {
  if (issues.length === 0) return null
  return (
    <ul className="build-issues">
      {issues.map((issue) => (
        <Issue key={issue.check} issue={issue} />
      ))}
    </ul>
  )
}

export function MissingParts({ missing }) {
  return (
    <p>
      {missing.map((kind) => KINDS[kind]).join(', ')}
      {missing.at(-1) === 'RAM' ? '을' : '를'} 골라 주세요
    </p>
  )
}

export function PriceNotes({ price }) {
  const [, month, day] = price.date.split('-').map(Number)
  return (
    <>
      {price.stale && (
        <small>
          {month}/{day} 기준
        </small>
      )}
      {TRENDS[price.trend] && <small>{TRENDS[price.trend]}</small>}
    </>
  )
}
