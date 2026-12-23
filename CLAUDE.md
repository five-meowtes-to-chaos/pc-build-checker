# CLAUDE.md

PC 견적 + 조립 간섭 확인 서비스의 코드 레포 (팀 five-meowtes-to-chaos). 사람용 규칙은 [CONTRIBUTING.md](CONTRIBUTING.md)이고, 이 파일은 그 규칙을 Claude가 지키도록 요약한 것이다. `[제안]` 근거: 다다익선 CRM 저장소의 CLAUDE.md, 팀 확인 전.

## 먼저 읽을 곳

| 알고 싶은 것 | 파일 |
| --- | --- |
| 기능 범위 · 평가 지표 · 열린 질문 | 문서 레포 `pc-build-checker-docs`의 `01-problem.md` |
| 폴더 구조 | `README.md` |
| 이슈 · 브랜치 · 커밋 · PR | `CONTRIBUTING.md` |

## 꼭 지킬 것

1. **기획에 없는 기능을 만들지 않는다.** 필요해 보이면 멈추고 사용자에게 말한 뒤 `논의 필요` 이슈로 제안한다.
2. **팀이 정한 값은 고치지 않는다.** 부품 목록 · 가격 · 판정 숫자 · 화면 문구는 기획 문서 그대로. 문서와 어긋나 보이면 고치지 말고 보고한다.
3. **이슈 범위 밖 파일은 건드리지 않는다.** 공용 파일은 추가만 하고, 바꿔야 하면 이유를 PR에 적는다.
4. **비밀값 · `.env` · 스크린샷 시험 사진 · 개인정보를 커밋하지 않는다.** 이 레포는 공개다.
5. **시간은 한국 시간** (Asia/Seoul).

## 깃

- `main`에 직접 커밋 · push하지 않는다 (main 보호가 켜져 있음). 사용자가 시킬 때만 커밋 · push · PR을 한다.
- 브랜치: `이름/작업` (예: `seoyeon/price-collector`), 이슈가 있으면 `이름/번호-작업`.
- 커밋: `종류: 한국어 요약 (#이슈번호)` — 종류는 feat · fix · docs · test · chore · refactor.
- PR: 제목은 커밋 형식, 본문은 `.github/pull_request_template.md`를 채우고 `Closes #번호`를 넣는다.
- 한글 파일 이름이 깨지면 `git config core.quotepath false`.

## 명령어

언어 · 프레임워크를 정한 뒤 채운다 `[?]`.
