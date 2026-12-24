import { useParams } from 'react-router'
import BlankPage from '../BlankPage.jsx'

export default function Build() {
  const { code } = useParams()
  return (
    <BlankPage
      title="S5 견적 화면"
      links={[
        [`/builds/${code}/check`, '간섭 확인'],
        ['/pick', '부품 바꾸기'],
        [`/builds/${code}/purchase`, '구매'],
        [`/share/${code}`, '공유 링크'],
        ['/', '홈'],
      ]}
    />
  )
}
