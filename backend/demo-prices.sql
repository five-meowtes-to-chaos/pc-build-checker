-- 매일 모으기 전 1년을 시연용 값으로 채운다. 진짜 가격이 아니라서 모두 is_demo = TRUE다 (01 6-1).
-- 부품마다 처음 받은 가격에서 시작해 거꾸로 물결 모양(위아래 약 10%)을 그린다. 이미 있는 날은 건드리지 않는다.
INSERT IGNORE INTO part_price (part_id, price_date, unit_price, is_demo, collected_at)
WITH RECURSIVE ago (days) AS (
  SELECT 1 UNION ALL SELECT days + 1 FROM ago WHERE days < 365
),
first_price AS (
  SELECT part_id, price_date, unit_price,
         ROW_NUMBER() OVER (PARTITION BY part_id ORDER BY price_date) AS nth
  FROM part_price WHERE NOT is_demo AND unit_price IS NOT NULL
)
SELECT part_id, price_date - INTERVAL days DAY,
       ROUND(unit_price * (1 + 0.08 * (SIN(days / 45 + part_id) - SIN(part_id)) / 2
                             + 0.015 * SIN(FLOOR(days / 6) * 1.7)), -1),
       TRUE, NOW()
FROM first_price JOIN ago
WHERE nth = 1;
