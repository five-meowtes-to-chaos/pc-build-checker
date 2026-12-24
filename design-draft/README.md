# 맞춤PC

용도와 예산을 고르면 PC 부품 조합을 추천하고, 3D로 케이스에 넣어 보며 호환을 mm 단위로 확인하는 견적 서비스의 화면 시안이에요.

참고용 시안이고, 판정 기준과 기능은 기획 문서와 다를 수 있어요.

결제와 서버는 없어요. 가격, 쇼핑몰, 조립 업체는 모두 예시예요.

## 여는 법

`index.html`을 더블클릭해서 크롬이나 엣지로 열어요. 3D 도구(three.js)와 글꼴을 인터넷에서 불러오니 인터넷 연결이 필요해요.

## 흐름

추천 받기 → 3D 조립 → 내 견적 → 사러 가기

마이페이지에서 실제 서비스 화면과 시연 화면을 바꿀 수 있어요. 시연 화면에서는 호환 실패 같은 예시 상황을 바로 열 수 있어요.

## 파일

| 경로 | 내용 |
|---|---|
| `index.html` | 화면 뼈대 |
| `style.css` | 스타일 |
| `app/core.js` | 부품 데이터, 호환 검사, 추천 계산 |
| `app/scene3d.js` | 3D 조립 화면 |
| `app/ui.js` | 화면 전환과 동작 |
| `models/` | 3D 모델(.glb)과, 파일을 더블클릭으로 열 수 있게 모델을 담은 `models.js` |
| `check-logic.mjs` | 호환·추천 계산 점검 (`node check-logic.mjs`) |

`models/*.glb`를 바꾸면 `node models/make-models-js.mjs`로 `models.js`를 다시 만들어요.

## 3D 모델 출처

다음 모델은 Sketchfab의 CC BY 4.0 모델이에요. 크기를 맞추고 로고를 지웠어요. 쿨러, 램, 수랭은 직접 만든 모양이에요.

- 케이스: SzaBa, https://sketchfab.com/3d-models/corsair-4000d-pc-case-bc15e007d6634579bc0e8ffdf238e665
- 메인보드: Igor.Jop, https://sketchfab.com/3d-models/x570-prime-motherboard-hq-pbr-25b3659935774b1e9d73d8954be065d8
- 3팬 그래픽카드: M E U, https://sketchfab.com/3d-models/msi-geforce-rtx-3080-gaming-x-trio-now-free-e5356746dcec48f9868164bb9674ab9a
- 2팬 그래픽카드: DatSketch, https://sketchfab.com/3d-models/nvidia-geforce-rtx-3070-updated-29da4e10eb6c427cb72f3ebdf822f89e
