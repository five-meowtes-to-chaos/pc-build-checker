import BlankPage from '../BlankPage.jsx'

export default function Share() {
  return (
    <BlankPage
      title="S8 공유 링크 보기"
      links={[
        ['/builds/sample', '이 견적으로 시작하기'],
        ['/', '홈'],
      ]}
    />
  )
}
