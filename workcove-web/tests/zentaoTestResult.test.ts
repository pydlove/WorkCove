import assert from 'node:assert/strict'
import test from 'node:test'

import {
  extractZentaoTestResult,
  zentaoTestResultPassed,
} from '../src/utils/zentaoTestResult.ts'

test('extracts a passing Codex test result', () => {
  assert.deepEqual(
    extractZentaoTestResult(
      [
        '测试结论：通过',
        '测试环境：研发环境，Chrome 141，分支 feature_V3.0.2_R100',
        '问题描述：列表最后一条告警的下一页按钮仍可点击。',
        '修复证明：最后一条告警时按钮已置灰，截图验证通过。',
      ].join('\n'),
    ),
    {
      status: 'passed',
      environment: '研发环境，Chrome 141，分支 feature_V3.0.2_R100',
      problemDescription: '列表最后一条告警的下一页按钮仍可点击。',
      proof: '最后一条告警时按钮已置灰，截图验证通过。',
    },
  )
})

test('supports markdown headings and failed results', () => {
  const result = extractZentaoTestResult(
    [
      '## 测试结论',
      '未通过',
      '## 测试环境',
      '研发环境 / Safari',
      '## 问题描述',
      '点击下一条仍然报错。',
      '## 修复证明',
      '控制台仍有异常。',
    ].join('\n'),
  )
  assert.equal(result.status, 'failed')
  assert.equal(result.environment, '研发环境 / Safari')
  assert.equal(result.problemDescription, '点击下一条仍然报错。')
  assert.equal(result.proof, '控制台仍有异常。')
})

test('falls back to the full response when structured labels are absent', () => {
  const result = extractZentaoTestResult(
    '页面可以正常打开，但没有可用的测试截图。',
  )
  assert.equal(result.status, 'blocked')
  assert.equal(
    result.proof,
    '页面可以正常打开，但没有可用的测试截图。',
  )
})

test('recognizes a passing retest from an automatic repair response', () => {
  const response = [
    '测试结论：通过',
    '测试环境：研发环境',
    '问题描述：刷新后页面已加载新构建。',
    '修复证明：页面字段已统一，截图已保存。',
  ].join('\n')

  assert.equal(zentaoTestResultPassed(response), true)
  assert.equal(
    zentaoTestResultPassed('测试结论：失败\n问题描述：仍有旧文案。'),
    false,
  )
})

test('infers a passing result from an explicit verification result section', () => {
  const response = [
    '已完成抽屉修复、部署和同入口复验。',
    '解决方案：统一风险等级字段。',
    '定位原因：公共配置引用旧字段。',
    '验证结果：相关自动化测试、ESLint、npm run build 和 git diff --check 均通过；页面实际显示“风险等级：中”，且不存在“合规性等级”。',
  ].join('\n')

  const result = extractZentaoTestResult(response)
  assert.equal(result.status, 'passed')
  assert.match(result.proof, /均通过/)
})
