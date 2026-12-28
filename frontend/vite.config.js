import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'
import mockApi from './mocks/api.js'

export default defineConfig({ plugins: [react(), mockApi] })
