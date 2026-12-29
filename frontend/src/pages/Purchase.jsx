import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router'
import { PageHead, Thumb } from '../Demo.jsx'
import { Issues, KINDS, Pill, PURCHASE_CLOSED, won } from '../parts.jsx'
import { request } from '../request.js'
import './Build.css'
import './Purchase.css'

function shippingOf(fee) {
  if (fee == null) return '배송비는 쇼핑몰에서 확인'
  return fee === 0 ? '무료 배송' : `배송비 ${won(fee)}`
}

function Mall({ mall, item }) {
  return (
    <li className="purchase-mall">
      <Thumb kind={item.kind} />
      <p>
        <span className="build-kind">{KINDS[item.kind]}</span> {item.name}
      </p>
      {/* 서버가 싼 순서로 준다. 화면에서 순서를 바꾸지 않는다 (05 P4) */}
      <ol>
        {mall.offers.map((offer, index) => (
          <li key={index}>
            <span>{offer.mallName}</span>
            <small>{shippingOf(offer.shippingFee)}</small>
            <strong>{won(offer.amount)}</strong>
          </li>
        ))}
      </ol>
      {item.price?.soldOut ? (
        <p className="build-soldout">품절이라 살 수 없어요. 견적에서 다른 부품으로 바꿔 주세요</p>
      ) : (
        <a href={mall.productUrl} target="_blank" rel="noreferrer" aria-label={`${item.name} 다나와에서 보기 (새 창)`}>
          다나와에서 보기
        </a>
      )}
    </li>
  )
}

// 서버가 누를 때마다 구매 기록을 남겨서, 화면을 연 것만으로는 보내지 않고 고른 갈래만 한 번 보낸다
function Routes({ code, items }) {
  const [results, setResults] = useState({})
  const [sending, setSending] = useState()
  const [failed, setFailed] = useState()

  async function choose(route) {
    setSending(route)
    setFailed(undefined)
    try {
      const result = await request(`/builds/${code}/purchases`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ route }),
      })
      setResults((before) => ({ ...before, [route]: result }))
    } catch (error) {
      console.error(error)
      setFailed(route)
    }
    setSending(undefined)
  }

  const { PARTS: parts, ASSEMBLY: assembly } = results
  const buttonOf = (route, label) => (
    <>
      <button type="button" className="button button-primary" disabled={Boolean(sending)} onClick={() => choose(route)}>
        {sending === route ? '연결하는 중이에요' : label}
      </button>
      {failed === route && (
        <p className="build-soldout" role="alert">
          연결하지 못했어요. 잠시 뒤에 다시 눌러 주세요
        </p>
      )}
    </>
  )
  return (
    <div className="d-buy">
      <section className="d-card" aria-live="polite">
        <h2>부품만 사기</h2>
        <p className="build-sub">부품마다 가장 싼 쇼핑몰부터 보여 드려요</p>
        {parts ? (
          <>
            <ul className="build-items">
              {parts.malls.map((mall) => (
                <Mall key={mall.partId} mall={mall} item={items.find(({ partId }) => partId === mall.partId)} />
              ))}
            </ul>
            <Fee result={parts} payer="쇼핑몰이" />
          </>
        ) : (
          buttonOf('PARTS', '쇼핑몰 보기')
        )}
      </section>
      <section className="d-card" aria-live="polite">
        <h2>조립까지 맡기기</h2>
        <p className="build-sub">간섭 확인 결과를 조립 업체에 함께 보내요</p>
        {assembly ? (
          <>
            <p>
              <strong>가상 조립 업체 (시연용)</strong>
              <br />
              견적과 간섭 확인 결과를 함께 보냈어요
            </p>
            <Pill verdict={assembly.check.verdict} />
            <Issues issues={assembly.check.issues} />
            <Fee result={assembly} payer="조립 업체가" />
          </>
        ) : (
          buttonOf('ASSEMBLY', '조립 맡기기')
        )}
      </section>
    </div>
  )
}

function Fee({ result, payer }) {
  return (
    <div className="d-plate d-fee">
      <p className="d-between">
        <span>부품 총액</span>
        <strong className="d-big">{won(result.partsTotal)}</strong>
      </p>
      <p className="d-between">
        <span>연결 수수료 ({result.feeBasis})</span>
        <b>{won(result.fee)}</b>
      </p>
      <p>연결 수수료는 {payer} 내요. 총액에 더해지지 않아요</p>
    </div>
  )
}

function PurchaseView({ code }) {
  const [build, setBuild] = useState()
  const [failure, setFailure] = useState()

  useEffect(() => {
    const controller = new AbortController()
    request(`/builds/${code}`, { signal: controller.signal })
      .then(setBuild)
      .catch((error) => {
        if (controller.signal.aborted) return
        console.error(error)
        setFailure('견적을 불러오지 못했어요. 잠시 뒤에 다시 열어 주세요')
      })
    return () => controller.abort()
  }, [code])

  const backLink = <Link to={`/builds/${code}`}>견적으로 돌아가기</Link>

  if (!build)
    return (
      <main>
        {backLink}
        <p role="status">{failure ?? '견적을 불러오는 중이에요'}</p>
      </main>
    )

  const { open, reason, unchecked } = build.purchase
  if (open)
    return (
      <main>
        <PageHead title="사러 가기" sub="부품만 사거나, 조립까지 맡길 수 있어요. 시연용 화면이라 실제 주문이나 결제는 되지 않아요.">
          <Link className="button" to={`/builds/${code}`}>견적으로 돌아가기</Link>
        </PageHead>
        <div className={`d-passbar ${build.verdict === 'WARN' ? 'warn' : ''}`}>
          <Pill verdict={build.verdict} />
          <strong>{build.verdict === 'WARN' ? '사기 전에 확인할 곳이 있어요' : '이 견적은 그대로 조립할 수 있어요'}</strong>
          <span>합계 {won(build.total)}</span>
          {unchecked.length > 0 && <ul>{unchecked.map((message) => <li key={message}>{message}</li>)}</ul>}
        </div>
        <Routes code={code} items={build.items} />
      </main>
    )

  return (
    <main>
      <PageHead title="사러 가기" sub={PURCHASE_CLOSED[reason] ?? '부품을 다 골라야 구매할 수 있어요'}>
        <Link className="button" to={`/builds/${code}`}>견적으로 돌아가기</Link>
      </PageHead>
    </main>
  )
}

export default function Purchase() {
  const { code } = useParams()
  return <PurchaseView key={code} code={code} />
}
