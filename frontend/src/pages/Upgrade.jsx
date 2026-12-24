import BlankPage from '../BlankPage.jsx'

export default function Upgrade() {
  return (
    <BlankPage
      title="S4 스크린샷 올리기·확인"
      links={[
        ['/quote', '용도·예산 고르기'],
        ['/pick', '직접 고르기'],
        ['/', '홈'],
      ]}
    />
  )
}
