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

## 표 바꾸기

- 표는 `src/main/resources/db/migration`의 SQL로 만들고, 서버가 켜질 때 자동으로 적용됩니다.
- **이미 합친 SQL 파일은 고치지 않습니다.** 바꿀 때는 `V2__무엇을.sql`처럼 새 파일을 더합니다. 고치면 다른 사람 컴퓨터에서 서버가 켜지지 않습니다.

## 부품 넣기

부품과 가격 파일(`load.sql`)은 공개 레포에 올리지 않고 팀 안에서만 나눕니다. 서버를 한 번 켜서 표를 만든 뒤, 빈 DB에 한 번만 넣습니다.

```bash
docker compose cp <받은 폴더>/load.sql mysql:/tmp/load.sql
docker compose exec mysql sh -c 'mysql --default-character-set=utf8mb4 -upcbuild -p$MYSQL_PASSWORD pcbuild < /tmp/load.sql'
```

## 매일 모은 가격 넣기

`.env`의 `PRICES_DIR`에 수집 파일 폴더를 적으면, 서버가 켜질 때와 매일 05:40(한국 시간)에 최근 7일 파일을 DB에 넣습니다. 같은 파일을 다시 넣어도 늘어나지 않습니다. 비워 두면 넣지 않습니다.

매일 모으기 전 1년은 시연용 값으로 채웁니다. 부품과 가격을 넣은 뒤 한 번만 실행합니다. 화면에 "시연용 값"으로 표시되고, 싼 편/비싼 편을 정할 때는 쓰지 않습니다.

```bash
docker compose cp demo-prices.sql mysql:/tmp/demo-prices.sql
docker compose exec mysql sh -c 'mysql -upcbuild -p$MYSQL_PASSWORD pcbuild < /tmp/demo-prices.sql'
```

## 배포할 때

`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `PRICES_DIR`를 환경 변수로 넣으면 그 값을 씁니다.
