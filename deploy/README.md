# deploy

서버 한 대에서 화면, API, DB를 Docker로 함께 켭니다.

```
브라우저 → web (화면, HTTPS) → /api 요청만 → backend → mysql
                                              ↑
                                         S3의 가격 파일
```

- 화면과 API가 같은 주소라서 CORS 설정이 필요 없습니다.
- 밖에서 열리는 것은 `web`의 80, 443뿐입니다. `backend`와 `mysql`에는 밖에서 바로 접속할 수 없습니다.
- 서버가 꺼졌다 켜지거나 프로그램이 죽으면 스스로 다시 켜집니다.

## AWS에서 서버 만들기 (EC2)

| 설정 | 값 | 이유 |
|---|---|---|
| 리전 | 서울 (`ap-northeast-2`) | |
| 운영체제 | Ubuntu 24.04 | |
| 크기 | 메모리 2GB 이상 | 켜 두면 약 600MB, 묶을 때는 더 씀 |
| 디스크 | 20GB 이상 | |
| 보안 그룹 | 80, 443은 모두 허용. 22는 내 IP만 | DB 포트 3306은 열지 않음 |
| IAM 역할 | 가격 버킷의 `s3:ListBucket`, `s3:GetObject` | AWS 키를 서버에 두지 않으려고 |
| 메타데이터 응답 홉 제한 | **2** | 1이면 Docker 안의 서버가 IAM 역할을 쓰지 못함 |
| 탄력적 IP | 연결 | 서버를 껐다 켜도 주소가 바뀌지 않게 |

## 처음 켜기

서버에 접속해서 차례로 실행합니다.

```bash
curl -fsSL https://get.docker.com | sudo sh
git clone https://github.com/five-meowtes-to-chaos/pc-build-checker.git
cd pc-build-checker/deploy
cp .env.example .env
nano .env                        # DB_PASSWORD를 꼭 채운다
sudo docker compose up -d --build
```

`http://서버IP`에서 화면이 나오면 된 것입니다. 부품은 비어 있으니 `load.sql`, 게임 프레임(`frames.sql`), 시연용 가격을 차례로 넣습니다. `load.sql`과 `frames.sql`은 가격과 벤치마크 값이 들어 있어 레포에 올리지 않고, `scp`로 서버의 이 폴더에 보냅니다. 프레임 자료가 바뀌면 `frames.sql`만 다시 넣습니다.

```bash
sudo docker compose exec -T mysql sh -c 'mysql --default-character-set=utf8mb4 -upcbuild -p$MYSQL_PASSWORD pcbuild' < load.sql
sudo docker compose exec -T mysql sh -c 'mysql --default-character-set=utf8mb4 -upcbuild -p$MYSQL_PASSWORD pcbuild' < frames.sql
sudo docker compose exec -T mysql sh -c 'mysql -upcbuild -p$MYSQL_PASSWORD pcbuild' < ../backend/demo-prices.sql
rm load.sql frames.sql
```

## 도메인과 HTTPS

도메인의 A 레코드를 서버 IP로 향하게 한 뒤, `.env`의 `SITE_ADDRESS`에 도메인을 적고 `sudo docker compose up -d`를 실행합니다. 인증서는 자동으로 받고 갱신합니다.

## 새 버전 올리기

DB 표가 바뀔 수 있으니 **먼저 백업합니다.**

```bash
sudo docker compose exec -T mysql sh -c 'mysqldump --single-transaction --no-tablespaces -upcbuild -p$MYSQL_PASSWORD pcbuild' > ~/backup-$(date +%F-%H%M).sql
git pull
sudo docker compose up -d --build
```

## 되돌리기

문제가 생기면 앞 버전으로 돌아갑니다. 커밋 번호는 `git log --oneline`에서 찾습니다.

```bash
git switch --detach 커밋번호
sudo docker compose up -d --build
```

그사이 새 `V2__...sql` 같은 파일로 DB 표가 바뀌었다면 백업도 되돌립니다. 백업 뒤에 만든 견적은 사라집니다.

```bash
sudo docker compose stop backend
sudo docker compose exec -T mysql sh -c 'mysql -upcbuild -p$MYSQL_PASSWORD -e "DROP DATABASE pcbuild; CREATE DATABASE pcbuild"'
sudo docker compose exec -T mysql sh -c 'mysql -upcbuild -p$MYSQL_PASSWORD pcbuild' < ~/backup-날짜.sql
sudo docker compose up -d
```

고친 뒤에는 `git switch main`으로 돌아와 새 버전을 올립니다.

## 이상할 때

```bash
sudo docker compose ps               # 셋 다 Up인지
sudo docker compose logs --tail 100 backend
```

`docker compose down -v`는 **DB를 모두 지웁니다.** 쓰지 않습니다.
