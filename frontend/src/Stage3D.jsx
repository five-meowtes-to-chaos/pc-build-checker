import { useEffect, useRef, useState } from 'react'

const STEPS = ['CASE', 'BOARD', 'CPU', 'RAM', 'RADIATOR', 'COOLER', 'GPU', 'PSU', 'SIDE_PANEL', 'POWER_ON']

// 고른 부품만 케이스 안에 세워 보여 준다. 재생은 하지 않는다
export default function Stage3D({ dimensions, issues = [], kinds, covered = 0, children }) {
  const stage = useRef(null)
  const scene = useRef(null)
  const [state, setState] = useState('loading')
  const [isPanelShown, setIsPanelShown] = useState(false)
  const key = JSON.stringify([dimensions, issues, kinds])

  useEffect(() => {
    let isClosed = false
    let opened
    async function open() {
      const { openScene } = await import('./scene.js')
      if (isClosed) return
      opened = await openScene(stage.current, { dimensions, issues, stopAt: null }, STEPS, covered)
      if (isClosed) return opened.close()
      scene.current = opened
      opened.finish()
      opened.showOnly(kinds)
      opened.showPanel(isPanelShown)
      setState('ready')
    }
    open().catch((error) => {
      if (isClosed) return
      console.error(error)
      setState('failed')
    })
    return () => {
      isClosed = true
      opened?.close()
    }
    // eslint-disable-next-line
  }, [key])

  return (
    <div className="check-stage">
      <div ref={stage} className="check-canvas" />
      {state !== 'ready' && <p className="check-message">{state === 'failed' ? '3D를 불러오지 못했어요' : '3D를 준비하는 중이에요'}</p>}
      {children?.({
        isPanelShown,
        togglePanel: () => {
          scene.current?.showPanel(!isPanelShown)
          setIsPanelShown(!isPanelShown)
        },
        aim: () => scene.current?.aim(),
      })}
    </div>
  )
}
