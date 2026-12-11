import { defineStore } from 'pinia'

import {
  getDeploymentExecution,
  startDeploymentScript,
} from '@/api/deployments'
import { ApiError } from '@/api/http'
import {
  loadLocalDeployments,
  newDeploymentId,
  saveLocalDeployments,
} from '@/services/localDeployments'
import type {
  DeploymentConfig,
  DeploymentExecutionResponse,
  DeploymentInput,
  DeploymentRun,
} from '@/types/deployment'
import { DEFAULT_WORKSPACE_ID } from '@/types/workspace'

function errorMessage(error: unknown) {
  return error instanceof Error ? error.message : '部署执行失败'
}

function responseToRun(
  deployment: DeploymentConfig,
  response: DeploymentExecutionResponse,
): DeploymentRun {
  return {
    id: response.jobId || newDeploymentId(),
    jobId: response.jobId,
    workspaceId: deployment.workspaceId,
    deploymentId: deployment.id,
    deploymentName: deployment.name,
    serverId: deployment.serverId,
    serverName: deployment.serverName,
    status: response.status,
    exitCode: response.exitCode,
    summary: response.summary,
    output: response.output,
    startedAt: response.startedAt,
    finishedAt: response.finishedAt,
  }
}

function isRunning(run: DeploymentRun) {
  return run.status === 'RUNNING'
}

export const useDeploymentStore = defineStore('deployments', {
  state: () => ({
    ownerEmail: '',
    deployments: [] as DeploymentConfig[],
    runs: [] as DeploymentRun[],
  }),
  actions: {
    load(email: string) {
      const normalizedEmail =
        email.trim().toLocaleLowerCase('en-US')
      if (!normalizedEmail) {
        this.ownerEmail = ''
        this.deployments = []
        this.runs = []
        return
      }
      if (this.ownerEmail === normalizedEmail) return

      const state = loadLocalDeployments(normalizedEmail)
      this.ownerEmail = normalizedEmail
      this.deployments = state.deployments
      this.runs = state.runs
    },
    persist() {
      if (!this.ownerEmail) return
      saveLocalDeployments(this.ownerEmail, {
        deployments: this.deployments,
        runs: this.runs,
      })
    },
    saveDeployment(input: DeploymentInput) {
      const existing = input.id
        ? this.deployments.find((item) => item.id === input.id)
        : null
      const now = new Date().toISOString()
      const deployment: DeploymentConfig = {
        id: input.id ?? newDeploymentId(),
        workspaceId:
          input.workspaceId ??
          existing?.workspaceId ??
          DEFAULT_WORKSPACE_ID,
        name: input.name.trim(),
        serverId: input.serverId,
        serverName: input.serverName.trim(),
        remoteDirectory: '',
        scriptFilename: input.scriptFilename.trim(),
        scriptContent: input.scriptContent,
        projectPaths: [
          ...new Set(
            (input.projectPaths ?? existing?.projectPaths ?? [])
              .map((projectPath) => projectPath.trim())
              .filter(Boolean),
          ),
        ],
        createdAt: existing?.createdAt ?? now,
        updatedAt: now,
      }
      this.deployments = existing
        ? this.deployments.map((item) =>
            item.id === deployment.id ? deployment : item,
          )
        : [deployment, ...this.deployments]
      this.persist()
      return deployment
    },
    copyDeployments(ids: string[], targetWorkspaceId: string) {
      const selectedIds = new Set(ids)
      const sources = this.deployments.filter(
        (deployment) =>
          selectedIds.has(deployment.id) &&
          deployment.workspaceId !== targetWorkspaceId,
      )
      if (sources.length === 0) return 0

      const now = new Date().toISOString()
      const copies = sources.map<DeploymentConfig>((deployment) => ({
        ...deployment,
        id: newDeploymentId(),
        workspaceId: targetWorkspaceId,
        serverId: null,
        serverName: '',
        createdAt: now,
        updatedAt: now,
      }))
      this.deployments = [...copies, ...this.deployments]
      this.persist()
      return copies.length
    },
    moveDeployments(ids: string[], targetWorkspaceId: string) {
      const selectedIds = new Set(ids)
      const moved = this.deployments.filter(
        (deployment) =>
          selectedIds.has(deployment.id) &&
          deployment.workspaceId !== targetWorkspaceId,
      )
      if (moved.length === 0) return 0

      const now = new Date().toISOString()
      this.deployments = this.deployments.map((deployment) =>
        selectedIds.has(deployment.id)
          ? {
              ...deployment,
              workspaceId: targetWorkspaceId,
              serverId: null,
              serverName: '',
              updatedAt: now,
            }
          : deployment,
      )
      this.runs = this.runs.map((run) =>
        selectedIds.has(run.deploymentId)
          ? { ...run, workspaceId: targetWorkspaceId }
          : run,
      )
      this.persist()
      return moved.length
    },
    removeDeployments(ids: string[]) {
      const selectedIds = new Set(ids)
      const next = this.deployments.filter(
        (deployment) => !selectedIds.has(deployment.id),
      )
      const removed = this.deployments.length - next.length
      if (removed === 0) return 0

      this.deployments = next
      this.runs = this.runs.filter(
        (run) => !selectedIds.has(run.deploymentId),
      )
      this.persist()
      return removed
    },
    upsertRun(run: DeploymentRun) {
      const existing = this.runs.some((item) => item.id === run.id)
      this.runs = existing
        ? this.runs.map((item) => (item.id === run.id ? run : item))
        : [run, ...this.runs].slice(0, 200)
      this.persist()
      return run
    },
    async startDeployment(id: string) {
      const deployment = this.deployments.find((item) => item.id === id)
      if (!deployment) throw new Error('部署配置不存在')
      if (deployment.serverId === null) {
        throw new Error('请先为部署配置选择服务器')
      }

      const submittedAt = new Date().toISOString()
      try {
        const result = await startDeploymentScript(deployment)
        return this.upsertRun(responseToRun(deployment, result))
      } catch (error) {
        return this.upsertRun({
          id: newDeploymentId(),
          jobId: '',
          workspaceId: deployment.workspaceId,
          deploymentId: deployment.id,
          deploymentName: deployment.name,
          serverId: deployment.serverId,
          serverName: deployment.serverName,
          status: 'FAILED',
          exitCode: null,
          summary: errorMessage(error),
          output: `[平台] ${errorMessage(error)}\n`,
          startedAt: submittedAt,
          finishedAt: new Date().toISOString(),
        })
      }
    },
    async refreshDeploymentRun(id: string) {
      const run = this.runs.find((item) => item.id === id)
      if (!run) throw new Error('执行记录不存在')
      if (!isRunning(run) || !run.jobId) return run

      try {
        const result = await getDeploymentExecution(
          run.jobId,
          run.workspaceId,
        )
        return this.upsertRun({
          ...run,
          status: result.status,
          exitCode: result.exitCode,
          summary: result.summary,
          output: result.output,
          finishedAt: result.finishedAt,
        })
      } catch (error) {
        if (error instanceof ApiError && error.status === 404) {
          return this.upsertRun({
            ...run,
            status: 'FAILED',
            summary: '后台部署任务不存在或已中断',
            output:
              run.output +
              '\n[平台][ERROR] 后台部署任务不存在或已中断\n',
            finishedAt: new Date().toISOString(),
          })
        }
        throw error
      }
    },
    markDeploymentRunFailed(id: string, summary: string) {
      const run = this.runs.find((item) => item.id === id)
      if (!run) throw new Error('执行记录不存在')
      return this.upsertRun({
        ...run,
        status: 'FAILED',
        summary,
        output: `${run.output}\n[平台][ERROR] ${summary}\n`,
        finishedAt: new Date().toISOString(),
      })
    },
    async waitForDeploymentRun(id: string) {
      const deadline = Date.now() + 21 * 60 * 1000
      let run = this.runs.find((item) => item.id === id)
      if (!run) throw new Error('执行记录不存在')
      let failures = 0
      while (isRunning(run) && Date.now() < deadline) {
        await new Promise((resolve) => {
          globalThis.setTimeout(resolve, 1000)
        })
        try {
          run = await this.refreshDeploymentRun(id)
          failures = 0
        } catch (error) {
          failures += 1
          if (failures >= 3) {
            return this.markDeploymentRunFailed(
              id,
              `读取部署状态失败：${errorMessage(error)}`,
            )
          }
        }
      }
      if (run && isRunning(run)) {
        return this.markDeploymentRunFailed(
          id,
          '等待部署执行结果超时',
        )
      }
      return run
    },
    async executeDeployment(id: string) {
      const run = await this.startDeployment(id)
      return this.waitForDeploymentRun(run.id)
    },
  },
})
