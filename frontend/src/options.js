// 값은 석민 DB·API 초안 3-1, 3-2의 글자와 같다
export const PURPOSES = [
  ['GAME', '게임'],
  ['VIDEO', '영상 편집'],
  ['LOCAL_AI', '로컬 AI', '내 PC에서 AI를 직접 돌려요'],
]
export const GAME_GROUPS = [
  ['FPS', 'FPS 대전', '카운터 스트라이크 2, 발로란트'],
  ['BATTLE_ROYALE', '배틀로얄', '배틀그라운드, 에이펙스 레전드'],
  ['MMORPG', 'MMORPG', '로스트아크, 검은사막'],
  ['AAA', '최신 대작', '몬스터 헌터 와일즈, 사이버펑크 2077'],
  ['STRATEGY', '전략·시뮬레이션', '문명 VII, 시티즈: 스카이라인 II'],
  ['LIGHT', '가벼운 온라인 게임', '롤, 피파, 메이플'],
]
export const FHD = ['FHD', 'FHD', '1920×1080']
export const QHD = ['QHD', 'QHD', '2560×1440']
export const UHD = ['UHD', '4K', '3840×2160']
export const FPS_TARGETS = [['60', '60프레임'], ['144', '144프레임'], ['240', '240프레임']]
export const RAY_TRACING = [['false', '끄기'], ['true', '켜기', '빛과 그림자가 더 진짜 같지만 프레임이 내려가요']]
export const VIDEO_WORKS = [['CUT', '컷 편집'], ['COLOR', '색보정']]
export const RUNS_LOCALLY = [['true', '내 PC에서 직접 돌려요'], ['false', 'ChatGPT·Claude 같은 서비스만 써요']]
export const AI_TASKS = [['CHAT', '대화·요약'], ['CODING', '코딩 보조'], ['ADVANCED', '고급 대화·코딩'], ['IMAGE', '이미지 생성']]
