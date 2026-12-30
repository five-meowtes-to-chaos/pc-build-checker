import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'
import mockApi from './mocks/api.js'

// npm run dev는 내 컴퓨터의 백엔드로, npm run dev:mock은 mocks/의 가짜 응답으로 보낸다
export default defineConfig(({ mode }) => ({
  plugins: [react(), mode === 'mock' && mockApi],
  server: { proxy: mode === 'mock' ? undefined : { '/api': 'http://localhost:8080' } },
}))
