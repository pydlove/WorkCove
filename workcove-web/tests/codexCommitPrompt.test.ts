import assert from 'node:assert/strict'
import test from 'node:test'

import {
  buildCodexBatchCommitPrompt,
  buildCodexCommitPrompt,
  buildCodexQuickCommitPrompt,
} from '../src/utils/codexCommitPrompt.ts'

test('commit prompt disables bug detection and does not block on unrelated changes', () => {
  const prompt = buildCodexCommitPrompt({
    name: 'WorkCove',
    path: '/tmp/WorkCove',
  })

  assert.match(prompt, /不要进行 Bug 检测/)
  assert.match(prompt, /不得因为同时存在多个功能/)
  assert.match(prompt, /暂存所有剩余的当前改动/)
  assert.match(prompt, /fetch 远端更新当前分支/)
  assert.match(prompt, /git pull --rebase/)
  assert.match(prompt, /rebase 到该远端分支/)
  assert.match(prompt, /普通 `git push`/)
  assert.match(prompt, /git push -u origin/)
  assert.match(prompt, /禁止 force push/)
  assert.doesNotMatch(prompt, /发现异常时停止/)
  assert.doesNotMatch(prompt, /与当前任务无关的改动.*停止/)
})

test('commit prompt still guards conflicts and confirmed plaintext secrets', () => {
  const prompt = buildCodexCommitPrompt({
    name: 'WorkCove',
    path: '/tmp/WorkCove',
  })

  assert.match(prompt, /未解决的合并冲突/)
  assert.match(prompt, /明文密码、令牌、私钥/)
  assert.match(prompt, /不要仅凭文件名/)
})

test('batch commit prompt processes every repository independently', () => {
  const prompt = buildCodexBatchCommitPrompt([
    { name: 'api_pak', path: '/repo/api_pak' },
    { name: 'app_audit', path: '/repo/app_audit' },
    { name: 'app-audit-frontend', path: '/repo/app-audit-frontend' },
  ])

  assert.match(prompt, /Git 批量提交任务/)
  assert.match(prompt, /api_pak：\/repo\/api_pak/)
  assert.match(prompt, /app_audit：\/repo\/app_audit/)
  assert.match(prompt, /git -C <仓库路径>/)
  assert.match(prompt, /无改动，已跳过/)
  assert.match(prompt, /各仓库相互独立/)
  assert.match(prompt, /fetch 更新当前分支/)
  assert.match(prompt, /git -C <仓库路径> pull --rebase/)
  assert.match(prompt, /git push -u origin/)
  assert.match(prompt, /禁止 force push/)
})

test('quick commit prompt authorizes branch selection and push', () => {
  const prompt = buildCodexQuickCommitPrompt({
    name: 'http_parse',
    path: '/repo/http_parse',
    remoteUrl: 'git@example.com:aisg/http_parse.git',
  })

  assert.match(prompt, /【Git 分支约束】/)
  assert.match(prompt, /明确授权 Codex.*选择合适分支/)
  assert.match(prompt, /保护分支/)
  assert.match(prompt, /创建语义清晰的新功能分支/)
  assert.match(prompt, /git pull --rebase/)
  assert.match(prompt, /git push -u origin/)
  assert.match(prompt, /禁止 force push/)
  assert.match(prompt, /选择的分支及原因/)
})
