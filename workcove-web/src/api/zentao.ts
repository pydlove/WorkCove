import {
  deleteNoContentWithHeaders,
  get,
  postJsonWithHeaders,
  putJsonWithHeaders,
} from '@/api/http'
import type {
  ZentaoBug,
  ZentaoBuild,
  ZentaoBuildBugConflictResult,
  ZentaoBuildBugManualVerification,
  ZentaoBuildCreateInput,
  ZentaoBuildOptions,
  ZentaoBuildPushResult,
  ZentaoConnection,
  ZentaoConnectionInput,
  ZentaoCreatedBuild,
  ZentaoCreatedTestTask,
  ZentaoLocalResolveInput,
  ZentaoNotBugInput,
  ZentaoProject,
  ZentaoProjectInput,
  ZentaoResolveInput,
  ZentaoSystem,
  ZentaoStory,
  ZentaoSyncResult,
  ZentaoTestTaskCreateInput,
  ZentaoTestTaskOptions,
  ZentaoVerificationStatus,
} from '@/types/zentao'
import type {
  ZentaoTestEvidence,
  ZentaoTestRun,
} from '@/types/zentaoTest'

const ACTION_HEADER = { 'X-WorkCove-Action': 'manage-zentao' }

export const getZentaoConnection = (workspaceId: string) =>
  get<ZentaoConnection>(
    `/development/zentao/connection?workspaceId=${encodeURIComponent(workspaceId)}`,
  )

export const saveZentaoConnection = (input: ZentaoConnectionInput) =>
  putJsonWithHeaders<ZentaoConnection>(
    '/development/zentao/connection',
    input,
    ACTION_HEADER,
  )

export const listZentaoProjects = (input: ZentaoProjectInput) =>
  postJsonWithHeaders<ZentaoProject[]>(
    '/development/zentao/projects',
    input,
    ACTION_HEADER,
    45_000,
  )

export const syncZentaoBugs = (workspaceId: string) =>
  postJsonWithHeaders<ZentaoSyncResult>(
    '/development/zentao/sync',
    { workspaceId },
    ACTION_HEADER,
    120_000,
  )

export const listZentaoBugs = (workspaceId: string) =>
  get<ZentaoBug[]>(
    `/development/zentao/bugs?workspaceId=${encodeURIComponent(workspaceId)}`,
  )

export const listZentaoBuilds = (workspaceId: string) =>
  get<ZentaoBuild[]>(
    `/development/zentao/builds?workspaceId=${encodeURIComponent(workspaceId)}`,
  )

export const listZentaoStories = (workspaceId: string) =>
  get<ZentaoStory[]>(
    `/development/zentao/stories?workspaceId=${encodeURIComponent(workspaceId)}`,
  )

export const listZentaoBuildBugs = (
  buildId: number,
  workspaceId: string,
) =>
  get<ZentaoBug[]>(
    `/development/zentao/builds/${buildId}/bugs?workspaceId=${encodeURIComponent(workspaceId)}`,
  )

export const listZentaoBuildOptions = (workspaceId: string) =>
  get<ZentaoBuildOptions>(
    `/development/zentao/build-options?workspaceId=${encodeURIComponent(workspaceId)}`,
  )

export const listZentaoSystems = (
  workspaceId: string,
  productId: string,
) =>
  get<ZentaoSystem[]>(
    `/development/zentao/systems?workspaceId=${encodeURIComponent(workspaceId)}`
      + `&productId=${encodeURIComponent(productId)}`,
  )

export const listZentaoTestTaskOptions = (
  workspaceId: string,
  productId: string,
) =>
  get<ZentaoTestTaskOptions>(
    `/development/zentao/test-task-options?workspaceId=${encodeURIComponent(workspaceId)}`
      + `&productId=${encodeURIComponent(productId)}`,
  )

export const createZentaoBuild = (input: ZentaoBuildCreateInput) =>
  postJsonWithHeaders<ZentaoCreatedBuild>(
    '/development/zentao/builds',
    input,
    ACTION_HEADER,
    60_000,
  )

export const pushZentaoBuild = (
  buildId: number,
  workspaceId: string,
  bugIds: number[],
) =>
  postJsonWithHeaders<ZentaoBuildPushResult>(
    `/development/zentao/builds/${buildId}/push`,
    { workspaceId, bugIds },
    ACTION_HEADER,
    60_000,
  )

export const keepZentaoBuildBug = (
  buildId: number,
  bugId: number,
  workspaceId: string,
) =>
  postJsonWithHeaders<ZentaoBuildBugConflictResult>(
    `/development/zentao/builds/${buildId}/bugs/${bugId}/keep`,
    { workspaceId },
    ACTION_HEADER,
    180_000,
  )

export const listZentaoBuildBugManualVerifications = (
  buildId: number,
  workspaceId: string,
) =>
  get<ZentaoBuildBugManualVerification[]>(
    `/development/zentao/builds/${buildId}/manual-verifications?workspaceId=${encodeURIComponent(workspaceId)}`,
  )

export const markZentaoBuildBugManualVerificationPassed = (
  buildId: number,
  bugId: number,
  workspaceId: string,
) =>
  postJsonWithHeaders<ZentaoBuildBugManualVerification>(
    `/development/zentao/builds/${buildId}/bugs/${bugId}/manual-verification`,
    { workspaceId },
    ACTION_HEADER,
    60_000,
  )

export const createZentaoTestTask = (
  buildId: number,
  input: ZentaoTestTaskCreateInput,
) =>
  postJsonWithHeaders<ZentaoCreatedTestTask>(
    `/development/zentao/builds/${buildId}/test-tasks`,
    input,
    ACTION_HEADER,
    60_000,
  )

export const resolveZentaoBug = (
  bugId: number,
  input: ZentaoResolveInput,
) =>
  postJsonWithHeaders<ZentaoBug>(
    `/development/zentao/bugs/${bugId}/resolve`,
    input,
    ACTION_HEADER,
    60_000,
  )

export const confirmZentaoBug = (
  bugId: number,
  workspaceId: string,
) =>
  putJsonWithHeaders<ZentaoBug>(
    `/development/zentao/bugs/${bugId}/confirm`,
    { workspaceId },
    ACTION_HEADER,
    60_000,
  )

export const resolveZentaoBugLocally = (
  bugId: number,
  input: ZentaoLocalResolveInput,
) =>
  putJsonWithHeaders<ZentaoBug>(
    `/development/zentao/bugs/${bugId}/local-resolve`,
    input,
    ACTION_HEADER,
  )

export const markZentaoBugFixing = (
  bugId: number,
  workspaceId: string,
) =>
  putJsonWithHeaders<ZentaoBug>(
    `/development/zentao/bugs/${bugId}/fixing`,
    { workspaceId },
    ACTION_HEADER,
  )

export const completeZentaoBugFix = (
  bugId: number,
  input: ZentaoLocalResolveInput,
) =>
  putJsonWithHeaders<ZentaoBug>(
    `/development/zentao/bugs/${bugId}/fix-completed`,
    input,
    ACTION_HEADER,
  )

export const publishZentaoBugSolution = (
  bugId: number,
  workspaceId: string,
) =>
  postJsonWithHeaders<ZentaoBug>(
    `/development/zentao/bugs/${bugId}/solution-comment`,
    { workspaceId },
    ACTION_HEADER,
    60_000,
  )

export const markZentaoBugResolved = (
  bugId: number,
  workspaceId: string,
) =>
  postJsonWithHeaders<ZentaoBug>(
    `/development/zentao/bugs/${bugId}/mark-resolved`,
    { workspaceId },
    ACTION_HEADER,
    60_000,
  )

export const recordZentaoBugVerification = (
  bugId: number,
  workspaceId: string,
  status: Exclude<ZentaoVerificationStatus, 'none'>,
) =>
  putJsonWithHeaders<ZentaoBug>(
    `/development/zentao/bugs/${bugId}/verification`,
    { workspaceId, status },
    ACTION_HEADER,
  )

export const markZentaoBugNotBug = (
  bugId: number,
  input: ZentaoNotBugInput,
) =>
  postJsonWithHeaders<ZentaoBug>(
    `/development/zentao/bugs/${bugId}/not-bug`,
    input,
    ACTION_HEADER,
    60_000,
  )

export const markZentaoBugManualRequired = (
  bugId: number,
  workspaceId: string,
  reason: string,
) =>
  putJsonWithHeaders<ZentaoBug>(
    `/development/zentao/bugs/${bugId}/manual-required`,
    { workspaceId, reason },
    ACTION_HEADER,
  )

export const deleteZentaoBug = (
  bugId: number,
  workspaceId: string,
) =>
  deleteNoContentWithHeaders(
    `/development/zentao/bugs/${bugId}?workspaceId=${encodeURIComponent(workspaceId)}`,
    ACTION_HEADER,
  )

export const prepareZentaoTestRun = (
  bugId: number,
  workspaceId: string,
) =>
  postJsonWithHeaders<ZentaoTestRun>(
    `/development/zentao/bugs/${bugId}/test-runs`,
    { workspaceId },
    ACTION_HEADER,
  )

export const appendZentaoTestComment = (
  bugId: number,
  input: {
    workspaceId: string
    runId: string
    environment: string
    proof: string
    screenshots: string[]
  },
) =>
  postJsonWithHeaders<{
    alreadyExists: boolean
    screenshotsUploaded: boolean
    bug: ZentaoBug
  }>(
    `/development/zentao/bugs/${bugId}/test-comment`,
    input,
    ACTION_HEADER,
    60_000,
  )

export const listZentaoTestEvidence = (
  bugId: number,
  runId: string,
  workspaceId: string,
) =>
  get<ZentaoTestEvidence[]>(
    `/development/zentao/bugs/${bugId}/test-runs/`
      + `${encodeURIComponent(runId)}/evidence`
      + `?workspaceId=${encodeURIComponent(workspaceId)}`,
  )
