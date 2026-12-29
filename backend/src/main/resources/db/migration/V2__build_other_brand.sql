-- 게임 목적 견적은 엔비디아와 AMD 견적을 함께 만든다. 화면의 "AMD로 보기"가 이 칸으로 찾는다 (API 초안 3-3 otherBrand).
ALTER TABLE build
  ADD COLUMN other_brand_build_id BIGINT NULL COMMENT '함께 나온 다른 브랜드 견적. 없으면 NULL' AFTER sibling_build_id,
  ADD FOREIGN KEY (other_brand_build_id) REFERENCES build (id);
