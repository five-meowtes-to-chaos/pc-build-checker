-- PC 견적 서비스 DB 표 초안 v0.1 (2026-12-23, PM 우석민) / MySQL 8.4
-- 설명과 정할 것은 같은 폴더의 DB-API-초안-v0.1.md
-- 길이는 모두 mm, 전력은 W, 돈은 원. 모르는 값은 0이 아니라 NULL로 둔다.

-- 1. 부품 -------------------------------------------------------------
CREATE TABLE part (
  id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
  kind          VARCHAR(10)  NOT NULL COMMENT 'CPU BOARD RAM STORAGE PSU COOLER CASE GPU',
  name          VARCHAR(200) NOT NULL,
  tier          VARCHAR(40)  NULL     COMMENT '화면 표시용 등급. 글카 등급은 gpu_chipset.tier',
  for_sale      BOOLEAN      NOT NULL COMMENT 'true=파는 부품, false=가진 부품용(추천·가격 수집 안 함)',
  danawa_pcode  VARCHAR(20)  NULL     COMMENT '다나와 상품번호. 가진 부품용은 NULL',
  pack_qty      TINYINT      NOT NULL DEFAULT 1 COMMENT '한 세트를 만들려면 이 상품을 몇 개 사나. 낱개 램 8GB x2면 2',
  active        BOOLEAN      NOT NULL DEFAULT TRUE COMMENT '단종되면 false. 지우지 않는다(옛 견적이 가리킴)',
  source_url    VARCHAR(500) NULL,
  checked_on    DATE         NULL,
  measured_by   VARCHAR(20)  NULL     COMMENT '직접 잰 치수면 잰 사람. 이때 source_url은 비운다',
  note          VARCHAR(500) NULL,
  UNIQUE KEY uk_part_pcode (danawa_pcode),
  KEY ix_part_kind (kind, for_sale, active)
);

CREATE TABLE cpu_spec (
  part_id        BIGINT      NOT NULL PRIMARY KEY,
  socket         VARCHAR(20) NOT NULL COMMENT 'AM5 LGA1851 AM4 LGA1700 ...',
  ram_types      VARCHAR(20) NOT NULL COMMENT 'DDR5 또는 DDR4/DDR5',
  max_power_w    SMALLINT    NOT NULL,
  power_source   VARCHAR(100) NULL    COMMENT '추정이면 추정이라고 적는다',
  has_422_decode BOOLEAN     NULL     COMMENT '10비트 4:2:2 영상을 하드웨어로 푸나. 11세대 이상 인텔 내장 그래픽만 true, F 모델과 AMD는 false',
  FOREIGN KEY (part_id) REFERENCES part (id)
);

CREATE TABLE board_spec (
  part_id     BIGINT      NOT NULL PRIMARY KEY,
  socket      VARCHAR(20) NOT NULL,
  chipset     VARCHAR(20) NOT NULL COMMENT 'A620 B650 ... 균형 검사용',
  form_factor VARCHAR(10) NOT NULL COMMENT 'ATX M-ATX',
  ram_type    VARCHAR(5)  NOT NULL,
  ram_slots   TINYINT     NOT NULL,
  x16_slot_pos  TINYINT      NULL COMMENT '그래픽카드를 꽂는 슬롯이 위에서 몇 번째 칸인가',
  cpu_to_x16_mm DECIMAL(5,1) NULL COMMENT 'CPU 중심에서 그래픽카드 슬롯 중심까지. 사진으로 잼',
  FOREIGN KEY (part_id) REFERENCES part (id)
);

CREATE TABLE ram_spec (
  part_id   BIGINT       NOT NULL PRIMARY KEY,
  ram_type  VARCHAR(5)   NOT NULL,
  total_gb  SMALLINT     NOT NULL COMMENT '한 세트 전체 용량',
  sticks    TINYINT      NOT NULL COMMENT '한 세트 개수',
  speed_mhz SMALLINT     NOT NULL,
  height_mm DECIMAL(5,1) NULL,
  FOREIGN KEY (part_id) REFERENCES part (id)
);

CREATE TABLE storage_spec (
  part_id     BIGINT   NOT NULL PRIMARY KEY,
  capacity_gb INT      NOT NULL,
  FOREIGN KEY (part_id) REFERENCES part (id)
);

CREATE TABLE psu_spec (
  part_id        BIGINT       NOT NULL PRIMARY KEY,
  watt           SMALLINT     NOT NULL,
  efficiency     VARCHAR(10)  NOT NULL COMMENT 'BRONZE GOLD',
  length_mm      DECIMAL(5,1) NULL,
  has_16pin      BOOLEAN      NOT NULL COMMENT '12V-2x6 케이블이 기본으로 들어 있나',
  FOREIGN KEY (part_id) REFERENCES part (id)
);

CREATE TABLE cooler_spec (
  part_id          BIGINT       NOT NULL PRIMARY KEY,
  cooler_type      VARCHAR(10)  NOT NULL COMMENT 'AIR LIQUID',
  tdp_w            SMALLINT     NOT NULL,
  width_mm         DECIMAL(5,1) NULL,
  depth_mm         DECIMAL(5,1) NULL,
  height_mm        DECIMAL(5,1) NULL COMMENT '공랭만',
  ram_clearance_mm DECIMAL(5,1) NULL COMMENT '쿨러 밑 램 여유. 제조사 값을 못 찾아 지금은 전부 NULL',
  rad_fans         TINYINT      NULL COMMENT '수랭만. 2=240mm급, 3=360mm급',
  rad_length_mm    DECIMAL(5,1) NULL,
  rad_thick_mm     DECIMAL(5,1) NULL,
  FOREIGN KEY (part_id) REFERENCES part (id)
);

CREATE TABLE case_spec (
  part_id         BIGINT       NOT NULL PRIMARY KEY,
  max_board       VARCHAR(10)  NOT NULL COMMENT '들어가는 가장 큰 보드. ATX면 M-ATX도 된다',
  gpu_max_mm      DECIMAL(5,1) NOT NULL,
  cooler_max_mm   DECIMAL(5,1) NOT NULL,
  psu_max_mm      DECIMAL(5,1) NOT NULL,
  slot_count      TINYINT      NULL COMMENT '가로 확장 슬롯 수. 세로 장착용은 뺀다',
  front_type      VARCHAR(10)  NOT NULL COMMENT 'MESH SOLID GLASS. SOLID와 GLASS는 막힌 전면',
  has_intake_fan  BOOLEAN      NULL COMMENT '앞이나 옆에 바람을 넣는 팬이 달려 있나. 뒤와 위 팬은 세지 않는다',
  color           VARCHAR(20)  NULL,
  width_mm        DECIMAL(5,1) NULL,
  height_mm       DECIMAL(5,1) NULL,
  depth_mm        DECIMAL(5,1) NULL,
  rad_top_fans    TINYINT      NOT NULL DEFAULT 0 COMMENT '윗면에 들어간다고 확인된 최대. 2=240mm 3=360mm 0=수랭 불가. 앞면은 1차에서 안 다룸',
  FOREIGN KEY (part_id) REFERENCES part (id)
);

-- 성능과 전력은 칩셋마다, 치수와 가격은 제품마다 다르다.
CREATE TABLE gpu_chipset (
  id       BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
  name     VARCHAR(40) NOT NULL UNIQUE,
  brand    VARCHAR(10) NOT NULL COMMENT 'NVIDIA AMD',
  tier     VARCHAR(10) NULL     COMMENT '입문 보급 중급 중상급 상급 최상급. 가진 부품용은 NULL',
  vram_gb  TINYINT     NULL,
  power_w  SMALLINT    NULL     COMMENT '칩셋 공식 전력. 전력 검사에 이 값을 쓴다',
  has_422_decode BOOLEAN NULL    COMMENT '10비트 4:2:2 영상을 하드웨어로 푸나. RTX 50만 true'
);

CREATE TABLE gpu_spec (
  part_id           BIGINT       NOT NULL PRIMARY KEY,
  chipset_id        BIGINT       NOT NULL,
  model_name        VARCHAR(200) NOT NULL COMMENT '유통사만 다른 같은 카드를 묶는 이름',
  distributor       VARCHAR(40)  NULL,
  length_mm         DECIMAL(5,1) NULL,
  thick_mm          DECIMAL(5,1) NULL,
  height_mm         DECIMAL(5,1) NULL,
  recommended_psu_w SMALLINT     NULL,
  power_port        VARCHAR(30)  NULL,
  warranty_years    TINYINT      NULL,
  FOREIGN KEY (part_id) REFERENCES part (id),
  FOREIGN KEY (chipset_id) REFERENCES gpu_chipset (id),
  KEY ix_gpu_model (model_name)
);

-- 2. 가격 -------------------------------------------------------------
-- 하루에 한 줄. 못 읽은 상품은 줄을 만들지 않고 collect_run에만 실패로 남긴다.
-- Lambda는 DB에 접속하지 않는다. "오늘 이미 받은 상품"은 S3의 오늘 파일로 확인하고, 백엔드가 그 파일을 읽어 넣는다.
CREATE TABLE part_price (
  part_id      BIGINT   NOT NULL,
  price_date   DATE     NOT NULL COMMENT '한국 날짜',
  unit_price   INT      NULL COMMENT '상품 1개 최저가(배송비 빼고). 견적 금액 = unit_price x pack_qty. 품절이면 NULL',
  sold_out     BOOLEAN  NOT NULL DEFAULT FALSE COMMENT '품절이 확실할 때만 true',
  mall_count   SMALLINT NULL,
  is_demo      BOOLEAN  NOT NULL DEFAULT FALSE COMMENT '쌓이기 전 구간을 채운 시연용 값',
  collected_at DATETIME NOT NULL,
  PRIMARY KEY (part_id, price_date),
  FOREIGN KEY (part_id) REFERENCES part (id)
);

-- "부품만 사기"에서 보여 줄 쇼핑몰. 부품마다 최신 것만 두고 새로 받으면 바꾼다. 못 읽은 날은 그대로 두고, 품절이면 지운다.
CREATE TABLE mall_offer (
  id           BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
  part_id      BIGINT       NOT NULL,
  mall_name    VARCHAR(50)  NOT NULL,
  unit_price   INT          NOT NULL,
  shipping_fee INT          NULL COMMENT '0=무료, NULL=모름',
  collected_at DATETIME     NOT NULL,
  FOREIGN KEY (part_id) REFERENCES part (id),
  KEY ix_offer_price (part_id, unit_price)
);

CREATE TABLE collect_run (
  id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
  run_date    DATE         NOT NULL COMMENT '한국 날짜',
  batch_no    TINYINT      NOT NULL COMMENT '1=04:00 2=04:30 3=05:00',
  started_at  DATETIME     NOT NULL,
  finished_at DATETIME     NULL,
  ok_count    SMALLINT     NOT NULL DEFAULT 0,
  fail_count  SMALLINT     NOT NULL DEFAULT 0,
  fail_note   TEXT         NULL COMMENT '실패한 상품번호와 이유',
  UNIQUE KEY uk_run (run_date, batch_no, started_at)
);

-- 3. 게임 프레임 -------------------------------------------------------
CREATE TABLE bench_game (
  id          BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
  game_group  VARCHAR(20) NOT NULL COMMENT 'FPS BATTLE_ROYALE MMORPG AAA STRATEGY',
  name        VARCHAR(60) NOT NULL,
  ray_tracing BOOLEAN     NOT NULL,
  UNIQUE KEY uk_bench (game_group, ray_tracing)
);

CREATE TABLE gpu_fps (
  chipset_id    BIGINT       NOT NULL,
  bench_game_id BIGINT       NOT NULL,
  resolution    VARCHAR(5)   NOT NULL COMMENT 'FHD QHD UHD',
  avg_fps       DECIMAL(5,1) NOT NULL,
  is_estimated  BOOLEAN      NOT NULL COMMENT '3DMark로 채운 값이면 true',
  source_name   VARCHAR(60)  NOT NULL,
  source_url    VARCHAR(500) NOT NULL,
  measured_on   DATE         NULL,
  settings      VARCHAR(200) NULL,
  PRIMARY KEY (chipset_id, bench_game_id, resolution),
  FOREIGN KEY (chipset_id) REFERENCES gpu_chipset (id),
  FOREIGN KEY (bench_game_id) REFERENCES bench_game (id)
);

CREATE TABLE cpu_fps (
  part_id       BIGINT       NOT NULL,
  bench_game_id BIGINT       NOT NULL,
  max_fps       DECIMAL(5,1) NOT NULL COMMENT '저해상도에서 잰 평균. CPU가 낼 수 있는 최대',
  is_estimated  BOOLEAN      NOT NULL,
  source_name   VARCHAR(60)  NOT NULL,
  source_url    VARCHAR(500) NOT NULL,
  measured_on   DATE         NULL,
  settings      VARCHAR(200) NULL,
  PRIMARY KEY (part_id, bench_game_id),
  FOREIGN KEY (part_id) REFERENCES part (id),
  FOREIGN KEY (bench_game_id) REFERENCES bench_game (id)
);

-- 4. 견적 -------------------------------------------------------------
CREATE TABLE build (
  id              BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
  code            CHAR(10)    NOT NULL UNIQUE COMMENT '주소에 쓰는 무작위 글자. id는 밖에 보이지 않는다',
  name            VARCHAR(60) NULL     COMMENT '덱 대비. 1차 화면에는 없음',
  origin_build_id BIGINT      NULL     COMMENT '어느 견적에서 시작했나',
  sibling_build_id BIGINT     NULL     COMMENT '함께 나온 견적. 예산 안 최선과 목표 맞춤이 서로를 가리킨다',
  entry           VARCHAR(10) NOT NULL COMMENT 'PURPOSE MANUAL',
  variant         VARCHAR(15) NULL     COMMENT 'ENOUGH IN_BUDGET MEET_GOAL',
  conditions      JSON        NULL     COMMENT '목적 견적 입력값 그대로',
  upgrade         JSON        NULL     COMMENT '업그레이드에서 바꾼 종류, 원래 부품 이름, 이유. 업그레이드가 아니면 NULL',
  budget          INT         NULL,
  revision        INT         NOT NULL DEFAULT 1 COMMENT '부품을 바꿀 때마다 +1',
  shared_at       DATETIME    NULL     COMMENT '값이 있으면 공유용 사본이고 읽기 전용',
  created_at      DATETIME    NOT NULL,
  updated_at      DATETIME    NOT NULL,
  FOREIGN KEY (origin_build_id) REFERENCES build (id),
  FOREIGN KEY (sibling_build_id) REFERENCES build (id)
);

CREATE TABLE build_item (
  id           BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
  build_id     BIGINT       NOT NULL,
  kind         VARCHAR(10)  NOT NULL,
  part_id      BIGINT       NULL COMMENT '목록에 없는 부품이면 NULL',
  quantity     TINYINT      NOT NULL DEFAULT 1 COMMENT '세트 수',
  owned        BOOLEAN      NOT NULL DEFAULT FALSE COMMENT '가진 부품이면 총액에서 뺀다',
  assumed      BOOLEAN      NOT NULL DEFAULT FALSE COMMENT '글카 제품을 몰라 가장 긴 것으로 넣었나',
  unknown      BOOLEAN      NOT NULL DEFAULT FALSE COMMENT '가진 부품인데 사용자가 모른다고 함. 필요한 검사는 DATA_MISSING 주의',
  custom_name  VARCHAR(200) NULL,
  custom_spec  JSON         NULL COMMENT '직접 넣은 치수·규격. 키는 각 spec 표의 칸 이름',
  shared_price INT          NULL COMMENT '공유한 날 금액. 공유용 사본만',
  FOREIGN KEY (build_id) REFERENCES build (id),
  FOREIGN KEY (part_id) REFERENCES part (id),
  CONSTRAINT ck_item_part CHECK (part_id IS NOT NULL OR custom_name IS NOT NULL OR unknown)
);

-- "간섭 확인" 버튼을 누른 기록. 마지막 기록의 revision이 견적과 같고 FAIL이 아니어야 구매가 열린다.
CREATE TABLE check_run (
  id         BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
  build_id   BIGINT      NOT NULL,
  revision   INT         NOT NULL,
  verdict    VARCHAR(5)  NOT NULL COMMENT 'PASS WARN FAIL',
  issues     JSON        NOT NULL COMMENT '그때 걸린 항목 전부. 조립 업체에 이대로 넘긴다',
  created_at DATETIME    NOT NULL,
  FOREIGN KEY (build_id) REFERENCES build (id),
  KEY ix_check_build (build_id, revision)
);

CREATE TABLE ai_explanation (
  build_id   BIGINT      NOT NULL,
  revision   INT         NOT NULL,
  body       TEXT        NULL COMMENT '두 번 써도 사실과 다르면 NULL. 화면은 설명을 숨긴다(05 P19)',
  model      VARCHAR(60) NOT NULL,
  fact_ok    BOOLEAN     NOT NULL COMMENT '부품명·가격·숫자 대조 통과 여부',
  mismatches JSON        NULL,
  created_at DATETIME    NOT NULL,
  PRIMARY KEY (build_id, revision),
  FOREIGN KEY (build_id) REFERENCES build (id)
);

-- 구매 시연 기록. 결제는 없다.
CREATE TABLE purchase_demo (
  id           BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
  build_id     BIGINT       NOT NULL,
  check_run_id BIGINT       NOT NULL,
  route        VARCHAR(10)  NOT NULL COMMENT 'PARTS ASSEMBLY',
  parts_total  INT          NOT NULL,
  fee          INT          NOT NULL,
  fee_basis    VARCHAR(100) NOT NULL COMMENT '예: 판매액의 3%, 조립 확정 건당 5,000원',
  created_at   DATETIME     NOT NULL,
  FOREIGN KEY (build_id) REFERENCES build (id),
  FOREIGN KEY (check_run_id) REFERENCES check_run (id)
);
