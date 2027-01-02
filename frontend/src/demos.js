// 팀이 맞춘 견적의 공유 주소 (#83). 공유 주소는 서버마다 달라서, 시연 서버에서 만든 주소로 바꿔 넣는다
export const TEAM_DECKS = [
  { code: 'deckQhd001', name: 'QHD 게임용', tag: '게임용' },
  { code: 'deckLight1', name: '가벼운 게임용', tag: '게임용' },
  { code: 'deckVideo1', name: '4K 영상 편집 작업용', tag: '작업용' },
]

export const PRESETS = [
  { code: 'demoPass01', name: '모두 맞는 조합', urlOf: (code) => `/builds/${code}/check` },
  { code: 'demoFail01', name: '그래픽카드가 안 맞는 조합', urlOf: (code) => `/builds/${code}/check` },
  { code: 'demoLess01', name: '부품을 덜 고른 조합', urlOf: (code) => `/pick?build=${code}` },
]
