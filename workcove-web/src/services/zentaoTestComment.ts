import { appendZentaoTestComment } from '@/api/zentao'
import type { ZentaoBug } from '@/types/zentao'
import type { ZentaoTestResult } from '@/types/zentaoTest'

export async function publishZentaoTestResultComment(
  result: ZentaoTestResult,
  options: { force?: boolean } = {},
): Promise<{
  alreadyExists: boolean
  screenshotsUploaded: boolean
  bug: ZentaoBug
  result: ZentaoTestResult
}> {
  void options
  if (result.status !== 'passed') {
    throw new Error('只有测试通过的 Codex 结果才能回写禅道')
  }
  const response = await appendZentaoTestComment(result.bugId, {
    workspaceId: result.workspaceId,
    runId: result.runId,
    environment: result.environment,
    screenshots: result.screenshots,
    proof: [
      result.proof,
      '',
      `问题描述：${result.problemDescription}`,
    ].join('\n'),
  })
  return {
    alreadyExists: response.alreadyExists,
    screenshotsUploaded: response.screenshotsUploaded,
    bug: response.bug,
    result: {
      ...result,
      zentaoNoteAt: new Date().toISOString(),
      zentaoNoteError: '',
    },
  }
}

export function failedZentaoTestComment(
  result: ZentaoTestResult,
  error: unknown,
) {
  return {
    ...result,
    zentaoNoteError:
      error instanceof Error
        ? error.message
        : '同步测试说明到禅道失败',
  }
}
