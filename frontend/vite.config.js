import { readFileSync } from 'node:fs'
import { json } from 'node:stream/consumers'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// shortcut: 백엔드가 생길 때까지 npm run dev에서만 mocks/ 파일로 답한다. 생기면 이 플러그인을 지우고 server.proxy로 바꾼다.
const mockApi = {
  name: 'mock-api',
  apply: 'serve',
  configureServer(server) {
    server.middlewares.use('/api/recommendations', async (req, res) => {
      const { budget } = await json(req)
      const file = budget !== null && budget < 1100000 ? 'recommendation-impossible' : 'recommendation-ok'
      res.setHeader('Content-Type', 'application/json')
      res.end(readFileSync(new URL(`./mocks/${file}.json`, import.meta.url)))
    })
  },
}

export default defineConfig({ plugins: [react(), mockApi] })
