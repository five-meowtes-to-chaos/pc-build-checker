# frontend

React + Vite. Node.js 22.22 이상이 필요합니다.

```bash
cd frontend
npm install
npm run dev       # http://localhost:5173, 내 컴퓨터의 백엔드(8080)에 연결
npm run dev:mock  # 백엔드 없이 가짜 응답으로 보기
npm run build     # 배포할 파일이 dist/에 생김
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

- `npm run dev`는 백엔드를 먼저 켜야 합니다. 켜는 법은 `backend/README.md`에 있습니다. 덱과 시연 조합은 아직 서버에 없습니다. 스크린샷 읽기와 AI 설명은 `.env`에 Gemini 키를 넣어야 나옵니다.
- `npm run dev:mock`에서는 `/api`가 `mocks/`의 가짜 응답으로 답합니다. 고른 부품은 서버를 끄면 사라집니다. S2에서 예산이 110만 원보다 적으면 "만들 수 없음", 280만 3천 원보다 적으면 두 안이 나옵니다.

| 볼 견적 | 주소 |
|---|---|
| 기본 / 다른 브랜드 | `/builds/k7Qm2XwP9a` / `/builds/m3Fq8ZsE1u` |
| 예산 안 최선 / 목표 맞춤 | `/builds/r4Tn8YbK2c` / `/builds/h6Vd3JqL7e` |
| 불가 | `/builds/n7Hw2CvT9q` |
| 덜 고름 | `/builds/f3Xb7KtP5z` |
| 품절 | `/builds/w9Zc5MfR3x` |
| 가벼운 게임 / 영상 편집 | `/builds/c8Rj4DyS6n` / `/builds/t5Lk9QxB4m` |
| 그래픽카드를 바꾸면 예상 성능이 올라감 | `/builds/v2Gx6RpC4w` |
| 공유용 (3만 원 오름) / 없는 링크 | `/share/p2Gs6NhW8v` / `/share/none` |
| 구매가 열림 / 없는 견적 | `/builds/checked` / `/builds/none` |

- S4(`/upgrade`)에는 아무 그림이나 2장 올리면 읽은 부품이 나옵니다. 그림을 진짜로 읽지는 않습니다. 첫 번째 그림의 파일 이름을 바꾸면 다른 경우를 볼 수 있습니다: `laptop`(노트북), `blurry`(못 읽음), `limit`(AI 한도), `partial`(일부만 읽음), `integrated`(내장 그래픽). 이어서 S2에서 용도를 고르면 더 묻는 질문이 나옵니다. 게임은 파워·케이스, 영상 편집은 쿨러(램 종류를 모르면 램도), 로컬 AI는 그래픽카드 제품·보드 크기를 묻습니다. 답하면 바꿀 부품이 나옵니다. 영상 편집은 CPU를 바꾸는 견적, `integrated`는 그래픽카드를 새로 사는 견적, 예산이 140만 원보다 적으면 두 안입니다. 게임에서 가벼운 게임을 고르면 "바꿀 것 없음"입니다. `partial`로 올리거나 CPU·그래픽카드를 목록에서 고르지 않으면 "성능 자료가 없는 부품"이 나옵니다. 정해 둔 견적이라 용도는 늘 게임으로 보입니다.
- 화면을 만들 때는 자기 파일의 `BlankPage`를 지우고 내용을 넣습니다.
- 배포할 때는 없는 파일 주소를 모두 `index.html`로 보내야 `/share/...` 같은 주소를 바로 열 수 있습니다.
