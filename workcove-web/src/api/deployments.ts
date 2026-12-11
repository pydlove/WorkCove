import {
  get as getJson,
  postJsonWithHeaders,
} from '@/api/http'
import type {
  DeploymentConfig,
  DeploymentExecutionResponse,
} from '@/types/deployment'

const ACTION_HEADER = { 'X-WorkCove-Action': 'deploy-script' }
const START_TIMEOUT_MS = 20_000

export const startDeploymentScript = (
  deployment: DeploymentConfig,
) =>
  postJsonWithHeaders<DeploymentExecutionResponse>(
    '/development/deployments/execute',
    {
      workspaceId: deployment.workspaceId,
      serverId: deployment.serverId,
      remoteDirectory: deployment.remoteDirectory,
      scriptFilename: deployment.scriptFilename,
      scriptContent: deployment.scriptContent,
    },
    ACTION_HEADER,
    START_TIMEOUT_MS,
  )

export const getDeploymentExecution = (
  jobId: string,
  workspaceId: string,
) =>
  getJson<DeploymentExecutionResponse>(
    `/development/deployments/executions/${encodeURIComponent(jobId)}` +
      `?workspaceId=${encodeURIComponent(workspaceId)}`,
  )
