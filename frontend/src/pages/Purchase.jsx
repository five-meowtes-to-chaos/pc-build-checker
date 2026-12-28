import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router'
import { Issues, KINDS, Pill, PURCHASE_CLOSED, won } from '../parts.jsx'
import { request } from '../request.js'
import './Build.css'
import './Purchase.css'

const ROUTES = [
  ['PARTS', '부품만 사기', '부품마다 가장 싼 쇼핑몰부터 보여 드려요'],
  ['ASSEMBLY', '조립까지 맡기기', '간섭 확인 결과를 조립 업체에 함께 보내요'],
]

function shippingOf(fee) {
  if (fee == null) return '배송비는 쇼핑몰에서 확인'
  return fee === 0 ? '무료 배송' : `배송비 ${won(fee)}`
}

function Mall({ mall, item }) {
  return (
    <li className="purchase-mall">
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

function Result({ result, items }) {
  const isParts = result.route === 'PARTS'
  return (
    <section className="purchase-result">
      {isParts ? (
        <>
          <h2>부품마다 가장 싼 쇼핑몰</h2>
          <ul className="build-items">
            {result.malls.map((mall) => (
              <Mall key={mall.partId} mall={mall} item={items.find(({ partId }) => partId === mall.partId)} />
            ))}
          </ul>
        </>
      ) : (
        <>
          <h2>가상 조립 업체 (시연용)</h2>
          <p>견적과 간섭 확인 결과를 함께 보냈어요</p>
          <Pill verdict={result.check.verdict} />
          <Issues issues={result.check.issues} />
        </>
      )}
      <dl className="purchase-sum">
        <dt>부품 총액</dt>
        <dd>{won(result.partsTotal)}</dd>
        <dt>
          연결 수수료 <small>{result.feeBasis}</small>
        </dt>
        <dd>{won(result.fee)}</dd>
      </dl>
      <p className="build-sub">연결 수수료는 {isParts ? '쇼핑몰이' : '조립 업체가'} 내요. 총액에 더해지지 않아요</p>
    </section>
  )
}

function PurchaseView({ code }) {
  const [build, setBuild] = useState()
  const [result, setResult] = useState()
  const [isSending, setIsSending] = useState(false)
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

  async function choose(route) {
    setIsSending(true)
    setFailure(undefined)
    try {
      setResult(
        await request(`/builds/${code}/purchases`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ route }),
        }),
      )
    } catch (error) {
      console.error(error)
      setResult(undefined)
      setFailure('연결하지 못했어요. 잠시 뒤에 다시 눌러 주세요')
    }
    setIsSending(false)
  }

  const backLink = <Link to={`/builds/${code}`}>견적으로 돌아가기</Link>

  if (!build)
    return (
      <main>
        {backLink}
        <p role="status">{failure ?? '견적을 불러오는 중이에요'}</p>
      </main>
    )

  const { open, reason, unchecked } = build.purchase

  return (
    <main>
      {backLink}
      <h1 className="build-title">구매</h1>
      {open ? (
        <>
          <p className="build-sub">시연용 화면이에요. 실제 주문이나 결제는 되지 않아요</p>
          {unchecked.length > 0 && (
            <section className="purchase-unchecked">
              <h2>사기 전에 확인해 주세요</h2>
              <ul>
                {unchecked.map((message) => (
                  <li key={message}>{message}</li>
                ))}
              </ul>
            </section>
          )}
          <div className="purchase-routes">
            {ROUTES.map(([route, label, hint]) => (
              <button
                key={route}
                type="button"
                aria-pressed={result?.route === route}
                disabled={isSending}
                onClick={() => choose(route)}
              >
                <strong>{label}</strong>
                {hint}
              </button>
            ))}
          </div>
          <p className="build-soldout" role="alert">
            {failure}
          </p>
          <div aria-live="polite">{result && <Result result={result} items={build.items} />}</div>
        </>
      ) : (
        <p>{PURCHASE_CLOSED[reason] ?? '부품을 다 골라야 구매할 수 있어요'}</p>
      )}
    </main>
  )
}

export default function Purchase() {
  const { code } = useParams()
  return <PurchaseView key={code} code={code} />
}
