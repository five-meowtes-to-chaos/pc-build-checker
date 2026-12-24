import { Link } from 'react-router'

// shortcut: 화면 자리만 잡아 둔 빈 페이지. S1~S9를 모두 만들면 이 파일을 지운다.
export default function BlankPage({ title, links }) {
  return (
    <main>
      <h1>{title}</h1>
      <ul>
        {links.map(([to, label]) => (
          <li key={label}>
            <Link to={to}>{label}</Link>
          </li>
        ))}
      </ul>
    </main>
  )
}
