# backend

Spring Boot 4.2 + MySQL 8.4입니다. **Java 21**과 **Docker Desktop**이 필요합니다.

## 처음 한 번

1. Docker Desktop을 켭니다.
2. `backend` 폴더의 `.env.example`을 복사해 `.env`를 만들고, `DB_PASSWORD`에 아무 값이나 정해 넣습니다. `.env`는 레포에 올리지 않습니다.

## 켜기

```bash
cd backend
docker compose up -d --wait   # 개발용 DB
./gradlew bootRun             # 서버. Windows PowerShell은 .\gradlew bootRun
```

http://localhost:8080/actuator/health 에서 `"status":"UP"`이 나오면 서버와 DB가 모두 켜진 것입니다. 서버는 `Ctrl+C`, DB는 `docker compose stop`으로 끕니다.

## 시험

```bash
./gradlew test   # 시험용 DB를 따로 띄웠다가 지웁니다. 개발용 DB는 건드리지 않습니다
```

## 폴더 구조

수업에서 배운 대로 컨텍스트(업무 영역)마다 네 계층으로 나눕니다. 부품·가격은 `parts`, 견적은 `builds`, 간섭 확인은 `check`, 추천은 `recommend`, 가진 부품 읽기는 `owned`, AI 정확도는 `accuracy`입니다. 필요 없는 계층은 만들지 않습니다. 예를 들어 `check`는 규칙만 있어서 `presentation`과 `infrastructure`가 없습니다.

| 폴더 | 하는 일 | 알아도 되는 것 |
| --- | --- | --- |
| `presentation` | 주소와 요청을 받는다 | `application`의 `usecase`, `command` |
| `application` | 일의 순서를 정한다 | `domain` |
| `domain` | 규칙. 스프링과 DB를 모른다 | 없음 |
| `infrastructure` | DB, 파일, 다른 컨텍스트와 잇는다 | `application`, `domain` |

- 외부 시스템(Gemini 같은 것)은 `application/port`에 인터페이스를 만들고 `infrastructure/gateway`에서 부릅니다. 예: `owned`의 `ScreenshotReaderPort`와 `GeminiScreenshotReader`
- 다른 컨텍스트가 필요하면 내 `application/port`에 인터페이스를 만들고, `infrastructure/adapter`에서 상대의 `application/usecase`를 부릅니다. 예: `builds`의 `PartPort`와 `PartAdapter`
- 여러 곳이 같은 뜻으로 쓰는 것(`Kind`, 오류)만 `common`에 둡니다.
- 이 경계를 어기면 `ArchitectureTests`가 실패합니다. 새 컨텍스트를 만들면 그 파일의 `CONTEXTS`에 이름을 더합니다.

## 표 바꾸기

- 표는 `src/main/resources/db/migration`의 SQL로 만들고, 서버가 켜질 때 자동으로 적용됩니다.
- **이미 합친 SQL 파일은 고치지 않습니다.** 바꿀 때는 `V2__무엇을.sql`처럼 새 파일을 더합니다. 고치면 다른 사람 컴퓨터에서 서버가 켜지지 않습니다.

## 부품 넣기

부품과 가격 파일(`load.sql`)은 공개 레포에 올리지 않고 팀 안에서만 나눕니다. 서버를 한 번 켜서 표를 만든 뒤, 빈 DB에 한 번만 넣습니다.

```bash
docker compose cp <받은 폴더>/load.sql mysql:/tmp/load.sql
docker compose exec mysql sh -c 'mysql --default-character-set=utf8mb4 -upcbuild -p$MYSQL_PASSWORD pcbuild < /tmp/load.sql'
```

## 게임 프레임 넣기

예상 성능에 쓰는 프레임 자료(`frames.sql`)도 벤치마크 값이 들어 있어 팀 안에서만 나눕니다. **부품을 넣은 뒤에** 넣습니다. 넣지 않으면 "잰 자료가 없다"는 안내가 나옵니다.

```bash
docker compose cp <받은 폴더>/frames.sql mysql:/tmp/frames.sql
docker compose exec mysql sh -c 'mysql --default-character-set=utf8mb4 -upcbuild -p$MYSQL_PASSWORD pcbuild < /tmp/frames.sql'
```

자료가 바뀌면 새 파일로 다시 넣습니다. 여러 번 넣어도 늘어나지 않고 값만 바뀝니다. DB에 없는 부품 이름이 있으면 오류가 나고 아무것도 들어가지 않습니다.

## 매일 모은 가격 넣기

`.env`의 `PRICES_DIR`에 수집 파일 폴더를 적으면, 서버가 켜질 때와 매일 05:40(한국 시간)에 최근 7일 파일을 DB에 넣습니다. 같은 파일을 다시 넣어도 늘어나지 않습니다. 비워 두면 넣지 않습니다.

배포한 서버에서는 `PRICES_DIR` 대신 `PRICES_BUCKET`에 S3 버킷 이름을 적습니다. AWS 키는 적지 않습니다. 서버에 붙인 IAM 역할에 그 버킷의 `s3:ListBucket`, `s3:GetObject` 권한이 있으면 됩니다.

매일 모으기 전 1년은 시연용 값으로 채웁니다. 부품과 가격을 넣은 뒤 한 번만 실행합니다. 화면에 "시연용 값"으로 표시되고, 싼 편/비싼 편을 정할 때는 쓰지 않습니다.

```bash
docker compose cp demo-prices.sql mysql:/tmp/demo-prices.sql
docker compose exec mysql sh -c 'mysql -upcbuild -p$MYSQL_PASSWORD pcbuild < /tmp/demo-prices.sql'
```

## 배포할 때

`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `PRICES_BUCKET`을 환경 변수로 넣으면 그 값을 씁니다.
