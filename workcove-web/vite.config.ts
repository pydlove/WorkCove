import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath, URL } from 'node:url'

import vue from '@vitejs/plugin-vue'
import { defineConfig, type Plugin } from 'vite'

import { applicationHostPlugin } from './dev/applicationHostPlugin.mjs'

const apiTarget =
  process.env.WORKCOVE_API_TARGET ?? 'http://127.0.0.1:8790'
const releaseInfoPath = fileURLToPath(
  new URL('../workcove-desktop/release-info.json', import.meta.url),
)
const releaseInfo = JSON.parse(
  fs.readFileSync(releaseInfoPath, 'utf8'),
)
const devServerStartedAt = new Date().toISOString()
const releaseInfoModuleId = 'virtual:workcove-release-info'
const resolvedReleaseInfoModuleId = `\0${releaseInfoModuleId}`

function releaseInfoPlugin(): Plugin {
  return {
    name: 'workcove-release-info',
    resolveId(id) {
      return id === releaseInfoModuleId
        ? resolvedReleaseInfoModuleId
        : null
    },
    load(id) {
      if (id !== resolvedReleaseInfoModuleId) return null
      const releaseCode =
        process.env.WORKCOVE_RELEASE_CODE?.trim() ||
        releaseInfo.releaseCode
      return [
        `export const version = ${JSON.stringify(releaseInfo.version)}`,
        `export const releaseCode = ${JSON.stringify(releaseCode)}`,
      ].join('\n')
    },
    buildStart() {
      this.addWatchFile(releaseInfoPath)
    },
    configureServer(server) {
      const releaseInfo = JSON.parse(
        fs.readFileSync(releaseInfoPath, 'utf8'),
      )
      server.middlewares.use('/version.json', (_request, response) => {
        response.statusCode = 200
        response.setHeader(
          'Content-Type',
          'application/json; charset=utf-8',
        )
        response.setHeader('Cache-Control', 'no-store')
        response.end(
          JSON.stringify({
            service: 'workcove-dev-frontend',
            version: releaseInfo.version,
            releaseCode:
              process.env.WORKCOVE_RELEASE_CODE?.trim() ||
              releaseInfo.releaseCode,
            startedAt: devServerStartedAt,
          }),
        )
      })
      server.watcher.add(releaseInfoPath)
      server.watcher.on('change', (file) => {
        if (path.resolve(file) === releaseInfoPath) {
          void server.restart()
        }
      })
    },
  }
}

export default defineConfig({
  plugins: [releaseInfoPlugin(), vue(), applicationHostPlugin()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  clearScreen: false,
  server: {
    host: '127.0.0.1',
    port: 32581,
    strictPort: true,
    proxy: {
      '/api': {
        target: apiTarget,
        changeOrigin: true,
      },
      '/ws': {
        target: apiTarget,
        changeOrigin: true,
        ws: true,
      },
    },
  },
})
