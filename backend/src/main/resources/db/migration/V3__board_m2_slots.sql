-- 영상 편집 · 로컬 AI 견적에 SSD를 두 개 넣을 때 보드에 자리가 있는지 본다 (01 5-1). 모르면 NULL이고, 그 보드에는 SSD를 하나만 넣는다.
ALTER TABLE board_spec
  ADD COLUMN m2_slots TINYINT NULL COMMENT 'SSD용 M.2 슬롯 수. 무선랜용은 세지 않는다' AFTER ram_slots;
