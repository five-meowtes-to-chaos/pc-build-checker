# frontend

React + Vite. Node.js 22.22 이상이 필요합니다.

```bash
cd frontend
npm install
npm run dev     # http://localhost:5173
npm run build   # 배포할 파일이 dist/에 생김
```

| 화면 | 주소 | 파일 (`src/pages/`) |
|---|---|---|
| S1 홈 | `/` | `Home.jsx` |
| S2 용도·예산 고르기 | `/quote` | `Quote.jsx` |
| S3 직접 고르기 | `/pick` | `Pick.jsx` |
| S4 스크린샷 올리기·확인 | `/upgrade` | `Upgrade.jsx` |
| S5 견적 화면 | `/builds/:code` | `Build.jsx` |
| S6 간섭 확인 (3D) | `/builds/:code/check` | `Check.jsx` |
| S7 구매 | `/builds/:code/purchase` | `Purchase.jsx` |
| S8 공유 링크 보기 | `/share/:code` | `Share.jsx` |
| S9 AI 정확도 | `/accuracy` | `Accuracy.jsx` |

- `npm run dev`에서는 `/api`가 `mocks/`의 가짜 응답으로 답합니다. 예산이 110만 원보다 적으면 "만들 수 없음", 견적 주소가 `/builds/none`이면 "없는 견적", `/builds/checked`이면 구매가 열린 견적이 나옵니다. 고른 부품은 서버를 끄면 사라집니다.
- 화면을 만들 때는 자기 파일의 `BlankPage`를 지우고 내용을 넣습니다.
- 배포할 때는 없는 파일 주소를 모두 `index.html`로 보내야 `/share/...` 같은 주소를 바로 열 수 있습니다.
