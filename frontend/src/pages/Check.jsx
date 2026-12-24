import { useParams } from 'react-router'
import BlankPage from '../BlankPage.jsx'

export default function Check() {
  const { code } = useParams()
  return (
    <BlankPage
      title="S6 간섭 확인"
      links={[
        [`/builds/${code}`, '견적 화면'],
      ]}
    />
  )
}
