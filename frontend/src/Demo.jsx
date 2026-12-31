// 여러 화면이 함께 쓰는 틀과 조각
import { useEffect, useState } from 'react'
import { Link, NavLink, useLocation, useSearchParams } from 'react-router'
import { KINDS, won } from './parts.jsx'
import { request } from './request.js'

const pictures = import.meta.glob('./thumbs/*.png', { eager: true, import: 'default' })
export const Thumb = ({ kind }) => <img className="d-thumb" src={pictures[`./thumbs/${kind}.png`]} alt="" />

export function PageHead({ title, sub, children }) {
  return (
    <header className="d-head">
      <div>
        <h1>{title}</h1>
        {sub && <p>{sub}</p>}
      </div>
      {children}
    </header>
  )
}

export function Meter({ total, budget }) {
  return (
    <>
      <div className={`d-meter ${total > budget ? 'over' : ''}`}>
        <span style={{ width: `${Math.min(100, (total / budget) * 100)}%` }} />
      </div>
      <p className="d-between">
        <span>예산 {won(budget)}</span>
        <span>{total > budget ? `${won(total - budget)} 넘어요` : `${won(budget - total)} 남아요`}</span>
      </p>
    </>
  )
}

// 예산이 많이 남아도 오류가 아니라고 알려 준다 (01 5-1). 가벼운 게임은 성능 판정이 없어 용도로 본다
export function BudgetLeft({ build: { budget, total, siblingCode, performance, conditions, upgrade, items, purchase } }) {
  const left = budget - total
  const isEnough = performance?.level === 'GOOD' || conditions?.game?.gameGroup === 'LIGHT'
  // 목표에 조금 모자란데 돈이 남으면, 급 표가 여기까지만 골라서 남은 것이라고 알려 준다. CPU 프레임이 같거나 낮으면 그래픽카드를 바꿔도 안 올라서 뺀다
  const canGoFaster = performance?.level === 'OK' && performance.gpuFps != null && performance.gpuFps < performance.cpuFps
  // 가진 부품이나 빈 자리 때문에 남은 돈은 목표에 충분해서 남은 것이 아니다
  const isCheaperByEdit = items.some(({ owned }) => owned) || purchase.missing.length > 0
  if (left < 500000 || siblingCode || upgrade || !(isEnough || canGoFaster) || isCheaperByEdit) return null
  const amount = `${Math.round(left / 10000).toLocaleString('ko-KR')}만 원`
  return canGoFaster
    ? <p>고른 목표에 맞춘 등급으로 골라서 예산이 약 {amount} 남아요. 그래픽카드를 더 좋은 것으로 바꾸면 프레임을 더 올릴 수 있어요</p>
    : <p>고른 목표에 충분해서 더 비싼 부품은 권하지 않았어요. 예산이 약 {amount} 남아요</p>
}

export function Tiles({ items }) {
  return (
    <div className="d-tiles">
      {items.map((item, index) => (
        <div key={`${item.kind}-${index}`}>
          <Thumb kind={item.kind} />
          <span>
            <small>{KINDS[item.kind]}</small>
            {item.name ?? item.customName ?? '모름'}
          </span>
          <em>{item.price ? `${Math.round(item.price.amount / 10000)}만 원` : '가진 부품'}</em>
        </div>
      ))}
    </div>
  )
}

// 마지막으로 본 견적을 기억해 위쪽 메뉴가 그 견적으로 간다
export function Shell({ children }) {
  const { pathname } = useLocation()
  const [params] = useSearchParams()
  const here = pathname.match(/^\/builds\/([^/]+)/)?.[1] ?? params.get('build')
  if (here) sessionStorage.setItem('build', here)
  const code = here ?? sessionStorage.getItem('build')
  const [total, setTotal] = useState()

  useEffect(() => {
    if (!code) return
    const load = () => request(`/builds/${code}`).then((build) => setTotal(build.total), () => setTotal(undefined))
    load()
    addEventListener('build-changed', load)
    return () => removeEventListener('build-changed', load)
  }, [code, pathname])

  const quote = code ? `/builds/${code}` : '/quote'
  const pick = code ? `/pick?build=${code}` : '/pick'
  const steps = [
    ['추천 받기', '/quote'],
    ['3D 조립', pick],
    ['내 견적', quote],
    ['사러 가기', code ? `/builds/${code}/purchase` : '/quote'],
  ]
  const at = pathname === '/quote' ? 0 : pathname === '/pick' || pathname.endsWith('/check') ? 1 : pathname.endsWith('/purchase') ? 3 : pathname.startsWith('/builds/') ? 2 : -1
  const on = (index) => (at === index ? 'on' : undefined)
  return (
    <>
      <header className="d-top">
        <Link className="d-logo" to="/">
          <i />
          맞춤PC
        </Link>
        <nav aria-label="주 메뉴">
          <NavLink to="/" className={({ isActive }) => (isActive ? 'on' : undefined)}>홈</NavLink>
          <Link to="/quote" className={on(0)}>추천 받기</Link>
          <Link to={pick} className={on(1)}>3D 조립</Link>
          <Link to={quote} className={on(2)}>내 견적</Link>
          <NavLink to="/upgrade" className={({ isActive }) => (isActive ? 'on' : undefined)}>업그레이드</NavLink>
          <NavLink to="/decks" className={({ isActive }) => (isActive ? 'on' : undefined)}>내 덱</NavLink>
          <NavLink to="/me" className={({ isActive }) => (isActive ? 'on' : undefined)}>마이페이지</NavLink>
        </nav>
        {code && total !== undefined && (
          <Link className="d-total" to={quote}>
            <i /> 내 견적 <b>{won(total)}</b>
          </Link>
        )}
      </header>
      <div className="d-bar">
        <ol>
          {steps.map(([label, to], index) => (
            <li key={label} className={index === at ? 'now' : index < at ? 'done' : undefined}>
              <Link to={to} aria-current={index === at ? 'step' : undefined}>
                <span>{index + 1}</span>
                <b>{label}</b>
              </Link>
            </li>
          ))}
        </ol>
      </div>
      {children}
    </>
  )
}
