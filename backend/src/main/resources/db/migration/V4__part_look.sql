-- 3D에서 어느 케이스 모양으로 그릴지 정한다. 판정에는 쓰지 않는다.
ALTER TABLE case_spec
  ADD COLUMN shape VARCHAR(10) NOT NULL DEFAULT 'TOWER' COMMENT '3D 모양. TOWER=기본 탑, DUAL=보드 뒤에 파워 칸이 따로 있는 넓은 케이스' AFTER front_type;
ALTER TABLE cooler_spec
  ADD COLUMN shape VARCHAR(10) NULL COMMENT '공랭만. SINGLE=방열판 하나, DUAL=방열판 둘(듀얼타워). 모르면 NULL이고 싱글로 그린다' AFTER cooler_type,
  ADD COLUMN color VARCHAR(20) NULL COMMENT '3D 색. 모르면 NULL이고 블랙으로 그린다';
ALTER TABLE gpu_spec
  ADD COLUMN shape VARCHAR(10) NULL COMMENT '3D 모양. GAMING=회색 백플레이트 3팬, AERO=흰색 3팬. NULL이면 길이와 색으로 고른다' AFTER distributor,
  ADD COLUMN color VARCHAR(20) NULL COMMENT '3D 색. 모르면 NULL이고 블랙으로 그린다' AFTER shape;
ALTER TABLE board_spec
  ADD COLUMN shape VARCHAR(10) NULL COMMENT '3D 모양. COVERED=덮개와 방열판이 기판을 많이 가림. 모르면 NULL이고 기본 보드로 그린다',
  ADD COLUMN color VARCHAR(20) NULL COMMENT '3D 색. 모르면 NULL이고 블랙으로 그린다';
ALTER TABLE ram_spec
  ADD COLUMN shape VARCHAR(10) NULL COMMENT '3D 모양. BARE=방열판 없음, HEATSINK=방열판, RGB=위에 조명. 모르면 NULL이고 방열판으로 그린다',
  ADD COLUMN color VARCHAR(20) NULL COMMENT '3D 색. 모르면 NULL이고 블랙으로 그린다';
