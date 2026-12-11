import assert from 'node:assert/strict'
import test from 'node:test'

import type { CodeReviewRecord } from '../src/types/codeReview.ts'
import type { CodexTask } from '../src/types/codex.ts'
import {
  codeReviewPatchFromTask,
  codeReviewPrompt,
  codeReviewRepairPrompt,
  parseCodeReviewResult,
  sanitizeLegacyCodeReviewRecord,
} from '../src/utils/codeReview.ts'

function review(): CodeReviewRecord {
  return {
    id: 'review-1',
    workspaceId: 'default',
    repositoryId: 'repo-1',
    repositoryName: 'WorkCove',
    repositoryPath: '/tmp/workcove',
    branch: 'refs/heads/feature/review',
    branchLabel: 'feature/review',
    branchAuthor: 'Alice',
    branchAuthorEmail: 'alice@example.com',
    reviewSince: '2026-10-29',
    reviewUntil: '2026-10-29',
    baseBranch: 'develop',
    baseCommit: '1111111111111111',
    headCommit: '2222222222222222',
    fromCommit: '1111111111111111',
    commitCount: 3,
    fileCount: 8,
    changedFiles: [
      'src/example.ts',
      'src/auth/session.ts',
    ],
    additions: 120,
    deletions: 24,
    focus: '重点检查权限',
    origin: 'manual',
    zentaoBugId: null,
    zentaoBugRemoteId: '',
    status: 'reviewing',
    summary: '',
    findings: [],
    manualNote: '',
    rawResult: '',
    iteration: 1,
    previousReviewId: null,
    codexSessionId: '',
    codexTaskId: '',
    repairSessionId: '',
    repairTaskId: '',
    createdAt: '2026-10-29T00:00:00Z',
    updatedAt: '2026-10-29T00:00:00Z',
    reviewedAt: null,
  }
}

test('builds a branch-scoped, read-only review prompt', () => {
  const prompt = codeReviewPrompt(review())

  assert.match(prompt, /1111111111111111\.\.2222222222222222/)
  assert.match(prompt, /不要修改代码/)
  assert.match(prompt, /重点检查权限/)
  assert.match(prompt, /提交时间范围：2026-10-29/)
  assert.match(prompt, /<CODE_REVIEW_RESULT>/)
  assert.match(prompt, /不要仅因为文件路径或类型就要求人工审核/)
  assert.doesNotMatch(
    prompt,
    /高风险文件的修改必须进入人工审核/,
  )
})

test('parses a pass verdict', () => {
  const result = parseCodeReviewResult(`
检查完成。
<CODE_REVIEW_RESULT>
{
  "verdict": "pass",
  "summary": "差异集中在页面和接口层，未发现需要人工介入的问题。",
  "findings": []
}
</CODE_REVIEW_RESULT>
`)

  assert.equal(result?.verdict, 'pass')
  assert.equal(result?.findings.length, 0)
})

test('a concrete warning does not require manual review by itself', () => {
  const result = parseCodeReviewResult(`
<CODE_REVIEW_RESULT>
{
  "verdict": "pass",
  "summary": "其他逻辑正常。",
  "findings": [{
    "title": "会话校验分支需要确认",
    "file": "src/auth/session.ts",
    "line": 42,
    "severity": "warning",
    "needsManual": false,
    "reason": "调整了登录态判断。",
    "suggestion": "人工确认过期会话行为。"
  }]
}
</CODE_REVIEW_RESULT>
`)

  assert.equal(result?.verdict, 'pass')
  assert.equal(result?.findings[0]?.needsManual, false)
})

test('high-risk file paths do not create manual review items', () => {
  const result = parseCodeReviewResult(
    `
<CODE_REVIEW_RESULT>
{
  "verdict": "pass",
  "summary": "未发现具体问题。",
  "findings": []
}
</CODE_REVIEW_RESULT>
`,
    ['src/services/order.ts', 'src/auth/session.ts'],
  )

  assert.equal(result?.verdict, 'pass')
  assert.deepEqual(result?.findings, [])
})

test('blocking findings still require manual review', () => {
  const result = parseCodeReviewResult(`
<CODE_REVIEW_RESULT>
{
  "verdict": "pass",
  "summary": "迁移可能删除现有字段。",
  "findings": [{
    "title": "迁移不可逆",
    "file": "db/migration/V3__change.sql",
    "line": 1,
    "severity": "blocking",
    "needsManual": false,
    "reason": "DROP COLUMN 可能导致数据丢失。",
    "suggestion": "确认备份和回滚方案。"
  }]
}
</CODE_REVIEW_RESULT>
`)

  assert.equal(result?.verdict, 'manual')
  assert.equal(result?.findings[0]?.severity, 'blocking')
})

test('malformed output never becomes an automatic approval', () => {
  assert.equal(
    parseCodeReviewResult('Codex 检查完成，没有问题。'),
    null,
  )
})

test('an interrupted review is recorded as stopped, not failed', () => {
  const completedAt = '2026-10-30T10:00:00.000Z'
  const patch = codeReviewPatchFromTask(review(), {
    id: 'review-task',
    status: 'interrupted',
    completedAt,
    error: 'Codex 初审已手动停止。',
    response: '',
  } as CodexTask)

  assert.equal(patch.status, 'stopped')
  assert.equal(patch.summary, 'Codex 初审已手动停止。')
  assert.equal(patch.reviewedAt, completedAt)
})

test('repair prompt contains confirmed review scope and notes', () => {
  const record = review()
  record.manualNote = '需要补充失败场景测试。'
  const prompt = codeReviewRepairPrompt(record, [
    {
      id: 'finding-1',
      title: '缺少异常分支测试',
      file: 'src/example.ts',
      line: 10,
      severity: 'warning',
      needsManual: true,
      reason: '新增分支没有测试覆盖。',
      suggestion: '补充失败请求用例。',
      status: 'confirmed',
    },
  ])

  assert.match(prompt, /src\/example\.ts:10/)
  assert.match(prompt, /需要补充失败场景测试/)
  assert.match(prompt, /不要自动提交/)
})

test('post-commit manual findings are recorded without blocking delivery', () => {
  const record = review()
  record.origin = 'zentao-plan'
  record.zentaoBugId = 31887
  record.zentaoBugRemoteId = '31887'
  const patch = codeReviewPatchFromTask(record, {
    id: 'review-task',
    status: 'completed',
    completedAt: '2026-10-30T10:00:00.000Z',
    error: '',
    response: `
<CODE_REVIEW_RESULT>
{
  "verdict": "manual",
  "summary": "权限判断需要人工确认。",
  "findings": [{
    "title": "权限分支需要确认",
    "file": "src/auth/session.ts",
    "line": 42,
    "severity": "warning",
    "needsManual": true,
    "reason": "本次提交修改了会话校验。",
    "suggestion": "人工确认过期会话行为。"
  }]
}
</CODE_REVIEW_RESULT>
`,
  } as CodexTask)

  assert.equal(patch.status, 'pending_manual')
  assert.equal(patch.findings?.length, 1)
  assert.equal(patch.findings?.[0]?.needsManual, true)
  assert.doesNotMatch(JSON.stringify(patch), /push|提交失败/)
})

test('legacy path-based risk items are removed when Codex passed', () => {
  const record = review()
  record.status = 'pending_manual'
  record.summary = 'Codex 初审发现需要人工确认的内容。'
  record.rawResult = `
<CODE_REVIEW_RESULT>
{
  "verdict": "pass",
  "summary": "迁移文件已检查，未发现具体问题。",
  "findings": []
}
</CODE_REVIEW_RESULT>
`
  record.findings = [
    {
      id: 'finding-risk-abc',
      title: '高风险文件改动需人工确认',
      file: 'audit/audit-impl/src/main/resources/task/migration/mysql/3.2.7.1/V1.sql',
      line: null,
      severity: 'warning',
      needsManual: true,
      reason: '旧版系统按文件类型强制标记。',
      suggestion: '无需人工确认。',
      status: 'pending',
    },
  ]

  const normalized = sanitizeLegacyCodeReviewRecord(record)
  assert.equal(normalized.status, 'passed')
  assert.deepEqual(normalized.findings, [])
  assert.equal(
    normalized.summary,
    '迁移文件已检查，未发现具体问题。',
  )
})
