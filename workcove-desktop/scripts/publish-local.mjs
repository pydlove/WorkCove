import crypto from 'node:crypto'
import fs from 'node:fs'
import os from 'node:os'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const userApproved = process.argv.includes('--user-approved')
const environmentApproved =
  process.env.WORKCOVE_CLIENT_UPDATE_APPROVED === '1'
if (!userApproved || !environmentApproved) {
  console.error(
    [
      '拒绝发布：客户端更新必须由用户在当前对话中明确授权。',
      '普通任务只能在研发环境更新和验证，禁止自动更新本机客户端。',
      '获得明确授权后执行：',
      'WORKCOVE_CLIENT_UPDATE_APPROVED=1 pnpm publish:local -- --user-approved',
    ].join('\n'),
  )
  process.exit(1)
}

const desktopDirectory = path.resolve(
  path.dirname(fileURLToPath(import.meta.url)),
  '..',
)
const distDirectory = path.join(desktopDirectory, 'dist')
const manifestPath = path.join(distDirectory, 'latest.json')
if (!fs.existsSync(manifestPath)) {
  throw new Error('缺少 dist/latest.json，请先执行 pnpm build:release')
}
const manifest = JSON.parse(fs.readFileSync(manifestPath, 'utf8'))
if (!manifest.runtime?.url || !manifest.runtime?.sha256) {
  throw new Error('dist/latest.json 缺少有效的 Runtime 描述')
}
const targetDirectory =
  process.env.WORKCOVE_RELEASES_DIR?.trim() ||
  path.join(
    os.homedir(),
    'Library',
    'Application Support',
    'com.pydlove.workcove',
    'backend',
    'downloads',
  )
fs.mkdirSync(targetDirectory, { recursive: true })

const assetFilenames = new Set()
for (const descriptor of [
  manifest.runtime,
  manifest.downloads?.macos,
]) {
  if (descriptor?.url) assetFilenames.add(path.basename(descriptor.url))
}
const runtimeArchive = path.join(
  distDirectory,
  path.basename(manifest.runtime.url),
)
if (!fs.existsSync(runtimeArchive)) {
  throw new Error(`Runtime 文件不存在：${runtimeArchive}`)
}
const runtimeDigest = crypto
  .createHash('sha256')
  .update(fs.readFileSync(runtimeArchive))
  .digest('hex')
if (runtimeDigest !== String(manifest.runtime.sha256).toLowerCase()) {
  throw new Error('Runtime SHA-256 校验失败，拒绝发布')
}

function copyAtomic(source, destination) {
  const temporary = `${destination}.tmp-${process.pid}-${Date.now()}`
  fs.copyFileSync(source, temporary)
  try {
    fs.renameSync(temporary, destination)
  } catch {
    fs.copyFileSync(temporary, destination)
    fs.rmSync(temporary, { force: true })
  }
}

// Publish immutable payloads first. The manifest is the commit point and is
// replaced last, so clients never observe a manifest before its archive.
for (const filename of assetFilenames) {
  const source = path.join(distDirectory, filename)
  if (!fs.existsSync(source)) {
    throw new Error(`发布文件不存在：${source}`)
  }
  copyAtomic(
    source,
    path.join(targetDirectory, filename),
  )
}
copyAtomic(manifestPath, path.join(targetDirectory, 'latest.json'))
console.log(`已发布到本机客户端更新目录：${targetDirectory}`)
