import { Link } from 'react-router'
import { AI_TASKS, GAME_GROUPS, PURPOSES, UHD, VIDEO_WORKS } from './options.js'

// S3, S5, S7, S8이 같이 쓰는 부품·판정 표시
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
  SHARED: '공유된 견적은 구매할 수 없어요. 견적으로 돌아가서 ‘이 견적으로 시작하기’를 눌러 주세요',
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
      {issues.map((issue, index) => (
        <Issue key={`${issue.check}-${index}`} issue={issue} />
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

const labelOf = (options, value) => options.find(([key]) => key === value)?.[1]
const resolutionOf = (value) => (value === 'UHD' ? UHD[1] : value)

export function describe({ purpose, game, video, localAi }) {
  const details = {
    GAME: () => [
      labelOf(GAME_GROUPS, game.gameGroup),
      resolutionOf(game.resolution),
      game.targetFps && `${game.targetFps}프레임`,
      game.rayTracing && '레이 트레이싱',
    ],
    VIDEO: () => [resolutionOf(video.resolution), labelOf(VIDEO_WORKS, video.work)],
    LOCAL_AI: () => [labelOf(AI_TASKS, localAi.task)],
  }[purpose]()
  return [labelOf(PURPOSES, purpose), ...details].filter(Boolean).join(' · ')
}

// pickUrl이 없으면 읽기 전용
export function Item({ item, pickUrl, children }) {
  const { price, substitute } = item
  return (
    <li className="build-item">
      <span className="build-kind">{KINDS[item.kind]}</span>
      <div>
        {item.name ?? item.customName ?? '모름'}
        {item.quantity > 1 && ` × ${item.quantity}`}
        {price?.soldOut && (
          <p className="build-soldout">
            {substitute ? (
              <>
                품절, 대체품 {substitute.name} ({difference(substitute.priceDiff, '더 들어요', '덜 들어요')})
              </>
            ) : (
              <>
                품절, 대체품이 없어요
                {pickUrl && (
                  <>
                    . 다른 부품을 골라 주세요 <Link to={pickUrl}>부품 바꾸기</Link>
                  </>
                )}
              </>
            )}
          </p>
        )}
      </div>
      <div className="build-price">
        {price ? won(price.amount) : '가진 부품'}
        {price && <PriceNotes price={price} />}
      </div>
      {children}
    </li>
  )
}
