# CLAUDE.md

PC 견적 + 조립 간섭 확인 서비스의 코드 레포 (팀 five-meowtes-to-chaos). 사람용 규칙은 [CONTRIBUTING.md](CONTRIBUTING.md)이고, 이 파일은 그 규칙을 Claude가 지키도록 요약한 것이다. `[제안]` 근거: 다다익선 CRM 저장소의 CLAUDE.md, 팀 확인 전.

## 먼저 읽을 곳

| 알고 싶은 것 | 파일 |
| --- | --- |
| 기능 범위 · 평가 지표 · 열린 질문 | 문서 레포 `pc-build-checker-docs`의 `01-problem.md` |
| 폴더 구조 | `README.md`, 백엔드 계층은 `backend/README.md` |
| 화면 주소와 파일, 가짜 응답 | `frontend/README.md` |
| 이슈 · 브랜치 · 커밋 · PR | `CONTRIBUTING.md` |

## 꼭 지킬 것

1. **기획에 없는 기능을 만들지 않는다.** 필요해 보이면 멈추고 사용자에게 말한 뒤 `논의 필요` 이슈로 제안한다.
2. **팀이 정한 값은 고치지 않는다.** 부품 목록 · 가격 · 판정 숫자 · 화면 문구는 기획 문서 그대로. 문서와 어긋나 보이면 고치지 말고 보고한다.
3. **이슈 범위 밖 파일은 건드리지 않는다.** 공용 파일은 추가만 하고, 바꿔야 하면 이유를 PR에 적는다.
4. **비밀값 · `.env` · 스크린샷 시험 사진 · 개인정보를 커밋하지 않는다.** 이 레포는 공개다.
5. **시간은 한국 시간** (Asia/Seoul).

## 백엔드 구조

`backend/src/main/java/com/fivemeowtes/pcbuild/` 아래를 컨텍스트(업무 영역)마다 네 계층으로 나눈다. 계층별 설명은 `backend/README.md`에 있고, `ArchitectureTests`가 경계를 검사한다.

1. **`domain`은 다른 계층 · 스프링 · JPA를 모른다.** 규칙과 판정은 여기에 둔다.
2. **`application`은 `infrastructure` · `presentation` · DB · 웹을 모른다.** 일의 순서만 정한다.
3. **`presentation`은 `domain.model` · `domain.repository` · `infrastructure`를 모른다.** `usecase`와 `command`만 부른다.
4. **다른 컨텍스트는 공개한 문으로만 쓴다.** 내 `application/port`에 인터페이스를 만들고, `infrastructure/adapter`에서 상대의 `application/usecase`를 부른다. 예: `builds`의 `PartPort`와 `PartAdapter`.
5. **`common`에는 여러 곳이 같은 뜻으로 쓰는 것만 둔다.** `common`은 컨텍스트를 모른다.
6. **새 컨텍스트를 만들면 `ArchitectureTests`의 `CONTEXTS`에 이름을 더한다.**
7. **`ArchitectureTests`가 실패하면 코드를 고친다.** 통과시키려고 규칙을 지우거나 느슨하게 하거나 `NOT_YET`에 넣지 않는다.

`check`는 아직 계층으로 나누지 않아 4번을 테스트가 잡지 못한다. `domain`과 `application`에서 `check`를 직접 쓰지 않고 `CheckPort`처럼 port를 거친다.

## 깃

- `main`에 직접 커밋 · push하지 않는다 (main 보호가 켜져 있음). 사용자가 시킬 때만 커밋 · push · PR을 한다.
- 브랜치: `이름/작업` (예: `seoyeon/price-collector`), 이슈가 있으면 `이름/번호-작업`.
- 커밋: `종류: 한국어 요약 (#이슈번호)` — 종류는 feat · fix · docs · test · chore · refactor.
- PR: 제목은 커밋 형식, 본문은 `.github/pull_request_template.md`를 채우고 `Closes #번호`를 넣는다.
- 한글 파일 이름이 깨지면 `git config core.quotepath false`.

## 명령어

레포 맨 위 폴더에서 시작한다. Windows PowerShell에서는 `./gradlew` 대신 `.\gradlew`를 쓴다.

| 할 일 | 명령 | 필요한 것 |
| --- | --- | --- |
| 백엔드 전체 시험 | `cd backend` 후 `./gradlew build` | Java 21, Docker |
| 구조 검사만 | `cd backend` 후 `./gradlew test --tests "*ArchitectureTests"` | Java 21 |
| 백엔드 켜기 | `cd backend` 후 `docker compose up -d --wait`, `./gradlew bootRun` | `backend/.env` |
| 프론트 빌드 | `cd frontend` 후 `npm ci`, `npm run build` | Node.js 22.22 이상 |
| 프론트 켜기 (가짜 응답) | `cd frontend` 후 `npm run dev` | 위와 같음 |
| 수집기 시험 | `python -m unittest discover collector` | Python 3.13 |

- PR 전에 바꾼 폴더의 시험이나 빌드를 돌린다. CI는 `backend` · `frontend` · `collector`를 모두 돌린다.
- `collector/danawa.py`와 `collect.py`를 직접 실행하면 다나와에 접속한다. 사용자가 시킬 때만 실행한다.
