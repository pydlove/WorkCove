import { defineStore } from 'pinia'

import {
  completeZentaoBugFix,
  confirmZentaoBug,
  createZentaoBuild,
  createZentaoTestTask,
  deleteZentaoBug,
  getZentaoConnection,
  keepZentaoBuildBug,
  listZentaoBuildBugs,
  listZentaoBuildBugManualVerifications,
  listZentaoBuilds,
  listZentaoBuildOptions,
  listZentaoBugs,
  listZentaoProjects,
  listZentaoStories,
  listZentaoSystems,
  pushZentaoBuild,
  resolveZentaoBug,
  resolveZentaoBugLocally,
  listZentaoTestTaskOptions,
  markZentaoBugFixing,
  markZentaoBugManualRequired,
  markZentaoBugNotBug,
  markZentaoBugResolved,
  markZentaoBuildBugManualVerificationPassed,
  publishZentaoBugSolution,
  recordZentaoBugVerification,
  saveZentaoConnection,
  syncZentaoBugs,
} from '@/api/zentao'
import type {
  ZentaoBug,
  ZentaoBuild,
  ZentaoBuildBugManualVerification,
  ZentaoBuildCreateInput,
  ZentaoBuildOptions,
  ZentaoConnection,
  ZentaoConnectionInput,
  ZentaoCreatedBuild,
  ZentaoCreatedTestTask,
  ZentaoLocalResolveInput,
  ZentaoNotBugInput,
  ZentaoProjectInput,
  ZentaoResolveInput,
  ZentaoSystem,
  ZentaoStory,
  ZentaoTestTaskCreateInput,
  ZentaoTestTaskOptions,
  ZentaoVerificationStatus,
} from '@/types/zentao'
import type { CodexTaskAttachment } from '@/types/codex'
import type { TestEnvironment } from '@/types/testEnvironment'
import type { ZentaoPlanTaskContext } from '@/types/zentaoPlan'

const EMPTY_CONNECTION: ZentaoConnection = {
  configured: false,
  baseUrl: '',
  username: '',
  password: '',
  projectIds: [],
  lastSyncedAt: null,
}

export const useZentaoStore = defineStore('zentao', {
  state: () => ({
    ownerEmail: '',
    workspaceId: '',
    connection: { ...EMPTY_CONNECTION } as ZentaoConnection,
    bugs: [] as ZentaoBug[],
    stories: [] as ZentaoStory[],
    builds: [] as ZentaoBuild[],
    selectedBugId: 0,
    codexPrefillRequest: null as {
      bugIds: number[]
      prompt: string
      displayPrompt?: string
      bugs: ZentaoBug[]
      nonce: number
      attachments: CodexTaskAttachment[]
    } | null,
    codexTestPrefillRequest: null as {
      bugId: number
      runId: string
      evidenceDirectory: string
      environment: TestEnvironment
      cwd?: string
      sessionId?: string
      autoSend?: boolean
      planTask?: ZentaoPlanTaskContext
      bug?: ZentaoBug
      deploymentHandledByCodex?: boolean
      nonce: number
    } | null,
    loading: false,
    syncing: false,
    error: '',
    loadSequence: 0,
  }),
  getters: {
    activeBugs: (state) =>
      state.bugs.filter(
        (bug) =>
          !bug.localDeleted &&
          bug.platformStatus !== 'verified_completed' &&
          bug.platformStatus !== 'verified_resolved' &&
          bug.platformStatus !== 'not_bug_resolved',
      ),
    selectedBug(state): ZentaoBug | null {
      return (
        state.bugs.find((bug) => bug.id === state.selectedBugId) ?? null
      )
    },
  },
  actions: {
    replaceBug(updated: ZentaoBug) {
      this.bugs = this.bugs.map((bug) =>
        bug.id === updated.id ? updated : bug,
      )
    },
    async load(email: string, workspaceId: string, force = false) {
      const normalizedEmail = email.trim().toLocaleLowerCase('en-US')
      if (!normalizedEmail || !workspaceId) {
        this.ownerEmail = ''
        this.workspaceId = ''
        this.connection = { ...EMPTY_CONNECTION }
        this.bugs = []
        this.stories = []
        this.builds = []
        this.selectedBugId = 0
        this.codexPrefillRequest = null
        this.codexTestPrefillRequest = null
        this.loading = false
        this.syncing = false
        this.error = ''
        this.loadSequence += 1
        return
      }
      if (
        !force &&
        this.ownerEmail === normalizedEmail &&
        this.workspaceId === workspaceId
      ) {
        return
      }

      const sequence = ++this.loadSequence
      const workspaceChanged = this.workspaceId !== workspaceId
      this.ownerEmail = normalizedEmail
      this.workspaceId = workspaceId
      this.loading = true
      this.error = ''
      if (workspaceChanged) {
        this.connection = { ...EMPTY_CONNECTION }
        this.bugs = []
        this.stories = []
        this.builds = []
        this.selectedBugId = 0
        this.codexPrefillRequest = null
        this.codexTestPrefillRequest = null
      }
      try {
        const [connection, bugs, stories, builds] = await Promise.all([
          getZentaoConnection(workspaceId),
          listZentaoBugs(workspaceId),
          listZentaoStories(workspaceId),
          listZentaoBuilds(workspaceId),
        ])
        if (
          sequence !== this.loadSequence ||
          this.workspaceId !== workspaceId
        ) {
          return
        }
        this.connection = connection
        this.bugs = bugs
        this.stories = stories
        this.builds = builds
        if (
          this.selectedBugId &&
          !bugs.some((bug) => bug.id === this.selectedBugId)
        ) {
          this.selectedBugId = 0
        }
      } catch (error) {
        if (
          sequence !== this.loadSequence ||
          this.workspaceId !== workspaceId
        ) {
          return
        }
        this.connection = { ...EMPTY_CONNECTION }
        this.bugs = []
        this.stories = []
        this.builds = []
        this.error =
          error instanceof Error ? error.message : '无法读取禅道数据'
      } finally {
        if (
          sequence === this.loadSequence &&
          this.workspaceId === workspaceId
        ) {
          this.loading = false
        }
      }
    },
    async saveConnection(input: ZentaoConnectionInput) {
      const workspaceId = this.workspaceId
      if (!workspaceId || input.workspaceId !== workspaceId) {
        throw new Error('禅道配置不属于当前工作空间')
      }
      const connection = await saveZentaoConnection(input)
      if (this.workspaceId === workspaceId) {
        this.connection = connection
      }
      return connection
    },
    async loadProjects(input: ZentaoProjectInput) {
      return listZentaoProjects(input)
    },
    async loadBuildOptions(): Promise<ZentaoBuildOptions> {
      if (!this.workspaceId) {
        throw new Error('工作空间尚未初始化')
      }
      return listZentaoBuildOptions(this.workspaceId)
    },
    async loadSystems(productId: string): Promise<ZentaoSystem[]> {
      if (!this.workspaceId) {
        throw new Error('工作空间尚未初始化')
      }
      return listZentaoSystems(this.workspaceId, productId)
    },
    async loadTestTaskOptions(
      productId: string,
    ): Promise<ZentaoTestTaskOptions> {
      if (!this.workspaceId) {
        throw new Error('工作空间尚未初始化')
      }
      return listZentaoTestTaskOptions(this.workspaceId, productId)
    },
    async createBuild(
      input: Omit<ZentaoBuildCreateInput, 'workspaceId'>,
    ): Promise<ZentaoCreatedBuild> {
      if (!this.workspaceId) {
        throw new Error('工作空间尚未初始化')
      }
      const created = await createZentaoBuild({
        ...input,
        workspaceId: this.workspaceId,
      })
      return created
    },
    async createTestTask(
      buildId: number,
      input: Omit<ZentaoTestTaskCreateInput, 'workspaceId'>,
    ): Promise<ZentaoCreatedTestTask> {
      if (!this.workspaceId) {
        throw new Error('工作空间尚未初始化')
      }
      return createZentaoTestTask(buildId, {
        ...input,
        workspaceId: this.workspaceId,
      })
    },
    async pushBuild(buildId: number, bugIds: number[]) {
      if (!this.workspaceId) {
        throw new Error('工作空间尚未初始化')
      }
      const pushed = await pushZentaoBuild(
        buildId,
        this.workspaceId,
        bugIds,
      )
      const build = this.builds.find((item) => item.id === buildId)
      if (build) {
        build.bugIds = [
          ...new Set([
            ...(build.bugIds ?? []),
            ...pushed.remoteBugIds,
          ]),
        ]
      }
      const selectedBugIds = new Set(bugIds)
      const resolvedAt = new Date().toISOString()
      for (const bug of this.bugs) {
        if (!selectedBugIds.has(bug.id)) continue
        bug.platformStatus = 'verified_resolved'
        bug.status = 'resolved'
        bug.active = false
        bug.assignedTo = bug.openedBy || this.connection.username
        bug.resolvedBy = this.connection.username
        bug.resolution = 'fixed'
        bug.resolutionAt = resolvedAt
      }
      return pushed
    },
    async keepBuildBug(buildId: number, bugId: number) {
      if (!this.workspaceId) {
        throw new Error('工作空间尚未初始化')
      }
      const result = await keepZentaoBuildBug(
        buildId,
        bugId,
        this.workspaceId,
      )
      const removedBuildIds = new Set(
        result.removedRemoteBuildIds,
      )
      for (const build of this.builds) {
        if (build.remoteId === result.remoteBuildId) {
          build.bugIds = [
            ...new Set([
              ...(build.bugIds ?? []),
              result.remoteBugId,
            ]),
          ]
          continue
        }
        if (removedBuildIds.has(build.remoteId)) {
          build.bugIds = (build.bugIds ?? []).filter(
            (remoteId) => remoteId !== result.remoteBugId,
          )
        }
      }
      return result
    },
    async buildBugManualVerifications(buildId: number) {
      if (!this.workspaceId) {
        throw new Error('工作空间尚未初始化')
      }
      return listZentaoBuildBugManualVerifications(
        buildId,
        this.workspaceId,
      )
    },
    async markBuildBugManualVerificationPassed(
      buildId: number,
      bugId: number,
    ): Promise<ZentaoBuildBugManualVerification> {
      if (!this.workspaceId) {
        throw new Error('工作空间尚未初始化')
      }
      return markZentaoBuildBugManualVerificationPassed(
        buildId,
        bugId,
        this.workspaceId,
      )
    },
    async buildBugs(buildId: number) {
      if (!this.workspaceId) {
        throw new Error('工作空间尚未初始化')
      }
      return listZentaoBuildBugs(buildId, this.workspaceId)
    },
    async sync() {
      const workspaceId = this.workspaceId
      if (!workspaceId) return null
      this.syncing = true
      this.error = ''
      try {
        const result = await syncZentaoBugs(workspaceId)
        const [bugs, stories, builds] = await Promise.all([
          listZentaoBugs(workspaceId),
          listZentaoStories(workspaceId),
          listZentaoBuilds(workspaceId),
        ])
        if (this.workspaceId !== workspaceId) return result
        this.bugs = bugs
        this.stories = stories
        this.builds = builds
        this.connection = {
          ...this.connection,
          configured: true,
          lastSyncedAt: result.syncedAt,
        }
        return result
      } catch (error) {
        if (this.workspaceId === workspaceId) {
          this.error =
            error instanceof Error ? error.message : '同步禅道数据失败'
        }
        throw error
      } finally {
        if (this.workspaceId === workspaceId) {
          this.syncing = false
        }
      }
    },
    selectBug(id: number) {
      this.selectedBugId = id
    },
    requestCodexPrefill(
      bugIds: number | number[],
      prompt: string,
      bugs: ZentaoBug[] = [],
      options: {
        displayPrompt?: string
        attachments?: CodexTaskAttachment[]
      } = {},
    ) {
      const normalizedBugIds = [
        ...new Set(
          (Array.isArray(bugIds) ? bugIds : [bugIds]).filter(
            (bugId) => bugId > 0,
          ),
        ),
      ]
      this.selectedBugId = normalizedBugIds[0] ?? 0
      this.codexPrefillRequest = {
        bugIds: normalizedBugIds,
        prompt,
        displayPrompt: options.displayPrompt?.trim() || undefined,
        bugs: bugs.filter((bug) =>
          normalizedBugIds.includes(bug.id)),
        nonce: Date.now() + Math.random(),
        attachments: (options.attachments ?? []).map(
          (attachment) => ({ ...attachment }),
        ),
      }
    },
    clearCodexPrefillRequest() {
      this.codexPrefillRequest = null
    },
    requestCodexTest(
      bugId: number,
      runId: string,
      evidenceDirectory: string,
      environment: TestEnvironment,
      options: {
        cwd?: string
        sessionId?: string
        autoSend?: boolean
        planTask?: ZentaoPlanTaskContext
        bug?: ZentaoBug
        deploymentHandledByCodex?: boolean
      } = {},
    ) {
      this.selectedBugId = bugId
      this.codexTestPrefillRequest = {
        bugId,
        runId,
        evidenceDirectory,
        environment,
        cwd: options.cwd,
        sessionId: options.sessionId,
        autoSend: options.autoSend,
        planTask: options.planTask,
        bug: options.bug,
        deploymentHandledByCodex:
          options.deploymentHandledByCodex,
        nonce: Date.now() + Math.random(),
      }
    },
    clearCodexTestPrefillRequest() {
      this.codexTestPrefillRequest = null
    },
    async resolveBug(id: number, input: Omit<ZentaoResolveInput, 'workspaceId'>) {
      const workspaceId = this.workspaceId
      const updated = await resolveZentaoBug(id, {
        ...input,
        workspaceId,
      })
      if (this.workspaceId !== workspaceId) return updated
      this.replaceBug(updated)
      return updated
    },
    async confirmBug(id: number) {
      const workspaceId = this.workspaceId
      if (!workspaceId) {
        throw new Error('工作空间尚未初始化')
      }
      const updated = await confirmZentaoBug(id, workspaceId)
      if (this.workspaceId !== workspaceId) return updated
      this.replaceBug(updated)
      return updated
    },
    async resolveBugLocally(
      id: number,
      input: Omit<ZentaoLocalResolveInput, 'workspaceId'>,
    ) {
      const workspaceId = this.workspaceId
      if (!workspaceId) {
        throw new Error('工作空间尚未初始化')
      }
      const updated = await resolveZentaoBugLocally(
        id,
        {
          ...input,
          workspaceId,
        },
      )
      if (this.workspaceId !== workspaceId) return updated
      this.replaceBug(updated)
      return updated
    },
    async markBugFixing(id: number) {
      const workspaceId = this.workspaceId
      if (!workspaceId) {
        throw new Error('工作空间尚未初始化')
      }
      const updated = await markZentaoBugFixing(id, workspaceId)
      if (this.workspaceId === workspaceId) this.replaceBug(updated)
      return updated
    },
    async completeBugFix(
      id: number,
      input: Omit<ZentaoLocalResolveInput, 'workspaceId'>,
    ) {
      const workspaceId = this.workspaceId
      if (!workspaceId) {
        throw new Error('工作空间尚未初始化')
      }
      const updated = await completeZentaoBugFix(id, {
        ...input,
        workspaceId,
      })
      if (this.workspaceId === workspaceId) this.replaceBug(updated)
      return updated
    },
    async publishBugSolution(id: number) {
      const workspaceId = this.workspaceId
      if (!workspaceId) {
        throw new Error('工作空间尚未初始化')
      }
      const updated = await publishZentaoBugSolution(id, workspaceId)
      if (this.workspaceId === workspaceId) this.replaceBug(updated)
      return updated
    },
    async markBugResolved(id: number) {
      const workspaceId = this.workspaceId
      if (!workspaceId) {
        throw new Error('工作空间尚未初始化')
      }
      const updated = await markZentaoBugResolved(id, workspaceId)
      if (this.workspaceId === workspaceId) this.replaceBug(updated)
      return updated
    },
    async recordBugVerification(
      id: number,
      status: Exclude<ZentaoVerificationStatus, 'none'>,
    ) {
      const workspaceId = this.workspaceId
      if (!workspaceId) {
        throw new Error('工作空间尚未初始化')
      }
      const updated = await recordZentaoBugVerification(
        id,
        workspaceId,
        status,
      )
      if (this.workspaceId === workspaceId) this.replaceBug(updated)
      return updated
    },
    async markBugNotBug(
      id: number,
      input: Omit<ZentaoNotBugInput, 'workspaceId'>,
    ) {
      const workspaceId = this.workspaceId
      if (!workspaceId) {
        throw new Error('工作空间尚未初始化')
      }
      const updated = await markZentaoBugNotBug(id, {
        ...input,
        workspaceId,
      })
      if (this.workspaceId === workspaceId) this.replaceBug(updated)
      return updated
    },
    async markBugManualRequired(id: number, reason: string) {
      const workspaceId = this.workspaceId
      if (!workspaceId) {
        throw new Error('工作空间尚未初始化')
      }
      const updated = await markZentaoBugManualRequired(
        id,
        workspaceId,
        reason,
      )
      if (this.workspaceId === workspaceId) this.replaceBug(updated)
      return updated
    },
    async deleteBug(id: number) {
      const workspaceId = this.workspaceId
      if (!workspaceId) {
        throw new Error('工作空间尚未初始化')
      }
      await deleteZentaoBug(id, workspaceId)
      if (this.workspaceId !== workspaceId) return
      this.bugs = this.bugs.filter((bug) => bug.id !== id)
      if (this.selectedBugId === id) this.selectedBugId = 0
    },
  },
})
