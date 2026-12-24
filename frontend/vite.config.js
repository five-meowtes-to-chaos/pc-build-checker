import { readFileSync } from 'node:fs'
import { json } from 'node:stream/consumers'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// shortcut: 백엔드가 생길 때까지 npm run dev에서만 mocks/ 파일로 답한다. 생기면 이 플러그인을 지우고 server.proxy로 바꾼다.
const mockApi = {
  name: 'mock-api',
  apply: 'serve',
  configureServer(server) {
    server.middlewares.use('/api', async (req, res) => {
      const mock = (name) => readFileSync(new URL(`./mocks/${name}.json`, import.meta.url))
      const [resource, code, action] = req.url.slice(1).split('/')
      const route = `${req.method} ${[resource, code && ':code', action].filter(Boolean).join('/')}`

      let body
      if (route === 'POST recommendations') {
        const { budget } = await json(req)
        body = mock(budget !== null && budget < 1100000 ? 'recommendation-impossible' : 'recommendation-ok')
      } else if (route === 'GET builds/:code' && code !== 'none') body = mock('build-basic')
      else if (route === 'POST builds/:code/explanation') body = mock('explanation')
      else if (route === 'POST builds/:code/share') body = '{ "code": "s3Rk8TnV5b" }'
      else {
        res.statusCode = 404
        body = '{ "error": "NOT_FOUND" }'
      }
      res.setHeader('Content-Type', 'application/json')
      res.end(body)
    })
  },
}

export default defineConfig({ plugins: [react(), mockApi] })
