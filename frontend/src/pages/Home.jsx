import BlankPage from '../BlankPage.jsx'

export default function Home() {
  return (
    <BlankPage
      title="S1 홈"
      links={[
        ['/quote', '목적 견적'],
        ['/pick', '직접 고르기'],
        ['/upgrade', '업그레이드'],
        ['/accuracy', 'AI 정확도'],
      ]}
    />
  )
}
