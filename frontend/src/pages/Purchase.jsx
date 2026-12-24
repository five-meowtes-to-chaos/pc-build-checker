import { useParams } from 'react-router'
import BlankPage from '../BlankPage.jsx'

export default function Purchase() {
  const { code } = useParams()
  return (
    <BlankPage
      title="S7 구매"
      links={[
        [`/builds/${code}`, '견적 화면'],
      ]}
    />
  )
}
