<script setup lang="ts">
import {
  AppWindow,
  Archive,
  ArrowDown,
  ArrowUpRight,
  ArrowUp,
  Bot,
  Bug,
  ChartNoAxesColumn,
  Check,
  ChevronDown,
  ChevronRight,
  CircleAlert,
  CircleX,
  Clock3,
  Copy,
  CornerDownRight,
  Database,
  Eye,
  FileImage,
  FileSearch,
  FileText,
  Folder,
  FolderOpen,
  FolderPlus,
  GitBranch,
  GitCommitHorizontal,
  Globe2,
  GripVertical,
  Images,
  ListChecks,
  NotebookPen,
  ListX,
  PackageCheck,
  PanelLeft,
  PanelLeftOpen,
  Paperclip,
  Pencil,
  Pin,
  Plus,
  Rocket,
  RotateCcw,
  ScanSearch,
  Search,
  Server,
  ShieldCheck,
  SquarePen,
  Square,
  Trash2,
  Undo2,
  Wrench,
  X,
} from '@lucide/vue'
import DOMPurify from 'dompurify'
import { marked } from 'marked'
import {
  computed,
  nextTick,
  onBeforeUnmount,
  onMounted,
  ref,
  watch,
} from 'vue'

import {
  chooseCodexDirectory,
  getCodexAttachmentPreview,
  getCodexStatus,
  interruptCodexTurn,
  listCodexModels,
  resumeCodexThread,
  setCodexThreadName,
  steerCodexTurn,
  startCodexThread,
  startCodexTurn,
  subscribeCodexEvents,
  uploadCodexAttachment,
  type AgentEngineId,
  type CodexModelInfo,
  type CodexSandboxMode,
  type CodexGatewayEvent,
} from '@/api/codex'
import { ApiError } from '@/api/http'
import { listZentaoTestEvidence } from '@/api/zentao'
import clickhouseIcon from '@/assets/integrations/clickhouse.svg'
import mysqlIcon from '@/assets/integrations/mysql.svg'
import { PRODUCT_NAME } from '@/brand'
import { useAuthStore } from '@/stores/useAuthStore'
import { useCodexStore } from '@/stores/useCodexStore'
import { useDatabaseStore } from '@/stores/useDatabaseStore'
import { useDeploymentStore } from '@/stores/useDeploymentStore'
import { useGitRepositoryStore } from '@/stores/useGitRepositoryStore'
import { useManagedServerStore } from '@/stores/useManagedServerStore'
import { useShortcutStore } from '@/stores/useShortcutStore'
import { useWorkDirectoryStore } from '@/stores/useWorkDirectoryStore'
import { useWorkNoteStore } from '@/stores/useWorkNoteStore'
import { useWorkspaceStore } from '@/stores/useWorkspaceStore'
import { useZentaoStore } from '@/stores/useZentaoStore'
import { useZentaoTestStore } from '@/stores/useZentaoTestStore'
import ArchivedCodexDialog from '@/components/business/codex/ArchivedCodexDialog.vue'
import ZentaoTestResultDialog from '@/components/business/development/ZentaoTestResultDialog.vue'
import TokenUsageCharts from '@/components/business/workbench/TokenUsageCharts.vue'
import ShortcutVisual from '@/components/business/workbench/ShortcutVisual.vue'
import CodexMark from '@/components/ui/CodexMark.vue'
import CodexTerminalMark from '@/components/ui/CodexTerminalMark.vue'
import UiActionMenu from '@/components/ui/UiActionMenu.vue'
import UiPagination from '@/components/ui/UiPagination.vue'
import UiButton from '@/components/ui/UiButton.vue'
import UiConfirmDialog from '@/components/ui/UiConfirmDialog.vue'
import UiDialog from '@/components/ui/UiDialog.vue'
import UiFidgetSpinner from '@/components/ui/UiFidgetSpinner.vue'
import UiInput from '@/components/ui/UiInput.vue'
import UiSegmentedControl from '@/components/ui/UiSegmentedControl.vue'
import UiTextarea from '@/components/ui/UiTextarea.vue'
import { usePagination } from '@/composables/usePagination'
import { loadTokenUsage } from '@/services/tokenUsage'
import {
  decorateCodeReviewResultMarkdown,
  decorateStructuredMarkdown,
  prepareCodeReviewResultMarkdown,
} from '@/utils/codexMessageHighlights'
import {
  BUILTIN_MCP_CATALOG,
  promptWithBuiltinMcpContext,
  selectedBuiltinMcpDefinitions,
  type BuiltinMcpId,
} from '@/services/builtinMcp'
import { zentaoBugStatusMeta } from '@/utils/zentaoBugWorkflow'
import {
  loadPreferredCodexDirectory,
  savePreferredCodexDirectory,
} from '@/services/localCodexSessions'
import {
  loadCodexProjectOrder,
  saveCodexProjectOrder,
  type CodexProjectOrderByWorkspace,
} from '@/services/localCodexProjectOrder'
import { shortcutIconUrls } from '@/services/localShortcuts'
import {
  workTaskDisplayText,
  workTaskListSummary,
} from '@/services/userTasks'
import {
  shouldAutoRepairZentaoTest,
  zentaoTestRepairPrompt,
  zentaoTestRepairTitle,
} from '@/services/zentaoTestRepair'
import {
  failedZentaoTestComment,
  publishZentaoTestResultComment,
} from '@/services/zentaoTestComment'
import { extractZentaoResolution } from '@/utils/zentaoResolution'
import { extractZentaoTestResult } from '@/utils/zentaoTestResult'
import { parseCodeReviewResult } from '@/utils/codeReview'
import {
  reusableZentaoBugSessionId,
  zentaoPlanProjectReferenceLines,
} from '@/utils/zentaoPlan'
import {
  applyCodexGitBranchPolicy,
  validateCodexDevelopmentBranchName,
} from '@/utils/codexGitPolicy'
import { buildCodexBatchCommitPrompt } from '@/utils/codexCommitPrompt'
import { codexTaskDisplayText } from '@/utils/codexTaskDisplay'
import { splitCodexBugReferences } from '@/utils/codexBugLinks'
import { codexTaskResources } from '@/utils/codexTaskResources'
import {
  codexProjectDisplayName,
  orderCodexProjectGroups,
  reorderCodexProjectKeys,
} from '@/utils/codexProjects'
import {
  CODEX_ACTIVE_STALL_MS,
  CODEX_START_STALL_MS,
  codexTaskStallReason,
} from '@/utils/codexStall'
import { highlightDiffLines } from '@/utils/codeHighlight'
import { normalizeTextUrl } from '@/utils/textUrls'
import type {
  CodexAccessMode,
  CodexActivity,
  CodexActivityType,
  CodexFileChange,
  CodexMessageTimelineEntry,
  CodexSession,
  CodexTask,
  CodexTaskAttachment,
  CodexTaskResource,
  CodexTaskResourceKind,
  CodexTestRepairTaskPayload,
  CodexTimelineEntry,
  ZentaoAutomationCaseContext,
} from '@/types/codex'
import type { GitRepository } from '@/types/gitRepository'
import type { PageSearchRequest } from '@/types/pageSearch'
import type { ZentaoBug } from '@/types/zentao'
import type {
  TokenUsageSnapshot,
  UsageRange,
} from '@/types/usage'
import type { TestEnvironment } from '@/types/testEnvironment'
import type { ZentaoTestResult } from '@/types/zentaoTest'
import type {
  ZentaoPlanProject,
  ZentaoPlanTaskContext,
} from '@/types/zentaoPlan'
import type { WorkDirectory } from '@/types/workDirectory'
import type { WorkNote } from '@/types/workNote'
import type {
  TaskExecutionStatus,
  WorkTask,
  WorkTaskExecutionUpdate,
} from '@/types/workbench'

const emit = defineEmits<{
  notify: [message: string]
  openUrl: [url: string]
  userTaskUpdate: [update: WorkTaskExecutionUpdate]
  repairTaskCreated: [payload: CodexTestRepairTaskPayload]
  openZentaoBug: [payload: { bugId: number; remoteId: string }]
  openCodeReview: [reviewId: string]
  openWorkNote: [noteId: string]
  taskPanelVisibility: [open: boolean]
  searchRequestHandled: [nonce: number]
}>()

const props = withDefaults(
  defineProps<{
    active?: boolean
    assistantName?: string
    assistantIcon?: string | null
    userTasks?: WorkTask[]
    searchHistoryOpen?: boolean
    searchRequest?: PageSearchRequest | null
  }>(),
  {
    active: true,
    assistantName: 'Codex',
    assistantIcon: null,
    userTasks: () => [],
    searchHistoryOpen: false,
    searchRequest: null,
  },
)

const assistantDisplayName = computed(
  () => props.assistantName.trim() || 'Codex',
)
const auth = useAuthStore()
const codex = useCodexStore()
const executingCodexTaskIds = new Set<string>()
const threadResumePromises = new Map<string, Promise<void>>()
const databaseStore = useDatabaseStore()
const deploymentStore = useDeploymentStore()
const gitRepositoryStore = useGitRepositoryStore()
const managedServerStore = useManagedServerStore()
const shortcutStore = useShortcutStore()
const workDirectories = useWorkDirectoryStore()
const noteStore = useWorkNoteStore()
const zentaoTestStore = useZentaoTestStore()
const workspaces = useWorkspaceStore()
const zentao = useZentaoStore()
const draft = ref('')
const composer = ref<HTMLTextAreaElement | null>(null)
const attachmentInput = ref<HTMLInputElement | null>(null)
const pendingAttachments = ref<PendingAttachment[]>([])
const imageAttachmentPreview =
  ref<ImageAttachmentPreview | null>(null)
const attachmentDragActive = ref(false)
const codexModels = ref<CodexModelInfo[]>([])
const modelsLoading = ref(false)
const modelsError = ref('')
const transcript = ref<HTMLElement | null>(null)
const transcriptFollow = ref(true)
const transcriptHasNewContent = ref(false)
const planExpanded = ref(false)
const copiedTaskId = ref('')
const replayingTaskId = ref('')
const bridgeChecked = ref(false)
const bridgeReady = ref(false)
const bridgeConnected = ref(false)
const bridgeExecutable = ref('')
const activeAgentEngine = ref<AgentEngineId>('codex')
const taskPanelOpen = ref(false)
const taskPanel = ref<HTMLElement | null>(null)
const taskPanelTrigger = ref<HTMLElement | null>(null)
const expandedFileChangeGroups = ref<string[]>([])
const fileChangePreview = ref<{
  title: string
  changes: CodexFileChange[]
} | null>(null)
const highlightedFileChanges = computed(() => {
  const preview = fileChangePreview.value
  if (!preview) return []
  return preview.changes.map((change) => ({
    ...change,
    lines: highlightDiffLines(change.path, change.diff),
  }))
})
const undoFileChangeTarget = ref<{
  task: CodexTask
  changes: CodexFileChange[]
} | null>(null)
const undoingFileChanges = ref(false)
const draggingQueueTaskId = ref('')
const queueDropTargetId = ref('')
const steeringQueueTaskId = ref('')
const editingQueueTask = ref<CodexTask | null>(null)
const queueEditDraft = ref('')
const taskTestResult = ref<{
  bug: ZentaoBug
  result: ZentaoTestResult
} | null>(null)
const publishingTaskTestNote = ref(false)
const sessionPanelOpen = ref(false)
const sessionBrandMenuOpen = ref(false)
const sessionBrandMenu = ref<HTMLElement | null>(null)
const sessionSearchOpen = ref(false)
const sessionSearchQuery = ref('')
const pinnedSectionOpen = ref(true)
const projectsSectionOpen = ref(true)
const collapsedProjectKeys = ref<string[]>([])
const draggingProjectKey = ref('')
const projectDropTargetKey = ref('')
const projectOrderByWorkspace =
  ref<CodexProjectOrderByWorkspace>({})
const createProjectOpen = ref(false)
const projectName = ref('')
const projectSourceMode = ref<'folder' | 'workDirectory'>('folder')
const projectFolderPath = ref('')
const projectWorkDirectoryPath = ref('')
const choosingProjectFolder = ref(false)
const projectError = ref('')
const deleteSessionTarget = ref<CodexSession | null>(null)
const archiveDialogOpen = ref(false)
const sessionContextMenuOpen = ref(false)
const sessionContextMenu = ref<HTMLElement | null>(null)
const contextMenuSession = ref<CodexSession | null>(null)
const contextMenuX = ref(0)
const contextMenuY = ref(0)
const renamingSessionId = ref('')
const renameDraft = ref('')
const bugPickerOpen = ref(false)
const bugPicker = ref<HTMLElement | null>(null)
const notePickerOpen = ref(false)
const notePicker = ref<HTMLElement | null>(null)
const noteSearchQuery = ref('')
const selectedNoteId = ref('')
const userTaskPickerOpen = ref(false)
const userTaskPicker = ref<HTMLElement | null>(null)
const userTaskSearchQuery = ref('')
const selectedUserTaskIds = ref<number[]>([])
const developmentPickerOpen = ref(false)
const developmentPicker = ref<HTMLElement | null>(null)
const gitCommitPickerOpen = ref(false)
const gitCommitPicker = ref<HTMLElement | null>(null)
const gitCommitSearchQuery = ref('')
const gitCommitRepositoryIds = ref<string[]>([])
const developmentResourceKind = ref<DevelopmentResourceKind>('git')
const developmentSearchQuery = ref('')
const developmentResourcesLoading = ref(false)
const developmentResourcesError = ref('')
const selectedDevelopmentResources = ref<DevelopmentResourceItem[]>([])
const composerAddMenuOpen = ref(false)
const composerAddMenu = ref<HTMLElement | null>(null)
const selectedBuiltinMcpIds = ref<BuiltinMcpId[]>([])
const developmentBranchDialogOpen = ref(false)
const developmentBranchNameDraft = ref('')
const developmentBranchNameError = ref('')
const pendingDevelopmentBranch = ref('')
const runSettingsOpen = ref(false)
const runSettingsModelListOpen = ref(false)
const runSettings = ref<HTMLElement | null>(null)
const runSettingsPopover = ref<HTMLElement | null>(null)
const accessModeOpen = ref(false)
const accessMode = ref<HTMLElement | null>(null)
const accessModePopover = ref<HTMLElement | null>(null)
const bugSearchQuery = ref('')
const composerBugIds = ref<number[]>([])
const composerExternalBugs = ref<ZentaoBug[]>([])
const composerTestBugId = ref<number | null>(null)
const composerTestRunId = ref('')
const composerTestEvidenceDirectory = ref('')
const composerTestEnvironment = ref<TestEnvironment | null>(null)
const composerTestDeploymentHandledByCodex = ref(false)
const composerCodeReviewId = ref('')
const composerCodeReviewMode = ref<'initial' | 'repair'>('initial')
const composerCodeReviewTitle = ref('')
const pendingCodeReviewAutoSend = ref(false)
const usageOpen = ref(false)
const usageLoading = ref(false)
const usageError = ref('')
const usageRange = ref<UsageRange>('today')
const usageSnapshot = ref<TokenUsageSnapshot | null>(null)
const clockNow = ref(Date.now())
const resumedThreads = new Set<string>()
const threadSandboxModes = new Map<string, CodexSandboxMode>()
const savingBugTaskIds = new Set<string>()
const scheduledZentaoSaveTimers = new Map<string, number>()
const savingZentaoTestTaskIds = new Set<string>()
const scheduledZentaoTestTimers = new Map<string, number>()
const transientTaskPrompts = new Map<string, string>()
const pendingInternalPrompt = ref<{
  prompt: string
  displayPrompt: string
} | null>(null)
const pendingPlanTask = ref<ZentaoPlanTaskContext | null>(null)
const pendingAutomationCase =
  ref<ZentaoAutomationCaseContext | null>(null)
const pendingPrefillNonce = ref<number | null>(null)
let stopCodexEvents: (() => void) | null = null
let persistTimer: number | null = null
let clockTimer: number | null = null
let copiedTaskTimer: number | null = null
let lastScrollKey = ''
let transcriptProgrammaticScrollUntil = 0

const TRANSCRIPT_BOTTOM_THRESHOLD = 56
const MAX_ATTACHMENTS = 8
const MAX_ATTACHMENT_BYTES = 20 * 1024 * 1024
const MAX_DEVELOPMENT_RESOURCES = 8
const ZENTAO_SAVE_DELAY_MS = 250
const NO_RESPONSE_UPDATE_ERROR = 'Codex 未返回修复说明，暂不更新 Bug 单'
const TASK_WAITING_THRESHOLD_MS = 30_000
const MCP_TOOL_WATCHDOG_TIMEOUTS: Record<string, number> = {
  browser_status: 25_000,
  browser_snapshot: 35_000,
  browser_open: 40_000,
  browser_click: 40_000,
  browser_type: 40_000,
  browser_press: 35_000,
  browser_wait: 50_000,
  browser_evaluate: 35_000,
  browser_screenshot: 45_000,
  browser_downloads: 25_000,
  browser_fill_credentials: 150_000,
  capability_set_update: 150_000,
}
const MCP_TOOL_WATCHDOG_DEFAULT_MS = 45_000
const SESSION_CONTEXT_MENU_WIDTH = 188
const SESSION_CONTEXT_MENU_HEIGHT = 160
const stalledMcpActivityInterrupts = new Set<string>()
const stalledCodexTaskIds = new Set<string>()

interface PendingAttachment extends CodexTaskAttachment {
  localId: string
  previewUrl: string
  uploading: boolean
  error: string
}

interface ImageAttachmentPreview {
  id: string
  name: string
  url: string
  loading: boolean
  error: string
  revokeUrl?: boolean
}

type DevelopmentResourceKind = CodexTaskResourceKind

interface DevelopmentResourceItem {
  key: string
  kind: DevelopmentResourceKind
  name: string
  meta: string
  iconUrl?: string
  iconUrls?: string[]
  promptLines: string[]
  fullAccessPromptLines?: string[]
  searchText: string
}

type TaskExecutionRenderEntry =
  | {
      id: string
      kind: 'activity'
      activity: CodexActivity
    }
  | {
      id: string
      kind: 'commandGroup'
      activities: CodexActivity[]
    }
  | {
      id: string
      kind: 'fileReadGroup'
      activities: CodexActivity[]
    }

type TaskTimelineRenderEntry =
  | TaskExecutionRenderEntry
  | {
      id: string
      kind: 'message'
      text: string
      streaming: boolean
    }
  | {
      id: string
      kind: 'userMessage'
      text: string
      createdAt: string
    }
  | TaskExecutionRenderEntry
  | {
      id: string
      kind: 'fileChangeGroup'
      changes: CodexFileChange[]
    }
  | {
      id: string
      kind: 'executionGroup'
      entries: TaskExecutionRenderEntry[]
    }

const usageRangeItems: Array<{ value: UsageRange; label: string }> = [
  { value: 'today', label: '当天' },
  { value: '7d', label: '近 7 天' },
  { value: '30d', label: '近 30 天' },
  { value: 'all', label: '全部' },
]

const workspaceSessions = computed(() =>
  codex.sessions.filter(
    (session) =>
      session.workspaceId === workspaces.activeWorkspaceId,
  ),
)

const workspaceDirectories = computed(() =>
  workDirectories.directories.filter(
    (directory) =>
      directory.workspaceId === workspaces.activeWorkspaceId,
  ),
)
const projectSourceItems: Array<{
  value: 'folder' | 'workDirectory'
  label: string
}> = [
  { value: 'folder', label: '文件夹' },
  { value: 'workDirectory', label: '工作目录' },
]
const selectedProjectPath = computed(() =>
  projectSourceMode.value === 'folder'
    ? projectFolderPath.value
    : projectWorkDirectoryPath.value,
)
const selectedWorkDirectory = computed(() =>
  workspaceDirectories.value.find(
    (directory) => directory.path === projectWorkDirectoryPath.value,
  ),
)

const activeSession = computed(() =>
  workspaceSessions.value.find(
    (session) => session.id === codex.activeSessionId,
  ),
)

watch(
  () => props.searchRequest?.nonce,
  () => {
    const request = props.searchRequest
    if (!request) return
    sessionSearchOpen.value = true
    sessionSearchQuery.value = request.text
    codex.selectSession(request.targetId)
    void nextTick(() => {
      sessionPanelOpen.value = true
      void nextTick(() => {
        document
          .querySelector<HTMLInputElement>(
            '.codex-sidebar-search input[type="search"]',
          )
          ?.focus()
      })
    })
    emit('searchRequestHandled', request.nonce)
  },
  { immediate: true },
)

const activeWorkingDirectory = computed(() =>
  workspaceDirectories.value.find(
    (directory) => directory.path === activeSession.value?.cwd,
  ),
)
const activeSessionBranch = computed(() =>
  sessionGitBranch(activeSession.value),
)

const workingDirectoryLabel = computed(() => {
  if (activeWorkingDirectory.value) return activeWorkingDirectory.value.name
  return (
    activeSession.value?.cwd?.split('/').filter(Boolean).pop() ||
    '选择目录'
  )
})
const selectedBug = computed(() => zentao.selectedBug)
const linkedTaskBugs = computed(() => {
  const ids =
    composerBugIds.value.length > 0
      ? composerBugIds.value
      : selectedBug.value
        ? [selectedBug.value.id]
        : []
  const bugsById = new Map(
    [
      ...zentao.bugs,
      ...composerExternalBugs.value,
    ].map((bug) => [bug.id, bug]),
  )
  return ids
    .map((id) => bugsById.get(id))
    .filter((bug): bug is ZentaoBug => Boolean(bug))
})
const linkedBugLabel = computed(() => {
  if (linkedTaskBugs.value.length > 1) {
    return `${linkedTaskBugs.value.length} 个 Bug`
  }
  const bug = linkedTaskBugs.value[0]
  return bug
    ? `#${bug.remoteId} ${bug.title}`
    : '选择 Bug'
})

const filteredBugChoices = computed(() => {
  const query = bugSearchQuery.value.trim().toLocaleLowerCase('zh-CN')
  const bugs = zentao.bugs.filter((bug) => !bug.localDeleted)
  if (!query) return bugs
  return bugs.filter((bug) =>
    [
      `#${bug.remoteId}`,
      bug.title,
      bug.productName,
      zentaoBugStatusMeta(bug).label,
    ]
      .join(' ')
      .toLocaleLowerCase('zh-CN')
      .includes(query),
  )
})

const selectedNote = computed(
  () =>
    noteStore.notes.find(
      (note) =>
        note.id === selectedNoteId.value &&
        note.workspaceId === workspaces.activeWorkspaceId,
    ) ?? null,
)

const workspaceNoteChoices = computed(() =>
  noteStore.notes
    .filter(
      (note) =>
        note.workspaceId === workspaces.activeWorkspaceId &&
        !note.archived,
    )
    .sort(
      (left, right) =>
        Number(right.pinned) - Number(left.pinned) ||
        right.updatedAt.localeCompare(left.updatedAt),
    ),
)

const filteredNoteChoices = computed(() => {
  const query = noteSearchQuery.value.trim().toLocaleLowerCase('zh-CN')
  if (!query) return workspaceNoteChoices.value
  return workspaceNoteChoices.value.filter((note) =>
    [
      note.title,
      note.content,
      note.tags.join(' '),
    ]
      .join(' ')
      .toLocaleLowerCase('zh-CN')
      .includes(query),
  )
})

const selectedUserTasks = computed(() =>
  selectedUserTaskIds.value
    .map((id) =>
      props.userTasks.find(
        (task) =>
          task.id === id &&
          (task.workspaceId ?? workspaces.activeWorkspaceId) ===
            workspaces.activeWorkspaceId,
      ),
    )
    .filter((task): task is WorkTask => Boolean(task)),
)
const selectedUserTask = computed(
  () => selectedUserTasks.value[0] ?? null,
)

const workspaceUserTaskChoices = computed(() =>
  props.userTasks
    .filter(
      (task) =>
        (task.workspaceId ?? workspaces.activeWorkspaceId) ===
          workspaces.activeWorkspaceId &&
        workTaskStatus(task) !== 'running',
    )
    .sort((left, right) => {
      const leftStatus = workTaskStatus(left)
      const rightStatus = workTaskStatus(right)
      const leftOpen =
        leftStatus === 'todo' ||
        leftStatus === 'failed' ||
        leftStatus === 'interrupted'
          ? 1
          : 0
      const rightOpen =
        rightStatus === 'todo' ||
        rightStatus === 'failed' ||
        rightStatus === 'interrupted'
          ? 1
          : 0
      if (leftOpen !== rightOpen) return rightOpen - leftOpen
      return String(right.updatedAt ?? right.createdAt ?? '').localeCompare(
        String(left.updatedAt ?? left.createdAt ?? ''),
      )
    }),
)

const filteredUserTaskChoices = computed(() => {
  const query = userTaskSearchQuery.value
    .trim()
    .toLocaleLowerCase('zh-CN')
  if (!query) return workspaceUserTaskChoices.value
  return workspaceUserTaskChoices.value.filter((task) =>
    [
      task.title,
      task.description ?? '',
      task.project,
      workTaskStatusLabel(task),
    ]
      .join(' ')
      .toLocaleLowerCase('zh-CN')
      .includes(query),
  )
})

const developmentResourceKindItems: Array<{
  value: DevelopmentResourceKind
  label: string
}> = [
  { value: 'git', label: 'Git' },
  { value: 'database', label: '数据库' },
  { value: 'deployment', label: '部署' },
  { value: 'server', label: '服务器' },
  { value: 'website', label: '网址' },
  { value: 'application', label: 'App' },
]

const developmentResourceItems = computed<DevelopmentResourceItem[]>(() => {
  const workspaceId = workspaces.activeWorkspaceId
  const gitRepositories = gitRepositoryStore.repositories
    .filter((repository) => repository.workspaceId === workspaceId)
    .map<DevelopmentResourceItem>((repository) => {
      const status = gitRepositoryStore.statuses[repository.id]
      const location = repository.path || repository.remoteUrl || '未设置路径'
      const promptLines = [
        '类型：Git 仓库',
        `名称：${repository.name}`,
        `分类：${repository.category}`,
        `本地路径：${repository.path || '无'}`,
        `远程地址：${repository.remoteUrl || '无'}`,
      ]
      if (status) {
        promptLines.push(
          `当前分支：${status.branch || '未知'}`,
          `工作区状态：${status.clean ? '干净' : `已暂存 ${status.staged}，未暂存 ${status.unstaged}，未跟踪 ${status.untracked}，冲突 ${status.conflicted}`}`,
          `领先/落后：${status.ahead}/${status.behind}`,
          `最新提交：${status.latestCommitShortHash || '无'} ${status.latestCommitSubject || ''}`.trim(),
        )
      }
      return {
        key: `git:${repository.id}`,
        kind: 'git',
        name: repository.name,
        meta: `${repository.category} · ${location}`,
        promptLines,
        searchText: [
          repository.name,
          repository.path,
          repository.remoteUrl,
          repository.category,
          status?.branch ?? '',
        ].join(' '),
      }
    })

  const databases = databaseStore.connections
    .filter((connection) => connection.workspaceId === workspaceId)
    .map<DevelopmentResourceItem>((connection) => ({
      key: `database:${connection.id}`,
      kind: 'database',
      name: connection.name,
      meta: `${connection.type} · ${connection.host}:${connection.port}/${connection.databaseName}`,
      iconUrl:
        connection.type === 'CLICKHOUSE'
          ? clickhouseIcon
          : mysqlIcon,
      promptLines: [
        '类型：数据库',
        `名称：${connection.name}`,
        `引擎：${connection.type}`,
        `地址：${connection.host}:${connection.port}`,
        `数据库：${connection.databaseName}`,
        `用户名：${connection.username}`,
        `SSL：${connection.sslEnabled ? '启用' : '未启用'}`,
      ],
      searchText: [
        connection.name,
        connection.type,
        connection.host,
        connection.databaseName,
        connection.username,
      ].join(' '),
    }))

  const deployments = deploymentStore.deployments
    .filter((deployment) => deployment.workspaceId === workspaceId)
    .map<DevelopmentResourceItem>((deployment) => {
      const latestRun = deploymentStore.runs.find(
        (run) => run.deploymentId === deployment.id,
      )
      const promptLines = [
        '类型：部署配置',
        `名称：${deployment.name}`,
        `服务器：${deployment.serverName || '未关联'}`,
        `远程目录：${deployment.remoteDirectory || '未设置'}`,
        `脚本文件：${deployment.scriptFilename || '未设置'}`,
      ]
      if (latestRun) {
        promptLines.push(
          `最近执行：${latestRun.status} · exit ${latestRun.exitCode ?? '-'} · ${latestRun.summary || '无摘要'}`,
          `最近执行时间：${latestRun.finishedAt ?? '执行中'}`,
        )
      }
      return {
        key: `deployment:${deployment.id}`,
        kind: 'deployment',
        name: deployment.name,
        meta: [
          deployment.serverName || '未关联服务器',
          deployment.remoteDirectory,
          latestRun ? `最近 ${latestRun.status}` : '',
        ]
          .filter(Boolean)
          .join(' · '),
        promptLines,
        fullAccessPromptLines: deployment.scriptContent.trim()
          ? [
              `部署脚本 ${deployment.scriptFilename}：`,
              deployment.scriptContent.trim().slice(0, 12_000),
            ]
          : [],
        searchText: [
          deployment.name,
          deployment.serverName,
          deployment.remoteDirectory,
          deployment.scriptFilename,
        ].join(' '),
      }
    })

  const servers = managedServerStore.servers
    .filter((server) => server.workspaceId === workspaceId)
    .map<DevelopmentResourceItem>((server) => ({
      key: `server:${server.id}`,
      kind: 'server',
      name: server.name,
      meta: `${server.host}:${server.port} · ${server.username}`,
      promptLines: [
        '类型：服务器',
        `名称：${server.name}`,
        `地址：${server.host}:${server.port}`,
        `登录用户：${server.username}`,
        `主机指纹：${server.hostKeyFingerprint || '未记录'}`,
      ],
      searchText: [
        server.name,
        server.host,
        server.username,
      ].join(' '),
    }))

  const websites = shortcutStore.websites
    .filter((website) => website.workspaceId === workspaceId)
    .map<DevelopmentResourceItem>((website) => {
      const safeUrl = sanitizedWebsiteUrl(website.url)
      return {
        key: `website:${website.id}`,
        kind: 'website',
        name: website.name,
        meta: `${website.category} · ${safeUrl}`,
        iconUrls: shortcutIconUrls(website),
        promptLines: [
          '类型：网址',
          `名称：${website.name}`,
          `分类：${website.category}`,
          `地址：${safeUrl}`,
          `累计访问：${website.clickCount} 次`,
          `最近访问：${website.lastClickedAt || '无记录'}`,
        ],
        fullAccessPromptLines:
          safeUrl === website.url
            ? []
            : [`完整 URL：${website.url}`],
        searchText: [
          website.name,
          website.url,
          website.category,
        ].join(' '),
      }
    })

  const applications = shortcutStore.applications
    .filter((application) => application.workspaceId === workspaceId)
    .map<DevelopmentResourceItem>((application) => ({
      key: `application:${application.id}`,
      kind: 'application',
      name: application.name,
      meta: application.path,
      iconUrls: shortcutIconUrls(application),
      promptLines: [
        '类型：App',
        `名称：${application.name}`,
        `本机路径：${application.path}`,
        `累计打开：${application.clickCount} 次`,
        `最近打开：${application.lastOpenedAt || '无记录'}`,
      ],
      searchText: [
        application.name,
        application.path,
      ].join(' '),
    }))

  return [
    ...gitRepositories,
    ...databases,
    ...deployments,
    ...servers,
    ...websites,
    ...applications,
  ]
})

function normalizeComparablePath(path: string) {
  const normalized = path.trim().replaceAll('\\', '/')
  return normalized.length > 1
    ? normalized.replace(/\/+$/, '')
    : normalized
}

function sessionGitBranch(session: CodexSession | null | undefined) {
  const cwd = normalizeComparablePath(session?.cwd ?? '')
  if (!session || !cwd) return ''
  const repository = gitRepositoryStore.repositories
    .filter(
      (item) =>
        item.workspaceId === session.workspaceId &&
        Boolean(item.path),
    )
    .filter((item) => {
      const path = normalizeComparablePath(item.path)
      return cwd === path || cwd.startsWith(`${path}/`)
    })
    .sort((left, right) => right.path.length - left.path.length)[0]
  return repository
    ? gitRepositoryStore.statuses[repository.id]?.branch ?? ''
    : ''
}

const activeDevelopmentResources = computed(() =>
  developmentResourceItems.value.filter(
    (resource) => resource.kind === developmentResourceKind.value,
  ),
)

const gitCommitRepositories = computed(() =>
  gitRepositoryStore.repositories
    .filter(
      (repository) =>
        repository.workspaceId === workspaces.activeWorkspaceId &&
        repository.source === 'local' &&
        Boolean(repository.path),
    )
    .sort((left, right) =>
      left.name.localeCompare(right.name, 'zh-CN'),
    ),
)

const selectedGitCommitRepositories = computed(() =>
  gitCommitRepositories.value.filter((repository) =>
    gitCommitRepositoryIds.value.includes(repository.id),
  ),
)
const gitCommitTaskWillQueue = computed(
  () =>
    Boolean(runningTask.value) || queuedTasks.value.length > 0,
)

const filteredGitCommitRepositories = computed(() => {
  const query = gitCommitSearchQuery.value
    .trim()
    .toLocaleLowerCase('zh-CN')
  if (!query) return gitCommitRepositories.value
  return gitCommitRepositories.value.filter((repository) =>
    [repository.name, repository.path, repository.category]
      .join(' ')
      .toLocaleLowerCase('zh-CN')
      .includes(query),
  )
})

const filteredDevelopmentResources = computed(() => {
  const query = developmentSearchQuery.value
    .trim()
    .toLocaleLowerCase('zh-CN')
  if (!query) return activeDevelopmentResources.value
  return activeDevelopmentResources.value.filter((resource) =>
    resource.searchText.toLocaleLowerCase('zh-CN').includes(query),
  )
})

const sortedSessions = computed(() => {
  const query = sessionSearchQuery.value.trim().toLocaleLowerCase('zh-CN')
  return [...workspaceSessions.value]
    .filter((session) => {
      if (session.archived) return false
      if (session.tasks.length === 0) return false
      if (!query) return true
      return [
        session.title,
        session.cwd,
        sessionPreviewSource(session),
      ]
        .join(' ')
        .toLocaleLowerCase('zh-CN')
        .includes(query)
    })
    .sort(
      (a, b) =>
        new Date(b.updatedAt).getTime() - new Date(a.updatedAt).getTime(),
    )
})
const allFilteredGitCommitRepositoriesSelected = computed(
  () =>
    filteredGitCommitRepositories.value.length > 0 &&
    filteredGitCommitRepositories.value.every((repository) =>
      gitCommitRepositoryIds.value.includes(repository.id),
    ),
)
const archivedSessions = computed(() =>
  workspaceSessions.value
    .filter((session) => session.archived)
    .sort((left, right) => {
      const leftTime = new Date(
        left.archivedAt ?? left.updatedAt ?? left.createdAt,
      ).getTime()
      const rightTime = new Date(
        right.archivedAt ?? right.updatedAt ?? right.createdAt,
      ).getTime()
      return rightTime - leftTime
    }),
)
const pinnedSessions = computed(() =>
  sortedSessions.value.filter((session) => session.pinned),
)
const allProjectKeysInOrder = computed(() => {
  const createdAtByKey = new Map<string, number>()
  for (const session of workspaceSessions.value) {
    if (session.archived || session.pinned) continue
    const path = normalizeComparablePath(session.cwd)
    const key = path || '__unlinked__'
    createdAtByKey.set(
      key,
      Math.min(
        createdAtByKey.get(key) ?? Number.POSITIVE_INFINITY,
        sessionCreatedAtMs(session),
      ),
    )
  }
  return orderCodexProjectGroups(
    [...createdAtByKey].map(([key, createdAt]) => ({
      key,
      createdAt,
    })),
    projectOrderByWorkspace.value[
      workspaces.activeWorkspaceId
    ] ?? [],
  ).map((group) => group.key)
})
const projectSessionGroups = computed(() => {
  const groups = new Map<
    string,
    {
      key: string
      label: string
      path: string
      sessions: CodexSession[]
      createdAt: number
    }
  >()

  for (const session of sortedSessions.value) {
    if (session.pinned) continue
    const path = normalizeComparablePath(session.cwd)
    const key = path || '__unlinked__'
    const label = path
      ? codexProjectDisplayName(session, path)
      : '未关联项目'
    const existing = groups.get(key)
    if (existing) {
      existing.sessions.push(session)
      existing.createdAt = Math.min(
        existing.createdAt,
        sessionCreatedAtMs(session),
      )
      continue
    }
    groups.set(key, {
      key,
      label,
      path,
      sessions: [session],
      createdAt: sessionCreatedAtMs(session),
    })
  }

  return orderCodexProjectGroups(
    [...groups.values()],
    projectOrderByWorkspace.value[
      workspaces.activeWorkspaceId
    ] ?? [],
  )
})

function sessionCreatedAtMs(session: CodexSession) {
  const createdAt = new Date(session.createdAt).getTime()
  return Number.isFinite(createdAt) ? createdAt : 0
}

const activeTasks = computed(() =>
  [...(activeSession.value?.tasks ?? [])].reverse(),
)
const transcriptTasks = computed(() =>
  (activeSession.value?.tasks ?? []).filter(
    (task) => task.status !== 'queued',
  ),
)
const {
  currentPage: taskPage,
  pageItems: pagedTasks,
  setPage: setTaskPage,
} = usePagination(activeTasks, () => codex.activeSessionId)

const runningTask = computed(() =>
  activeSession.value?.tasks.find((task) => task.status === 'running'),
)
const queuedTasks = computed(() =>
  (activeSession.value?.tasks ?? []).filter(
    (task) => task.status === 'queued',
  ),
)
const runningTaskProgressLabel = computed(() => {
  const task = runningTask.value
  const queuedLabel =
    queuedTasks.value.length > 0
      ? ` · ${queuedTasks.value.length} 个任务排队`
      : ''
  if (!task) {
    return queuedTasks.value.length > 0
      ? `${queuedTasks.value.length} 个任务排队`
      : 'Codex 正在处理当前任务'
  }
  return `${assistantPendingLabel(task)} · 已用时 ${taskElapsedLabel(task)}${queuedLabel}`
})
const activeSessionStatusSummary = computed(() => {
  const taskCount = activeSession.value?.tasks.length ?? 0
  return activeSession.value?.status === 'running'
    ? `${taskCount} 个任务 · ${runningTaskProgressLabel.value}`
    : `${taskCount} 个任务`
})
const interruptingTaskId = ref('')

const sessionStats = computed(() => {
  const tasks = activeSession.value?.tasks ?? []
  return {
    tasks: tasks.length,
    commands: tasks.reduce((sum, task) => sum + task.commandCount, 0),
    files: tasks.reduce((sum, task) => sum + task.fileChangeCount, 0),
    tools: tasks.reduce((sum, task) => sum + task.toolCount, 0),
  }
})

const availableModels = computed(() =>
  codexModels.value.filter((model) => !model.hidden),
)
const selectedModelInfo = computed(() => {
  const sessionModel = activeSession.value?.model
  return (
    availableModels.value.find((model) => model.model === sessionModel) ??
    availableModels.value.find((model) => model.isDefault) ??
    availableModels.value[0] ??
    null
  )
})
const modelOptions = computed(() =>
  availableModels.value.map((model) => ({
    value: model.model,
    label: model.model,
    description:
      model.displayName && model.displayName !== model.model
        ? model.displayName
        : model.description,
  })),
)
const selectedModel = computed({
  get: () => selectedModelInfo.value?.model ?? '',
  set: (value: string) => selectModel(value),
})
const effortOptions = computed(() =>
  (selectedModelInfo.value?.supportedReasoningEfforts ?? []).map(
    (option) => ({
      value: option.reasoningEffort,
      label: effortLabel(option.reasoningEffort),
      description: option.description,
    }),
  ),
)
const selectedEffort = computed({
  get: () => {
    const sessionEffort = activeSession.value?.reasoningEffort
    const supported = effortOptions.value
    if (supported.some((option) => option.value === sessionEffort)) {
      return sessionEffort ?? ''
    }
    return selectedModelInfo.value?.defaultReasoningEffort ?? ''
  },
  set: (value: string) => selectReasoningEffort(value),
})
const selectedEffortIndex = computed(() =>
  Math.max(
    0,
    effortOptions.value.findIndex(
      (option) => option.value === selectedEffort.value,
    ),
  ),
)
const effortProgress = computed(() => {
  if (effortOptions.value.length <= 1) return '100%'
  return `${(selectedEffortIndex.value / (effortOptions.value.length - 1)) * 100}%`
})
const currentAccessMode = computed(
  () => activeSession.value?.accessMode ?? 'workspace',
)
const currentAccessModeLabel = computed(() =>
  currentAccessMode.value === 'full' ? '完全访问' : '工作区访问',
)
const accessModeOptions: Array<{
  value: CodexAccessMode
  label: string
  description: string
}> = [
  {
    value: 'workspace',
    label: '工作区访问',
    description: '仅在工作目录内读写文件和执行命令',
  },
  {
    value: 'full',
    label: '完全访问权限',
    description: '可不受限制地访问互联网和你电脑上的任何文件',
  },
]

const selectedBuiltinMcps = computed(() =>
  selectedBuiltinMcpDefinitions(selectedBuiltinMcpIds.value),
)

const canSend = computed(
  () => {
    const attachmentsReady = pendingAttachments.value.every(
      (attachment) => !attachment.uploading && !attachment.error,
    )
    return (
      Boolean(activeSession.value) &&
      Boolean(
        draft.value.trim() ||
          pendingAttachments.value.length ||
          selectedNote.value ||
          selectedUserTasks.value.length ||
          selectedDevelopmentResources.value.length ||
          selectedBuiltinMcpIds.value.length,
      ) &&
      attachmentsReady &&
      bridgeReady.value
    )
  },
)
const composerPlaceholder = computed(() => {
  if (activeSession.value?.status === 'running') {
    return '添加后续任务，发送后进入队列'
  }
  return activeSession.value?.tasks.length
    ? '和 Codex 一起工作'
    : '随心输入'
})

function effortLabel(value: string) {
  const labels: Record<string, string> = {
    minimal: '最少',
    low: '低',
    medium: '中',
    high: '高',
    xhigh: '极高',
    max: '最高',
    ultra: '超强',
  }
  return labels[value] ?? value
}

function selectModel(value: string) {
  const session = activeSession.value
  const model = availableModels.value.find((item) => item.model === value)
  if (!session || !model) return
  session.model = model.model
  session.reasoningEffort = model.defaultReasoningEffort
  codex.persist()
}

function selectReasoningEffort(value: string) {
  const session = activeSession.value
  if (
    !session ||
    !effortOptions.value.some((option) => option.value === value)
  ) {
    return
  }
  session.reasoningEffort = value
  codex.persist()
}

function ensureSessionModelSelection() {
  const session = activeSession.value
  const model = selectedModelInfo.value
  if (!session || !model) return
  let changed = false
  if (session.model !== model.model) {
    session.model = model.model
    changed = true
  }
  const supportedEfforts = new Set(
    model.supportedReasoningEfforts.map(
      (option) => option.reasoningEffort,
    ),
  )
  if (
    !session.reasoningEffort ||
    !supportedEfforts.has(session.reasoningEffort)
  ) {
    session.reasoningEffort = model.defaultReasoningEffort
    changed = true
  }
  if (changed) codex.persist()
}

async function loadModels() {
  if (modelsLoading.value) return
  modelsLoading.value = true
  modelsError.value = ''
  try {
    const response = await listCodexModels()
    codexModels.value = Array.isArray(response.data) ? response.data : []
    if (codexModels.value.length === 0) {
      modelsError.value = '没有可用的 Codex 模型'
    }
    ensureSessionModelSelection()
  } catch (error) {
    codexModels.value = []
    modelsError.value =
      error instanceof Error ? error.message : '无法读取 Codex 模型'
  } finally {
    modelsLoading.value = false
  }
}

function openAttachmentPicker() {
  if (!bridgeReady.value) return
  attachmentInput.value?.click()
}

function toggleComposerAddMenu() {
  if (!bridgeReady.value) return
  runSettingsOpen.value = false
  runSettingsModelListOpen.value = false
  accessModeOpen.value = false
  bugPickerOpen.value = false
  notePickerOpen.value = false
  userTaskPickerOpen.value = false
  developmentPickerOpen.value = false
  gitCommitPickerOpen.value = false
  composerAddMenuOpen.value = !composerAddMenuOpen.value
}

function toggleRunSettings() {
  if (!bridgeReady.value || activeSession.value?.status === 'running') {
    return
  }
  composerAddMenuOpen.value = false
  bugPickerOpen.value = false
  notePickerOpen.value = false
  userTaskPickerOpen.value = false
  developmentPickerOpen.value = false
  gitCommitPickerOpen.value = false
  accessModeOpen.value = false
  runSettingsOpen.value = !runSettingsOpen.value
  runSettingsModelListOpen.value = false
}

function selectRunModel(value: string) {
  selectModel(value)
  runSettingsModelListOpen.value = false
}

function updateEffortFromSlider(event: Event) {
  const index = Number((event.target as HTMLInputElement).value)
  const option = effortOptions.value[index]
  if (option) selectReasoningEffort(option.value)
}

function toggleAccessMode() {
  if (!bridgeReady.value || activeSession.value?.status === 'running') {
    return
  }
  composerAddMenuOpen.value = false
  runSettingsOpen.value = false
  runSettingsModelListOpen.value = false
  bugPickerOpen.value = false
  notePickerOpen.value = false
  userTaskPickerOpen.value = false
  developmentPickerOpen.value = false
  gitCommitPickerOpen.value = false
  accessModeOpen.value = !accessModeOpen.value
}

function selectAccessMode(mode: CodexAccessMode) {
  const session = activeSession.value
  if (!session || session.status === 'running') {
    return
  }
  session.accessMode = mode
  codex.persist()
  accessModeOpen.value = false
}

function suggestedDevelopmentBranchName() {
  const now = new Date()
  const stamp = [
    now.getFullYear(),
    String(now.getMonth() + 1).padStart(2, '0'),
    String(now.getDate()).padStart(2, '0'),
    '-',
    String(now.getHours()).padStart(2, '0'),
    String(now.getMinutes()).padStart(2, '0'),
    String(now.getSeconds()).padStart(2, '0'),
  ].join('')
  const bug = linkedTaskBugs.value[0]
  if (bug) {
    const remoteId = bug.remoteId.replace(/[^\p{L}\p{N}._-]+/gu, '-')
    return `fix/bug-${remoteId}-${stamp}`
  }
  return `feature/codex-${stamp}`
}

function openDevelopmentBranchDialog() {
  const session = activeSession.value
  if (composerCodeReviewId.value) {
    emit('notify', '代码评审任务不能叠加新增分支开发')
    return
  }
  if (!session?.cwd) {
    emit('notify', '请先选择工作目录，再新增分支开发')
    return
  }
  composerAddMenuOpen.value = false
  developmentBranchNameDraft.value =
    pendingDevelopmentBranch.value ||
    suggestedDevelopmentBranchName()
  developmentBranchNameError.value = ''
  developmentBranchDialogOpen.value = true
}

function closeDevelopmentBranchDialog() {
  developmentBranchDialogOpen.value = false
  developmentBranchNameError.value = ''
}

function confirmDevelopmentBranch() {
  const branchName = developmentBranchNameDraft.value.trim()
  const validation = validateCodexDevelopmentBranchName(branchName)
  if (validation) {
    developmentBranchNameError.value = validation
    return
  }
  pendingDevelopmentBranch.value = branchName
  closeDevelopmentBranchDialog()
  void nextTick(() => composer.value?.focus())
}

function clearPendingDevelopmentBranch() {
  pendingDevelopmentBranch.value = ''
  developmentBranchNameDraft.value = ''
  developmentBranchNameError.value = ''
  developmentBranchDialogOpen.value = false
}

function handleComposerAddAction(
  action:
    | 'files'
    | 'directory'
    | 'branch'
    | 'commit'
    | 'userTask'
    | 'development'
    | 'bug'
    | 'note'
    | 'usage'
    | 'tasks',
) {
  composerAddMenuOpen.value = false
  if (action === 'files') {
    openAttachmentPicker()
  } else if (action === 'directory') {
    if (activeSession.value?.status === 'running') {
      emit('notify', '当前任务完成后才能切换工作目录')
      return
    }
    void chooseWorkingDirectory()
  } else if (action === 'branch') {
    openDevelopmentBranchDialog()
  } else if (action === 'commit') {
    toggleGitCommitPicker()
  } else if (action === 'userTask') {
    toggleUserTaskPicker()
  } else if (action === 'development') {
    toggleDevelopmentPicker()
  } else if (action === 'bug') {
    toggleBugPicker()
  } else if (action === 'note') {
    toggleNotePicker()
  } else if (action === 'usage') {
    openTokenUsage()
  } else {
    taskPanelOpen.value = true
  }
}

function toggleBuiltinMcp(id: BuiltinMcpId) {
  selectedBuiltinMcpIds.value = selectedBuiltinMcpIds.value.includes(id)
    ? selectedBuiltinMcpIds.value.filter((item) => item !== id)
    : [...selectedBuiltinMcpIds.value, id]
}

function clearBuiltinMcps() {
  selectedBuiltinMcpIds.value = []
}

function handleAttachmentInput(event: Event) {
  const input = event.target as HTMLInputElement
  const files = Array.from(input.files ?? [])
  input.value = ''
  void addAttachments(files)
}

function handleComposerPaste(event: ClipboardEvent) {
  const files = Array.from(event.clipboardData?.files ?? [])
  if (files.length === 0) return
  event.preventDefault()
  void addAttachments(files)
}

function handleAttachmentDragEnter(event: DragEvent) {
  if (!bridgeReady.value) return
  event.preventDefault()
  attachmentDragActive.value = true
}

function handleAttachmentDragOver(event: DragEvent) {
  if (!bridgeReady.value) return
  event.preventDefault()
  if (event.dataTransfer) event.dataTransfer.dropEffect = 'copy'
}

function handleAttachmentDrop(event: DragEvent) {
  attachmentDragActive.value = false
  if (!bridgeReady.value) return
  event.preventDefault()
  void addAttachments(Array.from(event.dataTransfer?.files ?? []))
}

async function addAttachments(files: File[]) {
  if (files.length === 0) return
  const slots = MAX_ATTACHMENTS - pendingAttachments.value.length
  if (slots <= 0) {
    emit('notify', `一次最多发送 ${MAX_ATTACHMENTS} 个附件`)
    return
  }
  const accepted = files.slice(0, slots)
  if (files.length > slots) {
    emit('notify', `一次最多发送 ${MAX_ATTACHMENTS} 个附件`)
  }

  for (const file of accepted) {
    if (file.size <= 0) {
      emit('notify', `「${file.name}」是空文件，已跳过`)
      continue
    }
    if (file.size > MAX_ATTACHMENT_BYTES) {
      emit('notify', `「${file.name}」超过 20MB，已跳过`)
      continue
    }
    const image = file.type.startsWith('image/')
    const inputModalities =
      selectedModelInfo.value?.inputModalities ?? ['text', 'image']
    if (
      image &&
      selectedModelInfo.value &&
      !inputModalities.includes('image')
    ) {
      emit('notify', `当前模型不支持图片附件：「${file.name}」`)
      continue
    }
    const pending: PendingAttachment = {
      localId: window.crypto.randomUUID(),
      id: '',
      name: file.name || (image ? '粘贴的图片.png' : '附件'),
      contentType: file.type || 'application/octet-stream',
      size: file.size,
      kind: image ? 'image' : 'file',
      previewUrl: image ? URL.createObjectURL(file) : '',
      uploading: true,
      error: '',
    }
    pendingAttachments.value = [
      ...pendingAttachments.value,
      pending,
    ]
    try {
      const uploaded = await uploadCodexAttachment(
        file,
        activeSession.value?.workspaceId ??
          workspaces.activeWorkspaceId,
      )
      pendingAttachments.value = pendingAttachments.value.map(
        (attachment) =>
          attachment.localId === pending.localId
            ? {
                ...attachment,
                ...uploaded,
                uploading: false,
              }
            : attachment,
      )
    } catch (error) {
      pendingAttachments.value = pendingAttachments.value.map(
        (attachment) =>
          attachment.localId === pending.localId
            ? {
                ...attachment,
                uploading: false,
                error:
                  error instanceof Error
                    ? error.message
                    : '附件上传失败',
              }
            : attachment,
      )
      emit(
        'notify',
        `「${pending.name}」上传失败：${
          error instanceof Error ? error.message : '请重试'
        }`,
      )
    }
  }
}

function removeAttachment(localId: string) {
  const attachment = pendingAttachments.value.find(
    (item) => item.localId === localId,
  )
  if (
    imageAttachmentPreview.value?.id === `pending:${localId}`
  ) {
    closeImageAttachmentPreview()
  }
  if (attachment?.previewUrl) {
    URL.revokeObjectURL(attachment.previewUrl)
  }
  pendingAttachments.value = pendingAttachments.value.filter(
    (item) => item.localId !== localId,
  )
}

function clearPendingAttachments() {
  if (imageAttachmentPreview.value?.id.startsWith('pending:')) {
    closeImageAttachmentPreview()
  }
  for (const attachment of pendingAttachments.value) {
    if (attachment.previewUrl) {
      URL.revokeObjectURL(attachment.previewUrl)
    }
  }
  pendingAttachments.value = []
  attachmentDragActive.value = false
}

async function hydratePrefillAttachments(
  attachments: CodexTaskAttachment[],
) {
  clearPendingAttachments()
  pendingAttachments.value = attachments.map((attachment) => ({
    ...attachment,
    localId: window.crypto.randomUUID(),
    previewUrl: '',
    uploading: false,
    error: '',
  }))
  const workspaceId =
    activeSession.value?.workspaceId ??
    workspaces.activeWorkspaceId
  if (!workspaceId) return
  await Promise.all(
    pendingAttachments.value
      .filter((attachment) => attachment.kind === 'image')
      .map(async (attachment) => {
        if (!attachment.id) return
        try {
          const blob = await getCodexAttachmentPreview(
            workspaceId,
            attachment.id,
          )
          const previewUrl = URL.createObjectURL(blob)
          const current = pendingAttachments.value.find(
            (item) => item.localId === attachment.localId,
          )
          if (!current) {
            URL.revokeObjectURL(previewUrl)
            return
          }
          pendingAttachments.value =
            pendingAttachments.value.map((item) =>
              item.localId === attachment.localId
                ? { ...item, previewUrl }
                : item,
            )
        } catch {
          // The uploaded attachment remains usable without a local thumbnail.
        }
      }),
  )
}

function closeImageAttachmentPreview() {
  if (
    imageAttachmentPreview.value?.revokeUrl &&
    imageAttachmentPreview.value.url.startsWith('blob:')
  ) {
    URL.revokeObjectURL(imageAttachmentPreview.value.url)
  }
  imageAttachmentPreview.value = null
}

function openPendingImageAttachmentPreview(
  attachment: PendingAttachment,
) {
  if (
    attachment.kind !== 'image' ||
    !attachment.previewUrl
  ) {
    return
  }
  closeImageAttachmentPreview()
  imageAttachmentPreview.value = {
    id: `pending:${attachment.localId}`,
    name: attachment.name,
    url: attachment.previewUrl,
    loading: false,
    error: '',
    revokeUrl: false,
  }
}

async function openLocalImagePreview(activity: CodexActivity) {
  const filePath = activity.detail.trim().split(/\r?\n/)[0]?.trim()
  if (!filePath) return
  closeImageAttachmentPreview()
  const preview: ImageAttachmentPreview = {
    id: `local:${filePath}`,
    name: pathBasename(filePath),
    url: '',
    loading: true,
    error: '',
    revokeUrl: false,
  }
  imageAttachmentPreview.value = preview
  try {
    if (!window.workCoveDesktop?.previewLocalImage) {
      throw new Error('本地图片预览仅支持桌面客户端')
    }
    const response =
      await window.workCoveDesktop.previewLocalImage(filePath)
    if (response.error || !response.dataUrl) {
      throw new Error(response.error || '图片加载失败')
    }
    if (imageAttachmentPreview.value?.id !== preview.id) return
    imageAttachmentPreview.value = {
      ...preview,
      url: response.dataUrl,
      loading: false,
    }
  } catch (error) {
    if (imageAttachmentPreview.value?.id !== preview.id) return
    imageAttachmentPreview.value = {
      ...preview,
      loading: false,
      error:
        error instanceof Error ? error.message : '图片加载失败',
    }
  }
}

async function openImageAttachmentPreview(
  attachment: CodexTaskAttachment,
) {
  if (attachment.kind !== 'image' || !attachment.id) return
  closeImageAttachmentPreview()
  const preview: ImageAttachmentPreview = {
    id: attachment.id,
    name: attachment.name,
    url: '',
    loading: true,
    error: '',
    revokeUrl: true,
  }
  imageAttachmentPreview.value = preview
  try {
    const workspaceId =
      activeSession.value?.workspaceId ||
      workspaces.activeWorkspaceId
    const blob = await getCodexAttachmentPreview(
      workspaceId,
      attachment.id,
    )
    const url = URL.createObjectURL(blob)
    if (imageAttachmentPreview.value?.id !== attachment.id) {
      URL.revokeObjectURL(url)
      return
    }
    imageAttachmentPreview.value = {
      ...preview,
      url,
      loading: false,
    }
  } catch (error) {
    if (imageAttachmentPreview.value?.id !== attachment.id) return
    imageAttachmentPreview.value = {
      ...preview,
      loading: false,
      error:
        error instanceof Error
          ? error.message
          : '图片加载失败',
    }
  }
}

function formatFileSize(size: number) {
  if (size < 1024) return `${size} B`
  if (size < 1024 * 1024) return `${Math.round(size / 1024)} KB`
  return `${(size / (1024 * 1024)).toFixed(1)} MB`
}

function asRecord(value: unknown): Record<string, unknown> {
  return value && typeof value === 'object'
    ? (value as Record<string, unknown>)
    : {}
}

function asText(value: unknown, fallback = '') {
  return typeof value === 'string' ? value : fallback
}

function asNumber(value: unknown, fallback = 0) {
  return typeof value === 'number' && Number.isFinite(value)
    ? value
    : fallback
}

function eventTime(value: unknown) {
  return new Date(asNumber(value, Date.now())).toISOString()
}

function ensureTaskTimeline(task: CodexTask) {
  if (!Array.isArray(task.timeline)) task.timeline = []
  return task.timeline
}

function ensureTimelineMessage(
  task: CodexTask,
  itemId: string,
  startedAt: string,
) {
  const timeline = ensureTaskTimeline(task)
  const normalizedItemId =
    itemId || task.responseItemId || window.crypto.randomUUID()
  if (
    task.response.trim() &&
    !timeline.some((entry) => entry.kind === 'message')
  ) {
    const legacyItemId =
      task.responseItemId || `legacy-${task.id}`
    timeline.push({
      id: `message:${legacyItemId}`,
      kind: 'message',
      itemId: legacyItemId,
      text: task.response,
      streaming:
        task.responseStreaming && legacyItemId === normalizedItemId,
      startedAt: task.lastActivityAt || task.startedAt,
      completedAt:
        legacyItemId === normalizedItemId &&
        task.responseStreaming
          ? null
          : task.lastActivityAt || task.startedAt,
    })
  }
  let message = timeline.find(
    (entry): entry is CodexMessageTimelineEntry =>
      entry.kind === 'message' &&
      entry.itemId === normalizedItemId,
  )
  if (!message) {
    message = {
      id: `message:${normalizedItemId}`,
      kind: 'message',
      itemId: normalizedItemId,
      text: '',
      streaming: true,
      startedAt,
      completedAt: null,
    }
    timeline.push(message)
  }
  return message
}

function syncTaskResponseFromTimeline(task: CodexTask) {
  const messages = (task.timeline ?? []).filter(
    (entry): entry is CodexMessageTimelineEntry =>
      entry.kind === 'message' && Boolean(entry.text),
  )
  if (messages.length > 0) {
    task.response = messages.map((entry) => entry.text).join('\n\n')
  }
}

function stopTimelineStreaming(task: CodexTask, completedAt: string) {
  for (const entry of task.timeline ?? []) {
    if (entry.kind !== 'message' || !entry.streaming) continue
    entry.streaming = false
    entry.completedAt ??= completedAt
  }
}

function appendActivityTimeline(task: CodexTask, activity: CodexActivity) {
  const timeline = ensureTaskTimeline(task)
  if (
    timeline.some(
      (entry) =>
        entry.kind === 'activity' && entry.activityId === activity.id,
    )
  ) {
    return
  }
  const entry: CodexTimelineEntry = {
    id: `activity:${activity.id}`,
    kind: 'activity',
    activityId: activity.id,
  }
  timeline.push(entry)
}

function appendSteerTimelineMessage(
  target: CodexTask,
  source: CodexTask,
) {
  const text = codexTaskDisplayText(source, '').trim()
  if (!text) return
  const timeline = ensureTaskTimeline(target)
  const id = `user-message:steer:${source.id}`
  if (timeline.some((entry) => entry.id === id)) return
  timeline.push({
    id,
    kind: 'userMessage',
    text,
    createdAt: new Date().toISOString(),
  })
}

function taskForEvent(
  session: CodexSession,
  turnId: string,
): CodexTask | undefined {
  const byTurn = turnId
    ? session.tasks.find((task) => task.turnId === turnId)
    : undefined
  return (
    byTurn ??
    session.tasks.find((task) => task.id === session.activeTaskId)
  )
}

function activityStatus(status: unknown) {
  if (status === 'failed' || status === 'declined') return status
  if (status === 'inProgress') return 'running' as const
  return 'completed' as const
}

function commandReadsFiles(command: string) {
  const normalized = unwrapShellCommand(command)
  if (
    /\bsed\b[^;\n]*(?:\s-i\b|--in-place\b)/i.test(normalized)
  ) {
    return false
  }
  return /(?:^|[;&|]\s*)(?:cat|bat|head|tail|nl|less|more|sed)\s+/i.test(
    normalized,
  )
}

function fileReadCommandPath(command: string) {
  const tokens =
    unwrapShellCommand(command).match(
      /'[^']*'|"[^"]*"|[^\s]+/g,
    ) ?? []
  return (
    [...tokens]
      .reverse()
      .map((token) => token.replace(/^['"]|['"]$/g, ''))
      .find(
        (token) =>
          token &&
          !token.startsWith('-') &&
          !/^\d+(?:,\d+)?p$/.test(token) &&
          !/^[|;&<>]/.test(token) &&
          (/[\\/]/.test(token) || /\.[a-z0-9_-]{1,12}$/i.test(token)),
      ) ?? ''
  )
}

function activityType(
  itemType: string,
  item: Record<string, unknown> = {},
): CodexActivityType {
  if (itemType === 'commandExecution') {
    return commandReadsFiles(asText(item.command))
      ? 'fileRead'
      : 'command'
  }
  if (itemType === 'fileChange') return 'fileChange'
  if (itemType === 'mcpToolCall' || itemType === 'dynamicToolCall') {
    return 'tool'
  }
  if (itemType === 'plan') return 'plan'
  if (itemType === 'webSearch') return 'webSearch'
  if (itemType === 'imageView') return 'imageView'
  if (itemType === 'contextCompaction') return 'contextCompaction'
  if (itemType === 'reasoning') return 'reasoning'
  return 'other'
}

function pathBasename(value: string) {
  return value.split(/[\\/]/).filter(Boolean).at(-1) || value
}

function sanitizedWebsiteUrl(value: string) {
  try {
    const url = new URL(value)
    url.username = ''
    url.password = ''
    url.search = ''
    url.hash = ''
    return url.toString()
  } catch {
    return value.replace(/[?#].*$/, '')
  }
}

function diffStats(diff: string) {
  let additions = 0
  let deletions = 0
  for (const line of diff.split(/\r?\n/)) {
    if (line.startsWith('+') && !line.startsWith('+++')) additions += 1
    if (line.startsWith('-') && !line.startsWith('---')) deletions += 1
  }
  return { additions, deletions }
}

function fileChangeKind(value: unknown): CodexFileChange['kind'] {
  const type =
    typeof value === 'string'
      ? value
      : asText(asRecord(value).type)
  if (type === 'add' || type === 'delete' || type === 'update') {
    return type
  }
  return 'unknown'
}

function fileChangesFromItem(
  item: Record<string, unknown>,
): CodexFileChange[] {
  const rawChanges = item.changes
  const changes: Array<{
    path: string
    kind: unknown
    diff: string
  }> = []
  if (Array.isArray(rawChanges)) {
    for (const value of rawChanges) {
      const change = asRecord(value)
      changes.push({
        path: asText(change.path),
        kind: change.kind,
        diff: asText(change.diff, asText(change.unified_diff)),
      })
    }
  } else if (rawChanges && typeof rawChanges === 'object') {
    for (const [path, value] of Object.entries(rawChanges)) {
      const change = asRecord(value)
      changes.push({
        path,
        kind: change.type,
        diff: asText(change.unified_diff, asText(change.diff)),
      })
    }
  }
  return changes
    .filter((change) => change.path || change.diff)
    .map((change) => {
      const diff = change.diff.slice(0, 200_000)
      const stats = diffStats(diff)
      return {
        path: change.path,
        kind: fileChangeKind(change.kind),
        additions: stats.additions,
        deletions: stats.deletions,
        diff,
      }
    })
    .slice(0, 100)
}

function unwrapShellCommand(value: string) {
  let command = value.trim()
  const shellWrapper = command.match(
    /^(?:\/(?:usr\/)?bin\/)?(?:zsh|bash|sh)\s+-l?c\s+([\s\S]+)$/,
  )
  if (shellWrapper?.[1]) command = shellWrapper[1].trim()
  if (
    (command.startsWith("'") && command.endsWith("'")) ||
    (command.startsWith('"') && command.endsWith('"'))
  ) {
    command = command.slice(1, -1)
  }
  return command.replace(/^\/(?:usr\/)?bin\//, '').trim()
}

function displayCommand(value: string) {
  const command = unwrapShellCommand(value)
    .replace(/\s+/g, ' ')
    .trim()
  return command || '命令'
}

function activityTitle(
  type: CodexActivityType,
  item: Record<string, unknown>,
) {
  if (type === 'command') {
    return '已运行'
  }
  if (type === 'fileRead') {
    return '已读取文件'
  }
  if (type === 'fileChange') {
    const changes = Array.isArray(item.changes) ? item.changes : []
    if (changes.length === 1) {
      const change = asRecord(changes[0])
      const path = asText(change.path)
      const stats = diffStats(asText(change.diff))
      const statText =
        stats.additions > 0 || stats.deletions > 0
          ? ` +${stats.additions} -${stats.deletions}`
          : ''
      return path
        ? `已编辑 ${pathBasename(path)}${statText}`
        : '已编辑 1 个文件'
    }
    return `已编辑 ${changes.length || 1} 个文件`
  }
  if (type === 'tool') {
    const tool = [asText(item.server), asText(item.tool)]
      .filter(Boolean)
      .join(' / ')
      .toLocaleLowerCase('en-US')
    if (
      /(read|view|open|list|search).*(file|folder|directory|path)|(?:cat|find|rg|grep)/.test(
        tool,
      )
    ) {
      return '已查看文件'
    }
    if (
      /(write|edit|patch|replace).*(file|folder|directory|path)/.test(
        tool,
      )
    ) {
      return '已编辑文件'
    }
    return '已运行工具'
  }
  if (type === 'webSearch') return '已搜索网页'
  if (type === 'imageView') return '已查看 1 张图像'
  if (type === 'contextCompaction') return '上下文已自动压缩'
  if (type === 'reasoning') return '分析推理'
  if (type === 'plan') return '任务计划'
  return '执行记录'
}

function activityDetail(
  type: CodexActivityType,
  item: Record<string, unknown>,
) {
  if (type === 'command') {
    const command = asText(item.command, '执行命令')
    const cwd = asText(item.cwd)
    return cwd ? `${command}\n\n工作目录：${cwd}` : command
  }
  if (type === 'fileRead') {
    const command = asText(item.command)
    const cwd = asText(item.cwd)
    const filePath = fileReadCommandPath(command)
    return [
      filePath ? `文件：${filePath}` : '',
      command ? `命令：${command}` : '',
      cwd ? `工作目录：${cwd}` : '',
    ]
      .filter(Boolean)
      .join('\n\n')
  }
  if (type === 'fileChange') {
    const changes = Array.isArray(item.changes) ? item.changes : []
    return changes
      .map((change) => asText(asRecord(change).path))
      .filter(Boolean)
      .join('\n')
  }
  if (type === 'reasoning') {
    const summary = Array.isArray(item.summary) ? item.summary : []
    return summary.map((entry) => asText(entry)).filter(Boolean).join('\n')
  }
  if (type === 'tool') {
    const toolName = [asText(item.server), asText(item.tool)]
      .filter(Boolean)
      .join(' / ')
    const input = item.arguments ?? item.input ?? item.parameters
    const inputText =
      typeof input === 'string'
        ? input
        : input && typeof input === 'object'
          ? JSON.stringify(input)
          : ''
    return [toolName, inputText].filter(Boolean).join('\n')
  }
  if (type === 'webSearch') return asText(item.query)
  if (type === 'imageView') return asText(item.path)
  if (type === 'contextCompaction') return ''
  return ''
}

function toolActivityInput(detail: string) {
  const [name = '', ...inputLines] = detail.split(/\r?\n/)
  const raw = inputLines.join('\n').trim()
  let input: Record<string, unknown> = {}
  if (raw) {
    try {
      input = asRecord(JSON.parse(raw))
    } catch {
      input = { query: raw }
    }
  }
  return { name, input }
}

function normalizedToolName(value: string) {
  const tool = value.trim()
  const browserTool = tool.match(
    /browser_(?:open|status|snapshot|click|type|press|wait|evaluate|screenshot|downloads|fill_credentials)/,
  )?.[0]
  if (browserTool) return browserTool
  if (tool.includes('capability_set_update')) {
    return 'capability_set_update'
  }
  return pathBasename(tool).replace(/^mcp__/, '').replace(/\./g, '_')
}

const toolActionLabels: Record<
  string,
  { running: string; completed: string }
> = {
  browser_open: {
    running: '正在打开内置浏览器',
    completed: '已打开内置浏览器',
  },
  browser_status: {
    running: '正在检查内置浏览器状态',
    completed: '已检查内置浏览器状态',
  },
  browser_snapshot: {
    running: '正在读取网页内容',
    completed: '已读取网页内容',
  },
  browser_click: {
    running: '正在点击网页元素',
    completed: '已点击网页元素',
  },
  browser_type: {
    running: '正在填写网页内容',
    completed: '已填写网页内容',
  },
  browser_press: {
    running: '正在操作网页',
    completed: '已完成网页操作',
  },
  browser_wait: {
    running: '正在等待网页加载',
    completed: '网页加载等待完成',
  },
  browser_evaluate: {
    running: '正在读取网页数据',
    completed: '已读取网页数据',
  },
  browser_screenshot: {
    running: '正在截取网页画面',
    completed: '已截取网页画面',
  },
  browser_downloads: {
    running: '正在检查下载文件',
    completed: '已检查下载文件',
  },
  capability_set_update: {
    running: '正在同步能力集',
    completed: '能力集同步完成',
  },
}

function firstInputText(
  input: Record<string, unknown>,
  keys: string[],
) {
  for (const key of keys) {
    const value = input[key]
    if (typeof value === 'string' && value.trim()) return value.trim()
  }
  return ''
}

function activityCommandSource(activity: CodexActivity) {
  const detail = activity.detail.split(/\n{1,2}工作目录：/)[0]?.trim()
  return activity.title === '已运行' && detail
    ? detail
    : activity.title
}

function activityLabel(activity: CodexActivity) {
  const running = activity.status === 'running'
  const failed = activity.status === 'failed'
  if (activity.type === 'command') {
    const command = displayCommand(activityCommandSource(activity))
    return `${running ? '正在运行' : '已运行'} ${command}`
  }
  if (activity.type === 'fileRead') {
    const path =
      activity.detail.match(/^文件：(.+)$/m)?.[1]?.trim() ||
      fileReadCommandPath(activityCommandSource(activity))
    return path
      ? `${running ? '正在读取' : '已读取'} ${pathBasename(path)}`
      : running
        ? '正在读取文件'
        : activity.title || '已读取文件'
  }
  if (activity.type === 'fileChange') {
    const firstPath = activity.detail.split(/\r?\n/)[0]?.trim()
    if (
      firstPath &&
      /个文件|文件变更/.test(activity.title)
    ) {
      return `已编辑 ${pathBasename(firstPath)}`
    }
    const count = activity.detail
      .split(/\r?\n/)
      .filter((path) => path.trim()).length
    return count > 1
      ? `${running ? '正在编辑' : '已编辑'} ${count} 个文件`
      : running
        ? '正在编辑文件'
        : activity.title || '已编辑文件'
  }
  if (activity.type === 'toolLoad') {
    if (failed) return '工具加载失败'
    return running ? '正在加载工具' : activity.title || '加载了工具'
  }
  if (activity.type === 'tool') {
    const { name, input } = toolActivityInput(activity.detail)
    const toolName = normalizedToolName(name)
    const action = toolActionLabels[toolName]
    if (action) {
      if (failed) {
        return `${action.completed.replace(/^已/, '')}失败 · ${toolName}`
      }
      return `${running ? action.running : action.completed} · ${toolName}`
    }
    const query = firstInputText(input, [
      'query',
      'pattern',
      'searchTerm',
      'search',
      'regex',
    ])
    const path = firstInputText(input, [
      'path',
      'file',
      'filePath',
      'directory',
      'cwd',
    ])
    if (query) {
      return path
        ? `${running ? '正在' : '已在'} ${pathBasename(path)} 中搜索“${query}”`
        : `${running ? '正在搜索' : '已搜索'}“${query}”`
    }
    if (path && /查看|读取|read|view|open/i.test(activity.title)) {
      return `已查看 ${pathBasename(path)}`
    }
    if (path && /编辑|修改|write|edit|patch/i.test(activity.title)) {
      return `已编辑 ${pathBasename(path)}`
    }
    if (/查看|读取|read|view|open|list|search/i.test(activity.title)) {
      return '已查看文件'
    }
    if (/编辑|修改|write|edit|patch|replace/i.test(activity.title)) {
      return '已编辑文件'
    }
    if (!name) return running ? '正在运行工具' : '已运行工具'
    return `${running ? '正在运行' : '已运行'} ${toolName}`
  }
  if (activity.type === 'webSearch') {
    const query = activity.detail.trim()
    return query
      ? `${running ? '正在搜索' : '已搜索'}“${query}”`
      : running
        ? '正在搜索网页'
        : '已搜索网页'
  }
  if (activity.type === 'imageView') {
    return '已查看 1 张图像'
  }
  if (activity.type === 'contextCompaction') {
    return '上下文已自动压缩'
  }
  return activity.title || '执行记录'
}

function activityPanelLabel(activity: CodexActivity) {
  if (activity.type === 'command') return 'Shell'
  if (activity.type === 'fileRead') return '读取内容'
  if (activity.type === 'fileChange') return '文件'
  if (activity.type === 'toolLoad') return '工具'
  if (activity.type === 'tool') return '工具'
  if (activity.type === 'webSearch') return '搜索'
  if (activity.type === 'imageView') return '图像'
  return '详情'
}

function activityPanelBody(activity: CodexActivity) {
  const parts: string[] = []
  if (activity.type === 'command') {
    const command = unwrapShellCommand(activityCommandSource(activity))
    if (command && command !== '执行命令') {
      parts.push(`$ ${command}`)
    }
  } else if (activity.detail.trim()) {
    parts.push(activity.detail.trim())
  }
  if (activity.output.trim()) parts.push(activity.output.trim())
  return parts.join('\n\n')
}

function ensureActivity(
  task: CodexTask,
  item: Record<string, unknown>,
  itemType: string,
  startedAt: string,
) {
  const type = activityType(itemType, item)
  if (
    ![
      'command',
      'fileRead',
      'fileChange',
      'tool',
      'webSearch',
      'imageView',
      'contextCompaction',
      'plan',
      'reasoning',
    ].includes(type)
  ) {
    return null
  }

  const id = asText(item.id)
  if (!id) return null
  let activity = task.activities.find((entry) => entry.id === id)
  if (!activity) {
    activity = {
      id,
      type,
      title: activityTitle(type, item),
      detail: activityDetail(type, item),
      status: activityStatus(item.status),
      startedAt,
      completedAt: null,
      output: '',
    }
    task.activities.push(activity)
    if (type === 'command') task.commandCount += 1
    if (type === 'fileChange') task.fileChangeCount += 1
    if (type === 'tool') task.toolCount += 1
    if (type === 'fileChange') {
      activity.fileChanges = fileChangesFromItem(item)
    }
  }
  appendActivityTimeline(task, activity)
  return activity
}

function trackToolLoadActivity(
  task: CodexTask,
  name: string,
  status: string,
  error: string,
) {
  if (!name) return
  const id = `tool-load:${task.id}`
  let activity = task.activities.find((entry) => entry.id === id)
  if (!activity) {
    activity = {
      id,
      type: 'toolLoad',
      title: '加载了工具',
      detail: '',
      status:
        status === 'failed'
          ? 'failed'
          : status === 'ready'
            ? 'completed'
            : 'running',
      startedAt: new Date().toISOString(),
      completedAt:
        status === 'ready' || status === 'failed'
          ? new Date().toISOString()
          : null,
      output: '',
    }
    task.activities.push(activity)
  }
  const names = new Set(
    activity.detail
      .split(/\r?\n/)
      .map((item) => item.trim())
      .filter(Boolean),
  )
  if (status === 'ready' || status === 'failed') names.add(name)
  activity.detail = [...names].join('\n')
  activity.status =
    status === 'failed'
      ? 'failed'
      : status === 'ready'
        ? 'completed'
        : status === 'starting'
          ? 'running'
          : activity.status
  if (error) activity.output = error
  if (status === 'ready' || status === 'failed') {
    activity.title = status === 'failed' ? '工具加载失败' : '加载了工具'
    activity.completedAt = new Date().toISOString()
  }
  appendActivityTimeline(task, activity)
}

function schedulePersist() {
  if (persistTimer) window.clearTimeout(persistTimer)
  persistTimer = window.setTimeout(() => {
    codex.persist()
    persistTimer = null
  }, 350)
}

function markTaskActivity(task: CodexTask, emittedAtMs?: unknown) {
  task.lastActivityAt = new Date(
    asNumber(emittedAtMs, Date.now()),
  ).toISOString()
}

function markRunningTasksInterrupted(message: string) {
  let changed = false
  const interruptedTestTasks: CodexTask[] = []
  for (const session of codex.sessions) {
    let sessionChanged = false
    for (const task of session.tasks) {
      if (task.status !== 'running') continue
      const completedAt = new Date().toISOString()
      task.status = 'interrupted'
      task.responseStreaming = false
      stopTimelineStreaming(task, completedAt)
      task.completedAt = completedAt
      task.lastActivityAt = task.completedAt
      task.error = message
      emitUserTaskUpdate(task, session, 'interrupted')
      changed = true
      sessionChanged = true
      if (task.zentaoTestBugId) {
        interruptedTestTasks.push(task)
      }
    }
    if (sessionChanged) {
      session.status = 'idle'
      session.activeTaskId = ''
    }
  }
  if (changed) {
    codex.persist()
    interruptedTestTasks.forEach((task) => {
      scheduleZentaoTestResultUpdate(task)
    })
    emit('notify', message)
  }
  return changed
}

function handleCodexEvent(event: CodexGatewayEvent) {
  if (event.type === 'bridge') {
    if (event.method === 'appServer/exit') {
      const message = asText(
        asRecord(event.params).message,
        'Codex app-server 已断开',
      )
      bridgeConnected.value = false
      interruptingTaskId.value = ''
      markRunningTasksInterrupted(message)
    }
    return
  }

  if (event.type === 'serverRequest') {
    emit(
      'notify',
      `Codex 请求需要处理：${event.method}`,
    )
    return
  }

  const params = asRecord(event.params)
  const threadId = asText(params.threadId)
  if (!threadId) return
  const session = codex.findByThreadId(threadId)
  if (!session) return
  const eventTurnId =
    asText(params.turnId) || asText(asRecord(params.turn).id)
  const eventTask = taskForEvent(session, eventTurnId)
  if (eventTask?.status === 'running') {
    markTaskActivity(eventTask, event.emittedAtMs)
  }

  if (event.method === 'mcpServer/startupStatus/updated') {
    const task =
      eventTask ??
      session.tasks.find(
        (item) => item.id === session.activeTaskId,
      )
    if (task) {
      trackToolLoadActivity(
        task,
        asText(params.name),
        asText(params.status),
        asText(params.error),
      )
      schedulePersist()
    }
    return
  }

  if (event.method === 'turn/started') {
    const turn = asRecord(params.turn)
    const task = taskForEvent(session, asText(turn.id))
    if (task) {
      task.turnId = asText(turn.id, task.turnId)
      task.status = 'running'
      markTaskActivity(task, event.emittedAtMs)
    }
    session.status = 'running'
    schedulePersist()
    return
  }

  if (event.method === 'item/started') {
    const turnId = asText(params.turnId)
    const task = taskForEvent(session, turnId)
    if (!task) return
    if (!task.turnId) task.turnId = turnId
    const item = asRecord(params.item)
    const itemType = asText(item.type)
    task.itemCount += 1
    markTaskActivity(task, event.emittedAtMs)

    if (itemType === 'agentMessage') {
      const itemId = asText(item.id)
      const startedAt = eventTime(
        asNumber(params.startedAtMs, Date.now()),
      )
      const message = ensureTimelineMessage(task, itemId, startedAt)
      if (!message.text) message.text = asText(item.text)
      message.streaming = true
      task.responseItemId = message.itemId
      task.responseStreaming = true
      syncTaskResponseFromTimeline(task)
    } else {
      ensureActivity(
        task,
        item,
        itemType,
        new Date(asNumber(params.startedAtMs, Date.now())).toISOString(),
      )
    }
    schedulePersist()
    return
  }

  if (event.method === 'item/agentMessage/delta') {
    const task = taskForEvent(session, asText(params.turnId))
    if (!task) return
    const message = ensureTimelineMessage(
      task,
      asText(params.itemId, task.responseItemId),
      eventTime(event.emittedAtMs),
    )
    message.text += asText(params.delta)
    message.streaming = true
    task.responseItemId = message.itemId
    task.responseStreaming = true
    syncTaskResponseFromTimeline(task)
    markTaskActivity(task, event.emittedAtMs)
    return
  }

  if (event.method === 'item/commandExecution/outputDelta') {
    const task = taskForEvent(session, asText(params.turnId))
    if (task) markTaskActivity(task, event.emittedAtMs)
    const activity = task?.activities.find(
      (entry) => entry.id === asText(params.itemId),
    )
    if (activity) {
      activity.output = `${activity.output}${asText(params.delta)}`.slice(
        -4000,
      )
    }
    return
  }

  if (event.method === 'item/completed') {
    const turnId = asText(params.turnId)
    const task = taskForEvent(session, turnId)
    if (!task) return
    if (!task.turnId) task.turnId = turnId
    const item = asRecord(params.item)
    const itemType = asText(item.type)
    const itemId = asText(item.id)
    markTaskActivity(task, event.emittedAtMs)

    if (itemType === 'agentMessage') {
      const completedText = asText(item.text)
      const completedAt = eventTime(
        asNumber(params.completedAtMs, Date.now()),
      )
      const message = ensureTimelineMessage(task, itemId, completedAt)
      if (completedText) message.text = completedText
      message.streaming = false
      message.completedAt = completedAt
      task.responseItemId = message.itemId
      task.responseStreaming = false
      syncTaskResponseFromTimeline(task)
      if (
        task.status === 'completed' &&
        task.zentaoPushError === NO_RESPONSE_UPDATE_ERROR
      ) {
        task.zentaoPushError = ''
      }
    } else {
      const activity = ensureActivity(
        task,
        item,
        itemType,
        new Date(Date.now()).toISOString(),
      )
      if (activity) {
        activity.status = activityStatus(item.status)
        activity.title = activityTitle(activity.type, item)
        activity.detail = activityDetail(activity.type, item) || activity.detail
        activity.output =
          asText(item.aggregatedOutput) || activity.output
        if (activity.type === 'fileChange') {
          const changes = fileChangesFromItem(item)
          if (changes.length > 0) activity.fileChanges = changes
        }
        activity.completedAt = new Date(
          asNumber(params.completedAtMs, Date.now()),
        ).toISOString()
      }
    }
    schedulePersist()
    if (task.status === 'completed') {
      scheduleZentaoResolutionUpdate(task)
    }
    return
  }

  if (event.method === 'turn/plan/updated') {
    const task = taskForEvent(session, asText(params.turnId))
    if (!task) return
    markTaskActivity(task, event.emittedAtMs)
    const plan = Array.isArray(params.plan) ? params.plan : []
    task.plan = plan.map((entry) => {
      const step = asRecord(entry)
      const status = asText(step.status)
      return {
        step: asText(step.step),
        status:
          status === 'inProgress'
            ? 'inProgress'
            : status === 'completed'
              ? 'completed'
              : 'pending',
      }
    })
    schedulePersist()
    return
  }

  if (event.method === 'thread/tokenUsage/updated') {
    const task = taskForEvent(session, asText(params.turnId))
    if (!task) return
    markTaskActivity(task, event.emittedAtMs)
    const usage = asRecord(params.tokenUsage)
    const last = asRecord(usage.last)
    const inputTokens = asNumber(last.inputTokens)
    const outputTokens = asNumber(last.outputTokens)
    task.inputTokens = inputTokens
    task.outputTokens = outputTokens
    task.cachedInputTokens = asNumber(
      last.cachedInputTokens,
      asNumber(last.cacheReadTokens),
    )
    task.totalTokens = asNumber(
      last.totalTokens,
      inputTokens + outputTokens,
    )
    schedulePersist()
    return
  }

  if (event.method === 'turn/completed') {
    const turn = asRecord(params.turn)
    const task = taskForEvent(session, asText(turn.id))
    if (task) {
      task.turnId = asText(turn.id, task.turnId)
      const turnStatus = asText(turn.status)
      task.status =
        turnStatus === 'failed'
          ? 'failed'
          : turnStatus === 'interrupted'
            ? 'interrupted'
            : 'completed'
      task.completedAt =
        asNumber(turn.completedAt) > 0
          ? new Date(asNumber(turn.completedAt) * 1000).toISOString()
          : new Date().toISOString()
      task.durationMs =
        asNumber(turn.durationMs) || null
      task.responseStreaming = false
      stopTimelineStreaming(
        task,
        task.completedAt ?? new Date().toISOString(),
      )
      task.error = asText(asRecord(turn.error).message)
      markTaskActivity(task, event.emittedAtMs)
      if (task.status === 'failed' && task.error) {
        emit('notify', `Codex 任务失败：${task.error}`)
      }
      emitUserTaskUpdate(
        task,
        session,
        task.status === 'completed'
          ? 'completed'
          : task.status === 'interrupted'
            ? 'interrupted'
            : 'failed',
      )
      if (task.status === 'completed') {
        markCompletedSessionUnread(session)
      }
    }
    advanceTaskQueue(
      session,
      task?.status === 'failed' ? 'error' : 'idle',
    )
    if (
      task?.status === 'completed' &&
      taskZentaoBugIds(task).length > 0
    ) {
      scheduleZentaoResolutionUpdate(task)
    }
    if (task?.zentaoTestBugId) {
      scheduleZentaoTestResultUpdate(task)
    }
    return
  }

  if (event.method === 'error') {
    const message = asText(
      asRecord(params.error).message,
      asText(params.message),
    )
    if (message) emit('notify', `Codex：${message}`)
  }
}

function openZentaoBugReference(remoteId: string) {
  const normalizedRemoteId = remoteId.trim()
  if (!/^\d+$/.test(normalizedRemoteId)) return
  const bug = zentao.bugs.find(
    (item) => item.remoteId === normalizedRemoteId,
  )
  taskPanelOpen.value = false
  emit('openZentaoBug', {
    bugId: bug?.id ?? 0,
    remoteId: normalizedRemoteId,
  })
}

function codexTaskTextSegments(task: CodexTask) {
  return splitCodexBugReferences(codexTaskDisplayText(task))
}

function codexTextSegments(value: string) {
  return splitCodexBugReferences(value)
}

function decorateZentaoBugLinks(html: string) {
  if (!html) return html
  const template = document.createElement('template')
  template.innerHTML = html
  const walker = document.createTreeWalker(
    template.content,
    NodeFilter.SHOW_TEXT,
  )
  const nodes: Text[] = []
  let node = walker.nextNode()
  while (node) {
    nodes.push(node as Text)
    node = walker.nextNode()
  }
  for (const textNode of nodes) {
    if (
      textNode.parentElement?.closest(
        'a, code, pre, button, script, style',
      )
    ) {
      continue
    }
    const segments = splitCodexBugReferences(textNode.textContent ?? '')
    if (!segments.some((segment) => segment.kind === 'bug')) continue
    const fragment = document.createDocumentFragment()
    for (const segment of segments) {
      if (segment.kind === 'text') {
        fragment.append(document.createTextNode(segment.text))
        continue
      }
      const button = document.createElement('button')
      button.type = 'button'
      button.className = 'codex-inline-bug-link'
      button.dataset.zentaoBugId = segment.remoteId ?? ''
      button.title = `打开禅道 Bug #${segment.remoteId}`
      button.textContent = segment.text
      fragment.append(button)
    }
    textNode.replaceWith(fragment)
  }
  return template.innerHTML
}

function renderMarkdown(value: string) {
  const prepared = prepareCodeReviewResultMarkdown(
    value,
    parseCodeReviewResult,
  )
  const sanitized = DOMPurify.sanitize(
    marked.parse(prepared.markdown) as string,
  )
  return decorateZentaoBugLinks(
    decorateStructuredMarkdown(
      decorateCodeReviewResultMarkdown(
        sanitized,
        prepared.results,
      ),
    ),
  )
}

function handleMarkdownClick(event: MouseEvent) {
  const target = event.target
  if (!(target instanceof Element)) return
  const bugLink = target.closest<HTMLElement>(
    'button.codex-inline-bug-link[data-zentao-bug-id]',
  )
  if (bugLink) {
    event.preventDefault()
    event.stopPropagation()
    openZentaoBugReference(
      bugLink.dataset.zentaoBugId ?? '',
    )
    return
  }
  const anchor = target.closest('a')
  const href = anchor?.getAttribute('href')?.trim() ?? ''
  if (!href || href.startsWith('#')) return
  event.preventDefault()
  event.stopPropagation()
  try {
    const url = normalizeTextUrl(
      new URL(href, window.location.href).toString(),
    )
    if (url) emit('openUrl', url)
  } catch {
    emit('notify', '链接格式无效')
  }
}

function formatTime(value: string) {
  return new Intl.DateTimeFormat('zh-CN', {
    hour: '2-digit',
    minute: '2-digit',
  }).format(new Date(value))
}

function formatDuration(value: number | null) {
  if (!value) return ''
  if (value < 1000) return `${value} ms`
  return `${(value / 1000).toFixed(value < 10_000 ? 1 : 0)} s`
}

function formatUsageCount(value: number) {
  return new Intl.NumberFormat('zh-CN').format(value)
}

function formatUsageTokens(value: number) {
  if (value >= 1_000_000_000) {
    return `${(value / 1_000_000_000).toFixed(2)}B`
  }
  if (value >= 1_000_000) {
    return `${(value / 1_000_000).toFixed(2)}M`
  }
  if (value >= 1_000) {
    return `${(value / 1_000).toFixed(1)}K`
  }
  return formatUsageCount(value)
}

function formatUsageCost(value: number | null) {
  if (value === null) return '--'
  return new Intl.NumberFormat('en-US', {
    style: 'currency',
    currency: 'USD',
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  }).format(value)
}

function formatUsageRate(value: number | null) {
  if (value === null) return '--'
  return `${value.toFixed(1)}%`
}

function formatUsageUpdated(value: string | undefined) {
  if (!value) return ''
  return new Intl.DateTimeFormat('zh-CN', {
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
  }).format(new Date(value))
}

async function refreshTokenUsage() {
  usageLoading.value = true
  usageError.value = ''
  try {
    usageSnapshot.value = await loadTokenUsage(
      usageRange.value,
      codex.sessions,
    )
  } catch (error) {
    usageError.value =
      error instanceof Error ? error.message : '无法读取 Token 用量'
  } finally {
    usageLoading.value = false
  }
}

function openTokenUsage() {
  usageOpen.value = true
  void refreshTokenUsage()
}

function activityIcon(activity: CodexActivity) {
  if (activity.type === 'command') return CodexTerminalMark
  if (activity.type === 'fileRead') return FileText
  if (activity.type === 'fileChange') return Pencil
  if (activity.type === 'webSearch') return Search
  if (activity.type === 'imageView') return Images
  if (activity.type === 'contextCompaction') return Archive
  if (activity.type === 'toolLoad') return Wrench
  if (activity.type === 'tool') {
    const signature = [
      activity.title,
      activity.detail,
      activityLabel(activity),
    ]
      .join(' ')
      .toLocaleLowerCase('en-US')
    if (
      /图像|图片|截图|image|screenshot|view_image/.test(signature)
    ) {
      return Images
    }
    if (/搜索|查找|search|query|regex|pattern/.test(signature)) {
      return FileSearch
    }
    if (
      /读取|查看|打开|read|open|view|\.(?:css|html|js|json|md|ts|txt|vue|ya?ml)\b/.test(
        signature,
      )
    ) {
      return FileText
    }
    return Wrench
  }
  if (activity.type === 'reasoning') return Bot
  return Wrench
}

function visibleActivities(task: CodexTask) {
  return task.activities.filter(
    (activity) =>
      activity.type === 'command' ||
      activity.type === 'fileRead' ||
      activity.type === 'fileChange' ||
      activity.type === 'tool' ||
      activity.type === 'toolLoad' ||
      activity.type === 'webSearch' ||
      activity.type === 'imageView' ||
      activity.type === 'contextCompaction',
  )
}

function renderableActivity(activity: CodexActivity): CodexActivity {
  if (
    activity.type === 'command' &&
    commandReadsFiles(activityCommandSource(activity))
  ) {
    return {
      ...activity,
      type: 'fileRead',
      title: '已读取文件',
    }
  }
  return activity
}

function activityFileChanges(activity: CodexActivity) {
  if (activity.fileChanges?.length) return activity.fileChanges
  return activity.detail
    .split(/\r?\n/)
    .map((path) => path.trim())
    .filter(Boolean)
    .map<CodexFileChange>((path) => ({
      path,
      kind: 'unknown',
      additions: 0,
      deletions: 0,
      diff: '',
    }))
}

function mergeFileChanges(
  current: CodexFileChange[],
  incoming: CodexFileChange[],
) {
  const merged = new Map(
    current.map((change) => [change.path, { ...change }]),
  )
  for (const change of incoming) {
    const existing = merged.get(change.path)
    if (!existing) {
      merged.set(change.path, { ...change })
      continue
    }
    existing.kind =
      existing.kind === change.kind ? existing.kind : 'update'
    existing.additions += change.additions
    existing.deletions += change.deletions
    if (change.diff && !existing.diff.includes(change.diff)) {
      existing.diff = [existing.diff, change.diff]
        .filter(Boolean)
        .join('\n')
        .slice(0, 250_000)
    }
  }
  return [...merged.values()]
}

function taskTimeline(task: CodexTask): TaskTimelineRenderEntry[] {
  const activityById = new Map(
    visibleActivities(task).map((activity) => {
      const rendered = renderableActivity(activity)
      return [rendered.id, rendered]
    }),
  )
  const entries: TaskTimelineRenderEntry[] = []
  let fileChangeGroup: TaskTimelineRenderEntry | null = null
  const appendActivity = (activity: CodexActivity) => {
    if (activity.type === 'fileRead') {
      const previous = entries.at(-1)
      if (previous?.kind === 'fileReadGroup') {
        previous.activities.push(activity)
        return
      }
      entries.push({
        id: `file-reads:${activity.id}`,
        kind: 'fileReadGroup',
        activities: [activity],
      })
      return
    }
    if (activity.type === 'command') {
      const previous = entries.at(-1)
      if (previous?.kind === 'commandGroup') {
        previous.activities.push(activity)
        return
      }
      entries.push({
        id: `commands:${activity.id}`,
        kind: 'commandGroup',
        activities: [activity],
      })
      return
    }
    if (activity.type === 'fileChange') {
      const changes = activityFileChanges(activity)
      if (changes.length === 0) return
      if (fileChangeGroup?.kind === 'fileChangeGroup') {
        fileChangeGroup.changes = mergeFileChanges(
          fileChangeGroup.changes,
          changes,
        )
        return
      }
      fileChangeGroup = {
        id: `file-changes:${activity.id}`,
        kind: 'fileChangeGroup',
        changes,
      }
      entries.push(fileChangeGroup)
      return
    }
    entries.push({
      id: `activity:${activity.id}`,
      kind: 'activity',
      activity,
    })
  }

  for (const item of task.timeline ?? []) {
    if (item.kind === 'userMessage') {
      if (!item.text.trim()) continue
      entries.push({
        id: item.id,
        kind: 'userMessage',
        text: item.text,
        createdAt: item.createdAt,
      })
      continue
    }
    if (item.kind === 'message') {
      if (!item.text && !item.streaming) continue
      entries.push({
        id: item.id,
        kind: 'message',
        text: item.text,
        streaming: item.streaming,
      })
      continue
    }
    const activity = activityById.get(item.activityId)
    if (activity) {
      appendActivity(activity)
    }
  }

  if (entries.length === 0) {
    for (const activity of activityById.values()) {
      appendActivity(activity)
    }
  }

  if (
    !entries.some((entry) => entry.kind === 'message') &&
    (task.response || task.responseStreaming)
  ) {
    entries.push({
      id: `legacy-response:${task.id}`,
      kind: 'message',
      text: task.response,
      streaming: task.responseStreaming,
    })
  }

  return groupExecutionEntries(entries)
}

function groupExecutionEntries(
  entries: TaskTimelineRenderEntry[],
) {
  const grouped: TaskTimelineRenderEntry[] = []
  let executionGroup:
    | Extract<TaskTimelineRenderEntry, { kind: 'executionGroup' }>
    | null = null

  for (const entry of entries) {
    const isExecution =
      entry.kind === 'activity' ||
      entry.kind === 'commandGroup' ||
      entry.kind === 'fileReadGroup'
    if (!isExecution) {
      executionGroup = null
      grouped.push(entry)
      continue
    }
    if (executionGroup) {
      executionGroup.entries.push(entry)
      continue
    }
    executionGroup = {
      id: `execution:${entry.id}`,
      kind: 'executionGroup',
      entries: [entry],
    }
    grouped.push(executionGroup)
  }

  return grouped
}

function fileChangeTotals(changes: CodexFileChange[]) {
  return changes.reduce(
    (totals, change) => ({
      additions: totals.additions + change.additions,
      deletions: totals.deletions + change.deletions,
    }),
    { additions: 0, deletions: 0 },
  )
}

function displayFileChangePath(value: string) {
  const root = (activeSession.value?.cwd || '')
    .replace(/\\/g, '/')
    .replace(/\/+$/, '')
  const path = value.replace(/\\/g, '/')
  return root && path.startsWith(`${root}/`)
    ? path.slice(root.length + 1)
    : path
}

function fileChangeExpanded(id: string) {
  return expandedFileChangeGroups.value.includes(id)
}

function visibleFileChanges(
  groupId: string,
  changes: CodexFileChange[],
) {
  return fileChangeExpanded(groupId) ? changes : changes.slice(0, 3)
}

function toggleFileChangeGroup(id: string) {
  expandedFileChangeGroups.value = fileChangeExpanded(id)
    ? expandedFileChangeGroups.value.filter((item) => item !== id)
    : [...expandedFileChangeGroups.value, id]
}

function openFileChangePreview(
  task: CodexTask,
  changes: CodexFileChange[],
) {
  if (!changes.length) {
    emit('notify', '没有可查看的文件变更')
    return
  }
  const taskLabel = codexTaskDisplayText(task)
    .replace(/\s+/g, ' ')
    .trim()
    .slice(0, 60)
  fileChangePreview.value = {
    title: `${taskLabel || 'Codex'} · 文件变更`,
    changes,
  }
}

function requestUndoFileChanges(
  task: CodexTask,
  changes: CodexFileChange[],
) {
  const pending = changes.filter(
    (change) => change.diff && !change.reverted,
  )
  if (pending.length === 0) {
    emit('notify', '这些文件没有可撤销的变更')
    return
  }
  undoFileChangeTarget.value = {
    task,
    changes: pending,
  }
}

async function confirmUndoFileChanges() {
  const target = undoFileChangeTarget.value
  const cwd = activeSession.value?.cwd
  if (!target || !cwd || undoingFileChanges.value) return
  if (!window.workCoveDesktop?.revertCodexFileChanges) {
    emit('notify', '当前环境不支持撤销文件变更')
    return
  }
  undoingFileChanges.value = true
  try {
    const error =
      await window.workCoveDesktop.revertCodexFileChanges({
        cwd,
        changes: target.changes.map((change) => ({
          path: change.path,
          kind: change.kind,
          diff: change.diff,
        })),
      })
    if (error) {
      emit('notify', error)
      return
    }
    const revertedPaths = new Set(
      target.changes.map((change) => change.path),
    )
    for (const activity of target.task.activities) {
      for (const change of activity.fileChanges ?? []) {
        if (revertedPaths.has(change.path)) change.reverted = true
      }
    }
    for (const change of target.changes) change.reverted = true
    codex.touchSession(activeSession.value)
    codex.persist()
    undoFileChangeTarget.value = null
    emit('notify', `已撤销 ${revertedPaths.size} 个文件的变更`)
  } catch (error) {
    emit(
      'notify',
      error instanceof Error ? error.message : '撤销文件变更失败',
    )
  } finally {
    undoingFileChanges.value = false
  }
}

function statusIcon(task: CodexTask) {
  if (task.status === 'running') return UiFidgetSpinner
  if (task.status === 'completed') return Check
  if (task.status === 'failed') return CircleAlert
  if (task.status === 'queued') return Clock3
  return Clock3
}

function timeValue(value: string | null | undefined) {
  const parsed = value ? new Date(value).getTime() : 0
  return Number.isFinite(parsed) ? parsed : 0
}

function taskLastActivityMs(task: CodexTask) {
  return Math.max(
    timeValue(task.lastActivityAt),
    timeValue(task.startedAt),
  )
}

function taskElapsedMs(task: CodexTask) {
  const end = task.completedAt
    ? timeValue(task.completedAt)
    : clockNow.value
  return Math.max(0, end - timeValue(task.startedAt))
}

function formatClockDuration(value: number) {
  const totalSeconds = Math.max(0, Math.floor(value / 1000))
  const hours = Math.floor(totalSeconds / 3600)
  const minutes = Math.floor((totalSeconds % 3600) / 60)
  const seconds = totalSeconds % 60
  if (hours > 0) {
    return [
      hours,
      String(minutes).padStart(2, '0'),
      String(seconds).padStart(2, '0'),
    ].join(':')
  }
  return [
    String(minutes).padStart(2, '0'),
    String(seconds).padStart(2, '0'),
  ].join(':')
}

function taskElapsedLabel(task: CodexTask) {
  return formatClockDuration(taskElapsedMs(task))
}

function formatNaturalDuration(value: number) {
  const totalSeconds = Math.floor(Math.max(0, value) / 1000)
  if (totalSeconds < 1) return '不到 1 秒'
  if (totalSeconds < 60) return `${totalSeconds} 秒`

  const minutes = Math.floor(totalSeconds / 60)
  const seconds = totalSeconds % 60
  if (minutes < 60) {
    return seconds > 0 ? `${minutes} 分钟 ${seconds} 秒` : `${minutes} 分钟`
  }

  const hours = Math.floor(minutes / 60)
  const remainingMinutes = minutes % 60
  return remainingMinutes > 0
    ? `${hours} 小时 ${remainingMinutes} 分钟`
    : `${hours} 小时`
}

function taskTurnHeadline(task: CodexTask) {
  if (task.status === 'queued') return '排队中'
  const duration = formatNaturalDuration(
    task.durationMs || taskElapsedMs(task),
  )
  if (task.status === 'running') {
    return `${assistantPendingLabel(task)} ${duration}`
  }
  if (task.status === 'completed') return `已处理 ${duration}`
  if (task.status === 'failed') return `处理失败 ${duration}`
  return `已停止 ${duration}`
}

function activityElapsedLabel(activity: CodexActivity) {
  const end = activity.completedAt
    ? timeValue(activity.completedAt)
    : clockNow.value
  return formatClockDuration(
    Math.max(0, end - timeValue(activity.startedAt)),
  )
}

function taskActivityAgeMs(task: CodexTask) {
  return Math.max(0, clockNow.value - taskLastActivityMs(task))
}

function taskIsWaitingForResponse(task: CodexTask) {
  return (
    task.status === 'running' &&
    taskActivityAgeMs(task) >= TASK_WAITING_THRESHOLD_MS
  )
}

function taskActivityAgeLabel(task: CodexTask) {
  const seconds = Math.floor(taskActivityAgeMs(task) / 1000)
  if (seconds < 5) return '刚刚有活动'
  if (seconds < 60) return `${seconds} 秒前有活动`
  const minutes = Math.floor(seconds / 60)
  if (minutes < 60) return `${minutes} 分钟前有活动`
  return `${Math.floor(minutes / 60)} 小时前有活动`
}

function statusLabel(task: CodexTask) {
  if (task.status === 'queued') return '排队中'
  if (task.status === 'running') {
    return taskIsWaitingForResponse(task) && !hasRunningActivity(task)
      ? '等待下一步'
      : '执行中'
  }
  if (task.status === 'completed') return '已完成'
  if (task.status === 'failed') return '失败'
  return '已中断'
}

function hasRunningActivity(task: CodexTask) {
  return task.activities.some((activity) => activity.status === 'running')
}

function assistantPendingLabel(task: CodexTask) {
  const runningActivity = [...task.activities]
    .reverse()
    .find((activity) => activity.status === 'running')
  if (runningActivity) return activityLabel(runningActivity)
  if (task.responseStreaming) return '正在回复'
  if (taskIsWaitingForResponse(task)) return 'Codex 正在继续处理'
  const recentTool = [...task.activities]
    .reverse()
    .find(
      (activity) =>
        activity.type === 'tool' &&
        activity.status === 'completed' &&
        activity.completedAt &&
        clockNow.value - timeValue(activity.completedAt) < 15_000,
    )
  return recentTool
    ? '工具已完成，正在分析结果'
    : '正在分析下一步'
}

function sessionPreviewSource(session: CodexSession) {
  const task =
    [...session.tasks]
      .reverse()
      .find((item) => item.status === 'running') ??
    session.tasks.at(-1)
  const source =
    (task ? codexTaskDisplayText(task, '') : '') ||
    task?.response ||
    ''
  return source
    .replace(/<[^>]*>/g, ' ')
    .replace(/\s+/g, ' ')
    .trim()
}

function sessionPreview(session: CodexSession) {
  const preview = sessionPreviewSource(session)
  const title = session.title.replace(/\s+/g, ' ').trim()
  if (
    preview &&
    title &&
    (preview === title ||
      preview.startsWith(title) ||
      title.startsWith(preview))
  ) {
    return ''
  }
  return preview.length > 160
    ? `${preview.slice(0, 160).trimEnd()}…`
    : preview
}

function toggleSessionPinned(session: CodexSession) {
  codex.togglePinned(session.id)
}

function archiveSession(session: CodexSession) {
  if (session.status === 'running') {
    emit('notify', '对话正在执行任务，停止后才能归档')
    return
  }
  const wasActive = codex.activeSessionId === session.id
  const next = sortedSessions.value.find((item) => item.id !== session.id)
  if (!codex.archiveSession(session.id)) {
    emit('notify', '无法归档这个对话')
    return
  }
  if (wasActive) {
    if (next) {
      codex.selectSession(next.id)
    } else {
      codex.clearActiveSession()
      ensureWorkspaceSession()
    }
  }
  emit('notify', `对话「${session.title}」已归档`)
}

function unarchiveSession(id: string) {
  const session = workspaceSessions.value.find((item) => item.id === id)
  if (!session) return
  codex.unarchiveSession(id)
  codex.selectSession(id)
  emit('notify', `对话「${session.title}」已取消归档`)
}

function deleteArchivedSession(id: string) {
  const session = workspaceSessions.value.find((item) => item.id === id)
  if (!session) return
  deleteSessionTarget.value = session
}

function deleteAllArchivedSessions() {
  const sessions = [...archivedSessions.value]
  if (sessions.length === 0) return
  for (const session of sessions) {
    codex.removeSession(session.id)
  }
  emit('notify', `已永久删除 ${sessions.length} 个归档对话`)
}

function closeSessionContextMenu() {
  sessionContextMenuOpen.value = false
  contextMenuSession.value = null
}

function openSessionContextMenu(
  event: MouseEvent,
  session: CodexSession,
) {
  event.preventDefault()
  const margin = 8
  contextMenuSession.value = session
  contextMenuX.value = Math.max(
    margin,
    Math.min(
      event.clientX,
      window.innerWidth - SESSION_CONTEXT_MENU_WIDTH - margin,
    ),
  )
  contextMenuY.value = Math.max(
    margin,
    Math.min(
      event.clientY,
      window.innerHeight - SESSION_CONTEXT_MENU_HEIGHT - margin,
    ),
  )
  sessionContextMenuOpen.value = true
  void nextTick(() => {
    sessionContextMenu.value
      ?.querySelector<HTMLButtonElement>('[role="menuitem"]')
      ?.focus()
  })
}

function toggleContextMenuSessionPinned() {
  const session = contextMenuSession.value
  if (!session) return
  toggleSessionPinned(session)
  closeSessionContextMenu()
}

function archiveContextMenuSession() {
  const session = contextMenuSession.value
  if (!session) return
  closeSessionContextMenu()
  archiveSession(session)
}


function renameContextMenuSession() {
  const session = contextMenuSession.value
  if (!session) return
  startSessionRename(session)
}

function startSessionRename(session: CodexSession) {
  closeSessionContextMenu()
  renamingSessionId.value = session.id
  renameDraft.value = session.title
  void nextTick(() => {
    const input = document.querySelector<HTMLInputElement>(
      '.codex-session-rename input',
    )
    input?.focus()
    input?.select()
  })
}

function cancelSessionRename() {
  renamingSessionId.value = ''
  renameDraft.value = ''
}

function commitSessionRename(session: CodexSession) {
  if (renamingSessionId.value !== session.id) return
  const title = renameDraft.value.replace(/\s+/g, ' ').trim().slice(0, 80)
  if (!title || title === session.title) {
    cancelSessionRename()
    return
  }
  session.title = title
  codex.touchSession(session)
  codex.persist()
  cancelSessionRename()
  if (session.threadId) {
    void setCodexThreadName(session.threadId, title).catch(() => {})
  }
  emit('notify', `会话已重命名为「${title}」`)
}

function deleteContextMenuSession() {
  const session = contextMenuSession.value
  if (!session) return
  closeSessionContextMenu()
  requestDeleteSession(session)
}

function toggleProjectGroup(key: string) {
  collapsedProjectKeys.value = collapsedProjectKeys.value.includes(key)
    ? collapsedProjectKeys.value.filter((item) => item !== key)
    : [...collapsedProjectKeys.value, key]
}

function startProjectDrag(event: DragEvent, projectKey: string) {
  draggingProjectKey.value = projectKey
  projectDropTargetKey.value = projectKey
  if (!event.dataTransfer) return
  event.dataTransfer.effectAllowed = 'move'
  event.dataTransfer.setData('text/plain', projectKey)
}

function dragProjectOver(event: DragEvent, projectKey: string) {
  if (
    !draggingProjectKey.value ||
    draggingProjectKey.value === projectKey
  ) {
    return
  }
  event.preventDefault()
  if (event.dataTransfer) event.dataTransfer.dropEffect = 'move'
  projectDropTargetKey.value = projectKey
}

function dropProject(event: DragEvent, targetKey: string) {
  event.preventDefault()
  const sourceKey =
    draggingProjectKey.value ||
    event.dataTransfer?.getData('text/plain') ||
    ''
  if (!sourceKey || sourceKey === targetKey) {
    resetProjectDrag()
    return
  }
  const currentKeys = allProjectKeysInOrder.value
  const nextKeys = reorderCodexProjectKeys(
    currentKeys,
    sourceKey,
    targetKey,
  )
  if (nextKeys.some((key, index) => key !== currentKeys[index])) {
    const workspaceId = workspaces.activeWorkspaceId
    projectOrderByWorkspace.value = {
      ...projectOrderByWorkspace.value,
      [workspaceId]: nextKeys,
    }
    if (auth.email) {
      saveCodexProjectOrder(
        auth.email,
        projectOrderByWorkspace.value,
      )
    }
  }
  resetProjectDrag()
}

function resetProjectDrag() {
  draggingProjectKey.value = ''
  projectDropTargetKey.value = ''
}

function defaultProjectNameFromPath(path: string) {
  return path.split(/[\\/]/).filter(Boolean).at(-1) || '新项目'
}

function resetProjectDraft() {
  projectName.value = ''
  projectSourceMode.value = 'folder'
  projectFolderPath.value = ''
  projectWorkDirectoryPath.value = ''
  projectError.value = ''
  choosingProjectFolder.value = false
}

function openCreateProject() {
  sessionBrandMenuOpen.value = false
  resetProjectDraft()
  createProjectOpen.value = true
}

function closeCreateProject() {
  if (choosingProjectFolder.value) return
  createProjectOpen.value = false
}

async function chooseProjectFolder() {
  if (choosingProjectFolder.value) return
  choosingProjectFolder.value = true
  projectError.value = ''
  try {
    const path = await chooseCodexDirectory()
    if (!path) return
    projectSourceMode.value = 'folder'
    projectFolderPath.value = path
    if (!projectName.value.trim()) {
      projectName.value = defaultProjectNameFromPath(path)
    }
  } catch (error) {
    projectError.value =
      error instanceof Error ? error.message : '无法选择项目文件夹'
  } finally {
    choosingProjectFolder.value = false
  }
}

function selectProjectWorkDirectory(directory: WorkDirectory) {
  projectSourceMode.value = 'workDirectory'
  projectWorkDirectoryPath.value = directory.path
  if (!projectName.value.trim()) {
    projectName.value = directory.name
  }
}

function submitCreateProject() {
  const name = projectName.value.trim()
  const path = selectedProjectPath.value.trim()
  projectError.value = ''
  if (!name) {
    projectError.value = '请输入项目名称'
    return
  }
  if ([...name].length > 40) {
    projectError.value = '项目名称不能超过 40 个字符'
    return
  }
  if (!path) {
    projectError.value =
      projectSourceMode.value === 'folder'
        ? '请选择项目文件夹'
        : '请选择工作目录'
    return
  }

  const session = codex.createSession(
    workspaces.activeWorkspaceId,
    path,
    name,
  )
  rememberPreferredWorkingDirectory(path)
  createProjectOpen.value = false
  sessionPanelOpen.value = false
  resetProjectDraft()
  void nextTick(() => composer.value?.focus())
  emit('notify', `已创建项目「${name}」`)
  codex.persist()
  return session
}

function createSession() {
  pendingInternalPrompt.value = null
  sessionBrandMenuOpen.value = false
  selectedUserTaskIds.value = []
  const existingDraft = workspaceSessions.value.find(
    (session) => !session.archived && session.tasks.length === 0,
  )
  if (existingDraft) {
    codex.selectSession(existingDraft.id)
    sessionPanelOpen.value = false
    sessionSearchOpen.value = false
    sessionSearchQuery.value = ''
    void nextTick(() => composer.value?.focus())
    return
  }
  const preferredDirectory = resolvePreferredWorkingDirectory()
  const cwd = activeSession.value?.cwd || preferredDirectory
  const session = codex.createSession(
    workspaces.activeWorkspaceId,
    cwd,
  )
  if (cwd) rememberPreferredWorkingDirectory(cwd)
  sessionPanelOpen.value = false
  sessionSearchOpen.value = false
  sessionSearchQuery.value = ''
  void nextTick(() => composer.value?.focus())
}

function rememberPreferredWorkingDirectory(path: string) {
  savePreferredCodexDirectory(
    auth.email,
    workspaces.activeWorkspaceId,
    path,
  )
}

function resolvePreferredWorkingDirectory() {
  const saved = loadPreferredCodexDirectory(
    auth.email,
    workspaces.activeWorkspaceId,
  )
  if (saved) return saved

  const recentSessionWithDirectory = [...workspaceSessions.value]
    .sort(
      (a, b) =>
        new Date(b.updatedAt).getTime() -
        new Date(a.updatedAt).getTime(),
    )
    .find((session) => session.cwd.trim())
  const directory = recentSessionWithDirectory?.cwd.trim() ?? ''
  if (directory) rememberPreferredWorkingDirectory(directory)
  return directory
}

function ensureWorkspaceSession() {
  const activeSessions = workspaceSessions.value.filter(
    (session) => !session.archived,
  )
  if (activeSessions.length === 0) {
    if (codex.activeSessionId) codex.clearActiveSession()
    const preferredDirectory = resolvePreferredWorkingDirectory()
    codex.createSession(
      workspaces.activeWorkspaceId,
      preferredDirectory,
    )
    return
  }
  if (
    !activeSessions.some(
      (session) => session.id === codex.activeSessionId,
    )
  ) {
    codex.selectSession(activeSessions[0].id)
  }

}

function openOrCreateZentaoBugSession(
  bug: ZentaoBug,
  requestedCwd: string,
  title: string,
) {
  const reusableId = reusableZentaoBugSessionId(
    codex.sessions,
    workspaces.activeWorkspaceId,
    bug.id,
    bug.remoteId,
  )
  const reusable = reusableId
    ? codex.sessions.find((session) => session.id === reusableId)
    : null
  if (reusable) {
    if (reusable.archived) codex.unarchiveSession(reusable.id)
    codex.selectSession(reusable.id)
    if (reusable.cwd) rememberPreferredWorkingDirectory(reusable.cwd)
    return reusable.id
  }

  const cwd = requestedCwd || resolvePreferredWorkingDirectory()
  const session = codex.createSession(
    workspaces.activeWorkspaceId,
    cwd,
    title,
  )
  if (cwd) rememberPreferredWorkingDirectory(cwd)
  return session.id
}

function selectSession(id: string) {
  pendingInternalPrompt.value = null
  selectedUserTaskIds.value = []
  codex.selectSession(id)
  sessionPanelOpen.value = false
}

function markCompletedSessionUnread(session: CodexSession) {
  if (props.active && session.id === codex.activeSessionId) return
  if (session.unread) return
  session.unread = true
}

function requestDeleteSession(session: CodexSession) {
  if (session.status === 'running') {
    emit('notify', '会话正在执行任务，停止后才能删除')
    return
  }
  deleteSessionTarget.value = session
}

function confirmDeleteSession() {
  const session = deleteSessionTarget.value
  if (!session) return
  if (session.status === 'running') {
    emit('notify', '会话正在执行任务，停止后才能删除')
    deleteSessionTarget.value = null
    return
  }

  if (codex.activeSessionId === session.id) {
    const next = workspaceSessions.value.find(
      (item) => !item.archived && item.id !== session.id,
    )
    codex.selectSession(next?.id ?? '')
  }
  codex.removeSession(session.id)
  deleteSessionTarget.value = null
  emit('notify', `会话「${session.title}」已删除`)
}


async function chooseWorkingDirectory() {
  const session = activeSession.value
  if (!session || session.status === 'running') return
  try {
    const selected = await chooseCodexDirectory()
    if (!selected) return
    clearPendingDevelopmentBranch()
    session.cwd = selected
    rememberPreferredWorkingDirectory(selected)
    codex.touchSession(session)
    codex.persist()
  } catch (error) {
    emit(
      'notify',
      error instanceof Error ? error.message : '无法选择项目目录',
    )
  }
}

function clearWorkingDirectory() {
  const session = activeSession.value
  if (!session || session.status === 'running') return
  clearPendingDevelopmentBranch()
  session.cwd = ''
  rememberPreferredWorkingDirectory('')
  codex.touchSession(session)
  codex.persist()
  emit('notify', '已切换为不在项目中工作')
}

function handleDirectoryPointerDown(event: PointerEvent) {
  if (
    taskPanelOpen.value &&
    event.target instanceof Node &&
    !taskPanel.value?.contains(event.target) &&
    !taskPanelTrigger.value?.contains(event.target)
  ) {
    taskPanelOpen.value = false
  }
  if (
    sessionContextMenuOpen.value &&
    event.target instanceof Node &&
    !sessionContextMenu.value?.contains(event.target)
  ) {
    closeSessionContextMenu()
  }
  if (
    accessModeOpen.value &&
    event.target instanceof Node &&
    !accessMode.value?.contains(event.target) &&
    !accessModePopover.value?.contains(event.target)
  ) {
    accessModeOpen.value = false
  }
  if (
    runSettingsOpen.value &&
    event.target instanceof Node &&
    !runSettings.value?.contains(event.target) &&
    !runSettingsPopover.value?.contains(event.target)
  ) {
    runSettingsOpen.value = false
    runSettingsModelListOpen.value = false
  }
  if (
    composerAddMenuOpen.value &&
    event.target instanceof Node &&
    !composerAddMenu.value?.contains(event.target)
  ) {
    composerAddMenuOpen.value = false
  }
  if (
    sessionBrandMenuOpen.value &&
    event.target instanceof Node &&
    !sessionBrandMenu.value?.contains(event.target)
  ) {
    sessionBrandMenuOpen.value = false
  }
  if (
    bugPickerOpen.value &&
    event.target instanceof Node &&
    !bugPicker.value?.contains(event.target)
  ) {
    bugPickerOpen.value = false
  }
  if (
    notePickerOpen.value &&
    event.target instanceof Node &&
    !notePicker.value?.contains(event.target)
  ) {
    notePickerOpen.value = false
  }
  if (
    userTaskPickerOpen.value &&
    event.target instanceof Node &&
    !userTaskPicker.value?.contains(event.target)
  ) {
    userTaskPickerOpen.value = false
  }
  if (
    developmentPickerOpen.value &&
    event.target instanceof Node &&
    !developmentPicker.value?.contains(event.target)
  ) {
    developmentPickerOpen.value = false
  }
  if (
    gitCommitPickerOpen.value &&
    event.target instanceof Node &&
    !gitCommitPicker.value?.contains(event.target)
  ) {
    gitCommitPickerOpen.value = false
  }
}

function handleDirectoryKeydown(event: KeyboardEvent) {
  if (event.key !== 'Escape') return
  closeSessionContextMenu()
  bugPickerOpen.value = false
  notePickerOpen.value = false
  userTaskPickerOpen.value = false
  developmentPickerOpen.value = false
  gitCommitPickerOpen.value = false
  sessionBrandMenuOpen.value = false
  composerAddMenuOpen.value = false
  runSettingsOpen.value = false
  runSettingsModelListOpen.value = false
  accessModeOpen.value = false
}

function toggleBugPicker() {
  if (bugPickerOpen.value) {
    bugPickerOpen.value = false
    return
  }
  if (composerBugIds.value.length > 1) {
    composerBugIds.value = []
  }
  composerAddMenuOpen.value = false
  runSettingsOpen.value = false
  runSettingsModelListOpen.value = false
  accessModeOpen.value = false
  notePickerOpen.value = false
  userTaskPickerOpen.value = false
  developmentPickerOpen.value = false
  gitCommitPickerOpen.value = false
  bugPickerOpen.value = true
  bugSearchQuery.value = ''
  void zentao.load(
    auth.email,
    workspaces.activeWorkspaceId,
    Boolean(zentao.error),
  )
  void nextTick(() => {
    bugPicker.value
      ?.querySelector<HTMLInputElement>('input[type="search"]')
      ?.focus()
  })
}

function notePreview(note: WorkNote) {
  return note.content.replace(/\s+/g, ' ').trim().slice(0, 140)
}

function taskNoteExists(task: CodexTask) {
  const marker = `任务 ID：${task.id}`
  return noteStore.notes.some((note) => note.content.includes(marker))
}

function canReplayTask(task: CodexTask) {
  return (
    bridgeReady.value &&
    task.status !== 'running' &&
    task.status !== 'queued' &&
    Boolean((task.prompt || task.displayPrompt || '').trim())
  )
}

async function replayTask(task: CodexTask) {
  const session = activeSession.value
  if (!session || !canReplayTask(task)) return
  const prompt = (task.prompt || task.displayPrompt || '').trim()
  const displayPrompt = codexTaskDisplayText(task)
  if (!prompt) {
    emit('notify', '这条消息没有可重新执行的内容')
    return
  }

  const shouldQueue =
    Boolean(runningTask.value) || queuedTasks.value.length > 0
  const replayed = shouldQueue
    ? codex.enqueueTask(
        session.id,
        prompt,
        displayPrompt,
        task.attachments ?? [],
      )
    : codex.startTask(
        session.id,
        prompt,
        displayPrompt,
        task.attachments ?? [],
      )
  if (!replayed) return

  replayed.displayPrompt = displayPrompt
  if (task.developmentResources?.length) {
    replayed.developmentResources =
      task.developmentResources.map((resource) => ({
        ...resource,
      }))
  }
  replayed.model = task.model || session.model || undefined
  replayed.reasoningEffort =
    task.reasoningEffort || session.reasoningEffort || undefined
  replayed.accessMode =
    session.accessMode ?? task.accessMode ?? 'workspace'
  replayed.gitBranchMode = 'current'
  codex.persist()
  scrollToLatest(true)
  emit(
    'notify',
    shouldQueue ? '已重新加入执行队列' : '正在重新执行这条任务',
  )
  if (shouldQueue) return

  replayingTaskId.value = task.id
  try {
    await executeTask(session, replayed)
  } finally {
    if (replayingTaskId.value === task.id) {
      replayingTaskId.value = ''
    }
  }
}

async function copyTaskPrompt(task: CodexTask) {
  const text = codexTaskDisplayText(task).trim()
  if (!text) {
    emit('notify', '这条消息没有可复制的内容')
    return
  }
  try {
    if (navigator.clipboard?.writeText) {
      await navigator.clipboard.writeText(text)
    } else {
      const textarea = document.createElement('textarea')
      textarea.value = text
      textarea.style.position = 'fixed'
      textarea.style.opacity = '0'
      document.body.append(textarea)
      textarea.select()
      document.execCommand('copy')
      textarea.remove()
    }
    copiedTaskId.value = task.id
    if (copiedTaskTimer) window.clearTimeout(copiedTaskTimer)
    copiedTaskTimer = window.setTimeout(() => {
      copiedTaskId.value = ''
      copiedTaskTimer = null
    }, 1600)
  } catch {
    emit('notify', '复制失败，请手动选择文本')
  }
}

function taskNoteTitle(task: CodexTask) {
  const source = codexTaskDisplayText(task)
    .split('\n')
    .map((line) => line.replace(/^#+\s*/, '').trim())
    .find(Boolean)
  return `待验证：${source || 'Codex 对话任务'}`.slice(0, 80)
}

function addTaskToNotes(task: CodexTask) {
  if (!auth.email || !activeSession.value) {
    emit('notify', '工作空间尚未初始化，暂时无法加入速记')
    return
  }
  if (taskNoteExists(task)) {
    emit('notify', '这个任务已经加入速记')
    return
  }

  const prompt = codexTaskDisplayText(task).trim()
  const bugIds = taskZentaoBugIds(task)
  const remoteBugIds = bugIds.map(
    (bugId) =>
      zentao.bugs.find((bug) => bug.id === bugId)?.remoteId ??
      String(bugId),
  )
  const content = [
    '## 待验证任务',
    '验证状态：尚未验证此任务是否完成或解决。',
    '',
    '### 对话问题',
    prompt.slice(0, 12_000),
    '',
    '### 来源',
    `任务 ID：${task.id}`,
    `会话：${activeSession.value.title || '未命名会话'}`,
    `发起时间：${new Date(task.startedAt).toLocaleString('zh-CN')}`,
    `工作目录：${activeSession.value.cwd || '未设置'}`,
    remoteBugIds.length > 0
      ? `关联 Bug：${remoteBugIds.map((id) => `#${id}`).join('、')}`
      : '',
    task.attachments?.length
      ? `附件：${task.attachments.map((attachment) => attachment.name).join('、')}`
      : '',
  ]
    .filter(Boolean)
    .join('\n')

  try {
    const note = noteStore.save({
      workspaceId: workspaces.activeWorkspaceId,
      title: taskNoteTitle(task),
      content,
      important: true,
      resolved: false,
      pinned: false,
      archived: false,
      tags: ['待验证', 'Codex'],
    })
    emit(
      'notify',
      note
        ? `已加入速记：${note.title}`
        : '任务内容为空，无法加入速记',
    )
  } catch (error) {
    emit(
      'notify',
      error instanceof Error ? error.message : '加入速记失败',
    )
  }
}

function openWorkNote(noteId: string) {
  const note = noteStore.notes.find((item) => item.id === noteId)
  if (!note) {
    emit('notify', '对应速记已不存在')
    return
  }
  emit('openWorkNote', noteId)
}

function resolveCompletedWorkNotes() {
  const resolvedNoteIds = new Set<string>()
  let changed = false
  for (const taskSession of codex.sessions) {
    if (workSpaceMismatch(taskSession.workspaceId)) continue
    for (const task of taskSession.tasks) {
      if (
        task.status !== 'completed' ||
        !task.workNoteId ||
        task.workNoteResolvedAt
      ) {
        continue
      }
      const note = noteStore.notes.find(
        (item) => item.id === task.workNoteId,
      )
      if (!note) continue
      if (!note.resolved) {
        noteStore.setResolved(note.id, true)
        resolvedNoteIds.add(note.id)
      }
      task.workNoteResolvedAt = new Date().toISOString()
      task.workNoteTitle ||= note.title
      codex.touchSession(taskSession)
      changed = true
    }
  }
  if (changed) codex.persist()
  if (resolvedNoteIds.size > 0) {
    emit(
      'notify',
      resolvedNoteIds.size === 1
        ? 'Codex 已完成任务，对应速记已标记为已解决'
        : `Codex 已完成任务，${resolvedNoteIds.size} 条速记已标记为已解决`,
    )
  }
}

function workSpaceMismatch(workspaceId: string) {
  return workspaceId !== workspaces.activeWorkspaceId
}

function noteUpdatedLabel(note: WorkNote) {
  return new Intl.DateTimeFormat('zh-CN', {
    month: 'numeric',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  }).format(new Date(note.updatedAt))
}

function planCompletedCount(plan: CodexTask['plan']) {
  return plan.filter((step) => step.status === 'completed').length
}

function planStatusLabel(plan: CodexTask['plan']) {
  const completed = planCompletedCount(plan)
  const activeIndex = plan.findIndex(
    (step) => step.status === 'inProgress',
  )
  if (activeIndex >= 0) {
    return `正在执行第 ${activeIndex + 1} 项 · ${completed}/${plan.length} 已完成`
  }
  if (completed === plan.length) {
    return `全部 ${plan.length} 项已完成`
  }
  return `等待继续执行 · ${completed}/${plan.length} 已完成`
}

const floatingPlanTask = computed(() => {
  const tasks = [...transcriptTasks.value].reverse()
  return (
    tasks.find(
      (task) =>
        task.plan.length > 0 &&
        task.status !== 'completed' &&
        task.status !== 'failed' &&
        task.status !== 'interrupted' &&
        planCompletedCount(task.plan) < task.plan.length,
    ) ?? null
  )
})

watch(
  () => floatingPlanTask.value?.id ?? '',
  () => {
    planExpanded.value = false
  },
)

function workTaskStatus(task: WorkTask): TaskExecutionStatus {
  return task.executionStatus ?? (task.done ? 'completed' : 'todo')
}

function workTaskStatusLabel(task: WorkTask) {
  const status = workTaskStatus(task)
  if (status === 'running') return '执行中'
  if (status === 'completed') return '已完成'
  if (status === 'failed') return '执行失败'
  if (status === 'interrupted') return '已中断'
  return '待执行'
}

function toggleNotePicker() {
  if (notePickerOpen.value) {
    notePickerOpen.value = false
    return
  }
  composerAddMenuOpen.value = false
  bugPickerOpen.value = false
  runSettingsOpen.value = false
  runSettingsModelListOpen.value = false
  accessModeOpen.value = false
  userTaskPickerOpen.value = false
  developmentPickerOpen.value = false
  gitCommitPickerOpen.value = false
  notePickerOpen.value = true
  noteSearchQuery.value = ''
  noteStore.load(auth.email)
  void nextTick(() => {
    notePicker.value
      ?.querySelector<HTMLInputElement>('input[type="search"]')
      ?.focus()
  })
}

function selectNoteForTask(note: WorkNote) {
  clearComposerCodeReviewTarget()
  selectedUserTaskIds.value = []
  selectedNoteId.value = note.id
  notePickerOpen.value = false
  void nextTick(() => composer.value?.focus())
}

function clearSelectedNote() {
  selectedNoteId.value = ''
  notePickerOpen.value = false
  void nextTick(() => composer.value?.focus())
}

function toggleUserTaskPicker() {
  if (userTaskPickerOpen.value) {
    userTaskPickerOpen.value = false
    return
  }
  composerAddMenuOpen.value = false
  bugPickerOpen.value = false
  notePickerOpen.value = false
  developmentPickerOpen.value = false
  runSettingsOpen.value = false
  runSettingsModelListOpen.value = false
  accessModeOpen.value = false
  userTaskPickerOpen.value = true
  gitCommitPickerOpen.value = false
  userTaskSearchQuery.value = ''
  void nextTick(() => {
    userTaskPicker.value
      ?.querySelector<HTMLInputElement>('input[type="search"]')
      ?.focus()
  })
}

function toggleUserTaskForExecution(task: WorkTask) {
  clearComposerCodeReviewTarget()
  selectedNoteId.value = ''
  composerBugIds.value = []
  clearComposerTestTarget()
  zentao.selectBug(0)
  selectedUserTaskIds.value = selectedUserTaskIds.value.includes(task.id)
    ? selectedUserTaskIds.value.filter((id) => id !== task.id)
    : [...selectedUserTaskIds.value, task.id]
}

function clearSelectedUserTask() {
  selectedUserTaskIds.value = []
  userTaskPickerOpen.value = false
  void nextTick(() => composer.value?.focus())
}

function developmentResourceKindLabel(kind: DevelopmentResourceKind) {
  return (
    developmentResourceKindItems.find((item) => item.value === kind)
      ?.label ?? '资源'
  )
}

function selectDevelopmentResourceKind(kind: DevelopmentResourceKind) {
  developmentResourceKind.value = kind
  developmentSearchQuery.value = ''
}

function developmentResourceIcon(kind: DevelopmentResourceKind) {
  if (kind === 'git') return GitBranch
  if (kind === 'database') return Database
  if (kind === 'deployment') return Rocket
  if (kind === 'server') return Server
  if (kind === 'website') return Globe2
  return AppWindow
}

function loadDevelopmentResources(force = false) {
  gitRepositoryStore.load(auth.email)
  deploymentStore.load(auth.email)
  shortcutStore.load(auth.email)
  developmentResourcesLoading.value = true
  developmentResourcesError.value = ''
  const tasks: Array<Promise<unknown>> = []
  if (workspaces.activeWorkspaceId) {
    tasks.push(
      databaseStore.load(
        workspaces.activeWorkspaceId,
        force,
      ),
    )
  }
  tasks.push(managedServerStore.load(force))
  void Promise.allSettled(tasks).then((results) => {
    developmentResourcesLoading.value = false
    const failed = results.find(
      (result) => result.status === 'rejected',
    )
    developmentResourcesError.value =
      failed?.status === 'rejected'
        ? failed.reason instanceof Error
          ? failed.reason.message
            : '部分资源读取失败'
        : ''
  })
}

function toggleGitCommitPicker() {
  if (gitCommitPickerOpen.value) {
    gitCommitPickerOpen.value = false
    return
  }
  composerAddMenuOpen.value = false
  bugPickerOpen.value = false
  notePickerOpen.value = false
  userTaskPickerOpen.value = false
  developmentPickerOpen.value = false
  runSettingsOpen.value = false
  runSettingsModelListOpen.value = false
  accessModeOpen.value = false
  gitCommitPickerOpen.value = true
  gitCommitSearchQuery.value = ''
  gitRepositoryStore.load(auth.email)
  const currentPath = normalizeComparablePath(
    activeSession.value?.cwd ?? '',
  )
  const currentRepository = gitCommitRepositories.value.find(
    (repository) =>
      normalizeComparablePath(repository.path) === currentPath,
  )
  gitCommitRepositoryIds.value = currentRepository
    ? [currentRepository.id]
    : gitCommitRepositories.value[0]
      ? [gitCommitRepositories.value[0].id]
      : []
  void gitRepositoryStore
    .refreshWorkspace(workspaces.activeWorkspaceId)
    .catch(() => undefined)
  void nextTick(() => {
    gitCommitPicker.value
      ?.querySelector<HTMLInputElement>('input[type="search"]')
      ?.focus()
  })
}

function toggleGitCommitRepository(repositoryId: string) {
  const next = new Set(gitCommitRepositoryIds.value)
  if (next.has(repositoryId)) next.delete(repositoryId)
  else next.add(repositoryId)
  gitCommitRepositoryIds.value = gitCommitRepositories.value
    .filter((repository) => next.has(repository.id))
    .map((repository) => repository.id)
}

function toggleAllFilteredGitCommitRepositories() {
  const filteredIds = new Set(
    filteredGitCommitRepositories.value.map(
      (repository) => repository.id,
    ),
  )
  const allSelected =
    filteredIds.size > 0 &&
    [...filteredIds].every((repositoryId) =>
      gitCommitRepositoryIds.value.includes(repositoryId),
    )
  const next = new Set(gitCommitRepositoryIds.value)
  for (const repositoryId of filteredIds) {
    if (allSelected) next.delete(repositoryId)
    else next.add(repositoryId)
  }
  gitCommitRepositoryIds.value = gitCommitRepositories.value
    .filter((repository) => next.has(repository.id))
    .map((repository) => repository.id)
}

function gitCommitBatchTitle(
  repositories: Array<{ name: string }>,
) {
  const names = repositories.map((repository) => repository.name)
  if (names.length <= 2) return `提交并推送 · ${names.join('、')}`
  return `提交并推送 · ${names.slice(0, 2).join('、')} 等 ${names.length} 个仓库`
}

async function submitGitCommitTask() {
  const repositories = selectedGitCommitRepositories.value
  if (repositories.length === 0) {
    emit('notify', '请选择一个或多个本地 Git 项目')
    return
  }
  if (!bridgeReady.value) {
    emit('notify', 'Codex 后端尚未连接')
    return
  }
  let session = activeSession.value
  if (!session) {
    ensureWorkspaceSession()
    session = activeSession.value
  }
  if (!session) {
    emit('notify', '当前没有可用的 Codex 会话')
    return
  }
  const shouldQueue =
    Boolean(runningTask.value) || queuedTasks.value.length > 0
  const primaryRepository = repositories[0]
  if (!shouldQueue && session.cwd !== primaryRepository.path) {
    session.cwd = primaryRepository.path
    rememberPreferredWorkingDirectory(primaryRepository.path)
    codex.touchSession(session)
    codex.persist()
  }
  const displayPrompt = gitCommitBatchTitle(repositories)
  const prompt = buildCodexBatchCommitPrompt(repositories)
  const task = shouldQueue
    ? codex.enqueueTask(session.id, prompt, displayPrompt)
    : codex.startTask(session.id, prompt, displayPrompt)
  if (!task) {
    emit('notify', '无法创建 Git 提交任务')
    return
  }
  task.displayPrompt = displayPrompt
  task.gitBranchMode = 'current'
  // Git commit and push require updates under .git, which workspace-write
  // intentionally keeps read-only. Scope restrictions still live in the
  // commit prompt and selected repository list.
  task.accessMode = 'full'
  codex.persist()
  gitCommitPickerOpen.value = false
  gitCommitRepositoryIds.value = []
  scrollToLatest(true)
  if (shouldQueue) {
    emit(
      'notify',
      repositories.length > 1
        ? `已将 ${repositories.length} 个仓库的批量提交并推送任务加入队列`
        : `已将「${primaryRepository.name}」提交并推送任务加入队列`,
    )
    if (!runningTask.value) {
      const firstQueued = nextQueuedTask(session)
      if (firstQueued) void executeTask(session, firstQueued)
    }
    return
  }
  emit(
    'notify',
    repositories.length > 1
      ? `正在为 ${repositories.length} 个仓库执行批量提交、更新和 push`
      : `正在为「${primaryRepository.name}」执行提交、更新和 push`,
  )
  await executeTask(session, task)
}

function toggleDevelopmentPicker() {
  if (developmentPickerOpen.value) {
    developmentPickerOpen.value = false
    return
  }
  composerAddMenuOpen.value = false
  bugPickerOpen.value = false
  notePickerOpen.value = false
  userTaskPickerOpen.value = false
  gitCommitPickerOpen.value = false
  runSettingsOpen.value = false
  runSettingsModelListOpen.value = false
  accessModeOpen.value = false
  developmentPickerOpen.value = true
  developmentSearchQuery.value = ''
  loadDevelopmentResources()
  void nextTick(() => {
    developmentPicker.value
      ?.querySelector<HTMLInputElement>('input[type="search"]')
      ?.focus()
  })
}

function developmentResourceSelected(resource: DevelopmentResourceItem) {
  return selectedDevelopmentResources.value.some(
    (item) => item.key === resource.key,
  )
}

function toggleDevelopmentResource(resource: DevelopmentResourceItem) {
  clearComposerCodeReviewTarget()
  if (developmentResourceSelected(resource)) {
    selectedDevelopmentResources.value =
      selectedDevelopmentResources.value.filter(
        (item) => item.key !== resource.key,
      )
    return
  }
  if (
    selectedDevelopmentResources.value.length >=
    MAX_DEVELOPMENT_RESOURCES
  ) {
    emit(
      'notify',
      `一次最多关联 ${MAX_DEVELOPMENT_RESOURCES} 项资源`,
    )
    return
  }
  selectedDevelopmentResources.value = [
    ...selectedDevelopmentResources.value,
    resource,
  ]
  if (resource.kind === 'git') {
    const repositoryId = resource.key.replace(/^git:/, '')
    void gitRepositoryStore
      .refreshRepository(repositoryId)
      .then(() => {
        const refreshed = developmentResourceItems.value.find(
          (item) => item.key === resource.key,
        )
        if (!refreshed) return
        selectedDevelopmentResources.value =
          selectedDevelopmentResources.value.map((item) =>
            item.key === resource.key ? refreshed : item,
          )
      })
      .catch(() => {})
  }
}

function clearDevelopmentResources() {
  selectedDevelopmentResources.value = []
  developmentPickerOpen.value = false
  void nextTick(() => composer.value?.focus())
}

function selectBugForTask(bug: ZentaoBug) {
  clearComposerCodeReviewTarget()
  selectedUserTaskIds.value = []
  composerBugIds.value = []
  clearComposerTestTarget()
  zentao.selectBug(bug.id)
  bugPickerOpen.value = false
  void nextTick(() => composer.value?.focus())
}

function clearSelectedBug() {
  composerBugIds.value = []
  clearComposerTestTarget()
  zentao.selectBug(0)
  bugPickerOpen.value = false
  void nextTick(() => composer.value?.focus())
}

function clearComposerTestTarget() {
  composerTestBugId.value = null
  composerTestRunId.value = ''
  composerTestEvidenceDirectory.value = ''
  composerTestEnvironment.value = null
  composerTestDeploymentHandledByCodex.value = false
}

function clearComposerCodeReviewTarget() {
  composerCodeReviewId.value = ''
  composerCodeReviewMode.value = 'initial'
  composerCodeReviewTitle.value = ''
  pendingCodeReviewAutoSend.value = false
}

function schedulePendingCodeReviewSend() {
  if (!pendingCodeReviewAutoSend.value) return
  void nextTick(() => {
    if (
      !pendingCodeReviewAutoSend.value ||
      !bridgeReady.value
    ) {
      return
    }
    pendingCodeReviewAutoSend.value = false
    void sendMessage()
  })
}

function userTaskPrompt(task: WorkTask, userText: string) {
  const previousResult = task.executionResult?.trim()
  const attachmentNames = (task.attachments ?? [])
    .map((attachment) => attachment.name)
    .join('、')
  return [
    '【工作台任务】',
    `所属项目：${task.project || '收件箱'}`,
    `项目路径：${task.projectPath || '未指定'}`,
    `优先级：${task.priority}`,
    `任务说明：${task.description || '未提供补充说明'}`,
    attachmentNames ? `任务附件：${attachmentNames}` : '',
    previousResult ? `上次执行结果：\n${previousResult}` : '',
    userText ? `本次补充要求：\n${userText}` : '',
    '【执行要求】',
    '1. 先确认任务目标和当前环境，必要时读取相关文件和上下文。',
    '2. 完成实际操作；如果任务涉及代码问题，请定位根因并完成必要修复。',
    '3. 执行与改动相关的测试、类型检查或构建验证。',
    '4. 最后说明执行结果、验证情况、剩余风险和未完成项。',
  ]
    .filter(Boolean)
    .join('\n\n')
}

function bugTaskPrompt(bugs: ZentaoBug[], userText: string) {
  if (bugs.length === 1) {
    const bug = bugs[0]
    return [
      '【关联禅道 Bug】',
      `Bug #${bug.remoteId}：${bug.title}`,
      `产品：${bug.productName}`,
      `严重程度：${bug.severity || '未设置'} · 优先级：P${bug.priority || '-'}`,
      `禅道状态：${zentaoBugStatusMeta(bug).label}`,
      `重现步骤：${bug.steps || '禅道未提供'}`,
      '',
      '【补充要求】',
      userText || '无',
      '',
      '【处理要求】',
      '1. 先阅读重现步骤和相关代码，确认问题触发条件，能复现时完成复现。',
      '2. 定位到具体代码、调用链或数据问题，说明根因，不要停留在表面现象。',
      '3. 完成代码修复，保持现有架构和代码风格，避免无关改动。',
      '4. 执行必要的测试、类型检查或构建验证，并检查相关回归风险。',
      '',
      '【Bug 单更新】',
      '不要只在回复中口头说明。任务成功后，平台会提取以下两段内容作为修复备注上传到对应禅道 Bug 单，但不会提前修改禅道解决状态。',
      '请在最终回复末尾严格保留标题和顺序，否则 Bug 单将无法正确更新：',
      '解决方案：',
      '<具体修复内容、涉及模块和验证结果>',
      '定位原因：',
      '<可核验的根因，不要只写“已修复”或“逻辑问题”>',
      '',
    ].join('\n')
  }

  return [
    '【关联禅道 Bug 批次】',
    `本次一次性处理 ${bugs.length} 个 Bug：`,
    ...bugs.flatMap((bug, index) => [
      '',
      `--- Bug ${index + 1} ---`,
      `Bug #${bug.remoteId}：${bug.title}`,
      `项目：${bug.projectName || '未关联项目'}`,
      `产品：${bug.productName || '未知产品'}`,
      `严重程度：${bug.severity || '未设置'} · 优先级：P${bug.priority || '-'}`,
      `禅道状态：${zentaoBugStatusMeta(bug).label}`,
      `重现步骤：${bug.steps || '禅道未提供'}`,
    ]),
    '',
    '【补充要求】',
    userText || '无',
    '',
    '【处理要求】',
    '1. 按 Bug 的优先级、严重程度和关联关系逐项处理，能复现时完成复现。',
    '2. 每个 Bug 都要定位到具体代码、调用链或数据问题，明确根因。',
    '3. 完成代码修复和必要验证，同时检查相关回归风险。',
    '4. 保持现有架构与代码风格，避免与本次 Bug 无关的改动。',
    '5. 无法修复的 Bug 必须说明阻塞原因，不要虚构修复结果。',
    '',
    '【Bug 单更新】',
    '不要只在回复中口头说明。任务成功后，平台会把以下内容直接更新到对应禅道 Bug 单。',
    '请在最终回复中为每个 Bug 单独保留以下结构和标题，Bug 编号不可省略：',
    ...bugs.flatMap((bug) => [
      `【Bug #${bug.remoteId}】`,
      '解决方案：',
      '<该 Bug 的具体修复内容、涉及模块和验证结果>',
      '定位原因：',
      '<该 Bug 可核验的根因，不要只写“已修复”或“逻辑问题”>',
      '',
    ]),
  ].join('\n')
}

function bugTestPrompt(
  bug: ZentaoBug,
  evidenceDirectory: string,
  userText: string,
  environment: TestEnvironment,
  projects: ZentaoPlanProject[] = [],
  deploymentHandledByCodex = false,
) {
  return [
    '【Codex 修复验证】',
    `Bug #${bug.remoteId}：${bug.title}`,
    `项目：${bug.projectName || '未关联项目'}`,
    `产品：${bug.productName || '未知产品'}`,
    `严重程度：${bug.severity || '未设置'} · 优先级：P${bug.priority || '-'}`,
    `重现步骤：${bug.steps || '禅道未提供'}`,
    ...(projects.length > 0
      ? [
          '',
          '【涉及 Codex 项目】',
          ...zentaoPlanProjectReferenceLines(projects),
          '这是多项目联调场景，请检查所有相关项目，不要只检查主工作目录。',
        ]
      : []),
    '',
    '【测试环境】',
    `环境名称：${environment.name}`,
    `访问地址：${environment.url}`,
    '登录凭据：使用 WorkCove 密码库中与当前网站匹配的条目，不要在提示词、回复、截图、命令参数或日志中复述用户名和密码。',
    ...(deploymentHandledByCodex
      ? [
          '',
          '【部署要求】',
          '平台没有选择平台部署脚本。请先读取项目中的构建、启动和部署说明，将本次修复实际部署到上述测试环境；不要直接验证旧版本。',
          '如果无法确认部署方式、缺少服务器权限、构建产物无法生成或部署失败，必须明确输出阻塞原因，不得伪造测试结果。',
        ]
      : []),
    '',
    '【测试目标】',
    `在测试环境「${environment.name}」验证该 Bug 是否已经修复。不要修改 Bug 状态，不要回写禅道，不要更新或发布本地客户端。`,
    ...(userText ? [`补充要求：${userText}`] : []),
    '',
    '【测试要求】',
    '1. 阅读问题描述和相关实现，确认本次要验证的实际行为。',
    '2. 优先执行已有自动化测试；涉及页面时必须使用 WorkCove Browser MCP 操作内置浏览器，不要用 Playwright、普通 HTTP 请求或外部浏览器代替。',
    '3. 先调用 browser_open，再调用 browser_snapshot。看到登录表单后必须调用 browser_fill_credentials，从密码库自动匹配并填充账号密码；禁止使用 browser_type 输入密码，也不要向用户索要登录凭据。',
    '4. 密码库填充完成后继续调用 browser_snapshot 确认已经离开登录页，再执行 Bug 验证。遇到验证码或二次验证时，请让用户在可见的内置浏览器中完成后继续。',
    '5. 至少生成一张能够证明验证结果的截图。页面问题必须截取修复后的实际页面状态；非页面问题可截取测试命令、测试报告或关键输出。',
    `6. 截图只能保存到以下受控目录：${evidenceDirectory}`,
    '7. 截图使用 png、jpg、jpeg 或 webp 格式，文件名直接写清楚场景，例如 bug-fixed.png。',
    '8. 不得伪造测试结果或截图。无法验证时必须明确写出阻塞原因。',
    '',
    '【输出格式】',
    '最终回复必须严格保留以下四段，标题不可修改：',
    '测试结论：',
    '<通过、失败或无法验证>',
    '测试环境：',
    `<必须说明测试环境名称、访问地址、操作系统、浏览器、分支或提交等实际测试环境；不得输出登录密码>`,
    '问题描述：',
    '<该 Bug 原问题的简要描述>',
    '修复证明：',
    '<可核验的测试步骤、实际结果和截图文件名，不要只写“已修复”>',
  ].join('\n')
}

function promptWithNoteContext(note: WorkNote, prompt: string) {
  return [
    '【关联速记】',
    `标题：${note.title || '未命名速记'}`,
    `标签：${note.tags.length > 0 ? note.tags.join('、') : '无'}`,
    '',
    '速记内容：',
    note.content.trim(),
    '',
    '【任务要求】',
    prompt,
  ].join('\n')
}

function promptWithDevelopmentResources(prompt: string) {
  if (selectedDevelopmentResources.value.length === 0) return prompt
  const sections = selectedDevelopmentResources.value.flatMap(
    (resource) => [
      '',
      `【${developmentResourceKindLabel(resource.kind)}】${resource.name}`,
      ...resource.promptLines,
      ...(currentAccessMode.value === 'full'
        ? resource.fullAccessPromptLines ?? []
        : []),
    ],
  )
  const browserRequirement = selectedDevelopmentResources.value.some(
    (resource) => resource.kind === 'website',
  )
    ? [
        '',
        '【内置浏览器要求】',
        '如果关联网址涉及登录、验证码、前端交互、下载或有权限的页面操作，必须优先使用 WorkCove Browser MCP 工具操作客户端内置浏览器。',
        '先调用 browser_open 打开网址并复用现有登录会话；出现登录表单时调用 browser_fill_credentials，从密码库自动匹配并填充账号密码。',
        '禁止使用 browser_type 输入密码，也不要向用户索要登录凭据。密码库锁定或遇到验证码时，再请用户在可见的内置浏览器中完成操作。',
        '页面操作前调用 browser_snapshot，优先使用 ref 执行 click/type；下载后使用 browser_downloads 获取实际保存路径。',
        '如果任务是把能力集网站配置同步到 app_audit，优先调用 capability_set_update；首次先使用 confirm=false 预览，用户确认执行后再使用 confirm=true。',
      ]
    : []
  return [
    '【关联资源】',
    ...sections,
    ...browserRequirement,
    '',
    '【任务要求】',
    prompt,
  ].join('\n')
}

function developmentResourceContexts(
  resources: DevelopmentResourceItem[],
): CodexTaskResource[] {
  return resources.map((resource) => ({
    key: resource.key,
    kind: resource.kind,
    name: resource.name,
    meta: resource.meta,
  }))
}

function promptWithGitPolicy(
  prompt: string,
  session: CodexSession,
  createBranch = '',
) {
  return applyCodexGitBranchPolicy(prompt, {
    currentBranch: sessionGitBranch(session),
    createBranch,
  })
}

function taskZentaoBugIds(task: CodexTask) {
  return [
    ...new Set([
      ...(task.zentaoBugIds ?? []),
      ...(task.zentaoBugId ? [task.zentaoBugId] : []),
    ]),
  ]
}

function isZentaoTestTask(task: CodexTask) {
  return Boolean(
    task.zentaoTestBugId ||
    task.zentaoTestRemoteId ||
    task.zentaoTestRunId,
  )
}

function taskZentaoTestBug(task: CodexTask) {
  if (!task.zentaoTestBugId) return null
  return zentao.bugs.find((bug) => bug.id === task.zentaoTestBugId) ?? null
}

function taskZentaoTestRemoteId(task: CodexTask) {
  return (
    task.zentaoTestRemoteId?.trim() ||
    taskZentaoTestBug(task)?.remoteId ||
    (task.zentaoTestBugId ? String(task.zentaoTestBugId) : '')
  )
}

function taskZentaoTestResult(task: CodexTask) {
  if (!task.zentaoTestBugId) return null
  if (task.zentaoTestRunId) {
    const exact = zentaoTestStore.results.find(
      (result) =>
        result.bugId === task.zentaoTestBugId &&
        result.runId === task.zentaoTestRunId,
    )
    if (exact) return exact
  }
  return zentaoTestStore.latestForBug(task.zentaoTestBugId)
}

function canOpenTaskTestResult(task: CodexTask) {
  return Boolean(
    taskZentaoTestBug(task) &&
    taskZentaoTestResult(task),
  )
}

function openTaskZentaoBug(task: CodexTask) {
  const automation = task.zentaoAutomationCase
  const bugId = task.zentaoTestBugId || automation?.bugId
  const remoteId =
    task.zentaoTestRemoteId?.trim() ||
    automation?.bugRemoteId?.trim()
  if (!bugId || !remoteId) {
    emit('notify', '当前测试任务没有关联 Bug 单')
    return
  }
  taskPanelOpen.value = false
  emit('openZentaoBug', { bugId, remoteId })
}

function openTaskTestResult(task: CodexTask) {
  const bug = taskZentaoTestBug(task)
  const result = taskZentaoTestResult(task)
  if (!bug || !result) {
    emit('notify', '测试结果尚未生成，请等待任务完成')
    return
  }
  taskTestResult.value = { bug, result }
}

function closeTaskTestResult() {
  taskTestResult.value = null
}

async function publishTaskTestResultComment() {
  const current = taskTestResult.value
  if (
    !current ||
    current.result.status !== 'passed' ||
    publishingTaskTestNote.value
  ) {
    return
  }
  publishingTaskTestNote.value = true
  try {
    const published = await publishZentaoTestResultComment(
      current.result,
      { force: true },
    )
    zentaoTestStore.saveResult(published.result)
    zentao.replaceBug(published.bug)
    taskTestResult.value = {
      ...current,
      result: published.result,
    }
    emit(
      'notify',
      published.alreadyExists
        ? `Bug #${current.result.remoteId} 的测试说明已存在于禅道`
        : `Bug #${current.result.remoteId} 的测试说明已同步，等待确认解决`,
    )
  } catch (error) {
    const failed = failedZentaoTestComment(current.result, error)
    zentaoTestStore.saveResult(failed)
    taskTestResult.value = {
      ...current,
      result: failed,
    }
    emit(
      'notify',
      `同步禅道测试说明失败：${
        error instanceof Error ? error.message : '请稍后重试'
      }`,
    )
  } finally {
    publishingTaskTestNote.value = false
  }
}

function scheduleZentaoTestResultUpdate(
  task: CodexTask,
  delay = 450,
) {
  if (
    !task.zentaoTestBugId ||
    !task.zentaoTestRunId ||
    task.zentaoTestResultSavedAt ||
    savingZentaoTestTaskIds.has(task.id) ||
    scheduledZentaoTestTimers.has(task.id)
  ) {
    return
  }
  const timer = window.setTimeout(() => {
    scheduledZentaoTestTimers.delete(task.id)
    void updateZentaoTestResult(task)
  }, delay)
  scheduledZentaoTestTimers.set(task.id, timer)
}

function restoreZentaoTestResults() {
  for (const session of codex.sessions) {
    for (const task of session.tasks) {
      if (
        task.zentaoTestBugId &&
        task.zentaoTestRunId &&
        !task.zentaoTestResultSavedAt &&
        task.status !== 'queued' &&
        task.status !== 'running'
      ) {
        scheduleZentaoTestResultUpdate(task, 0)
      }
    }
  }
}

async function createAutomaticTestRepairTask(
  testTask: CodexTask,
  session: CodexSession,
  bug: ZentaoBug | null,
  result: ZentaoTestResult,
) {
  if (
    testTask.zentaoTestRepairTaskId ||
    testTask.zentaoTestRepairTriggeredAt
  ) {
    return
  }
  const title = zentaoTestRepairTitle(bug, result)
  const planProjects = testTask.zentaoPlanTask?.projects ?? []
  const prompt = zentaoTestRepairPrompt(bug, result, planProjects)
  const shouldQueue = session.tasks.some(
    (task) => task.status === 'running' || task.status === 'queued',
  )
  const repairTask = shouldQueue
    ? codex.enqueueTask(session.id, prompt, title)
    : codex.startTask(session.id, prompt, title)
  if (!repairTask) return

  const bugId = bug?.id ?? result.bugId
  repairTask.displayPrompt = title
  repairTask.model = session.model || undefined
  repairTask.reasoningEffort = session.reasoningEffort || undefined
  repairTask.accessMode =
    planProjects.length > 1
      ? 'full'
      : session.accessMode ?? 'workspace'
  repairTask.zentaoBugId = bugId
  repairTask.zentaoBugIds = [bugId]
  if (testTask.zentaoPlanTask) {
    repairTask.zentaoPlanTask = {
      ...testTask.zentaoPlanTask,
      stage: 'solve',
    }
  }
  testTask.zentaoTestRepairTaskId = repairTask.id
  testTask.zentaoTestRepairTriggeredAt = new Date().toISOString()
  await zentao.markBugFixing(bugId).catch(() => undefined)
  codex.persist()

  const cwd = session.cwd.trim().replace(/[\\/]+$/, '')
  emit('repairTaskCreated', {
    workspaceId: session.workspaceId,
    codexSessionId: session.id,
    codexTaskId: repairTask.id,
    title,
    description: prompt.slice(0, 8_000),
    project: cwd.split(/[\\/]/).filter(Boolean).at(-1) || 'Codex',
    projectPath: cwd,
    bugId,
    remoteId: bug?.remoteId || result.remoteId,
  })
  emit(
    'notify',
    `Bug #${bug?.remoteId || result.remoteId} 的 Codex 测试未通过，已自动创建修复任务`,
  )

  if (!shouldQueue) {
    await executeTask(session, repairTask)
  } else if (
    !session.tasks.some((task) => task.status === 'running')
  ) {
    const next = nextQueuedTask(session)
    if (next) void executeTask(session, next)
  }
}

async function updateZentaoTestResult(task: CodexTask) {
  const bugId = task.zentaoTestBugId
  const runId = task.zentaoTestRunId
  if (
    !bugId ||
    !runId ||
    task.zentaoTestResultSavedAt ||
    savingZentaoTestTaskIds.has(task.id)
  ) {
    return
  }
  savingZentaoTestTaskIds.add(task.id)
  try {
    const workspaceId =
      task.zentaoTestWorkspaceId || workspaces.activeWorkspaceId
    const taskSession =
      codex.sessions.find((sessionItem) =>
        sessionItem.tasks.some((item) => item.id === task.id),
      ) ??
      activeSession.value ??
      null
    const sessionId = taskSession?.id ?? ''
    let bug = zentao.bugs.find((item) => item.id === bugId)
    if (
      !bug &&
      auth.email &&
      workspaceId === workspaces.activeWorkspaceId
    ) {
      await zentao.load(
        auth.email,
        workspaceId,
        true,
      )
      bug = zentao.bugs.find((item) => item.id === bugId)
    }
    const evidence = await listZentaoTestEvidence(
      bugId,
      runId,
      workspaceId,
    ).catch(() => [])
    const parsed = extractZentaoTestResult(task.response)
    const completed = task.status === 'completed'
    const status =
      !completed
        ? ('failed' as const)
        : parsed.status === 'passed' && evidence.length === 0
          ? ('blocked' as const)
          : parsed.status
    const proofWithoutEvidence =
      parsed.proof.trim() ||
      task.response.trim() ||
      task.error.trim() ||
      'Codex 没有返回可用的验证结论'
    const proof =
      parsed.status === 'passed' && evidence.length === 0
        ? `${proofWithoutEvidence}\n\n本次测试没有生成截图，平台未将其判定为通过。`
        : proofWithoutEvidence
    const compactProof = proof.slice(0, 8_000)
    let result: ZentaoTestResult = {
      id: task.id,
      bugId,
      remoteId:
        task.zentaoTestRemoteId ||
        bug?.remoteId ||
        String(bugId),
      workspaceId,
      taskId: task.id,
      sessionId,
      runId,
      status,
      environment:
        (
          parsed.environment.trim() ||
          [
            task.zentaoTestEnvironmentName,
            task.zentaoTestEnvironmentUrl,
          ]
            .filter(Boolean)
            .join(' · ') ||
          (completed
            ? 'Codex 未说明测试环境'
            : '测试环境（测试任务未完成）')
        ).slice(0, 2_000),
      problemDescription:
        (
          parsed.problemDescription.trim() ||
          bug?.title ||
          `Bug #${task.zentaoTestRemoteId || bugId}`
        ).slice(0, 4_000),
      proof: compactProof,
      screenshots: evidence.map((item) => item.filename),
      createdAt:
        task.completedAt ?? new Date().toISOString(),
    }
    zentaoTestStore.saveResult(result)
    let verificationStatusNote = ''
    try {
      await zentao.recordBugVerification(bugId, status)
    } catch (error) {
      verificationStatusNote =
        `，但平台验证状态更新失败：${
          error instanceof Error ? error.message : '请稍后重试'
        }`
    }
    task.zentaoTestResultSavedAt = new Date().toISOString()
    codex.persist()
    let noteSyncMessage = ''
    if (result.status === 'passed') {
      try {
        const published =
          await publishZentaoTestResultComment(result)
        result = published.result
        zentao.replaceBug(published.bug)
        noteSyncMessage = published.alreadyExists
          ? '，禅道中已有本次测试说明'
          : '，测试说明已同步，等待确认解决'
      } catch (error) {
        result = failedZentaoTestComment(result, error)
        noteSyncMessage =
          `，但禅道测试说明同步失败：${
            error instanceof Error ? error.message : '请手动重试'
          }`
      }
      zentaoTestStore.saveResult(result)
    }
    if (
      taskSession &&
      shouldAutoRepairZentaoTest(result, task.status) &&
      !task.zentaoPlanTask
    ) {
      await createAutomaticTestRepairTask(
        task,
        taskSession,
        bug ?? null,
        result,
      )
    }
    emit(
      'notify',
      `Bug #${result.remoteId} 的 Codex 测试结果已生成${verificationStatusNote}${noteSyncMessage}`,
    )
  } catch (error) {
    emit(
      'notify',
      error instanceof Error
        ? `保存 Codex 测试结果失败：${error.message}`
        : '保存 Codex 测试结果失败',
    )
  } finally {
    savingZentaoTestTaskIds.delete(task.id)
  }
}

function scheduleZentaoResolutionUpdate(
  task: CodexTask,
  delay = ZENTAO_SAVE_DELAY_MS,
) {
  if (
    task.status !== 'completed' ||
    taskZentaoBugIds(task).length === 0 ||
    task.zentaoPushedAt ||
    savingBugTaskIds.has(task.id) ||
    scheduledZentaoSaveTimers.has(task.id)
  ) {
    return
  }

  const timer = window.setTimeout(() => {
    scheduledZentaoSaveTimers.delete(task.id)
    if (task.status !== 'completed') return
    void updateZentaoResolution(task)
  }, delay)
  scheduledZentaoSaveTimers.set(task.id, timer)
}

async function updateZentaoResolution(task: CodexTask) {
  const bugIds = taskZentaoBugIds(task)
  if (bugIds.length === 0 || task.zentaoPushedAt) {
    return
  }
  if (savingBugTaskIds.has(task.id)) return
  if (!task.response.trim()) {
    task.zentaoPushError = NO_RESPONSE_UPDATE_ERROR
    codex.persist()
    return
  }

  savingBugTaskIds.add(task.id)
  const isBatch = bugIds.length > 1
  const failures: string[] = []
  const pushedBugIds = new Set(task.zentaoPushedBugIds ?? [])
  let updatedCount = 0

  try {
    task.zentaoPushError = ''
    if (
      auth.email &&
      workspaces.activeWorkspaceId &&
      bugIds.some(
        (bugId) => !zentao.bugs.some((bug) => bug.id === bugId),
      )
    ) {
      await zentao.load(
        auth.email,
        workspaces.activeWorkspaceId,
        true,
      )
    }

    for (const bugId of bugIds) {
      if (pushedBugIds.has(bugId)) continue
      const bug = zentao.bugs.find((item) => item.id === bugId)
      if (!bug) {
        failures.push(`未找到 Bug #${bugId}`)
        continue
      }

      const resolution = extractZentaoResolution(
        task.response,
        bug.remoteId,
        isBatch,
      )
      if (!resolution) {
        failures.push(`Bug #${bug.remoteId} 缺少独立回复`)
        continue
      }

      const solution = resolution.solution.trim().slice(0, 4000)
      const reason = resolution.reason.trim().slice(0, 4000)
      if (!solution) {
        failures.push(`Bug #${bug.remoteId} 缺少解决方案`)
        continue
      }
      if (!reason) {
        failures.push(`Bug #${bug.remoteId} 缺少问题原因`)
        continue
      }

      try {
        await zentao.completeBugFix(bug.id, {
          solution,
          reason,
        })
        await zentao.publishBugSolution(bug.id)
        pushedBugIds.add(bug.id)
        task.zentaoPushedBugIds = [...pushedBugIds]
        updatedCount += 1
      } catch (error) {
        failures.push(
          `Bug #${bug.remoteId}：${
            error instanceof Error
              ? error.message
              : '更新 Bug 单失败'
          }`,
        )
      }
    }

    if (failures.length > 0) {
      task.zentaoPushError = failures.join('；').slice(0, 800)
      emit(
        'notify',
        `已更新 ${updatedCount} 个 Bug 单，${failures.length} 个需要重试`,
      )
    } else if (bugIds.every((bugId) => pushedBugIds.has(bugId))) {
      task.zentaoPushedAt = new Date().toISOString()
      task.zentaoPushError = ''
      emit(
        'notify',
        isBatch
          ? `${bugIds.length} 个 Bug 单的修复备注已上传，进入待验证`
          : `Bug #${
              zentao.bugs.find((item) => item.id === bugIds[0])
                ?.remoteId ?? bugIds[0]
            } 的修复备注已上传，进入待验证`,
      )
    }
  } catch (error) {
    task.zentaoPushError =
      error instanceof Error
        ? error.message
        : '上传修复备注失败'
    emit(
      'notify',
      `上传修复备注失败：${task.zentaoPushError}`,
    )
  } finally {
    savingBugTaskIds.delete(task.id)
    codex.persist()
  }
}

function failTask(task: CodexTask, session: CodexSession, error: unknown) {
  const message =
    error instanceof Error ? error.message : 'Codex 任务启动失败'
  task.status = 'failed'
  task.error = message
  task.completedAt = new Date().toISOString()
  stopTimelineStreaming(task, task.completedAt)
  task.lastActivityAt = task.completedAt
  task.responseStreaming = false
  if (task.zentaoTestBugId) {
    scheduleZentaoTestResultUpdate(task)
  }
  emitUserTaskUpdate(task, session, 'failed')
  advanceTaskQueue(session, 'error')
  emit('notify', message)
}

function mcpToolWatchdogTimeout(toolName: string) {
  return (
    MCP_TOOL_WATCHDOG_TIMEOUTS[toolName] ??
    MCP_TOOL_WATCHDOG_DEFAULT_MS
  )
}

async function interruptStalledMcpTool(
  session: CodexSession,
  task: CodexTask,
  activity: CodexActivity,
  toolName: string,
) {
  const key = `${session.id}:${task.id}:${activity.id}`
  if (stalledMcpActivityInterrupts.has(key)) return
  stalledMcpActivityInterrupts.add(key)
  const timeout = mcpToolWatchdogTimeout(toolName)
  const completedAt = new Date().toISOString()
  const message = `${toolName} 超过 ${formatNaturalDuration(
    timeout,
  )}没有返回结果，已自动中断本次 Codex 任务`
  activity.status = 'failed'
  activity.completedAt = completedAt
  activity.output = [
    activity.output.trim(),
    `[WorkCove] ${message}`,
  ]
    .filter(Boolean)
    .join('\n\n')
    .slice(-4000)
  failTask(task, session, new Error(message))

  try {
    if (session.threadId && task.turnId) {
      const result = await interruptCodexTurn(
        session.threadId,
        task.turnId,
      )
      if (result.forced) bridgeConnected.value = false
    }
  } catch {
    // Local failure state is authoritative when the MCP call never returns.
  } finally {
    stalledMcpActivityInterrupts.delete(key)
  }
}

function checkStalledMcpTools() {
  const now = clockNow.value
  for (const session of workspaceSessions.value) {
    for (const task of session.tasks) {
      if (task.status !== 'running') continue
      const activity = task.activities.find(
        (item) => item.type === 'tool' && item.status === 'running',
      )
      if (!activity) continue
      const { name } = toolActivityInput(activity.detail)
      const toolName = normalizedToolName(name)
      if (
        !toolName.startsWith('browser_') &&
        toolName !== 'capability_set_update'
      ) {
        continue
      }
      const elapsed = Math.max(
        0,
        now - timeValue(activity.startedAt),
      )
      if (elapsed < mcpToolWatchdogTimeout(toolName)) continue
      void interruptStalledMcpTool(
        session,
        task,
        activity,
        toolName,
      )
    }
  }
}

async function recoverStalledCodexTask(
  session: CodexSession,
  task: CodexTask,
  reason: 'startup' | 'inactive',
) {
  if (stalledCodexTaskIds.has(task.id)) return
  stalledCodexTaskIds.add(task.id)
  const timeout =
    reason === 'startup'
      ? CODEX_START_STALL_MS
      : CODEX_ACTIVE_STALL_MS
  const message =
    reason === 'startup'
      ? `Codex 在启动阶段超过 ${formatNaturalDuration(
          timeout,
        )}没有返回，已自动结束任务并释放队列`
      : `Codex 超过 ${formatNaturalDuration(
          timeout,
        )}没有任何执行事件，已自动中断任务并释放队列`
  try {
    if (session.threadId && task.turnId) {
      try {
        const result = await interruptCodexTurn(
          session.threadId,
          task.turnId,
        )
        if (result.forced) bridgeConnected.value = false
      } catch {
        clearStaleCodexThread(session)
      }
    } else {
      clearStaleCodexThread(session)
    }
    if (task.status === 'running') {
      failTask(task, session, new Error(message))
    }
  } finally {
    stalledCodexTaskIds.delete(task.id)
  }
}

async function checkStalledCodexTasks() {
  const now = clockNow.value
  for (const session of workspaceSessions.value) {
    for (const task of session.tasks) {
      const reason = codexTaskStallReason(task, now)
      if (!reason) continue
      await recoverStalledCodexTask(session, task, reason)
    }
  }
}

function emitUserTaskUpdate(
  task: CodexTask,
  session: CodexSession,
  status: WorkTaskExecutionUpdate['status'],
) {
  if (!task.userTaskId) return
  emit('userTaskUpdate', {
    taskId: task.userTaskId,
    codexSessionId: session.id,
    codexTaskId: task.id,
    status,
    result: task.response.trim(),
    error: task.error.trim(),
  })
}

function nextQueuedTask(session: CodexSession) {
  return session.tasks.find((task) => task.status === 'queued')
}

function queueTaskEditable(task: CodexTask) {
  return Boolean(task.id)
}

function queueActionItems(task: CodexTask) {
  return [
    {
      id: 'edit',
      label: '编辑消息',
      icon: Pencil,
      disabled: !queueTaskEditable(task),
    },
    {
      id: 'open',
      label: '在侧边聊天中打开',
      icon: PanelLeftOpen,
    },
    {
      id: 'close',
      label: '关闭排队',
      icon: ListX,
      dividerBefore: true,
    },
  ]
}

function handleQueueAction(task: CodexTask, action: string) {
  if (action === 'edit') {
    openQueueEdit(task)
  } else if (action === 'open') {
    void openQueuedTaskInNewChat(task)
  } else if (action === 'close') {
    removeQueuedTask(task)
  }
}

function openQueueEdit(task: CodexTask) {
  editingQueueTask.value = task
  queueEditDraft.value = task.prompt
}

function closeQueueEdit() {
  editingQueueTask.value = null
  queueEditDraft.value = ''
}

function saveQueueEdit() {
  const task = editingQueueTask.value
  const text = queueEditDraft.value.trim()
  if (!task || !text) return
  const transientPrompt = transientTaskPrompts.get(task.id)
  if (transientPrompt) {
    const start = transientPrompt.indexOf('【测试环境】')
    const end =
      start >= 0 ? transientPrompt.indexOf('\n\n', start) : -1
    const credentialBlock =
      start >= 0
        ? transientPrompt.slice(
            start,
            end >= 0 ? end : undefined,
          )
        : ''
    transientTaskPrompts.set(
      task.id,
      credentialBlock && !text.includes(credentialBlock)
        ? `${text}\n\n${credentialBlock}`
        : text,
    )
  }
  task.prompt = text
  task.displayPrompt = text
  closeQueueEdit()
  codex.persist()
  emit('notify', '排队消息已更新')
}

function startQueueDrag(event: DragEvent, task: CodexTask) {
  draggingQueueTaskId.value = task.id
  queueDropTargetId.value = ''
  if (event.dataTransfer) {
    event.dataTransfer.effectAllowed = 'move'
    event.dataTransfer.setData('text/plain', task.id)
  }
}

function dropQueuedTask(event: DragEvent, target: CodexTask) {
  const session = activeSession.value
  const sourceId =
    draggingQueueTaskId.value ||
    event.dataTransfer?.getData('text/plain') ||
    ''
  resetQueueDrag()
  if (!session || !sourceId || sourceId === target.id) return
  const sourceIndex = session.tasks.findIndex(
    (task) => task.id === sourceId && task.status === 'queued',
  )
  if (sourceIndex < 0) return
  const [source] = session.tasks.splice(sourceIndex, 1)
  const targetIndex = session.tasks.findIndex(
    (task) => task.id === target.id,
  )
  if (targetIndex < 0) {
    session.tasks.splice(sourceIndex, 0, source)
    return
  }
  session.tasks.splice(targetIndex, 0, source)
  codex.touchSession(session)
  codex.persist()
}

function resetQueueDrag() {
  draggingQueueTaskId.value = ''
  queueDropTargetId.value = ''
}

function canSteerQueuedTask(task: CodexTask) {
  const session = activeSession.value
  const target = runningTask.value
  if (
    task.gitBranchMode === 'create' ||
    !bridgeConnected.value ||
    !session?.threadId ||
    !target?.turnId ||
    steeringQueueTaskId.value
  ) {
    return false
  }
  return Boolean(task.id)
}

function mergeQueuedTaskContext(target: CodexTask, source: CodexTask) {
  if (source.developmentResources?.length) {
    const resources = new Map(
      (target.developmentResources ?? []).map((resource) => [
        resource.key,
        resource,
      ]),
    )
    source.developmentResources.forEach((resource) => {
      resources.set(resource.key, { ...resource })
    })
    target.developmentResources = [...resources.values()]
  }
  const bugIds = [
    ...new Set([
      ...(target.zentaoBugIds ?? []),
      ...(source.zentaoBugIds ?? []),
      ...(target.zentaoBugId ? [target.zentaoBugId] : []),
      ...(source.zentaoBugId ? [source.zentaoBugId] : []),
    ]),
  ]
  if (bugIds.length > 0) {
    target.zentaoBugIds = bugIds
    target.zentaoBugId ??= bugIds[0]
  }
  target.zentaoLocalSavedAt ??= source.zentaoLocalSavedAt
  target.zentaoPushedAt ??= source.zentaoPushedAt
  target.zentaoPushError ??= source.zentaoPushError
  if (source.zentaoPushedBugIds?.length) {
    target.zentaoPushedBugIds = [
      ...new Set([
        ...(target.zentaoPushedBugIds ?? []),
        ...source.zentaoPushedBugIds,
      ]),
    ]
  }
  if (source.zentaoTestBugId && !target.zentaoTestBugId) {
    target.zentaoTestBugId = source.zentaoTestBugId
    target.zentaoTestRemoteId = source.zentaoTestRemoteId
    target.zentaoTestWorkspaceId = source.zentaoTestWorkspaceId
    target.zentaoTestRunId = source.zentaoTestRunId
    target.zentaoTestEvidenceDirectory =
      source.zentaoTestEvidenceDirectory
    target.zentaoTestEnvironmentName =
      source.zentaoTestEnvironmentName
    target.zentaoTestEnvironmentUrl =
      source.zentaoTestEnvironmentUrl
    target.zentaoTestResultSavedAt = null
  }
  target.userTaskId ??= source.userTaskId
  if (source.attachments?.length) {
    const attachments = new Map(
      (target.attachments ?? []).map((item) => [item.id, item]),
    )
    source.attachments.forEach((item) => attachments.set(item.id, item))
    target.attachments = [...attachments.values()]
  }
}

function mergeCodexAttachments(
  ...groups: Array<CodexTaskAttachment[] | undefined>
) {
  const attachments = new Map<string, CodexTaskAttachment>()
  for (const group of groups) {
    for (const attachment of group ?? []) {
      if (!attachment.id || attachments.has(attachment.id)) continue
      attachments.set(attachment.id, attachment)
    }
  }
  return [...attachments.values()].slice(0, 8)
}

async function steerQueuedTask(task: CodexTask) {
  const session = activeSession.value
  const target = runningTask.value
  if (!canSteerQueuedTask(task) || !session || !target) {
    emit('notify', '当前没有可引导的运行中任务')
    return
  }
  steeringQueueTaskId.value = task.id
  try {
    const rawPrompt =
      transientTaskPrompts.get(task.id) ?? task.prompt
    await steerCodexTurn({
      workspaceId: session.workspaceId,
      threadId: session.threadId,
      expectedTurnId: target.turnId,
      text: task.codeReviewId
        ? rawPrompt
        : promptWithGitPolicy(rawPrompt, session),
      attachmentIds: task.attachments?.map((item) => item.id),
    })
    const index = session.tasks.findIndex((item) => item.id === task.id)
    if (index >= 0) session.tasks.splice(index, 1)
    mergeQueuedTaskContext(target, task)
    appendSteerTimelineMessage(target, task)
    transientTaskPrompts.delete(task.id)
    target.lastActivityAt = new Date().toISOString()
    codex.touchSession(session)
    codex.persist()
    scrollToLatest()
    emit('notify', '排队消息已引导到当前任务')
  } catch (error) {
    if (
      session &&
      target &&
      codexTurnIsNoLongerActive(error)
    ) {
      finishInactiveRunningTask(
        session,
        target,
        '原任务已结束，继续消息已改为新任务执行',
      )
      if (codexThreadIsMissing(error)) {
        clearStaleCodexThread(session)
      }
      advanceTaskQueue(session)
      return
    }
    emit(
      'notify',
      error instanceof Error ? error.message : '引导排队任务失败',
    )
  } finally {
    steeringQueueTaskId.value = ''
  }
}

async function openQueuedTaskInNewChat(task: CodexTask) {
  const sourceSession = activeSession.value
  if (!sourceSession || !bridgeReady.value) {
    emit('notify', 'Codex 后端尚未就绪')
    return
  }
  const taskIndex = sourceSession.tasks.findIndex(
    (item) => item.id === task.id,
  )
  if (taskIndex < 0) return
  const title = codexTaskDisplayText(task, '排队消息')
    .replace(/\s+/g, ' ')
    .trim()
    .slice(0, 40)
  const nextSession = codex.createSession(
    sourceSession.workspaceId,
    sourceSession.cwd,
    title || '排队消息',
  )
  sourceSession.tasks.splice(taskIndex, 1)
  const startedAt = new Date().toISOString()
  task.status = 'running'
  task.turnId = ''
  task.startedAt = startedAt
  task.lastActivityAt = startedAt
  task.completedAt = null
  task.durationMs = null
  task.error = ''
  nextSession.tasks.push(task)
  nextSession.status = 'running'
  nextSession.activeTaskId = task.id
  codex.touchSession(sourceSession)
  codex.touchSession(nextSession)
  codex.persist()
  emit('notify', '排队消息已在新聊天中打开')
  await executeTask(nextSession, task)
}

function advanceTaskQueue(
  session: CodexSession,
  fallbackStatus: 'idle' | 'error' = 'idle',
) {
  const next = nextQueuedTask(session)
  if (next && bridgeReady.value) {
    void executeTask(session, next)
    return true
  }
  session.status = fallbackStatus
  session.activeTaskId = ''
  codex.touchSession(session)
  codex.persist()
  return false
}

function resumeQueuedSessions() {
  for (const session of codex.sessions) {
    if (session.tasks.some((task) => task.status === 'running')) continue
    const next = nextQueuedTask(session)
    if (next) void executeTask(session, next)
  }
}

async function executeTask(
  session: CodexSession,
  task: CodexTask,
  retryWithNewThread = true,
) {
  if (executingCodexTaskIds.has(task.id)) return
  if (task.status !== 'queued' && task.status !== 'running') return
  executingCodexTaskIds.add(task.id)

  const startedAt = new Date().toISOString()
  task.status = 'running'
  task.startedAt = startedAt
  task.lastActivityAt = startedAt
  task.completedAt = null
  task.durationMs = null
  task.error = ''
  session.status = 'running'
  session.activeTaskId = task.id
  codex.touchSession(session)
  codex.persist()
  emitUserTaskUpdate(task, session, 'running')
  if (session.id === activeSession.value?.id) {
    scrollToLatest(true)
  }

  try {
    const rawPrompt =
      transientTaskPrompts.get(task.id) ?? task.prompt
    const prompt = task.codeReviewId
      ? rawPrompt
      : promptWithGitPolicy(
          rawPrompt,
          session,
          task.gitBranchMode === 'create'
            ? task.developmentBranch ?? ''
            : '',
        )
    await alignSessionThreadWithEngine(session)
    let threadId = session.threadId
    const accessMode: CodexAccessMode =
      task.accessMode ??
      session.accessMode ??
      'workspace'
    const sandboxMode: CodexSandboxMode =
      accessMode === 'full' ? 'danger-full-access' : 'workspace-write'
    if (!threadId) {
      threadId = await startCodexSessionThread(session, sandboxMode)
    } else {
      if (
        !resumedThreads.has(threadId) ||
        threadSandboxModes.get(threadId) !== sandboxMode
      ) {
        let resumePromise = threadResumePromises.get(threadId)
        if (!resumePromise) {
          resumePromise = resumeCodexThread(threadId, {
            cwd: session.cwd || undefined,
            sandbox: sandboxMode,
          })
            .then(() => {
              resumedThreads.add(threadId)
              threadSandboxModes.set(threadId, sandboxMode)
            })
            .finally(() => {
              threadResumePromises.delete(threadId)
            })
          threadResumePromises.set(threadId, resumePromise)
        }
        try {
          await resumePromise
        } catch (error) {
          if (!codexResumeNeedsNewThread(error)) throw error
          threadId = await startCodexSessionThread(session, sandboxMode)
          emit(
            'notify',
            '当前 Codex 会话正被其他客户端使用，已自动开启新会话继续执行',
          )
        }
        bridgeConnected.value = true
      }
    }

    trackToolLoadActivity(task, '工作区工具', 'ready', '')
    codex.touchSession(session)
    codex.persist()
    if (session.title !== '新会话') {
      void setCodexThreadName(threadId, session.title).catch(() => {})
    }

    const turn = await startCodexTurn({
      workspaceId: session.workspaceId,
      threadId,
      text: prompt,
      cwd: session.cwd || undefined,
      attachmentIds: (task.attachments ?? []).map(
        (attachment) => attachment.id,
      ),
      model: task.model || session.model || undefined,
      effort: task.reasoningEffort || session.reasoningEffort || undefined,
      sandbox: sandboxMode,
      writableRoots:
        accessMode === 'workspace' &&
        task.zentaoTestEvidenceDirectory
        ? [task.zentaoTestEvidenceDirectory]
        : undefined,
    })
    if (!task.turnId) task.turnId = turn.turn.id
    transientTaskPrompts.delete(task.id)
    codex.persist()
  } catch (error) {
    if (retryWithNewThread && codexResumeNeedsNewThread(error)) {
      clearStaleCodexThread(session)
      task.turnId = ''
      task.status = 'running'
      task.error = ''
      task.completedAt = null
      task.responseStreaming = false
      codex.touchSession(session)
      codex.persist()
      emit(
        'notify',
        'Codex 原会话已失效，正在自动创建新会话继续执行',
      )
      executingCodexTaskIds.delete(task.id)
      await executeTask(session, task, false)
      return
    }
    transientTaskPrompts.delete(task.id)
    failTask(task, session, error)
  } finally {
    executingCodexTaskIds.delete(task.id)
  }
}

async function startCodexSessionThread(
  session: CodexSession,
  sandboxMode: CodexSandboxMode,
) {
  const started = await startCodexThread({
    cwd: session.cwd || undefined,
    sandbox: sandboxMode,
  })
  const threadId = started.thread.id
  session.threadId = threadId
  resumedThreads.add(threadId)
  threadSandboxModes.set(threadId, sandboxMode)
  bridgeConnected.value = true
  return threadId
}

function codexSessionIsBusy(error: unknown) {
  return (
    error instanceof ApiError &&
    (error.status === 409 ||
      error.code === 'CODEX_SESSION_BUSY')
  )
}

function codexErrorContains(error: unknown, values: string[]) {
  const message =
    error instanceof Error ? error.message.toLocaleLowerCase('en-US') : ''
  return values.some((value) => message.includes(value))
}

function codexTurnIsNoLongerActive(error: unknown) {
  return (
    (error instanceof ApiError &&
      error.code === 'CODEX_TURN_INACTIVE') ||
    codexErrorContains(error, [
      'no active turn to steer',
      'thread not found',
      'session not found',
    ])
  )
}

function codexThreadIsMissing(error: unknown) {
  return codexErrorContains(error, [
    'thread not found',
    'session not found',
  ])
}

function codexSessionNeedsNewThread(error: unknown) {
  return codexSessionIsBusy(error) ||
    codexThreadIsMissing(error) ||
    (error instanceof ApiError &&
      error.code === 'CODEX_TURN_INACTIVE')
}

function codexResumeNeedsNewThread(error: unknown) {
  return codexSessionNeedsNewThread(error) ||
    codexErrorContains(error, [
      'thread/resume',
      'failed to resume',
      'resume thread',
    ])
}

function clearStaleCodexThread(session: CodexSession) {
  const staleThreadId = session.threadId
  session.threadId = ''
  if (!staleThreadId) return
  resumedThreads.delete(staleThreadId)
  threadSandboxModes.delete(staleThreadId)
  threadResumePromises.delete(staleThreadId)
}

function threadMatchesAgentEngine(
  threadId: string,
  engine: AgentEngineId,
) {
  if (engine === 'claude-code') return threadId.startsWith('claude-')
  if (engine === 'dsh') return threadId.startsWith('dsh-')
  return (
    !threadId.startsWith('claude-') &&
    !threadId.startsWith('dsh-')
  )
}

async function alignSessionThreadWithEngine(session: CodexSession) {
  if (!session.threadId) return
  try {
    const status = await getCodexStatus()
    activeAgentEngine.value = status.engine ?? 'codex'
  } catch {
    // Keep the last known engine; a real request failure will surface.
  }
  if (threadMatchesAgentEngine(session.threadId, activeAgentEngine.value)) {
    return
  }
  const engineLabel =
    activeAgentEngine.value === 'claude-code'
      ? 'Claude Code'
      : activeAgentEngine.value === 'dsh'
        ? 'DSH'
        : 'Codex'
  clearStaleCodexThread(session)
  codex.persist()
  emit(
    'notify',
    `执行引擎已切换为 ${engineLabel}，当前会话将自动创建兼容的新执行上下文`,
  )
}

function finishInactiveRunningTask(
  session: CodexSession,
  task: CodexTask,
  message: string,
) {
  if (task.status !== 'running') return
  const completedAt = new Date().toISOString()
  task.status = 'completed'
  task.responseStreaming = false
  stopTimelineStreaming(task, completedAt)
  task.completedAt = completedAt
  task.lastActivityAt = completedAt
  task.durationMs = Math.max(
    0,
    new Date(completedAt).getTime() -
      new Date(task.startedAt).getTime(),
  )
  task.error = ''
  if (session.activeTaskId === task.id) session.activeTaskId = ''
  codex.touchSession(session)
  codex.persist()
  emitUserTaskUpdate(task, session, 'completed')
  emit('notify', message)
}

function removeQueuedTask(task: CodexTask) {
  const session = activeSession.value
  if (!session || task.status !== 'queued') return
  session.tasks = session.tasks.filter((item) => item.id !== task.id)
  if (
    !session.tasks.some((item) => item.status === 'running') &&
    !session.tasks.some((item) => item.status === 'queued')
  ) {
    session.status = 'idle'
    session.activeTaskId = ''
  }
  codex.touchSession(session)
  codex.persist()
  emit('notify', '已取消排队任务')
}

async function sendUserTaskBatch(
  session: CodexSession,
  tasks: WorkTask[],
  userText: string,
  attachments: CodexTaskAttachment[],
  developmentResources: DevelopmentResourceItem[],
  builtinMcpIds: BuiltinMcpId[],
) {
  const shouldQueue =
    Boolean(runningTask.value) || queuedTasks.value.length > 0
  const taskResources =
    developmentResourceContexts(developmentResources)
  const createdTasks: CodexTask[] = []
  for (const [index, userTask] of tasks.entries()) {
    let prompt = userTaskPrompt(userTask, userText)
    if (developmentResources.length > 0) {
      prompt = promptWithDevelopmentResources(prompt)
    }
    if (builtinMcpIds.length > 0) {
      prompt = promptWithBuiltinMcpContext(prompt, builtinMcpIds)
    }
    prompt = promptWithGitPolicy(prompt, session)
    const queued = shouldQueue || index > 0
    const taskAttachments = mergeCodexAttachments(
      attachments,
      userTask.attachments,
    )
    const task = queued
      ? codex.enqueueTask(
          session.id,
          prompt,
          `任务：${userTask.title}`,
          taskAttachments,
        )
      : codex.startTask(
          session.id,
          prompt,
          `任务：${userTask.title}`,
          taskAttachments,
        )
    if (!task) continue
    if (taskResources.length > 0) {
      task.developmentResources = taskResources
    }
    task.userTaskId = userTask.id
    task.displayPrompt = `任务：${userTask.title}`
    task.model = session.model || selectedModel.value || undefined
    task.reasoningEffort =
      session.reasoningEffort || selectedEffort.value || undefined
    task.accessMode = session.accessMode ?? 'workspace'
    task.gitBranchMode = 'current'
    createdTasks.push(task)
  }
  if (createdTasks.length === 0) return

  draft.value = ''
  clearPendingAttachments()
  clearSelectedUserTask()
  if (developmentResources.length > 0) {
    clearDevelopmentResources()
  }
  if (builtinMcpIds.length > 0) clearBuiltinMcps()
  codex.persist()
  scrollToLatest(true)
  void nextTick(() => composer.value?.focus())
  emit('notify', `已将 ${createdTasks.length} 个任务交给 Codex`)

  if (!shouldQueue) {
    await executeTask(session, createdTasks[0])
  } else if (!runningTask.value) {
    const firstQueued = nextQueuedTask(session)
    if (firstQueued) void executeTask(session, firstQueued)
  }
}

async function sendMessage() {
  const session = activeSession.value
  const visibleText = draft.value.trim()
  const internalPrompt = pendingInternalPrompt.value
  const text = internalPrompt?.prompt ?? visibleText
  const displayText =
    internalPrompt?.displayPrompt ?? visibleText
  const attachments = pendingAttachments.value.filter(
    (attachment) =>
      attachment.id && !attachment.uploading && !attachment.error,
  )
  const note = selectedNote.value
  const userTasks = [...selectedUserTasks.value]
  const developmentResources = [...selectedDevelopmentResources.value]
  const builtinMcpIds = [...selectedBuiltinMcpIds.value]
  if (
    !session ||
    (!text &&
      attachments.length === 0 &&
      !note &&
      userTasks.length === 0 &&
      developmentResources.length === 0 &&
      builtinMcpIds.length === 0) ||
    pendingAttachments.value.some(
      (attachment) => attachment.uploading || attachment.error,
    )
  ) {
    return
  }
  if (!bridgeReady.value) {
    emit('notify', 'Codex 后端尚未连接')
    return
  }

  const linkedBugs = [...linkedTaskBugs.value]
  const testBugId = composerTestBugId.value
  const testRunId = composerTestRunId.value
  const testEvidenceDirectory =
    composerTestEvidenceDirectory.value
  const testEnvironment = composerTestEnvironment.value
  const testBug = testBugId
    ? linkedBugs.find((bug) => bug.id === testBugId) ?? null
    : null
  const isTestTask = Boolean(
    testBug &&
      testRunId &&
      testEvidenceDirectory &&
      testEnvironment,
  )
  if (testBugId && !testBug) {
    emit('notify', '测试 Bug 已不在当前列表中，请重新发起测试')
    clearSelectedBug()
    return
  }
  if (testBugId && !isTestTask) {
    emit('notify', '测试环境登录信息已失效，请重新发起测试')
    clearSelectedBug()
    return
  }
  const attachmentMetadata: CodexTaskAttachment[] = attachments.map(
    ({ id, name, contentType, size, kind }) => ({
      id,
      name,
      contentType,
      size,
      kind,
    }),
  )
  if (userTasks.length > 1) {
    if (pendingDevelopmentBranch.value) {
      emit('notify', '新增分支开发一次只能发送一个任务')
      return
    }
    await sendUserTaskBatch(
      session,
      userTasks,
      text,
      attachmentMetadata,
      developmentResources,
      builtinMcpIds,
    )
    return
  }
  const userTask = userTasks[0] ?? null
  const taskAttachmentMetadata = mergeCodexAttachments(
    attachmentMetadata,
    userTask?.attachments,
  )
  draft.value = ''
  clearPendingAttachments()
  const baseTaskPrompt =
    userTask
      ? userTaskPrompt(userTask, text)
      : isTestTask && testBug
      ? bugTestPrompt(
          testBug,
          testEvidenceDirectory,
          text,
          testEnvironment as TestEnvironment,
          pendingPlanTask.value?.projects ?? [],
          composerTestDeploymentHandledByCodex.value,
        )
      : linkedBugs.length > 0
      ? bugTaskPrompt(linkedBugs, text)
      : text ||
        (builtinMcpIds.length > 0
          ? ''
          : '请分析这条速记，提炼结论、风险和待办；如果包含需要修复的问题，请定位根因、完成修复和必要验证。')
  let taskPrompt = note
    ? promptWithNoteContext(note, baseTaskPrompt)
    : baseTaskPrompt
  if (developmentResources.length > 0) {
    taskPrompt = promptWithDevelopmentResources(taskPrompt)
  }
  if (builtinMcpIds.length > 0) {
    taskPrompt = promptWithBuiltinMcpContext(
      taskPrompt,
      builtinMcpIds,
    )
  }
  const requestedDevelopmentBranch = composerCodeReviewId.value
    ? ''
    : pendingDevelopmentBranch.value
  if (!composerCodeReviewId.value) {
    taskPrompt = promptWithGitPolicy(
      taskPrompt,
      session,
      requestedDevelopmentBranch,
    )
  }
  const persistedTaskPrompt = taskPrompt
  const titleSource =
    userTask
      ? `任务：${userTask.title}`
      : composerCodeReviewId.value
      ? composerCodeReviewTitle.value || '代码评审'
      : isTestTask && testBug
      ? `Codex 测试 Bug #${testBug.remoteId}`
      : linkedBugs.length > 1
      ? `解决 ${linkedBugs.length} 个禅道 Bug`
      : displayText ||
        note?.title ||
        developmentResources.map((resource) => resource.name).join('、') ||
        selectedBuiltinMcpDefinitions(builtinMcpIds)
          .map((definition) => definition.name)
          .join('、') ||
        taskAttachmentMetadata
          .map((attachment) => attachment.name)
          .join('、')
  const shouldQueue =
    Boolean(runningTask.value) || queuedTasks.value.length > 0
  const task = shouldQueue
    ? codex.enqueueTask(
        session.id,
        persistedTaskPrompt,
        titleSource,
        taskAttachmentMetadata,
      )
    : codex.startTask(
        session.id,
        persistedTaskPrompt,
        titleSource,
        taskAttachmentMetadata,
      )
  if (!task) return
  if (note) {
    task.workNoteId = note.id
    task.workNoteTitle = note.title
  }
  if (developmentResources.length > 0) {
    task.developmentResources =
      developmentResourceContexts(developmentResources)
  }
  if (pendingPrefillNonce.value !== null) {
    codex.acknowledgePrefillRequest(pendingPrefillNonce.value)
    pendingPrefillNonce.value = null
  }
  pendingInternalPrompt.value = null
  const planTask = pendingPlanTask.value
  const automationCase = pendingAutomationCase.value
  if (pendingPlanTask.value) {
    task.zentaoPlanTask = { ...pendingPlanTask.value }
    pendingPlanTask.value = null
  }
  if (automationCase) {
    task.zentaoAutomationCase = { ...automationCase }
    pendingAutomationCase.value = null
  }
  if (isTestTask) {
    transientTaskPrompts.set(task.id, taskPrompt)
  }
  task.model = session.model || selectedModel.value || undefined
  task.reasoningEffort =
    session.reasoningEffort || selectedEffort.value || undefined
  task.accessMode =
    automationCase
      ? 'workspace'
      : (planTask?.projects.length ?? 0) > 1
      ? 'full'
      : session.accessMode ?? 'workspace'
  if (!composerCodeReviewId.value) {
    task.gitBranchMode = requestedDevelopmentBranch
      ? 'create'
      : 'current'
    if (requestedDevelopmentBranch) {
      task.developmentBranch = requestedDevelopmentBranch
    }
  }
  if (requestedDevelopmentBranch) {
    clearPendingDevelopmentBranch()
  }
  if (userTask) {
    task.userTaskId = userTask.id
    task.displayPrompt = `任务：${userTask.title}`
  } else if (composerCodeReviewId.value) {
    task.codeReviewId = composerCodeReviewId.value
    task.codeReviewMode = composerCodeReviewMode.value
    task.displayPrompt =
      composerCodeReviewTitle.value ||
      (composerCodeReviewMode.value === 'repair'
        ? '代码评审问题修复'
        : 'Codex 代码初审')
  } else if (isTestTask && testBug && testRunId) {
    task.zentaoTestBugId = testBug.id
    task.zentaoTestRemoteId = testBug.remoteId
    task.zentaoTestWorkspaceId = workspaces.activeWorkspaceId
    task.zentaoTestRunId = testRunId
    task.zentaoTestEvidenceDirectory = testEvidenceDirectory
    task.zentaoTestEnvironmentName = testEnvironment?.name
    task.zentaoTestEnvironmentUrl = testEnvironment?.url
    task.displayPrompt =
      `Codex 测试：Bug #${testBug.remoteId} · ${testBug.title}`
  } else if (automationCase) {
    task.displayPrompt =
      `开发自动化用例：Bug #${automationCase.bugRemoteId} · ${automationCase.bugTitle}`
  } else if (linkedBugs.length > 0) {
    task.zentaoBugId = linkedBugs[0].id
    task.zentaoBugIds = linkedBugs.map((bug) => bug.id)
    task.displayPrompt =
      linkedBugs.length > 1
        ? [
            `一次性解决 ${linkedBugs.length} 个 Bug`,
            linkedBugs
              .map((bug) => `#${bug.remoteId}`)
              .join(' · '),
            '',
            displayText,
          ].join('\n')
        : displayText
  } else if (note && !text) {
    task.displayPrompt = `速记：${note.title}`
  } else if (developmentResources.length > 0 && !text) {
    task.displayPrompt = `资源：${developmentResources
      .map((resource) => resource.name)
      .join('、')}`
  } else if (builtinMcpIds.length > 0 && !text) {
    task.displayPrompt = `内置 MCP：${selectedBuiltinMcpDefinitions(
      builtinMcpIds,
    )
      .map((definition) => definition.name)
      .join('、')}`
  }
  if (!task.displayPrompt) {
    task.displayPrompt =
      displayText ||
      (note ? `速记：${note.title}` : '') ||
      (developmentResources.length > 0
        ? `资源：${developmentResources
            .map((resource) => resource.name)
            .join('、')}`
        : '') ||
      (builtinMcpIds.length > 0
        ? `内置 MCP：${selectedBuiltinMcpDefinitions(builtinMcpIds)
            .map((definition) => definition.name)
            .join('、')}`
        : '') ||
      (linkedBugs.length === 1
        ? `禅道 Bug #${linkedBugs[0].remoteId}：${linkedBugs[0].title}`
        : linkedBugs.length > 1
          ? `一次性解决 ${linkedBugs.length} 个禅道 Bug`
          : '') ||
      taskAttachmentMetadata
        .map((attachment) => attachment.name)
        .join('、') ||
      titleSource ||
      '发起 Codex 任务'
  }
  if (linkedBugs.length > 0) clearSelectedBug()
  if (isTestTask) clearComposerTestTarget()
  if (userTask) clearSelectedUserTask()
  if (developmentResources.length > 0) {
    clearDevelopmentResources()
  }
  if (builtinMcpIds.length > 0) clearBuiltinMcps()
  clearComposerCodeReviewTarget()
  scrollToLatest(true)
  void nextTick(() => {
    resizeComposer()
    composer.value?.focus()
  })

  if (shouldQueue) {
    codex.persist()
    emit(
      'notify',
      `任务已加入队列，前面还有 ${queuedTasks.value.length - 1} 个任务`,
    )
    if (!runningTask.value) {
      const firstQueued = nextQueuedTask(session)
      if (firstQueued) void executeTask(session, firstQueued)
    }
    return
  }

  await executeTask(session, task)
}

async function interruptTask() {
  const session = activeSession.value
  const task = runningTask.value
  if (!session || !task || interruptingTaskId.value) return

  const markInterrupted = () => {
    if (task.status !== 'running') return false
    const completedAt = new Date().toISOString()
    task.status = 'interrupted'
    task.responseStreaming = false
    stopTimelineStreaming(task, completedAt)
    task.completedAt = completedAt
    task.lastActivityAt = task.completedAt
    emitUserTaskUpdate(task, session, 'interrupted')
    if (session.activeTaskId === task.id) {
      advanceTaskQueue(session)
    } else {
      codex.persist()
    }
    if (task.zentaoTestBugId) {
      scheduleZentaoTestResultUpdate(task)
    }
    return true
  }

  if (!session.threadId || !task.turnId) {
    if (markInterrupted()) {
      emit('notify', '已结束本地残留任务状态')
    }
    return
  }

  interruptingTaskId.value = task.id
  try {
    const result = await interruptCodexTurn(
      session.threadId,
      task.turnId,
    )
    if (result.forced) bridgeConnected.value = false
    if (result.alreadyStopped) {
      if (markInterrupted()) {
        emit(
          'notify',
          result.forced
            ? 'Codex 服务已重启，当前任务已结束'
            : '当前任务已停止',
        )
      }
      return
    }
    if (markInterrupted()) {
      emit('notify', '已停止当前 Codex 任务')
    }
  } catch (error) {
    emit(
      'notify',
      error instanceof Error ? error.message : '无法中断 Codex 任务',
    )
  } finally {
    interruptingTaskId.value = ''
  }
}

function handleComposerKeydown(event: KeyboardEvent) {
  if (
    event.key === 'Enter' &&
    !event.shiftKey &&
    !event.isComposing
  ) {
    event.preventDefault()
    void sendMessage()
  }
}

function resizeComposer() {
  const element = composer.value
  if (!element) return
  element.style.height = 'auto'
  element.style.height = `${Math.min(element.scrollHeight, 150)}px`
}

function handleComposerInput() {
  if (
    pendingInternalPrompt.value &&
    draft.value.trim() !== pendingInternalPrompt.value.displayPrompt
  ) {
    pendingInternalPrompt.value = null
  }
  resizeComposer()
}

function handleTranscriptScroll() {
  const element = transcript.value
  if (!element) return
  const distance =
    element.scrollHeight - element.scrollTop - element.clientHeight
  const atBottom = distance <= TRANSCRIPT_BOTTOM_THRESHOLD
  if (!atBottom && performance.now() < transcriptProgrammaticScrollUntil) {
    return
  }
  transcriptFollow.value = atBottom
  if (atBottom) transcriptHasNewContent.value = false
}

function handleTranscriptWheel(event: WheelEvent) {
  if (event.deltaY >= 0) return
  const element = transcript.value
  if (
    !element ||
    element.scrollHeight - element.clientHeight <=
      TRANSCRIPT_BOTTOM_THRESHOLD
  ) {
    return
  }
  transcriptProgrammaticScrollUntil = 0
  transcriptFollow.value = false
}

function scrollToLatest(force = false) {
  if (!force && !transcriptFollow.value) {
    transcriptHasNewContent.value = true
    return
  }
  void nextTick(() => {
    const element = transcript.value
    if (!element) return
    if (!force && !transcriptFollow.value) {
      transcriptHasNewContent.value = true
      return
    }
    transcriptProgrammaticScrollUntil = performance.now() + 180
    element.scrollTop = element.scrollHeight
    transcriptFollow.value = true
    transcriptHasNewContent.value = false
  })
}

function jumpToLatest() {
  const element = transcript.value
  if (!element) return
  transcriptProgrammaticScrollUntil = performance.now() + 500
  transcriptFollow.value = true
  transcriptHasNewContent.value = false
  element.scrollTo({
    top: element.scrollHeight,
    behavior: 'smooth',
  })
}

function jumpToTaskExecution(task: CodexTask) {
  taskPanelOpen.value = false
  void nextTick(() => {
    const attribute =
      task.status === 'queued'
        ? 'data-codex-queue-task-id'
        : 'data-codex-task-id'
    const escapedId = window.CSS?.escape
      ? window.CSS.escape(task.id)
      : task.id.replace(/["\\]/g, '\\$&')
    const target = document.querySelector<HTMLElement>(
      `[${attribute}="${escapedId}"]`,
    )
    if (!target) {
      emit('notify', '执行位置已不在当前对话中')
      return
    }
    transcriptProgrammaticScrollUntil = performance.now() + 800
    target.scrollIntoView({
      behavior: 'smooth',
      block: 'center',
    })
    target.classList.remove('codex-task-jump-target')
    void target.offsetWidth
    target.classList.add('codex-task-jump-target')
    window.setTimeout(() => {
      target.classList.remove('codex-task-jump-target')
    }, 1_400)
  })
}

watch(
  () => auth.email,
  (email) => {
    projectOrderByWorkspace.value = email
      ? loadCodexProjectOrder(email)
      : {}
    clearPendingDevelopmentBranch()
    selectedBuiltinMcpIds.value = []
    codex.load(email)
    deploymentStore.load(email)
    gitRepositoryStore.load(email)
    shortcutStore.load(email)
    workDirectories.load(email)
    noteStore.load(email)
    zentaoTestStore.load(email)
    workspaces.load(email)
    void zentao.load(email, workspaces.activeWorkspaceId)
    ensureWorkspaceSession()
  },
  { immediate: true },
)

watch(
  () => workspaces.activeWorkspaceId,
  () => {
    bugPickerOpen.value = false
    notePickerOpen.value = false
    developmentPickerOpen.value = false
    selectedDevelopmentResources.value = []
    selectedBuiltinMcpIds.value = []
    selectedNoteId.value = ''
    selectedUserTaskIds.value = []
    composerBugIds.value = []
    clearComposerTestTarget()
    clearPendingDevelopmentBranch()
    clearPendingAttachments()
    void zentao.load(auth.email, workspaces.activeWorkspaceId)
    ensureWorkspaceSession()
  },
)

watch(
  () => {
    const tasks = activeSession.value?.tasks ?? []
    return tasks
      .map(
        (task) =>
          [
            task.id,
            task.status,
            task.response.length,
            task.plan
              .map((step) => `${step.step}:${step.status}`)
              .join(','),
            task.activities
              .map(
                (activity) =>
                  `${activity.id}:${activity.status}:${activity.detail.length}:${activity.output.length}`,
              )
              .join(','),
            (task.timeline ?? [])
              .map((entry) =>
                entry.kind === 'message'
                  ? `${entry.id}:${entry.text.length}:${entry.streaming}`
                  : entry.id,
              )
              .join(','),
          ].join(':'),
      )
      .join('|')
  },
  (key) => {
    if (key === lastScrollKey) return
    lastScrollKey = key
    scrollToLatest()
  },
)

watch(
  () => codex.activeSessionId,
  () => {
    clearPendingDevelopmentBranch()
    closeSessionContextMenu()
    cancelSessionRename()
    taskPanelOpen.value = false
    sessionPanelOpen.value = false
    scrollToLatest(true)
  },
)

watch(
  () => zentao.selectedBugId,
  (bugId) => {
    if (bugId && workspaceSessions.value.length === 0) {
      codex.createSession(
        workspaces.activeWorkspaceId,
        resolvePreferredWorkingDirectory(),
      )
    }
    ensureWorkspaceSession()
  },
  { immediate: true },
)

watch(
  () => zentao.codexPrefillRequest,
  (request) => {
    if (!request) return
    const singleBug =
      request.bugs.length === 1 ? request.bugs[0] : null
    if (singleBug) {
      openOrCreateZentaoBugSession(
        singleBug,
        '',
        `Bug #${singleBug.remoteId}`,
      )
    } else {
      ensureWorkspaceSession()
    }
    composerBugIds.value = [...request.bugIds]
    composerExternalBugs.value = [...(request.bugs ?? [])]
    clearComposerTestTarget()
    void hydratePrefillAttachments(request.attachments ?? [])
    selectedUserTaskIds.value = []
    const displayPrompt = request.displayPrompt?.trim() || ''
    pendingInternalPrompt.value =
      displayPrompt && displayPrompt !== request.prompt.trim()
        ? {
            prompt: request.prompt,
            displayPrompt,
          }
        : null
    draft.value = displayPrompt || request.prompt
    zentao.clearCodexPrefillRequest()
    void nextTick(() => {
      resizeComposer()
      composer.value?.focus()
      const length = draft.value.length
      composer.value?.setSelectionRange(length, length)
    })
  },
  { immediate: true },
)

watch(
  () => zentao.codexTestPrefillRequest,
  (request) => {
    if (!request) return
    const requestedCwd = typeof request.cwd === 'string'
      ? request.cwd.trim().replace(/[\\/]+$/, '')
      : ''
    if (request.sessionId) {
      const requestedSession = codex.sessions.find(
        (session) =>
          session.id === request.sessionId &&
          session.workspaceId === workspaces.activeWorkspaceId,
      )
      if (requestedSession) {
        codex.selectSession(requestedSession.id)
      } else {
        codex.createSession(
          workspaces.activeWorkspaceId,
          requestedCwd,
        )
      }
    } else if (request.bug) {
      openOrCreateZentaoBugSession(
        request.bug,
        requestedCwd,
        `Codex 测试 Bug #${request.bug.remoteId}`,
      )
    } else if (requestedCwd) {
      const projectSession = [...workspaceSessions.value]
        .filter(
          (item) =>
            item.cwd.trim().replace(/[\\/]+$/, '') === requestedCwd,
        )
        .sort(
          (left, right) =>
            new Date(right.updatedAt).getTime() -
            new Date(left.updatedAt).getTime(),
        )[0]
      if (projectSession) codex.selectSession(projectSession.id)
      else {
        codex.createSession(
          workspaces.activeWorkspaceId,
          requestedCwd,
        )
      }
      rememberPreferredWorkingDirectory(requestedCwd)
    } else {
      ensureWorkspaceSession()
    }
    composerBugIds.value = [request.bugId]
    composerExternalBugs.value = request.bug ? [request.bug] : []
    composerTestBugId.value = request.bugId
    composerTestRunId.value = request.runId
    composerTestEvidenceDirectory.value =
      request.evidenceDirectory
    composerTestEnvironment.value = request.environment
    composerTestDeploymentHandledByCodex.value =
      request.deploymentHandledByCodex === true
    selectedNoteId.value = ''
    selectedUserTaskIds.value = []
    selectedDevelopmentResources.value = []
    selectedBuiltinMcpIds.value = ['workcove_browser']
    pendingPlanTask.value = request.planTask ?? null
    pendingAutomationCase.value = null
    pendingCodeReviewAutoSend.value = request.autoSend === true
    pendingInternalPrompt.value = null
    draft.value = [
      `请在测试环境「${request.environment.name}」验证这个 Bug 是否已经修复。`,
      '发送后会自动使用内置浏览器，并从密码库匹配登录信息后生成测试结果和截图。',
    ].join('\n')
    zentao.clearCodexTestPrefillRequest()
    void nextTick(() => {
      resizeComposer()
      composer.value?.focus()
      const length = draft.value.length
      composer.value?.setSelectionRange(length, length)
      schedulePendingCodeReviewSend()
    })
  },
  { immediate: true },
)

watch(
  () => codex.prefillRequest,
  (request) => {
    if (
      !request ||
      request.workspaceId !== workspaces.activeWorkspaceId
    ) {
      return
    }
    const rawRequestedCwd = request.cwd.trim()
    const requestedCwd =
      rawRequestedCwd === '/'
        ? rawRequestedCwd
        : rawRequestedCwd.replace(/[\\/]+$/, '')
    if (request.sessionId) {
      const requestedSession = codex.sessions.find(
        (session) =>
          session.id === request.sessionId &&
          session.workspaceId === workspaces.activeWorkspaceId,
      )
      if (requestedSession) {
        codex.selectSession(requestedSession.id)
      } else {
        codex.createSession(
          request.workspaceId,
          requestedCwd,
        )
      }
    } else if (requestedCwd) {
      const projectSession = [...workspaceSessions.value]
        .filter((item) => {
          const path = item.cwd.trim()
          const normalized =
            path === '/' ? path : path.replace(/[\\/]+$/, '')
          return normalized === requestedCwd
        })
        .sort(
          (left, right) =>
            new Date(right.updatedAt).getTime() -
            new Date(left.updatedAt).getTime(),
        )[0]
      if (projectSession) {
        codex.selectSession(projectSession.id)
      } else {
        codex.createSession(request.workspaceId, requestedCwd)
      }
    } else {
      ensureWorkspaceSession()
    }
    if (requestedCwd) rememberPreferredWorkingDirectory(requestedCwd)
    if (
      request.accessMode &&
      activeSession.value &&
      activeSession.value.accessMode !== request.accessMode
    ) {
      activeSession.value.accessMode = request.accessMode
      codex.touchSession(activeSession.value)
      codex.persist()
    }
    selectedUserTaskIds.value = [
      ...new Set([
        ...(request.userTaskIds ?? []),
        ...(request.userTaskId ? [request.userTaskId] : []),
      ]),
    ]
    clearPendingAttachments()
    if (selectedUserTaskIds.value.length === 1) {
      const selectedTask = props.userTasks.find(
        (task) => task.id === selectedUserTaskIds.value[0],
      )
      pendingAttachments.value = (selectedTask?.attachments ?? []).map(
        (attachment) => ({
          ...attachment,
          localId: `task-${selectedTask?.id}-${attachment.id}`,
          previewUrl: '',
          uploading: false,
          error: '',
        }),
      )
    }
    const displayPrompt =
      request.displayPrompt?.trim() ||
      request.codeReviewTitle?.trim() ||
      ''
    pendingInternalPrompt.value =
      displayPrompt && displayPrompt !== request.prompt.trim()
        ? {
            prompt: request.prompt,
            displayPrompt,
          }
        : null
    draft.value = displayPrompt || request.prompt
    const requestedNoteId = request.noteId?.trim() ?? ''
    selectedNoteId.value =
      requestedNoteId &&
      noteStore.notes.some(
        (note) =>
          note.id === requestedNoteId &&
          note.workspaceId === request.workspaceId,
      )
        ? requestedNoteId
        : ''
    selectedDevelopmentResources.value = []
    selectedBuiltinMcpIds.value = []
    pendingPlanTask.value = request.planTask ?? null
    pendingAutomationCase.value = request.automationCase ?? null
    composerBugIds.value = []
    clearComposerTestTarget()
    composerCodeReviewId.value = request.codeReviewId ?? ''
    composerCodeReviewMode.value =
      request.codeReviewMode === 'repair' ? 'repair' : 'initial'
    composerCodeReviewTitle.value =
      request.codeReviewTitle ?? ''
    clearPendingDevelopmentBranch()
    pendingCodeReviewAutoSend.value = request.autoSend === true
    pendingPrefillNonce.value = request.nonce
    void nextTick(() => {
      resizeComposer()
      composer.value?.focus()
      const length = draft.value.length
      composer.value?.setSelectionRange(length, length)
      schedulePendingCodeReviewSend()
    })
  },
  { immediate: true },
)

watch(usageRange, () => {
  if (usageOpen.value) void refreshTokenUsage()
})

watch(workspaceSessions, () => {
  ensureWorkspaceSession()
})

watch(
  [
    () =>
      codex.sessions
        .flatMap((taskSession) =>
          taskSession.tasks.map((task) =>
            [
              taskSession.workspaceId,
              task.id,
              task.status,
              task.workNoteId ?? '',
              task.workNoteResolvedAt ?? '',
            ].join(':'),
          ),
        )
        .join('|'),
    () =>
      noteStore.notes
        .map((note) => `${note.id}:${note.resolved}`)
        .join('|'),
  ],
  resolveCompletedWorkNotes,
  { immediate: true },
)

watch(
  () =>
    workspaceSessions.value
      .flatMap((session) =>
        session.tasks.map((task) =>
          [
            task.id,
            task.status,
            task.response.length,
            task.zentaoBugIds?.join(',') ?? task.zentaoBugId ?? '',
            task.zentaoLocalSavedAt ?? '',
            task.zentaoPushedAt ?? '',
            task.zentaoPushedBugIds?.join(',') ?? '',
            task.zentaoPushError ?? '',
          ].join(':'),
        ),
      )
      .join('|'),
  () => {
    for (const session of workspaceSessions.value) {
      for (const task of session.tasks) {
        if (
          task.zentaoPushError === NO_RESPONSE_UPDATE_ERROR &&
          task.response.trim()
        ) {
          task.zentaoPushError = ''
        }
        if (
          task.status === 'completed' &&
          !task.zentaoPushError &&
          taskZentaoBugIds(task).length > 0
        ) {
          scheduleZentaoResolutionUpdate(task)
        }
      }
    }
  },
  { immediate: true },
)

watch(
  () => activeSession.value?.id,
  () => {
    clearPendingAttachments()
    ensureSessionModelSelection()
  },
)

watch(
  () => props.searchHistoryOpen,
  (open) => {
    if (open) taskPanelOpen.value = false
  },
)

watch(taskPanelOpen, (open) => {
  emit('taskPanelVisibility', open)
})

watch(
  [() => props.active, () => codex.activeSessionId],
  ([isActive, sessionId]) => {
    if (!isActive || !sessionId) return
    const session = codex.sessions.find((item) => item.id === sessionId)
    if (!session?.unread) return
    session.unread = false
    codex.persist()
  },
  { immediate: true },
)

onMounted(async () => {
  document.addEventListener('pointerdown', handleDirectoryPointerDown)
  document.addEventListener('scroll', closeSessionContextMenu, true)
  window.addEventListener('keydown', handleDirectoryKeydown)
  window.addEventListener('resize', closeSessionContextMenu)
  window.addEventListener('blur', closeSessionContextMenu)
  stopCodexEvents = subscribeCodexEvents(handleCodexEvent)
  clockTimer = window.setInterval(() => {
    clockNow.value = Date.now()
    checkStalledMcpTools()
    void checkStalledCodexTasks()
  }, 1000)
  scrollToLatest(true)
  try {
    const status = await getCodexStatus()
    activeAgentEngine.value = status.engine ?? 'codex'
    bridgeReady.value = status.available
    bridgeConnected.value = status.connected
    bridgeExecutable.value = status.executable
    if (!status.connected) {
      markRunningTasksInterrupted(
        'Codex 服务已重启，未完成的任务已标记为中断',
      )
    } else {
      resumeQueuedSessions()
      void checkStalledCodexTasks()
    }
    if (status.available) {
      void loadModels()
    }
  } catch {
    bridgeReady.value = false
    bridgeConnected.value = false
  } finally {
    bridgeChecked.value = true
  }
  schedulePendingCodeReviewSend()
  restoreZentaoTestResults()
  void nextTick(() => {
    resizeComposer()
    composer.value?.focus()
  })
})

onBeforeUnmount(() => {
  document.removeEventListener('pointerdown', handleDirectoryPointerDown)
  document.removeEventListener('scroll', closeSessionContextMenu, true)
  window.removeEventListener('keydown', handleDirectoryKeydown)
  window.removeEventListener('resize', closeSessionContextMenu)
  window.removeEventListener('blur', closeSessionContextMenu)
  stopCodexEvents?.()
  clearPendingAttachments()
  closeImageAttachmentPreview()
  if (persistTimer) window.clearTimeout(persistTimer)
  if (clockTimer) window.clearInterval(clockTimer)
  if (copiedTaskTimer) window.clearTimeout(copiedTaskTimer)
  for (const timer of scheduledZentaoSaveTimers.values()) {
    window.clearTimeout(timer)
  }
  scheduledZentaoSaveTimers.clear()
  for (const timer of scheduledZentaoTestTimers.values()) {
    window.clearTimeout(timer)
  }
  scheduledZentaoTestTimers.clear()
  transientTaskPrompts.clear()
  pendingInternalPrompt.value = null
  clearComposerTestTarget()
  clearComposerCodeReviewTarget()
})
</script>

<template>
  <section class="codex-workspace">
    <button
      v-if="sessionPanelOpen"
      class="codex-mobile-scrim"
      type="button"
      aria-label="关闭会话列表"
      @click="sessionPanelOpen = false"
    />
    <button
      v-if="taskPanelOpen"
      class="codex-mobile-scrim"
      type="button"
      aria-label="关闭任务记录"
      @click="taskPanelOpen = false"
    />

    <aside
      class="codex-sessions"
      :class="{ 'codex-sessions--open': sessionPanelOpen }"
    >
      <header class="codex-sessions__header">
        <div ref="sessionBrandMenu" class="codex-sidebar-brand-wrap">
          <button
            class="codex-sidebar-brand"
            type="button"
            aria-haspopup="menu"
            :aria-expanded="sessionBrandMenuOpen"
            :title="
              bridgeConnected
                ? `Codex 已连接${bridgeExecutable ? ` · ${bridgeExecutable}` : ''}`
                : bridgeReady
                  ? 'Codex 已就绪，发送消息后连接'
                  : 'Codex CLI 不可用'
            "
            @click="sessionBrandMenuOpen = !sessionBrandMenuOpen"
          >
            <strong>Codex</strong>
            <ChevronDown :size="12" aria-hidden="true" />
          </button>
          <Transition name="codex-sidebar-menu">
            <div
              v-if="sessionBrandMenuOpen"
              class="codex-sidebar-menu"
              role="menu"
            >
              <button type="button" role="menuitem" @click="createSession">
                <SquarePen :size="14" />
                新聊天
              </button>
              <button
                type="button"
                role="menuitem"
                @click="openCreateProject"
              >
                <FolderPlus :size="14" />
                创建项目
              </button>
            </div>
          </Transition>
        </div>
        <div class="codex-sessions__actions">
          <button
            type="button"
            :class="{ 'codex-sidebar-action--active': sessionSearchOpen }"
            aria-label="搜索会话"
            title="搜索会话"
            @click="sessionSearchOpen = !sessionSearchOpen"
          >
            <Search :size="15" />
          </button>
          <button
            class="codex-mobile-panel-button"
            type="button"
            aria-label="关闭会话列表"
            @click="sessionPanelOpen = false"
          >
            <X :size="15" />
          </button>
        </div>
      </header>

      <button
        class="codex-sidebar-new"
        type="button"
        @click="createSession"
      >
        <SquarePen :size="15" />
        <span>新聊天</span>
      </button>

      <div v-if="sessionSearchOpen" class="codex-sidebar-search">
        <Search :size="14" aria-hidden="true" />
        <input
          v-model="sessionSearchQuery"
          type="search"
          aria-label="搜索 Codex 会话"
          placeholder="搜索会话"
          autofocus
        />
        <button
          type="button"
          aria-label="关闭搜索"
          @click="
            sessionSearchOpen = false;
            sessionSearchQuery = ''
          "
        >
          <X :size="13" />
        </button>
      </div>

      <div class="codex-session-list">
        <section
          v-if="pinnedSessions.length > 0"
          class="codex-sidebar-section"
        >
          <button
            class="codex-sidebar-section__heading"
            type="button"
            :aria-expanded="pinnedSectionOpen"
            @click="pinnedSectionOpen = !pinnedSectionOpen"
          >
            <span>置顶</span>
            <ChevronDown
              :size="12"
              :class="{
                'codex-sidebar-chevron--closed': !pinnedSectionOpen,
              }"
            />
          </button>
          <div v-show="pinnedSectionOpen" class="codex-session-group">
            <div
              v-for="session in pinnedSessions"
              :key="session.id"
              class="codex-session-row"
              :class="{
                'codex-session-item--active':
                  codex.activeSessionId === session.id,
              }"
              @contextmenu.prevent="
                openSessionContextMenu($event, session)
              "
            >
              <button
                v-if="renamingSessionId !== session.id"
                class="codex-session-item"
                type="button"
                :aria-current="
                  codex.activeSessionId === session.id
                    ? 'page'
                    : undefined
                "
                @click="selectSession(session.id)"
              >
                <span class="codex-session-item__copy">
                  <span class="codex-session-item__title">
                    <strong>{{ session.title }}</strong>
                    <UiFidgetSpinner
                      v-if="session.status === 'running'"
                      class="codex-session-running-spinner"
                      :size="13"
                      aria-label="正在运行"
                    />
                    <span
                      v-else-if="session.unread"
                      class="codex-session-unread-dot"
                      title="最近完成，尚未查看"
                      aria-label="最近完成，尚未查看"
                    />
                  </span>
                  <small
                    v-if="
                      codex.activeSessionId !== session.id &&
                      sessionPreview(session)
                    "
                  >
                    {{ sessionPreview(session) }}
                  </small>
                </span>
              </button>
              <div v-else class="codex-session-rename">
                <SquarePen :size="13" aria-hidden="true" />
                <input
                  v-model="renameDraft"
                  type="text"
                  maxlength="80"
                  aria-label="重命名会话"
                  @click.stop
                  @keydown.enter.prevent="
                    commitSessionRename(session)
                  "
                  @keydown.esc.prevent.stop="cancelSessionRename"
                  @blur="commitSessionRename(session)"
                />
              </div>
              <div
                v-if="renamingSessionId !== session.id"
                class="codex-session-actions"
              >
                <button
                  type="button"
                  :aria-label="`取消置顶 ${session.title}`"
                  title="取消置顶"
                  @click.stop="toggleSessionPinned(session)"
                >
                  <Pin :size="12" fill="currentColor" />
                </button>
                <button
                  type="button"
                  :aria-label="`删除会话 ${session.title}`"
                  :disabled="session.status === 'running'"
                  :title="
                    session.status === 'running'
                      ? '任务运行中，停止后才能删除'
                      : `删除会话 ${session.title}`
                  "
                  @click.stop="requestDeleteSession(session)"
                >
                  <Trash2 :size="12" />
                </button>
              </div>
            </div>
          </div>
        </section>

        <section
          v-if="projectSessionGroups.length > 0"
          class="codex-sidebar-section"
        >
          <div class="codex-project-section__header">
            <button
              class="codex-sidebar-section__heading"
              type="button"
              :aria-expanded="projectsSectionOpen"
              @click="projectsSectionOpen = !projectsSectionOpen"
            >
              <span>项目</span>
              <ChevronDown
                :size="12"
                :class="{
                  'codex-sidebar-chevron--closed':
                    !projectsSectionOpen,
                }"
              />
            </button>
            <button
              class="codex-project-section__create"
              type="button"
              aria-label="新建项目"
              title="新建项目"
              @click="openCreateProject"
            >
              <Plus :size="14" />
            </button>
          </div>
          <div v-show="projectsSectionOpen">
            <section
              v-for="group in projectSessionGroups"
              :key="group.key"
              class="codex-project-group"
              :class="{
                'codex-project-group--dragging':
                  draggingProjectKey === group.key,
                'codex-project-group--drop-target':
                  projectDropTargetKey === group.key &&
                  draggingProjectKey !== group.key,
              }"
            >
              <button
                class="codex-project-row"
                type="button"
                draggable="true"
                :title="`${group.path || '未关联工作目录'}；拖拽调整项目顺序`"
                :aria-expanded="
                  !collapsedProjectKeys.includes(group.key)
                "
                @click="toggleProjectGroup(group.key)"
                @dragstart="
                  startProjectDrag($event, group.key)
                "
                @dragover="
                  dragProjectOver($event, group.key)
                "
                @drop="dropProject($event, group.key)"
                @dragend="resetProjectDrag"
              >
                <GripVertical
                  class="codex-project-row__drag"
                  :size="12"
                  aria-hidden="true"
                />
                <Folder :size="14" />
                <span>{{ group.label }}</span>
                <ChevronDown
                  :size="12"
                  :class="{
                    'codex-sidebar-chevron--closed':
                      collapsedProjectKeys.includes(group.key),
                  }"
                />
              </button>
              <div
                v-show="!collapsedProjectKeys.includes(group.key)"
                class="codex-project-sessions"
              >
                <div
                  v-for="session in group.sessions"
                  :key="session.id"
                  class="codex-session-row"
                  :class="{
                    'codex-session-item--active':
                      codex.activeSessionId === session.id,
                  }"
                  @contextmenu.prevent="
                    openSessionContextMenu($event, session)
                  "
                >
                  <button
                    v-if="renamingSessionId !== session.id"
                    class="codex-session-item"
                    type="button"
                    :aria-current="
                      codex.activeSessionId === session.id
                        ? 'page'
                        : undefined
                    "
                    @click="selectSession(session.id)"
                  >
                    <span class="codex-session-item__copy">
                      <span class="codex-session-item__title">
                        <strong>{{ session.title }}</strong>
                        <UiFidgetSpinner
                          v-if="session.status === 'running'"
                          class="codex-session-running-spinner"
                          :size="13"
                          aria-label="正在运行"
                        />
                        <span
                          v-else-if="session.unread"
                          class="codex-session-unread-dot"
                          title="最近完成，尚未查看"
                          aria-label="最近完成，尚未查看"
                        />
                      </span>
                    </span>
                  </button>
                  <div v-else class="codex-session-rename">
                    <SquarePen :size="13" aria-hidden="true" />
                    <input
                      v-model="renameDraft"
                      type="text"
                      maxlength="80"
                      aria-label="重命名会话"
                      @click.stop
                      @keydown.enter.prevent="
                        commitSessionRename(session)
                      "
                      @keydown.esc.prevent.stop="cancelSessionRename"
                      @blur="commitSessionRename(session)"
                    />
                  </div>
                  <div
                    v-if="renamingSessionId !== session.id"
                    class="codex-session-actions"
                  >
                    <button
                      type="button"
                      :aria-label="`置顶会话 ${session.title}`"
                      title="置顶"
                      @click.stop="toggleSessionPinned(session)"
                    >
                      <Pin :size="12" />
                    </button>
                    <button
                      type="button"
                      :aria-label="`删除会话 ${session.title}`"
                      :disabled="session.status === 'running'"
                      :title="
                        session.status === 'running'
                          ? '任务运行中，停止后才能删除'
                          : `删除会话 ${session.title}`
                      "
                      @click.stop="requestDeleteSession(session)"
                    >
                      <Trash2 :size="12" />
                    </button>
                  </div>
                </div>
              </div>
            </section>
          </div>
        </section>

        <div
          v-if="
            sortedSessions.length === 0 &&
            sessionSearchQuery.trim()
          "
          class="codex-sessions__empty"
        >
          没有匹配的会话
        </div>
      </div>
    </aside>

    <section class="codex-main">
      <header
        class="codex-main__header"
        :class="{
          'codex-main__header--new': !activeSession?.tasks.length,
        }"
      >
        <div class="codex-main__heading">
          <button
            class="codex-mobile-panel-button"
            type="button"
            aria-label="打开会话列表"
            @click="sessionPanelOpen = true"
          >
            <PanelLeft :size="15" />
          </button>
          <div>
            <h2>{{ activeSession?.title || assistantDisplayName }}</h2>
            <p :title="activeSessionStatusSummary">
              {{ activeSessionStatusSummary }}
            </p>
          </div>
        </div>
        <div class="codex-main__actions">
          <button
            ref="taskPanelTrigger"
            class="codex-task-trigger"
            type="button"
            aria-label="打开任务记录"
            @click="taskPanelOpen = !taskPanelOpen"
          >
            <ListChecks :size="15" />
            <span>任务</span>
            <small>{{ activeSession?.tasks.length ?? 0 }}</small>
          </button>
          <button
            class="codex-task-trigger"
            type="button"
            aria-label="打开已归档的对话"
            @click="archiveDialogOpen = true"
          >
            <Archive :size="15" />
            <span>归档</span>
            <small>{{ archivedSessions.length }}</small>
          </button>
        </div>
      </header>

      <div v-if="bridgeChecked && !bridgeReady" class="codex-unavailable">
        <CircleAlert :size="18" />
        <div>
          <strong>{{ assistantDisplayName }} 尚未连接</strong>
          <p>
            请确认本机已安装并登录 Codex CLI，然后重新打开此页面。
          </p>
          <small v-if="bridgeExecutable">{{ bridgeExecutable }}</small>
        </div>
      </div>

      <div class="codex-transcript-shell">
        <div
          ref="transcript"
          class="codex-transcript"
          @scroll.passive="handleTranscriptScroll"
          @wheel.passive="handleTranscriptWheel"
        >
          <div
            v-if="!transcriptTasks.length"
            class="codex-welcome"
          >
            <span class="codex-welcome__avatar">
              <img
                v-if="assistantIcon"
                :src="assistantIcon"
                :alt="assistantDisplayName"
              />
              <CodexMark v-else :size="38" />
            </span>
            <h3>
              {{ assistantDisplayName }} 能帮你做些什么？
            </h3>
          </div>

          <article
            v-for="task in transcriptTasks"
            :key="task.id"
            class="codex-turn"
            :data-codex-task-id="task.id"
          >
            <div class="codex-user-turn">
              <div class="codex-user-message">
                <p>
                  <template
                    v-for="(segment, index) in codexTaskTextSegments(task)"
                    :key="`${segment.kind}-${segment.remoteId ?? ''}-${index}`"
                  >
                    <button
                      v-if="segment.kind === 'bug'"
                      class="codex-inline-bug-link"
                      type="button"
                      :title="`打开禅道 ${segment.text}`"
                      @click.stop="
                        openZentaoBugReference(segment.remoteId ?? '')
                      "
                    >
                      {{ segment.text }}
                    </button>
                    <template v-else>{{ segment.text }}</template>
                  </template>
                </p>
                <button
                  v-if="task.workNoteId"
                  class="codex-message-work-note"
                  type="button"
                  :title="`打开速记：${task.workNoteTitle || '未命名速记'}`"
                  @click.stop="openWorkNote(task.workNoteId)"
                >
                  <NotebookPen :size="13" aria-hidden="true" />
                  <span>
                    <strong>速记</strong>
                    {{ task.workNoteTitle || '未命名速记' }}
                  </span>
                  <ArrowUpRight :size="12" aria-hidden="true" />
                </button>
                <div
                  v-if="task.developmentBranch"
                  class="codex-user-branch"
                >
                  <GitBranch :size="12" aria-hidden="true" />
                  <span>新增分支</span>
                  <code>{{ task.developmentBranch }}</code>
                </div>
                <div
                  v-if="task.attachments?.length"
                  class="codex-message-attachments"
                >
                  <template
                    v-for="attachment in task.attachments"
                    :key="attachment.id"
                  >
                    <button
                      v-if="attachment.kind === 'image'"
                      class="codex-message-attachment codex-message-attachment--image"
                      type="button"
                      :title="`预览 ${attachment.name}`"
                      @click.stop="
                        openImageAttachmentPreview(attachment)
                      "
                    >
                      <FileImage :size="13" />
                      <span :title="attachment.name">
                        {{ attachment.name }}
                      </span>
                      <small>{{ formatFileSize(attachment.size) }}</small>
                    </button>
                    <span
                      v-else
                      class="codex-message-attachment"
                      :title="attachment.name"
                    >
                      <FileText :size="13" />
                      <span>{{ attachment.name }}</span>
                      <small>{{ formatFileSize(attachment.size) }}</small>
                    </span>
                  </template>
                </div>
                <div
                  v-if="codexTaskResources(task).length"
                  class="codex-message-resources"
                >
                  <span class="codex-message-resources__label">
                    <Wrench :size="12" aria-hidden="true" />
                    关联资源
                  </span>
                  <div class="codex-message-resources__list">
                    <span
                      v-for="resource in codexTaskResources(task)"
                      :key="resource.key"
                      class="codex-message-resource"
                      :title="resource.meta"
                    >
                      <component
                        :is="developmentResourceIcon(resource.kind)"
                        :size="12"
                        aria-hidden="true"
                      />
                      <span>
                        <strong>{{ resource.name }}</strong>
                        <small>
                          {{ developmentResourceKindLabel(resource.kind) }}
                          · {{ resource.meta }}
                        </small>
                      </span>
                    </span>
                  </div>
                </div>
                <time>{{ formatTime(task.startedAt) }}</time>
              </div>
              <div class="codex-user-actions">
                <button
                  class="codex-user-action"
                  type="button"
                  :disabled="!canReplayTask(task)"
                  :title="
                    task.status === 'running'
                      ? '当前任务仍在执行'
                      : task.status === 'queued'
                        ? '任务正在排队'
                        : '重新执行这条消息'
                  "
                  @click="replayTask(task)"
                >
                  <UiFidgetSpinner
                    v-if="replayingTaskId === task.id"
                    :size="12"
                  />
                  <RotateCcw v-else :size="12" />
                  {{
                    replayingTaskId === task.id
                      ? '正在执行'
                      : '重新执行'
                  }}
                </button>
                <button
                  class="codex-user-action"
                  type="button"
                  :title="
                    copiedTaskId === task.id
                      ? '已复制到剪贴板'
                      : '复制这条消息'
                  "
                  @click="copyTaskPrompt(task)"
                >
                  <Check
                    v-if="copiedTaskId === task.id"
                    :size="12"
                  />
                  <Copy v-else :size="12" />
                  {{
                    copiedTaskId === task.id
                      ? '已复制'
                      : '复制'
                  }}
                </button>
                <button
                  class="codex-user-action"
                  :class="{
                    'codex-user-note--saved': taskNoteExists(task),
                  }"
                  type="button"
                  :disabled="taskNoteExists(task)"
                  :title="
                    taskNoteExists(task)
                      ? '该任务已在速记中'
                      : '记录问题并标记为待验证'
                  "
                  @click="addTaskToNotes(task)"
                >
                  <NotebookPen :size="12" />
                  {{
                    taskNoteExists(task)
                      ? '已加入速记'
                      : '加入速记'
                  }}
                </button>
              </div>
            </div>

            <div
              v-if="taskTimeline(task).length"
              class="codex-turn-timeline"
              aria-label="Codex 执行过程"
            >
              <template
                v-for="entry in taskTimeline(task)"
                :key="entry.id"
              >
                <div
                  v-if="entry.kind === 'userMessage'"
                  class="codex-user-turn codex-user-turn--inline"
                >
                  <div class="codex-user-message">
                    <span class="codex-user-steer-label">
                      <CornerDownRight :size="11" aria-hidden="true" />
                      引导
                    </span>
                    <p>
                      <template
                        v-for="(segment, index) in codexTextSegments(entry.text)"
                        :key="`${segment.kind}-${segment.remoteId ?? ''}-${index}`"
                      >
                        <button
                          v-if="segment.kind === 'bug'"
                          class="codex-inline-bug-link"
                          type="button"
                          :title="`打开禅道 ${segment.text}`"
                          @click.stop="
                            openZentaoBugReference(segment.remoteId ?? '')
                          "
                        >
                          {{ segment.text }}
                        </button>
                        <template v-else>{{ segment.text }}</template>
                      </template>
                    </p>
                    <time>{{ formatTime(entry.createdAt) }}</time>
                  </div>
                </div>
                <details
                  v-else-if="entry.kind === 'executionGroup'"
                  class="codex-execution-group"
                >
                  <summary class="codex-execution-group__summary">
                    <span class="codex-execution-group__icon">
                      <ListChecks :size="14" />
                    </span>
                    <span>执行过程</span>
                    <small class="codex-execution-group__count">
                      {{ entry.entries.length }} 项
                    </small>
                    <ChevronRight
                      class="codex-execution-group__chevron"
                      :size="13"
                      aria-hidden="true"
                    />
                  </summary>
                  <div class="codex-execution-group__items">
                    <template
                      v-for="child in entry.entries"
                      :key="child.id"
                    >
                      <details
                        v-if="child.kind === 'fileReadGroup'"
                        class="codex-activity-group codex-activity-group--files"
                      >
                        <summary class="codex-activity-group__summary">
                          <span class="codex-activity-group__icon">
                            <FileText :size="14" />
                          </span>
                          <span>读取文件</span>
                          <small class="codex-activity-group__count">
                            {{ child.activities.length }}
                          </small>
                          <ChevronRight
                            class="codex-activity-group__chevron"
                            :size="13"
                            aria-hidden="true"
                          />
                        </summary>
                        <div class="codex-activity-group__items">
                          <details
                            v-for="activity in child.activities"
                            :key="activity.id"
                            class="codex-activity"
                          >
                            <summary>
                              <span class="codex-activity__icon">
                                <FileText :size="13" />
                              </span>
                              <span :title="activity.detail">
                                {{ activityLabel(activity) }}
                              </span>
                              <small
                                v-if="activity.status === 'running'"
                              >
                                <UiFidgetSpinner :size="12" />
                                {{ activityElapsedLabel(activity) }}
                              </small>
                              <small
                                v-else-if="
                                  activity.status === 'failed'
                                "
                              >
                                <CircleAlert :size="12" />
                              </small>
                              <small v-else>
                                <Check :size="12" />
                              </small>
                              <ChevronRight
                                class="codex-activity__chevron"
                                :size="13"
                                aria-hidden="true"
                              />
                            </summary>
                            <section
                              v-if="activity.detail || activity.output"
                              class="codex-activity__panel"
                            >
                              <header>
                                {{ activityPanelLabel(activity) }}
                              </header>
                              <pre>{{ activityPanelBody(activity) }}</pre>
                            </section>
                          </details>
                        </div>
                      </details>

                      <details
                        v-else-if="child.kind === 'commandGroup'"
                        class="codex-activity-group"
                      >
                        <summary class="codex-activity-group__summary">
                          <span class="codex-activity-group__icon">
                            <CodexTerminalMark :size="14" />
                          </span>
                          <span>运行命令</span>
                          <small class="codex-activity-group__count">
                            {{ child.activities.length }}
                          </small>
                          <ChevronRight
                            class="codex-activity-group__chevron"
                            :size="13"
                            aria-hidden="true"
                          />
                        </summary>
                        <div class="codex-activity-group__items">
                          <details
                            v-for="activity in child.activities"
                            :key="activity.id"
                            class="codex-activity"
                          >
                            <summary>
                              <span class="codex-activity__icon">
                                <component
                                  :is="activityIcon(activity)"
                                  :size="13"
                                />
                              </span>
                              <span>{{ activityLabel(activity) }}</span>
                              <small
                                v-if="activity.status === 'running'"
                              >
                                <UiFidgetSpinner :size="12" />
                                {{ activityElapsedLabel(activity) }}
                              </small>
                              <small
                                v-else-if="
                                  activity.status === 'failed'
                                "
                              >
                                <CircleAlert :size="12" />
                              </small>
                              <small v-else>
                                <Check :size="12" />
                              </small>
                              <ChevronRight
                                class="codex-activity__chevron"
                                :size="13"
                                aria-hidden="true"
                              />
                            </summary>
                            <section
                              v-if="activity.detail || activity.output"
                              class="codex-activity__panel"
                            >
                              <header>
                                {{ activityPanelLabel(activity) }}
                              </header>
                              <pre>{{ activityPanelBody(activity) }}</pre>
                            </section>
                          </details>
                        </div>
                      </details>

                      <div
                        v-else-if="
                          child.activity.type === 'contextCompaction'
                        "
                        class="codex-activity-notice"
                      >
                        <Archive :size="15" aria-hidden="true" />
                        <span>上下文已自动压缩</span>
                      </div>

                      <details
                        v-else
                        class="codex-activity"
                      >
                        <summary>
                          <span class="codex-activity__icon">
                            <component
                              :is="activityIcon(child.activity)"
                              :size="13"
                            />
                          </span>
                          <span>{{ activityLabel(child.activity) }}</span>
                          <small
                            v-if="child.activity.status === 'running'"
                          >
                            <UiFidgetSpinner :size="12" />
                            {{ activityElapsedLabel(child.activity) }}
                          </small>
                          <small
                            v-else-if="
                              child.activity.status === 'failed'
                            "
                          >
                            <CircleAlert :size="12" />
                          </small>
                          <small v-else>
                            <Check :size="12" />
                          </small>
                          <ChevronRight
                            class="codex-activity__chevron"
                            :size="13"
                            aria-hidden="true"
                          />
                        </summary>
                        <section
                          v-if="
                            child.activity.detail ||
                            child.activity.output
                          "
                          class="codex-activity__panel"
                        >
                          <header>
                            {{ activityPanelLabel(child.activity) }}
                          </header>
                          <button
                            v-if="
                              child.activity.type === 'imageView'
                            "
                            class="codex-activity__image"
                            type="button"
                            :title="child.activity.detail"
                            @click="openLocalImagePreview(child.activity)"
                          >
                            <Images :size="15" aria-hidden="true" />
                            <span>
                              {{
                                pathBasename(
                                  child.activity.detail,
                                )
                              }}
                            </span>
                            <small>预览图片</small>
                          </button>
                          <pre v-else>{{
                            activityPanelBody(child.activity)
                          }}</pre>
                        </section>
                      </details>
                    </template>
                  </div>
                </details>
                <section
                  v-else-if="entry.kind === 'fileChangeGroup'"
                  class="codex-file-changes"
                >
                  <header>
                    <span class="codex-file-changes__icon">
                      <Pencil :size="16" aria-hidden="true" />
                    </span>
                    <span class="codex-file-changes__copy">
                      <strong>
                        已编辑 {{ entry.changes.length }} 个文件
                      </strong>
                      <small>
                        <span class="codex-file-changes__add">
                          +{{
                            fileChangeTotals(entry.changes).additions
                          }}
                        </span>
                        <span class="codex-file-changes__delete">
                          -{{
                            fileChangeTotals(entry.changes).deletions
                          }}
                        </span>
                      </small>
                    </span>
                    <div class="codex-file-changes__actions">
                      <button
                        type="button"
                        :disabled="
                          task.status === 'running' ||
                          entry.changes.every(
                            (change) => change.reverted || !change.diff,
                          )
                        "
                        :title="
                          task.status === 'running'
                            ? '任务完成后才能撤销'
                            : '撤销这些文件变更'
                        "
                        @click="requestUndoFileChanges(task, entry.changes)"
                      >
                        <Undo2 :size="13" />
                        撤销
                      </button>
                      <button
                        type="button"
                        @click="openFileChangePreview(task, entry.changes)"
                      >
                        <Eye :size="13" />
                        查看变更
                      </button>
                    </div>
                  </header>

                  <div class="codex-file-changes__list">
                    <button
                      v-for="change in visibleFileChanges(
                        entry.id,
                        entry.changes,
                      )"
                      :key="change.path"
                      type="button"
                      @click="openFileChangePreview(task, entry.changes)"
                    >
                      <code>{{ displayFileChangePath(change.path) }}</code>
                      <span
                        v-if="change.reverted"
                        class="codex-file-changes__reverted"
                      >
                        已撤销
                      </span>
                      <span v-else class="codex-file-changes__stats">
                        <small class="codex-file-changes__add">
                          +{{ change.additions }}
                        </small>
                        <small class="codex-file-changes__delete">
                          -{{ change.deletions }}
                        </small>
                      </span>
                    </button>
                  </div>

                  <button
                    v-if="entry.changes.length > 3"
                    class="codex-file-changes__more"
                    type="button"
                    @click="toggleFileChangeGroup(entry.id)"
                  >
                    {{
                      fileChangeExpanded(entry.id)
                        ? '收起文件'
                        : `再显示 ${entry.changes.length - 3} 个文件`
                    }}
                    <ChevronDown
                      :size="13"
                      :class="{
                        'codex-file-changes__more--open':
                          fileChangeExpanded(entry.id),
                      }"
                    />
                  </button>
                </section>
                <div
                  v-else-if="entry.kind === 'message'"
                  class="codex-assistant-message"
                >
                  <div
                    v-if="entry.text"
                    class="codex-markdown"
                    v-html="renderMarkdown(entry.text)"
                    @click="handleMarkdownClick"
                  />
                  <span
                    v-if="entry.streaming"
                    class="codex-stream-cursor"
                  />
                </div>

                <div
                  v-else-if="
                    entry.kind === 'activity' &&
                    entry.activity.type === 'contextCompaction'
                  "
                  class="codex-activity-notice"
                >
                  <Archive :size="15" aria-hidden="true" />
                  <span>上下文已自动压缩</span>
                </div>

                <details
                  v-else-if="entry.kind === 'fileReadGroup'"
                  class="codex-activity-group codex-activity-group--files"
                >
                  <summary class="codex-activity-group__summary">
                    <span class="codex-activity-group__icon">
                      <FileText :size="14" />
                    </span>
                    <span>读取文件</span>
                    <small class="codex-activity-group__count">
                      {{ entry.activities.length }}
                    </small>
                    <ChevronRight
                      class="codex-activity-group__chevron"
                      :size="13"
                      aria-hidden="true"
                    />
                  </summary>
                  <div class="codex-activity-group__items">
                    <details
                      v-for="activity in entry.activities"
                      :key="activity.id"
                      class="codex-activity"
                    >
                      <summary>
                        <span class="codex-activity__icon">
                          <FileText :size="13" />
                        </span>
                        <span :title="activity.detail">
                          {{ activityLabel(activity) }}
                        </span>
                        <small v-if="activity.status === 'running'">
                          <UiFidgetSpinner :size="12" />
                          {{ activityElapsedLabel(activity) }}
                        </small>
                        <small v-else-if="activity.status === 'failed'">
                          <CircleAlert :size="12" />
                        </small>
                        <small v-else>
                          <Check :size="12" />
                        </small>
                        <ChevronRight
                          class="codex-activity__chevron"
                          :size="13"
                          aria-hidden="true"
                        />
                      </summary>
                      <section
                        v-if="activity.detail || activity.output"
                        class="codex-activity__panel"
                      >
                        <header>{{ activityPanelLabel(activity) }}</header>
                        <pre>{{ activityPanelBody(activity) }}</pre>
                      </section>
                    </details>
                  </div>
                </details>

                <details
                  v-else-if="entry.kind === 'commandGroup'"
                  class="codex-activity-group"
                >
                  <summary class="codex-activity-group__summary">
                    <span class="codex-activity-group__icon">
                      <CodexTerminalMark :size="14" />
                    </span>
                    <span>运行命令</span>
                    <small class="codex-activity-group__count">
                      {{ entry.activities.length }}
                    </small>
                    <ChevronRight
                      class="codex-activity-group__chevron"
                      :size="13"
                      aria-hidden="true"
                    />
                  </summary>
                  <div class="codex-activity-group__items">
                    <details
                      v-for="activity in entry.activities"
                      :key="activity.id"
                      class="codex-activity"
                    >
                      <summary>
                        <span class="codex-activity__icon">
                          <component
                            :is="activityIcon(activity)"
                            :size="13"
                          />
                        </span>
                        <span>{{ activityLabel(activity) }}</span>
                        <small v-if="activity.status === 'running'">
                          <UiFidgetSpinner :size="12" />
                          {{ activityElapsedLabel(activity) }}
                        </small>
                        <small v-else-if="activity.status === 'failed'">
                          <CircleAlert :size="12" />
                        </small>
                        <small v-else>
                          <Check :size="12" />
                        </small>
                        <ChevronRight
                          class="codex-activity__chevron"
                          :size="13"
                          aria-hidden="true"
                        />
                      </summary>
                      <section
                        v-if="activity.detail || activity.output"
                        class="codex-activity__panel"
                      >
                        <header>{{ activityPanelLabel(activity) }}</header>
                        <pre>{{ activityPanelBody(activity) }}</pre>
                      </section>
                    </details>
                  </div>
                </details>

                <details
                  v-else
                  class="codex-activity"
                >
                  <summary>
                    <span class="codex-activity__icon">
                      <component
                        :is="activityIcon(entry.activity)"
                        :size="13"
                      />
                    </span>
                    <span>{{ activityLabel(entry.activity) }}</span>
                    <small v-if="entry.activity.status === 'running'">
                      <UiFidgetSpinner :size="12" />
                      {{ activityElapsedLabel(entry.activity) }}
                    </small>
                    <small v-else-if="entry.activity.status === 'failed'">
                      <CircleAlert :size="12" />
                    </small>
                    <small v-else>
                      <Check :size="12" />
                    </small>
                    <ChevronRight
                      class="codex-activity__chevron"
                      :size="13"
                      aria-hidden="true"
                    />
                  </summary>
                  <section
                    v-if="
                      entry.activity.detail ||
                      entry.activity.output
                    "
                    class="codex-activity__panel"
                  >
                    <header>
                      {{ activityPanelLabel(entry.activity) }}
                    </header>
                    <button
                      v-if="entry.activity.type === 'imageView'"
                      class="codex-activity__image"
                      type="button"
                      :title="entry.activity.detail"
                      @click="openLocalImagePreview(entry.activity)"
                    >
                      <Images :size="15" aria-hidden="true" />
                      <span>
                        {{ pathBasename(entry.activity.detail) }}
                      </span>
                      <small>预览图片</small>
                    </button>
                    <pre v-else>{{
                      activityPanelBody(entry.activity)
                    }}</pre>
                  </section>
                </details>
              </template>
            </div>

            <div
              v-if="
                taskTimeline(task).length ||
                task.status === 'running' ||
                task.status === 'queued' ||
                visibleActivities(task).length
              "
              class="codex-turn-meta"
              :class="{
                'codex-turn-meta--waiting':
                  taskIsWaitingForResponse(task),
                'codex-turn-meta--queued':
                  task.status === 'queued',
              }"
            >
              <UiFidgetSpinner
                v-if="task.status === 'running'"
                class="codex-turn-meta__spinner"
                :size="14"
                aria-label="正在运行"
              />
              <span>{{ taskTurnHeadline(task) }}</span>
              <small v-if="taskIsWaitingForResponse(task)">
                · {{ taskActivityAgeLabel(task) }}
              </small>
            </div>

            <p v-if="task.error" class="codex-task-error">
              {{ task.error }}
            </p>

            <div
              v-if="task.codeReviewId && task.status === 'completed'"
              class="codex-review-link"
            >
              <button
                type="button"
                @click="emit('openCodeReview', task.codeReviewId)"
              >
                <ScanSearch :size="13" />
                前往代码评审
              </button>
            </div>
          </article>
        </div>

        <Transition name="codex-scroll-latest">
          <button
            v-if="!transcriptFollow"
            class="codex-scroll-latest"
            type="button"
            aria-label="回到最新内容"
            @click="jumpToLatest"
          >
            <ArrowDown :size="14" />
            {{
              transcriptHasNewContent
                ? '有新内容 · 回到最新'
                : '回到最新'
            }}
          </button>
        </Transition>
      </div>

      <footer class="codex-composer">
        <Transition name="codex-floating-plan">
          <section
            v-if="floatingPlanTask"
            class="codex-plan codex-plan--floating"
            :class="{
              'codex-plan--expanded': planExpanded,
            }"
            aria-label="当前任务整体计划"
          >
            <button
              class="codex-plan__heading"
              type="button"
              :aria-expanded="planExpanded"
              aria-controls="codex-floating-plan-steps"
              @click="planExpanded = !planExpanded"
            >
              <span class="codex-plan__avatar">
                <img
                  v-if="assistantIcon"
                  :src="assistantIcon"
                  alt=""
                />
                <CodexMark v-else :size="13" />
              </span>
              <span class="codex-plan__identity">
                <strong>{{ assistantDisplayName }}为您规划计划</strong>
                <small>
                  {{ planStatusLabel(floatingPlanTask.plan) }}
                </small>
              </span>
              <span
                class="codex-plan__progress"
                :class="{
                  'codex-plan__progress--complete':
                    planCompletedCount(floatingPlanTask.plan) ===
                    floatingPlanTask.plan.length,
                }"
              >
                {{ planCompletedCount(floatingPlanTask.plan) }}/{{
                  floatingPlanTask.plan.length
                }}
              </span>
              <ChevronDown
                class="codex-plan__toggle"
                :class="{
                  'codex-plan__toggle--expanded': planExpanded,
                }"
                :size="14"
                aria-hidden="true"
              />
            </button>
            <ol
              v-if="planExpanded"
              id="codex-floating-plan-steps"
              class="codex-plan__steps"
            >
              <li
                v-for="step in floatingPlanTask.plan"
                :key="step.step"
                class="codex-plan__step"
                :class="`codex-plan__step--${step.status}`"
              >
                <span class="codex-plan__marker">
                  <Check
                    v-if="step.status === 'completed'"
                    :size="11"
                    :stroke-width="2.5"
                  />
                  <UiFidgetSpinner
                    v-else-if="step.status === 'inProgress'"
                    :size="11"
                  />
                  <span v-else class="codex-plan__dot" />
                </span>
                <span class="codex-plan__step-copy">
                  {{ step.step }}
                </span>
              </li>
            </ol>
          </section>
        </Transition>
        <div
          v-if="!transcriptTasks.length && activeSession"
          class="codex-composer-project"
        >
          <button
            v-if="activeSession.cwd"
            class="codex-composer-project__clear"
            type="button"
            aria-label="不在项目中工作"
            data-tooltip="不在项目中工作"
            @click="clearWorkingDirectory"
          >
            <CircleX :size="14" />
          </button>
          <button
            class="codex-composer-project__select"
            type="button"
            :aria-label="
              activeSession.cwd ? '更换项目' : '选择项目'
            "
            :title="activeSession.cwd || '选择项目'"
            @click="chooseWorkingDirectory"
          >
            <Folder
              v-if="!activeSession.cwd"
              :size="14"
              aria-hidden="true"
            />
            <span>
              {{
                activeSession.cwd
                  ? workingDirectoryLabel
                  : '选择项目'
              }}
            </span>
          </button>
        </div>
        <section
          v-if="queuedTasks.length"
          class="codex-queue"
          aria-label="排队中的任务"
        >
          <header>
            <ListChecks :size="13" aria-hidden="true" />
            <span>排队中</span>
            <small>{{ queuedTasks.length }}</small>
          </header>
          <div
            v-for="(task, index) in queuedTasks"
            :key="task.id"
            class="codex-queue__item"
            :data-codex-queue-task-id="task.id"
            :class="{
              'codex-queue__item--dragging':
                draggingQueueTaskId === task.id,
              'codex-queue__item--drop-target':
                queueDropTargetId === task.id &&
                draggingQueueTaskId !== task.id,
            }"
            draggable="true"
            @dragstart="startQueueDrag($event, task)"
            @dragover.prevent="queueDropTargetId = task.id"
            @drop.prevent="dropQueuedTask($event, task)"
            @dragend="resetQueueDrag"
          >
            <span
              class="codex-queue__drag"
              title="拖拽调整顺序"
              aria-hidden="true"
            >
              <GripVertical :size="14" />
              <small>{{ index + 1 }}</small>
            </span>
            <span
              class="codex-queue__prompt"
              :title="codexTaskDisplayText(task)"
            >
              {{ codexTaskDisplayText(task) }}
            </span>
            <div class="codex-queue__actions">
              <button
                class="codex-queue__steer"
                type="button"
                :disabled="!canSteerQueuedTask(task)"
                :title="
                  task.gitBranchMode === 'create'
                    ? '新增分支任务必须独立执行'
                    : canSteerQueuedTask(task)
                    ? '将消息引导到当前运行中的任务'
                    : '当前任务暂不支持引导'
                "
                @click="steerQueuedTask(task)"
              >
                <UiFidgetSpinner
                  v-if="steeringQueueTaskId === task.id"
                  :size="13"
                />
                <CornerDownRight v-else :size="13" />
                引导
              </button>
              <button
                type="button"
                :aria-label="`删除排队任务 ${index + 1}`"
                title="删除排队任务"
                @click="removeQueuedTask(task)"
              >
                <Trash2 :size="13" />
              </button>
              <UiActionMenu
                :items="queueActionItems(task)"
                :label="`排队任务 ${index + 1} 更多操作`"
                @select="handleQueueAction(task, $event)"
              />
            </div>
          </div>
        </section>
        <div class="codex-composer__dock">
          <Transition name="codex-composer-menu">
            <section
              v-if="composerAddMenuOpen"
              ref="composerAddMenu"
              class="codex-composer-add"
              aria-label="添加上下文"
            >
              <header>添加</header>
              <button
                type="button"
                @click="handleComposerAddAction('files')"
              >
                <Paperclip :size="15" />
                <span>
                  <strong>文件和文件夹</strong>
                  <small>附件、图片和文档</small>
                </span>
              </button>
              <button
                class="codex-composer-add__directory"
                type="button"
                @click="handleComposerAddAction('directory')"
              >
                <FolderOpen :size="15" />
                <span>
                  <strong>选择工作目录</strong>
                  <small>切换项目源目录</small>
                </span>
              </button>
              <button
                class="codex-composer-add__branch"
                type="button"
                @click="handleComposerAddAction('branch')"
              >
                <GitBranch :size="15" />
                <span>
                  <strong>新增分支开发</strong>
                  <small>仅本次任务允许创建并切换到新分支</small>
                </span>
              </button>
              <button
                class="codex-composer-add__commit"
                type="button"
                @click="handleComposerAddAction('commit')"
              >
                <GitCommitHorizontal :size="15" />
                <span>
                  <strong>提交并推送</strong>
                  <small>提交后更新当前分支并 push</small>
                </span>
              </button>
              <button
                class="codex-composer-add__user-task"
                type="button"
                @click="handleComposerAddAction('userTask')"
              >
                <ListChecks :size="15" />
                <span>
                  <strong>选择任务</strong>
                  <small>从任务列表选择一项交给 Codex 执行</small>
                </span>
              </button>
              <button
                class="codex-composer-add__development"
                type="button"
                @click="handleComposerAddAction('development')"
              >
                <Wrench :size="15" />
                <span>
                  <strong>资源</strong>
                  <small>Git、数据库、部署、服务器、网址和 App</small>
                </span>
              </button>
              <button
                class="codex-composer-add__bug"
                type="button"
                @click="handleComposerAddAction('bug')"
              >
                <Bug :size="15" />
                <span>
                  <strong>关联 Bug</strong>
                  <small>附加禅道缺陷上下文</small>
                </span>
              </button>
              <button
                class="codex-composer-add__note"
                type="button"
                @click="handleComposerAddAction('note')"
              >
                <NotebookPen :size="15" />
                <span>
                  <strong>速记</strong>
                  <small>选择速记内容作为上下文</small>
                </span>
              </button>
              <p class="codex-composer-add__section">内置 MCP</p>
              <button
                v-for="definition in BUILTIN_MCP_CATALOG"
                :key="definition.id"
                class="codex-composer-add__mcp"
                :class="{
                  'codex-composer-add__mcp--selected':
                    selectedBuiltinMcpIds.includes(definition.id),
                }"
                type="button"
                :aria-pressed="
                  selectedBuiltinMcpIds.includes(definition.id)
                "
                :title="`${definition.name} · ${definition.id}`"
                @click="toggleBuiltinMcp(definition.id)"
              >
                <PackageCheck
                  v-if="definition.id === 'capability_set_update'"
                  :size="15"
                />
                <Globe2 v-else :size="15" />
                <span>
                  <strong>{{ definition.name }}</strong>
                  <small>{{ definition.description }}</small>
                  <Check
                    v-if="selectedBuiltinMcpIds.includes(definition.id)"
                    class="codex-composer-add__mcp-check"
                    :size="13"
                  />
                </span>
              </button>
              <p class="codex-composer-add__section">插件</p>
              <button
                class="codex-composer-add__usage"
                type="button"
                @click="handleComposerAddAction('usage')"
              >
                <ChartNoAxesColumn :size="15" />
                <span>
                  <strong>用量统计</strong>
                  <small>查看 Token 使用情况</small>
                </span>
              </button>
              <button
                class="codex-composer-add__tasks"
                type="button"
                @click="handleComposerAddAction('tasks')"
              >
                <ListChecks :size="15" />
                <span>
                  <strong>任务记录</strong>
                  <small>查看当前会话执行历史</small>
                </span>
              </button>
            </section>
          </Transition>
        <Transition name="codex-run-settings">
          <section
            v-if="runSettingsOpen"
            ref="runSettingsPopover"
            class="codex-run-settings"
            aria-label="Codex 模型和推理强度"
          >
            <strong>{{ effortLabel(selectedEffort) }}</strong>
            <button
              class="codex-run-settings__model"
              type="button"
              :aria-expanded="runSettingsModelListOpen"
              @click="
                runSettingsModelListOpen = !runSettingsModelListOpen
              "
            >
              <span>
                {{
                  selectedModelInfo?.displayName ||
                  selectedModelInfo?.model
                }}
              </span>
              <ChevronRight :size="12" />
            </button>
            <div
              v-if="runSettingsModelListOpen"
              class="codex-run-settings__models"
              role="listbox"
              aria-label="选择模型"
            >
              <button
                v-for="option in modelOptions"
                :key="option.value"
                type="button"
                role="option"
                :aria-selected="option.value === selectedModel"
                @click="selectRunModel(option.value)"
              >
                <span>{{ option.label }}</span>
                <Check
                  v-if="option.value === selectedModel"
                  :size="12"
                />
              </button>
            </div>
            <div
              v-if="effortOptions.length"
              class="codex-effort-slider"
            >
              <input
                type="range"
                min="0"
                :max="Math.max(effortOptions.length - 1, 0)"
                step="1"
                :value="selectedEffortIndex"
                :disabled="
                  effortOptions.length <= 1 ||
                  activeSession?.status === 'running'
                "
                :style="{
                  '--effort-progress': effortProgress,
                }"
                aria-label="选择推理强度"
                @input="updateEffortFromSlider"
              />
              <span
                class="codex-effort-slider__markers"
                aria-hidden="true"
              >
                <i
                  v-for="(_, index) in effortOptions"
                  :key="index"
                  :class="{ active: index <= selectedEffortIndex }"
                />
              </span>
            </div>
          </section>
        </Transition>
        <Transition name="codex-access-settings">
          <section
            v-if="accessModeOpen"
            ref="accessModePopover"
            class="codex-access-settings"
            aria-label="选择 Codex 访问权限"
          >
            <header>应如何批准 Codex 操作？</header>
            <div
              class="codex-access-options"
              role="listbox"
              aria-label="访问权限"
            >
              <button
                v-for="option in accessModeOptions"
                :key="option.value"
                type="button"
                role="option"
                :aria-selected="
                  option.value === currentAccessMode
                "
                :class="{
                  'codex-access-option--full':
                    option.value === 'full',
                  'codex-access-option--selected':
                    option.value === currentAccessMode,
                }"
                @click="selectAccessMode(option.value)"
              >
                <span class="codex-access-option__icon">
                  <ShieldCheck
                    v-if="option.value === 'workspace'"
                    :size="16"
                  />
                  <CircleAlert v-else :size="16" />
                </span>
                <span class="codex-access-option__copy">
                  <strong>{{ option.label }}</strong>
                  <small>{{ option.description }}</small>
                </span>
                <Check
                  v-if="option.value === currentAccessMode"
                  :size="15"
                  class="codex-access-option__check"
                />
              </button>
            </div>
          </section>
        </Transition>
        <Transition name="codex-composer-menu">
          <section
            v-if="bugPickerOpen"
            ref="bugPicker"
            class="codex-composer-bug-picker"
            aria-label="关联禅道 Bug"
          >
            <header>
              <span>
                <Bug :size="15" />
                <strong>关联 Bug</strong>
              </span>
              <small v-if="zentao.connection.configured">
                {{ filteredBugChoices.length }}
                {{ bugSearchQuery.trim() ? '个结果' : '个 Bug' }}
              </small>
            </header>
            <label class="codex-composer-bug-picker__search">
              <Search :size="14" aria-hidden="true" />
              <input
                v-model="bugSearchQuery"
                type="search"
                placeholder="搜索 Bug 编号或标题"
                autocomplete="off"
              />
            </label>
            <div
              v-if="zentao.loading"
              class="codex-composer-bug-picker__state"
            >
              <UiFidgetSpinner :size="14" />
              正在读取 Bug
            </div>
            <p
              v-else-if="zentao.error"
              class="codex-composer-bug-picker__error"
            >
              {{ zentao.error }}
            </p>
            <p
              v-else-if="!zentao.connection.configured"
              class="codex-composer-bug-picker__state"
            >
              请先在「研发」中的 Bug 清单连接禅道
            </p>
            <div
              v-else-if="filteredBugChoices.length"
              class="codex-composer-bug-picker__list"
              role="listbox"
              :aria-label="
                bugSearchQuery.trim() ? 'Bug 搜索结果' : '全部 Bug'
              "
            >
              <button
                v-for="bug in filteredBugChoices"
                :key="bug.id"
                type="button"
                role="option"
                :title="`#${bug.remoteId} ${bug.title}`"
                :aria-selected="
                  linkedTaskBugs.some(
                    (linkedBug) => linkedBug.id === bug.id,
                  )
                "
                @click="selectBugForTask(bug)"
              >
                <span class="codex-composer-bug-picker__id">
                  #{{ bug.remoteId }}
                </span>
                <span class="codex-composer-bug-picker__copy">
                  <strong>{{ bug.title }}</strong>
                  <small>
                    {{ bug.productName || bug.projectName || '未分类' }}
                    · P{{ bug.priority || '-' }}
                    · 严重度 {{ bug.severity || '-' }}
                    · {{ zentaoBugStatusMeta(bug).label }}
                  </small>
                </span>
                <Check
                  v-if="
                    linkedTaskBugs.some(
                      (linkedBug) => linkedBug.id === bug.id,
                    )
                  "
                  :size="14"
                />
              </button>
            </div>
            <p v-else class="codex-composer-bug-picker__state">
              {{
                bugSearchQuery.trim()
                  ? '没有匹配的 Bug'
                  : '暂无可关联的 Bug'
              }}
            </p>
            <button
              v-if="linkedTaskBugs.length"
              class="codex-composer-bug-picker__clear"
              type="button"
              @click="clearSelectedBug"
            >
              取消关联当前 Bug
            </button>
          </section>
        </Transition>
        <Transition name="codex-composer-menu">
          <section
            v-if="notePickerOpen"
            ref="notePicker"
            class="codex-composer-bug-picker codex-composer-note-picker"
            aria-label="选择速记"
          >
            <header>
              <span>
                <NotebookPen :size="15" />
                <strong>选择速记</strong>
              </span>
              <small>{{ filteredNoteChoices.length }} 条记录</small>
            </header>
            <label class="codex-composer-bug-picker__search">
              <Search :size="14" aria-hidden="true" />
              <input
                v-model="noteSearchQuery"
                type="search"
                placeholder="搜索速记标题、内容或标签"
                autocomplete="off"
              />
            </label>
            <div
              v-if="filteredNoteChoices.length"
              class="codex-composer-bug-picker__list"
              role="listbox"
              aria-label="速记列表"
            >
              <button
                v-for="note in filteredNoteChoices"
                :key="note.id"
                class="codex-composer-note-option"
                type="button"
                role="option"
                :aria-selected="selectedNoteId === note.id"
                @click="selectNoteForTask(note)"
              >
                <span class="codex-composer-note-option__icon">
                  <NotebookPen :size="14" />
                </span>
                <span class="codex-composer-bug-picker__copy">
                  <strong>{{ note.title }}</strong>
                  <small>{{ notePreview(note) || '无内容预览' }}</small>
                  <em>
                    {{ noteUpdatedLabel(note) }}
                    <template v-if="note.tags.length">
                      · #{{ note.tags.slice(0, 2).join(' #') }}
                    </template>
                  </em>
                </span>
                <Check
                  v-if="selectedNoteId === note.id"
                  :size="14"
                />
              </button>
            </div>
            <p v-else class="codex-composer-bug-picker__state">
              {{
                noteSearchQuery.trim()
                  ? '没有匹配的速记'
                  : '暂无速记，请先在工具中的速记页面创建'
              }}
            </p>
            <button
              v-if="selectedNote"
              class="codex-composer-bug-picker__clear"
              type="button"
              @click="clearSelectedNote"
            >
              取消选择当前速记
            </button>
          </section>
        </Transition>
        <Transition name="codex-composer-menu">
          <section
            v-if="userTaskPickerOpen"
            ref="userTaskPicker"
            class="codex-composer-bug-picker codex-composer-user-task-picker"
            aria-label="选择任务"
          >
            <header>
              <span>
                <ListChecks :size="15" />
                <strong>选择任务</strong>
              </span>
              <small>
                已选 {{ selectedUserTasks.length }} /
                {{ filteredUserTaskChoices.length }}
              </small>
            </header>
            <label class="codex-composer-bug-picker__search">
              <Search :size="14" aria-hidden="true" />
              <input
                v-model="userTaskSearchQuery"
                type="search"
                placeholder="搜索任务说明或项目"
                autocomplete="off"
              />
            </label>
            <div
              v-if="filteredUserTaskChoices.length"
              class="codex-composer-bug-picker__list"
              role="listbox"
              aria-label="任务列表"
            >
              <button
                v-for="task in filteredUserTaskChoices"
                :key="task.id"
                class="codex-composer-note-option"
                type="button"
                role="option"
                :aria-selected="selectedUserTaskIds.includes(task.id)"
                @click="toggleUserTaskForExecution(task)"
              >
                <span class="codex-composer-note-option__icon">
                  <ListChecks :size="14" />
                </span>
                <span class="codex-composer-bug-picker__copy">
                  <strong :title="workTaskDisplayText(task)">
                    {{ workTaskListSummary(task) }}
                  </strong>
                  <em>
                    {{ task.project || '收件箱' }}
                    · {{ workTaskStatusLabel(task) }}
                  </em>
                </span>
                <Check
                  v-if="selectedUserTaskIds.includes(task.id)"
                  :size="14"
                />
              </button>
            </div>
            <p v-else class="codex-composer-bug-picker__state">
              {{
                userTaskSearchQuery.trim()
                  ? '没有匹配的任务'
                  : '暂无待执行任务，请先在任务页面创建'
              }}
            </p>
            <button
              v-if="selectedUserTask"
              class="codex-composer-bug-picker__clear"
              type="button"
              @click="clearSelectedUserTask"
            >
              取消选择当前任务
            </button>
          </section>
        </Transition>
        <Transition name="codex-composer-menu">
          <section
            v-if="gitCommitPickerOpen"
            ref="gitCommitPicker"
            class="codex-composer-bug-picker codex-git-commit-picker"
            aria-label="选择 Git 提交并推送项目"
          >
            <header>
              <span>
                <GitCommitHorizontal :size="15" />
                <strong>提交并推送</strong>
              </span>
              <button
                class="codex-git-commit-picker__select-all"
                type="button"
                :disabled="filteredGitCommitRepositories.length === 0"
                @click="toggleAllFilteredGitCommitRepositories"
              >
                {{
                  allFilteredGitCommitRepositoriesSelected
                    ? '取消全选'
                    : '全选'
                }}
              </button>
            </header>
            <label class="codex-composer-bug-picker__search">
              <Search :size="14" aria-hidden="true" />
              <input
                v-model="gitCommitSearchQuery"
                type="search"
                placeholder="搜索 Git 项目名称或路径"
                autocomplete="off"
              />
            </label>
            <div
              v-if="filteredGitCommitRepositories.length"
              class="codex-composer-bug-picker__list"
              role="listbox"
              aria-label="Git 项目列表"
              aria-multiselectable="true"
            >
              <button
                v-for="repository in filteredGitCommitRepositories"
                :key="repository.id"
                type="button"
                role="option"
                :aria-selected="
                  gitCommitRepositoryIds.includes(repository.id)
                "
                @click="toggleGitCommitRepository(repository.id)"
              >
                <span class="codex-git-commit-picker__icon">
                  <GitBranch :size="14" />
                </span>
                <span class="codex-composer-bug-picker__copy">
                  <strong>{{ repository.name }}</strong>
                  <small>{{ repository.category }} · {{ repository.path }}</small>
                </span>
                <Check
                  v-if="gitCommitRepositoryIds.includes(repository.id)"
                  :size="14"
                />
              </button>
            </div>
            <p v-else class="codex-composer-bug-picker__state">
              {{
                gitCommitSearchQuery.trim()
                  ? '没有匹配的 Git 项目'
                  : '当前工作空间还没有本地 Git 项目，请先在“研发 → Git 仓库”添加'
              }}
            </p>
            <footer class="codex-development-resource-picker__footer">
              <span
                :title="
                  selectedGitCommitRepositories
                    .map((repository) => repository.name)
                    .join('、')
                "
              >
                {{
                  selectedGitCommitRepositories.length
                    ? `已选 ${selectedGitCommitRepositories.length} 个仓库：${selectedGitCommitRepositories
                        .map((repository) => repository.name)
                        .join('、')}`
                    : '请选择一个或多个 Git 项目'
                }}
              </span>
              <UiButton
                variant="primary"
                size="sm"
                :disabled="selectedGitCommitRepositories.length === 0"
                @click="submitGitCommitTask"
              >
                {{
                  gitCommitTaskWillQueue
                    ? '加入队列'
                    : selectedGitCommitRepositories.length > 1
                      ? '批量提交并推送'
                      : '提交并推送'
                }}
              </UiButton>
            </footer>
          </section>
        </Transition>
        <Transition name="codex-composer-menu">
          <section
            v-if="developmentPickerOpen"
            ref="developmentPicker"
            class="codex-composer-bug-picker codex-development-resource-picker"
            aria-label="选择资源"
          >
            <header>
              <span>
                <Wrench :size="15" />
                <strong>资源</strong>
              </span>
              <small>
                已选 {{ selectedDevelopmentResources.length }} 项
              </small>
            </header>
            <UiSegmentedControl
              :model-value="developmentResourceKind"
              :items="developmentResourceKindItems"
              aria-label="资源类型"
              @update:model-value="
                selectDevelopmentResourceKind(
                  $event as DevelopmentResourceKind,
                )
              "
            />
            <label class="codex-composer-bug-picker__search">
              <Search :size="14" aria-hidden="true" />
              <input
                v-model="developmentSearchQuery"
                type="search"
                placeholder="搜索名称、地址或路径"
                autocomplete="off"
              />
            </label>
            <p
              v-if="developmentResourcesError"
              class="codex-development-resource-picker__notice"
            >
              {{ developmentResourcesError }}
            </p>
            <div
              v-if="
                developmentResourcesLoading &&
                activeDevelopmentResources.length === 0
              "
              class="codex-composer-bug-picker__state"
            >
              <UiFidgetSpinner :size="14" />
              正在读取资源
            </div>
            <div
              v-else-if="filteredDevelopmentResources.length"
              class="codex-composer-bug-picker__list"
              role="listbox"
              aria-label="资源列表"
              aria-multiselectable="true"
            >
              <button
                v-for="resource in filteredDevelopmentResources"
                :key="resource.key"
                class="codex-development-resource-option"
                type="button"
                role="option"
                :aria-selected="
                  developmentResourceSelected(resource)
                "
                @click="toggleDevelopmentResource(resource)"
              >
                <ShortcutVisual
                  v-if="resource.iconUrls?.length"
                  :sources="resource.iconUrls"
                  :mode="
                    resource.kind === 'application'
                      ? 'application'
                      : 'website'
                  "
                  :size="24"
                />
                <span
                  v-else-if="resource.iconUrl"
                  class="codex-development-resource-option__asset"
                >
                  <img :src="resource.iconUrl" alt="" />
                </span>
                <span
                  v-else
                  class="codex-development-resource-option__icon"
                >
                  <component
                    :is="developmentResourceIcon(resource.kind)"
                    :size="14"
                  />
                </span>
                <span class="codex-composer-bug-picker__copy">
                  <strong>{{ resource.name }}</strong>
                  <small>{{ resource.meta }}</small>
                </span>
                <Check
                  v-if="developmentResourceSelected(resource)"
                  :size="14"
                />
              </button>
            </div>
            <p v-else class="codex-composer-bug-picker__state">
              {{
                developmentSearchQuery.trim()
                  ? '没有匹配的资源'
                  : `暂无${developmentResourceKindLabel(
                      developmentResourceKind,
                    )}`
              }}
            </p>
            <footer
              v-if="selectedDevelopmentResources.length"
              class="codex-development-resource-picker__footer"
            >
              <span>
                {{ selectedDevelopmentResources.length }} 项已加入上下文
              </span>
              <button
                type="button"
                @click="developmentPickerOpen = false"
              >
                完成
              </button>
            </footer>
          </section>
        </Transition>
        <div
          class="codex-composer__box"
          :class="{
            'codex-composer__box--dragging': attachmentDragActive,
          }"
          @dragenter="handleAttachmentDragEnter"
          @dragover="handleAttachmentDragOver"
          @dragleave="attachmentDragActive = false"
          @drop="handleAttachmentDrop"
        >
          <input
            ref="attachmentInput"
            class="codex-composer__file-input"
            type="file"
            multiple
            tabindex="-1"
            aria-hidden="true"
            @change="handleAttachmentInput"
          />
          <div
            v-if="linkedTaskBugs.length"
            class="codex-composer-bug-context"
          >
            <Bug :size="14" aria-hidden="true" />
            <span
              :title="
                linkedTaskBugs
                  .map((bug) => `#${bug.remoteId} ${bug.title}`)
                  .join('\n')
              "
            >
              <strong>#{{ linkedTaskBugs[0].remoteId }}</strong>
              {{ linkedTaskBugs[0].title }}
              <small v-if="linkedTaskBugs.length > 1">
                +{{ linkedTaskBugs.length - 1 }}
              </small>
            </span>
            <button
              type="button"
              aria-label="取消关联 Bug"
              title="取消关联"
              @click="clearSelectedBug"
            >
              <X :size="13" />
            </button>
          </div>
          <div
            v-if="selectedNote"
            class="codex-composer-bug-context codex-composer-note-context"
          >
            <NotebookPen :size="14" aria-hidden="true" />
            <span :title="selectedNote.content">
              <strong>速记</strong>
              {{ selectedNote.title }}
            </span>
            <button
              type="button"
              aria-label="取消选择速记"
              title="取消选择"
              @click="clearSelectedNote"
            >
              <X :size="13" />
            </button>
          </div>
          <div
            v-if="pendingDevelopmentBranch"
            class="codex-composer-bug-context codex-composer-branch-context"
          >
            <GitBranch :size="14" aria-hidden="true" />
            <span :title="pendingDevelopmentBranch">
              <strong>新增分支</strong>
              {{ pendingDevelopmentBranch }}
            </span>
            <button
              type="button"
              aria-label="取消新增分支开发"
              title="取消"
              @click="clearPendingDevelopmentBranch"
            >
              <X :size="13" />
            </button>
          </div>
          <div
            v-if="selectedDevelopmentResources.length"
            class="codex-composer-bug-context codex-composer-resource-context"
          >
            <Wrench :size="14" aria-hidden="true" />
            <span
              :title="
                selectedDevelopmentResources
                  .map((resource) => resource.name)
                  .join('\n')
              "
            >
              <strong>资源</strong>
              {{ selectedDevelopmentResources[0].name }}
              <small v-if="selectedDevelopmentResources.length > 1">
                +{{ selectedDevelopmentResources.length - 1 }}
              </small>
            </span>
            <button
              type="button"
              aria-label="取消选择资源"
              title="取消选择"
              @click="clearDevelopmentResources"
            >
              <X :size="13" />
            </button>
          </div>
          <div
            v-if="selectedBuiltinMcps.length"
            class="codex-composer-bug-context codex-composer-mcp-context"
          >
            <PackageCheck :size="14" aria-hidden="true" />
            <span
              :title="
                selectedBuiltinMcps
                  .map((definition) => definition.name)
                  .join('\n')
              "
            >
              <strong>内置 MCP</strong>
              {{ selectedBuiltinMcps[0].name }}
              <small v-if="selectedBuiltinMcps.length > 1">
                +{{ selectedBuiltinMcps.length - 1 }}
              </small>
            </span>
            <button
              type="button"
              aria-label="取消选择内置 MCP"
              title="取消选择"
              @click="clearBuiltinMcps"
            >
              <X :size="13" />
            </button>
          </div>
          <div
            v-if="selectedUserTask"
            class="codex-composer-bug-context codex-composer-user-task-context"
          >
            <ListChecks :size="14" aria-hidden="true" />
            <span :title="selectedUserTask.description || selectedUserTask.title">
              <strong>任务</strong>
              {{ selectedUserTask.title }}
              <small v-if="selectedUserTasks.length > 1">
                +{{ selectedUserTasks.length - 1 }}
              </small>
            </span>
            <button
              type="button"
              aria-label="取消选择任务"
              title="取消选择"
              @click="clearSelectedUserTask"
            >
              <X :size="13" />
            </button>
          </div>
          <div
            v-if="pendingAttachments.length"
            class="codex-pending-attachments"
            aria-label="待发送附件"
          >
            <div
              v-for="attachment in pendingAttachments"
              :key="attachment.localId"
              class="codex-pending-attachment"
              :class="{
                'codex-pending-attachment--error': attachment.error,
              }"
            >
              <button
                v-if="
                  attachment.kind === 'image' &&
                  attachment.previewUrl
                "
                class="codex-pending-attachment__preview codex-pending-attachment__preview-button"
                type="button"
                :aria-label="`预览图片 ${attachment.name}`"
                :title="`预览 ${attachment.name}`"
                @click="openPendingImageAttachmentPreview(attachment)"
              >
                <img
                  :src="attachment.previewUrl"
                  :alt="attachment.name"
                />
              </button>
              <span
                v-else
                class="codex-pending-attachment__preview"
              >
                <FileImage
                  v-if="attachment.kind === 'image'"
                  :size="17"
                />
                <FileText v-else :size="17" />
              </span>
              <span class="codex-pending-attachment__copy">
                <strong :title="attachment.name">
                  {{ attachment.name }}
                </strong>
                <small>
                  {{
                    attachment.uploading
                      ? '上传中…'
                      : attachment.error ||
                        formatFileSize(attachment.size)
                  }}
                </small>
              </span>
              <UiFidgetSpinner
                v-if="attachment.uploading"
                :size="13"
              />
              <button
                v-else
                class="codex-pending-attachment__remove"
                type="button"
                :aria-label="`移除附件 ${attachment.name}`"
                title="移除附件"
                @click="removeAttachment(attachment.localId)"
              >
                <X :size="13" />
              </button>
            </div>
          </div>
          <textarea
            ref="composer"
            v-model="draft"
            rows="2"
            :aria-label="composerPlaceholder"
            :placeholder="composerPlaceholder"
            :disabled="!bridgeReady"
            @keydown="handleComposerKeydown"
            @paste="handleComposerPaste"
            @input="handleComposerInput"
          />
          <div class="codex-composer__footer">
            <div class="codex-composer__leading">
              <button
                class="codex-composer-add-trigger"
                type="button"
                aria-label="添加文件和上下文"
                title="添加"
                :aria-expanded="composerAddMenuOpen"
                :disabled="!bridgeReady"
                @click="toggleComposerAddMenu"
              >
                <Plus :size="15" />
              </button>
              <button
                ref="accessMode"
                class="codex-composer-access"
                :class="{
                  'codex-composer-access--full':
                    currentAccessMode === 'full',
                }"
                type="button"
                aria-haspopup="listbox"
                :aria-expanded="accessModeOpen"
                :disabled="activeSession?.status === 'running'"
                :title="
                  currentAccessMode === 'full'
                    ? 'Codex 可访问工作目录外的文件和互联网'
                    : 'Codex 仅在工作目录内读写文件和执行命令'
                "
                @click="toggleAccessMode"
              >
                <CircleAlert
                  v-if="currentAccessMode === 'full'"
                  :size="14"
                />
                <ShieldCheck v-else :size="14" />
                {{ currentAccessModeLabel }}
              </button>
            </div>
            <div class="codex-composer__actions">
              <div
                v-if="modelOptions.length"
                ref="runSettings"
                class="codex-run-config"
              >
                <button
                  class="codex-run-trigger"
                  type="button"
                  :aria-label="`模型和推理强度：${
                    selectedModelInfo?.displayName ||
                    selectedModelInfo?.model
                  } ${effortLabel(selectedEffort)}`"
                  :aria-expanded="runSettingsOpen"
                  :disabled="activeSession?.status === 'running'"
                  @click="toggleRunSettings"
                >
                  <span v-if="runSettingsOpen">选择推理强度</span>
                  <template v-else>
                    <span class="codex-run-trigger__model">
                      {{
                        selectedModelInfo?.displayName ||
                        selectedModelInfo?.model
                      }}
                    </span>
                    <span
                      v-if="effortOptions.length"
                      class="codex-run-trigger__effort"
                    >
                      {{ effortLabel(selectedEffort) }}
                    </span>
                  </template>
                  <ChevronDown :size="11" />
                </button>
              </div>
              <span
                v-else-if="modelsLoading"
                class="codex-model-loading"
              >
                读取模型…
              </span>
              <span
                v-else-if="modelsError"
                class="codex-model-loading"
                :title="modelsError"
              >
                默认模型
              </span>
              <button
                v-if="
                  activeSession?.status === 'running' && !canSend
                "
                type="button"
                :disabled="interruptingTaskId === runningTask?.id"
                :aria-label="
                  interruptingTaskId === runningTask?.id
                    ? '正在停止 Codex 任务'
                    : '停止 Codex 任务'
                "
                :title="
                  interruptingTaskId === runningTask?.id
                    ? '正在停止'
                    : '停止'
                "
                @click="interruptTask"
              >
                <UiFidgetSpinner
                  v-if="interruptingTaskId === runningTask?.id"
                  :size="14"
                />
                <Square v-else :size="14" />
              </button>
              <button
                v-else
                type="button"
                :aria-label="
                  activeSession?.status === 'running'
                    ? '加入任务队列'
                    : '发送消息'
                "
                :title="
                  activeSession?.status === 'running'
                    ? '加入队列'
                    : '发送'
                "
                :disabled="!canSend"
                @click="sendMessage"
              >
                <ArrowUp :size="16" />
              </button>
            </div>
          </div>
        </div>
        </div>
      </footer>
    </section>

    <aside
      ref="taskPanel"
      class="codex-tasks"
      :class="{ 'codex-tasks--open': taskPanelOpen }"
    >
      <header class="codex-tasks__header">
        <div>
          <small>任务日志</small>
          <strong>任务记录</strong>
        </div>
        <button
          class="codex-panel-close"
          type="button"
          aria-label="关闭任务记录"
          @click="taskPanelOpen = false"
        >
          <X :size="15" />
        </button>
      </header>

      <div class="codex-task-stats">
        <span><strong>{{ sessionStats.tasks }}</strong>任务</span>
        <span><strong>{{ sessionStats.commands }}</strong>命令</span>
        <span><strong>{{ sessionStats.files }}</strong>文件</span>
      </div>

      <div v-if="activeTasks.length" class="codex-task-list">
        <article
          v-for="task in pagedTasks"
          :key="task.id"
          class="codex-task"
          :data-codex-task-card-id="task.id"
          role="button"
          tabindex="0"
          :aria-label="`跳转到任务“${
            codexTaskDisplayText(task)
          }”的执行位置`"
          @click="jumpToTaskExecution(task)"
          @keydown.enter.prevent="jumpToTaskExecution(task)"
          @keydown.space.prevent="jumpToTaskExecution(task)"
        >
          <header :class="`codex-task__header--${task.status}`">
            <component
              :is="statusIcon(task)"
              :size="14"
            />
            <strong>{{ statusLabel(task) }}</strong>
            <time>
              {{
                task.status === 'running'
                  ? taskElapsedLabel(task)
                  : formatTime(task.startedAt)
              }}
            </time>
          </header>
          <p>{{ codexTaskDisplayText(task) }}</p>
          <div>
            <span class="codex-task-stat codex-task-stat--items">
              {{ task.itemCount }} 项
            </span>
            <span
              v-if="task.commandCount"
              class="codex-task-stat codex-task-stat--commands"
            >
              {{ task.commandCount }} 命令
            </span>
            <span
              v-if="task.fileChangeCount"
              class="codex-task-stat codex-task-stat--files"
            >
              {{ task.fileChangeCount }} 文件
            </span>
            <span
              v-if="task.durationMs || task.status === 'running'"
              class="codex-task-stat codex-task-stat--duration"
            >
              {{
                task.status === 'running'
                  ? `已用时 ${taskElapsedLabel(task)}`
                  : formatDuration(task.durationMs)
              }}
            </span>
            <span
              v-if="task.totalTokens"
              class="codex-task-stat codex-task-stat--tokens"
            >
              {{ task.totalTokens }} tokens
            </span>
            <span
              v-if="taskZentaoBugIds(task).length"
              class="codex-task-stat codex-task-stat--bugs"
            >
              {{ taskZentaoBugIds(task).length }} 个 Bug
            </span>
            <span
              v-if="task.zentaoAutomationCase"
              class="codex-task-stat codex-task-stat--automation"
            >
              自动化用例
            </span>
            <button
              v-if="task.zentaoPushError"
              class="codex-zentao-status codex-zentao-status--error codex-zentao-retry"
              type="button"
              @click="updateZentaoResolution(task)"
            >
              更新失败 · 重试
            </button>
            <span
              v-else-if="task.zentaoPushedAt"
              class="codex-zentao-status codex-zentao-status--success"
            >
              修复备注已上传 · 待验证
            </span>
            <span
              v-else-if="task.zentaoLocalSavedAt"
              class="codex-zentao-status"
            >
              修复备注已生成 · 待上传
            </span>
            <span
              v-else-if="taskZentaoBugIds(task).length > 0"
              class="codex-zentao-status"
            >
              待上传修复备注
            </span>
          </div>
          <div
            v-if="isZentaoTestTask(task) || task.zentaoAutomationCase"
            class="codex-task__zentao-actions"
            @click.stop
            @keydown.stop
          >
            <button
              type="button"
              :title="`打开 Bug #${taskZentaoTestRemoteId(task)} 详情`"
              @click="openTaskZentaoBug(task)"
            >
              <Bug :size="13" />
              关联 Bug 单
            </button>
            <button
              v-if="isZentaoTestTask(task)"
              type="button"
              :disabled="!canOpenTaskTestResult(task)"
              :title="
                canOpenTaskTestResult(task)
                  ? '打开本次 Codex 测试结果'
                  : '测试结果尚未生成'
              "
              @click="openTaskTestResult(task)"
            >
              <Images :size="13" />
              测试结果
            </button>
          </div>
        </article>
      </div>

      <div v-else class="codex-tasks__empty">
        当前会话还没有任务记录
      </div>

      <UiPagination
        :page="taskPage"
        :total="activeTasks.length"
        label="Codex 任务分页"
        compact
        @update:page="setTaskPage"
      />
    </aside>

    <Teleport to="body">
      <Transition name="codex-session-context-menu">
        <div
          v-if="sessionContextMenuOpen && contextMenuSession"
          ref="sessionContextMenu"
          class="codex-session-context-menu"
          role="menu"
          aria-label="会话操作"
          :style="{
            left: `${contextMenuX}px`,
            top: `${contextMenuY}px`,
          }"
          @contextmenu.prevent
        >
          <button
            type="button"
            role="menuitem"
            @click="renameContextMenuSession"
          >
            <SquarePen :size="15" />
            <span>重命名</span>
          </button>
          <button
            type="button"
            role="menuitem"
            @click="toggleContextMenuSessionPinned"
          >
            <Pin
              :size="15"
              :fill="contextMenuSession.pinned ? 'currentColor' : 'none'"
            />
            <span>
              {{ contextMenuSession.pinned ? '取消置顶' : '置顶' }}
            </span>
          </button>
          <button
            type="button"
            role="menuitem"
            :disabled="contextMenuSession.status === 'running'"
            :title="
              contextMenuSession.status === 'running'
                ? '任务运行中，停止后才能归档'
                : '归档对话'
            "
            @click="archiveContextMenuSession"
          >
            <Archive :size="15" />
            <span>归档</span>
          </button>
          <button
            class="codex-session-context-menu__danger"
            type="button"
            role="menuitem"
            :disabled="contextMenuSession.status === 'running'"
            :title="
              contextMenuSession.status === 'running'
                ? '任务运行中，停止后才能删除'
                : '删除会话'
            "
            @click="deleteContextMenuSession"
          >
            <Trash2 :size="15" />
            <span>删除</span>
          </button>
        </div>
      </Transition>
    </Teleport>

    <ZentaoTestResultDialog
      v-if="taskTestResult"
      :bug="taskTestResult.bug"
      :result="taskTestResult.result"
      :publishing-note="publishingTaskTestNote"
      @close="closeTaskTestResult"
      @sync-note="publishTaskTestResultComment"
    />

    <UiDialog
      v-if="developmentBranchDialogOpen"
      title="新增分支开发"
      description="只对下一次 Codex 任务生效。确认后，Codex 才会从当前 HEAD 创建并切换到指定分支。"
      size="wide"
      height="compact"
      initial-focus="#codex-development-branch"
      @close="closeDevelopmentBranchDialog"
    >
      <form
        id="codex-development-branch-form"
        class="codex-branch-form"
        @submit.prevent="confirmDevelopmentBranch"
      >
        <label for="codex-development-branch">
          <span>分支名称</span>
          <UiInput
            id="codex-development-branch"
            v-model="developmentBranchNameDraft"
            :invalid="Boolean(developmentBranchNameError)"
            maxlength="120"
            autocomplete="off"
            spellcheck="false"
            placeholder="例如 feature/codex-login"
            @input="developmentBranchNameError = ''"
          />
        </label>
        <div class="codex-branch-form__current">
          <GitBranch :size="14" aria-hidden="true" />
          <span>
            当前分支：
            <strong>{{ activeSessionBranch || '发送后由 Codex 检查' }}</strong>
          </span>
        </div>
        <p class="codex-branch-form__hint">
          目标分支已存在、当前目录不是 Git 仓库或工作区状态不安全时，Codex
          会停止并报告，不会覆盖已有分支。
        </p>
        <p
          v-if="developmentBranchNameError"
          class="codex-branch-form__error"
          role="alert"
        >
          {{ developmentBranchNameError }}
        </p>
      </form>

      <template #footer>
        <UiButton size="lg" @click="closeDevelopmentBranchDialog">
          取消
        </UiButton>
        <UiButton
          variant="primary"
          size="lg"
          type="submit"
          form="codex-development-branch-form"
        >
          <GitBranch :size="14" />
          确认新增
        </UiButton>
      </template>
    </UiDialog>

    <UiDialog
      v-if="editingQueueTask"
      title="编辑排队消息"
      size="wide"
      height="compact"
      initial-focus="#codex-queue-edit"
      @close="closeQueueEdit"
    >
      <div class="codex-queue-editor">
        <UiTextarea
          id="codex-queue-edit"
          v-model="queueEditDraft"
          :rows="8"
          maxlength="12000"
          aria-label="编辑排队消息"
        />
      </div>
      <template #footer>
        <UiButton size="lg" @click="closeQueueEdit">取消</UiButton>
        <UiButton
          variant="primary"
          size="lg"
          :disabled="!queueEditDraft.trim()"
          @click="saveQueueEdit"
        >
          保存修改
        </UiButton>
      </template>
    </UiDialog>

    <UiDialog
      v-if="createProjectOpen"
      title="创建项目"
      description="选择本机文件夹或工作空间中的工作目录，新建一个可继续对话的 Codex 项目。"
      size="wide"
      height="standard"
      max-height="min(680px, calc(100dvh - 32px))"
      initial-focus="#codex-project-name"
      @close="closeCreateProject"
    >
      <form
        id="codex-create-project-form"
        class="codex-project-form"
        @submit.prevent="submitCreateProject"
      >
        <label class="codex-project-name" for="codex-project-name">
          <Folder :size="17" aria-hidden="true" />
          <input
            id="codex-project-name"
            v-model="projectName"
            type="text"
            maxlength="40"
            autocomplete="off"
            placeholder="项目名称"
          />
        </label>

        <section class="codex-project-source">
          <span class="codex-project-source__label">项目来源</span>
          <div
            class="codex-project-source__card"
            :class="{
              'codex-project-source__card--compact':
                projectSourceMode === 'folder',
            }"
          >
            <UiSegmentedControl
              :model-value="projectSourceMode"
              :items="projectSourceItems"
              aria-label="选择项目源位置方式"
              @update:model-value="
                projectSourceMode = $event as
                  | 'folder'
                  | 'workDirectory'
              "
            />

            <button
              v-if="projectSourceMode === 'folder'"
              class="codex-project-folder"
              :class="{
                'codex-project-folder--selected':
                  Boolean(projectFolderPath),
              }"
              type="button"
              :disabled="choosingProjectFolder"
              @click="chooseProjectFolder"
            >
              <span class="codex-project-folder__icon">
                <UiFidgetSpinner
                  v-if="choosingProjectFolder"
                  :size="17"
                />
                <FolderOpen v-else :size="17" />
              </span>
              <span class="codex-project-folder__copy">
                <strong>
                  {{
                    projectFolderPath
                      ? '已选择文件夹'
                      : '在此电脑上添加文件夹'
                  }}
                </strong>
                <small :title="projectFolderPath || undefined">
                  {{
                    projectFolderPath ||
                    '选择本机任意文件夹作为项目源目录'
                  }}
                </small>
              </span>
              <span class="codex-project-folder__action">
                {{ projectFolderPath ? '更换' : '添加' }}
              </span>
            </button>

            <div v-else class="codex-project-work-directories">
              <button
                v-for="directory in workspaceDirectories"
                :key="directory.id"
                type="button"
                :class="{
                  'codex-project-work-directory--selected':
                    directory.path === projectWorkDirectoryPath,
                }"
                @click="selectProjectWorkDirectory(directory)"
              >
                <Folder :size="16" />
                <span>
                  <strong>{{ directory.name }}</strong>
                  <small>{{ directory.path }}</small>
                </span>
                <Check
                  v-if="directory.path === projectWorkDirectoryPath"
                  :size="14"
                />
              </button>
              <p v-if="workspaceDirectories.length === 0">
                当前工作空间还没有工作目录，请切换到“文件夹”选择本机目录。
              </p>
            </div>
          </div>
        </section>

        <p v-if="projectError" class="codex-project-error" role="alert">
          {{ projectError }}
        </p>
      </form>

      <template #footer>
        <UiButton size="lg" @click="closeCreateProject">
          取消
        </UiButton>
        <UiButton
          variant="primary"
          size="lg"
          type="submit"
          form="codex-create-project-form"
          :disabled="choosingProjectFolder"
        >
          创建项目
        </UiButton>
      </template>
    </UiDialog>

    <ArchivedCodexDialog
      v-if="archiveDialogOpen"
      :sessions="archivedSessions"
      @close="archiveDialogOpen = false"
      @restore="unarchiveSession"
      @delete="deleteArchivedSession"
      @delete-all="deleteAllArchivedSessions"
    />

    <UiDialog
      v-if="deleteSessionTarget"
      title="删除会话？"
      :description="`「${deleteSessionTarget.title}」及 ${deleteSessionTarget.tasks.length} 条任务记录将从本机移除，此操作不可撤销。`"
      height="auto"
      @close="deleteSessionTarget = null"
    >
      <div class="codex-session-delete-confirm">
        <p>如果该会话仍在后台运行，请先在会话中停止任务。</p>
      </div>

      <template #footer>
        <UiButton size="lg" @click="deleteSessionTarget = null">
          取消
        </UiButton>
        <UiButton
          variant="danger"
          size="lg"
          @click="confirmDeleteSession"
        >
          <Trash2 :size="14" />
          删除会话
        </UiButton>
      </template>
    </UiDialog>

    <UiDialog
      v-if="imageAttachmentPreview"
      title="图片预览"
      :description="imageAttachmentPreview.name"
      size="extra-wide"
      height="tall"
      scroll-mode="body"
      @close="closeImageAttachmentPreview"
    >
      <div class="codex-image-preview">
        <div
          v-if="imageAttachmentPreview.loading"
          class="codex-image-preview__state"
        >
          <UiFidgetSpinner :size="20" />
          正在加载图片…
        </div>
        <img
          v-else-if="imageAttachmentPreview.url"
          :src="imageAttachmentPreview.url"
          :alt="imageAttachmentPreview.name"
        />
        <p
          v-else
          class="codex-image-preview__state is-error"
          role="alert"
        >
          {{ imageAttachmentPreview.error || '图片加载失败' }}
        </p>
      </div>

      <template #footer>
        <UiButton
          size="lg"
          @click="closeImageAttachmentPreview"
        >
          关闭
        </UiButton>
      </template>
    </UiDialog>

    <UiDialog
      v-if="fileChangePreview"
      :title="fileChangePreview.title"
      description="查看本次任务记录的逐文件变更。"
      size="wide"
      height="tall"
      @close="fileChangePreview = null"
    >
      <div class="codex-file-diff-list">
        <section
          v-for="change in highlightedFileChanges"
          :key="change.path"
          class="codex-file-diff"
        >
          <header>
            <code>{{ displayFileChangePath(change.path) }}</code>
            <span>{{ change.additions }} 行新增 · {{ change.deletions }} 行删除</span>
          </header>
          <pre v-if="change.diff"><code><span
            v-for="(line, index) in change.lines"
            :key="`${change.path}:${index}`"
            :class="line.className"
          ><span
            class="codex-diff-line__marker"
            aria-hidden="true"
          >{{ line.prefix || ' ' }}</span><span
            class="codex-diff-line__code"
            v-html="line.html"
          /></span></code></pre>
          <p v-else>这条历史记录没有保存 diff 内容。</p>
        </section>
      </div>
    </UiDialog>

    <UiConfirmDialog
      v-if="undoFileChangeTarget"
      title="撤销文件变更？"
      :description="`将尝试反向应用 ${undoFileChangeTarget.changes.length} 个文件的补丁。`"
      warning="只有文件当前内容仍与任务记录一致时才能撤销；如果之后又修改过，操作会安全失败，不会覆盖新改动。"
      confirm-label="撤销"
      busy-label="正在撤销…"
      :busy="undoingFileChanges"
      @close="undoFileChangeTarget = null"
      @confirm="confirmUndoFileChanges"
    >
      <code class="codex-file-undo-list">
        {{
          undoFileChangeTarget.changes
            .map((change) => displayFileChangePath(change.path))
            .join('\n')
        }}
      </code>
    </UiConfirmDialog>

    <UiDialog
      v-if="usageOpen"
      title="Token 用量"
      :description="`优先读取本机 CC Switch 数据，读取失败时使用 ${PRODUCT_NAME}自有统计。`"
      size="wide"
      scroll-mode="body"
      max-height="min(560px, calc(100dvh - 32px))"
      @close="usageOpen = false"
    >
      <div class="codex-usage-dialog">
        <div class="codex-usage-toolbar">
          <UiSegmentedControl
            :model-value="usageRange"
            :items="usageRangeItems"
            aria-label="用量时间范围"
            @update:model-value="
              usageRange = $event as UsageRange
            "
          />
          <span
            v-if="usageSnapshot"
            class="codex-usage-source"
            :class="{
              'codex-usage-source--fallback':
                usageSnapshot.source === 'workcove',
            }"
          >
            {{
              usageSnapshot.source === 'cc-switch'
                ? 'CC Switch 本地数据'
                : `${PRODUCT_NAME}自有统计`
            }}
          </span>
        </div>

        <div v-if="usageLoading" class="codex-usage-loading">
          <UiFidgetSpinner :size="16" />
          正在读取用量…
        </div>

        <template v-else-if="usageSnapshot">
          <div class="codex-usage-grid">
            <article>
              <span>总成本</span>
              <strong>{{ formatUsageCost(usageSnapshot.costUsd) }}</strong>
              <small>
                {{
                  usageSnapshot.costUsd === null
                    ? '自有统计暂不计算费用'
                    : '按 CC Switch 模型价格计算'
                }}
              </small>
            </article>
            <article>
              <span>总请求数</span>
              <strong>
                {{ formatUsageCount(usageSnapshot.requestCount) }}
              </strong>
              <small>
                成功 {{ formatUsageCount(usageSnapshot.successCount) }}
              </small>
            </article>
            <article>
              <span>真实消耗 Tokens</span>
              <strong>
                {{ formatUsageTokens(usageSnapshot.totalTokens) }}
              </strong>
              <small>输入 + 输出</small>
            </article>
            <article>
              <span>缓存命中率</span>
              <strong>
                {{ formatUsageRate(usageSnapshot.cacheHitRate) }}
              </strong>
              <small>缓存读取 / 输入 Tokens</small>
            </article>
          </div>

          <div class="codex-usage-breakdown">
            <span>
              输入
              <strong>
                {{ formatUsageTokens(usageSnapshot.inputTokens) }}
              </strong>
            </span>
            <span>
              输出
              <strong>
                {{ formatUsageTokens(usageSnapshot.outputTokens) }}
              </strong>
            </span>
            <span>
              缓存读取
              <strong>
                {{ formatUsageTokens(usageSnapshot.cacheReadTokens) }}
              </strong>
            </span>
            <span>
              缓存写入
              <strong>
                {{ formatUsageTokens(usageSnapshot.cacheCreationTokens) }}
              </strong>
            </span>
          </div>

          <TokenUsageCharts :snapshot="usageSnapshot" />

          <p
            v-if="usageSnapshot.reason"
            class="codex-usage-note"
          >
            {{ usageSnapshot.reason }}
          </p>
          <p class="codex-usage-updated">
            更新于 {{ formatUsageUpdated(usageSnapshot.updatedAt) }}
          </p>
        </template>

        <p v-else class="codex-usage-error">
          {{ usageError || '暂无用量数据' }}
        </p>
      </div>
    </UiDialog>

  </section>
</template>

<style scoped>
.codex-workspace {
  position: relative;
  display: grid;
  height: 100%;
  min-height: 0;
  overflow: hidden;
  grid-template-columns: 296px minmax(0, 1fr);
  background: var(--canvas-raised);
  border-top: 1px solid var(--line-soft);
}

.codex-sessions,
.codex-tasks {
  display: flex;
  min-width: 0;
  min-height: 0;
  flex-direction: column;
}

.codex-sessions {
  background: var(--canvas-raised);
  border-right: 1px solid var(--line-soft);
}

.codex-tasks {
  position: absolute;
  z-index: 12;
  top: 0;
  right: 0;
  bottom: 0;
  width: min(92%, 340px);
  background: var(--canvas);
  border-left: 1px solid var(--line-soft);
  box-shadow: var(--shadow-popover);
  transform: translateX(102%);
  transition: transform var(--duration-window) var(--ease-apple);
}

.codex-tasks--open {
  transform: translateX(0);
}

.codex-tasks__header {
  display: flex;
  min-height: 64px;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-2);
  padding: var(--space-3) var(--space-4);
}

.codex-tasks__header > div {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 1px;
}

.codex-tasks__header small {
  color: var(--text-subtle);
  font-size: var(--font-caption);
}

.codex-tasks__header strong {
  overflow: hidden;
  color: var(--text);
  font-size: var(--font-body);
  font-weight: var(--weight-emphasis);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.codex-sessions__header {
  display: flex;
  min-height: 48px;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 10px 10px 4px;
}

.codex-sidebar-brand {
  display: flex;
  width: 100%;
  min-width: 0;
  align-items: center;
  gap: 4px;
  flex: 1;
  padding: 0;
  color: var(--text);
  text-align: left;
  background: transparent;
  border: 0;
}

.codex-sidebar-brand strong {
  font-size: var(--font-title);
  font-weight: var(--weight-semibold);
  line-height: var(--line-title);
}

.codex-sidebar-brand > svg {
  color: var(--text-muted);
}

.codex-sidebar-brand-wrap {
  position: relative;
  min-width: 0;
  flex: 1;
}

.codex-sidebar-menu {
  position: absolute;
  z-index: 30;
  top: calc(100% + 4px);
  left: -6px;
  width: 184px;
  padding: 4px;
  background: var(--dropdown-bg);
  border: 1px solid var(--dropdown-border);
  border-radius: 10px;
  box-shadow: var(--dropdown-shadow);
  backdrop-filter: blur(24px) saturate(1.35);
}

.codex-sidebar-menu > button {
  display: flex;
  width: 100%;
  min-height: 32px;
  align-items: center;
  gap: 8px;
  padding: 0 8px;
  color: var(--text);
  font-size: var(--font-body);
  text-align: left;
  background: transparent;
  border-radius: 7px;
}

.codex-sidebar-menu > button:hover {
  background: var(--hover-bg);
}

.codex-sidebar-menu > button > svg {
  color: var(--text-muted);
}

.codex-sidebar-menu-enter-active,
.codex-sidebar-menu-leave-active {
  transition:
    opacity var(--duration-fast) var(--ease-apple),
    transform var(--duration-fast) var(--ease-apple);
  transform-origin: top left;
}

.codex-sidebar-menu-enter-from,
.codex-sidebar-menu-leave-to {
  opacity: 0;
  transform: translateY(-4px) scale(0.98);
}

.codex-session-context-menu {
  position: fixed;
  z-index: var(--z-popover);
  width: 188px;
  padding: 4px;
  background: var(--dropdown-bg);
  border: 1px solid var(--dropdown-border);
  border-radius: 10px;
  box-shadow: var(--dropdown-shadow);
  backdrop-filter: blur(24px) saturate(1.35);
}

.codex-session-context-menu > button {
  display: flex;
  width: 100%;
  min-height: 32px;
  align-items: center;
  gap: 9px;
  padding: 0 9px;
  color: var(--text);
  font-size: 13px;
  text-align: left;
  background: transparent;
  border-radius: 7px;
}

.codex-session-context-menu > button:hover:not(:disabled),
.codex-session-context-menu > button:focus-visible {
  background: var(--hover-bg);
  outline: none;
}

.codex-session-context-menu > button > svg {
  flex: 0 0 auto;
  color: var(--text-muted);
}

.codex-session-context-menu > button > span {
  min-width: 0;
  flex: 1;
}

.codex-session-context-menu > .codex-session-context-menu__danger {
  color: var(--system-red);
}

.codex-session-context-menu
  > .codex-session-context-menu__danger
  > svg {
  color: var(--system-red);
}

.codex-session-context-menu > button:disabled {
  cursor: not-allowed;
  opacity: 0.38;
}

.codex-session-context-menu-enter-active,
.codex-session-context-menu-leave-active {
  transition:
    opacity var(--duration-fast) var(--ease-apple),
    transform var(--duration-fast) var(--ease-apple);
  transform-origin: top left;
}

.codex-session-context-menu-enter-from,
.codex-session-context-menu-leave-to {
  opacity: 0;
  transform: translateY(-3px) scale(0.98);
}

.codex-sessions__actions {
  display: flex;
  flex: 0 0 auto;
  align-items: center;
  gap: 2px;
}

.codex-sessions__actions > button {
  position: relative;
  display: grid;
  width: 28px;
  height: 28px;
  flex: 0 0 auto;
  padding: 0;
  color: var(--text-muted);
  background: transparent;
  border-radius: 8px;
  place-items: center;
  transition:
    color var(--duration-fast) var(--ease-apple),
    background var(--duration-fast) var(--ease-apple);
}

.codex-sessions__actions > button:hover,
.codex-sessions__actions > .codex-sidebar-action--active {
  color: var(--text);
  background: var(--hover-bg);
}

.codex-sessions__actions > .codex-mobile-panel-button {
  display: none;
}

.codex-sidebar-new {
  display: flex;
  width: calc(100% - 8px);
  min-height: 32px;
  align-items: center;
  gap: 8px;
  margin: 2px 4px 4px;
  padding: 0 6px;
  color: var(--text);
  font-size: 14px;
  font-weight: var(--weight-emphasis);
  text-align: left;
  background: transparent;
  border: 0;
  border-radius: 8px;
  transition: background var(--duration-fast) var(--ease-apple);
}

.codex-sidebar-new:hover {
  background: var(--hover-bg);
}

.codex-sidebar-new > svg {
  color: var(--text-muted);
}

.codex-sidebar-search {
  display: flex;
  min-height: 30px;
  align-items: center;
  gap: 6px;
  margin: 2px 8px 6px;
  padding: 0 7px;
  color: var(--text-subtle);
  background: var(--surface-inset);
  border-radius: 8px;
}

.codex-sidebar-search input {
  min-width: 0;
  flex: 1;
  padding: 0;
  color: var(--text);
  font-size: var(--font-body);
  background: transparent;
  border: 0;
}

.codex-sidebar-search input::-webkit-search-cancel-button {
  display: none;
}

.codex-sidebar-search > button {
  display: grid;
  width: 20px;
  height: 20px;
  padding: 0;
  color: var(--text-subtle);
  background: transparent;
  border-radius: 5px;
  place-items: center;
}

.codex-sidebar-search > button:hover {
  color: var(--text);
  background: var(--hover-bg);
}

.codex-session-list {
  display: flex;
  min-height: 0;
  flex: 1;
  flex-direction: column;
  gap: 3px;
  padding: 2px 4px 12px;
  overflow-y: auto;
}

.codex-sidebar-section {
  display: flex;
  flex-direction: column;
}

.codex-sidebar-section + .codex-sidebar-section {
  margin-top: 10px;
}

.codex-project-section__header {
  display: flex;
  width: 100%;
  min-width: 0;
  align-items: center;
  gap: 2px;
}

.codex-project-section__header > .codex-sidebar-section__heading {
  width: auto;
  min-width: 0;
  flex: 1;
}

.codex-project-section__create {
  display: grid;
  width: 24px;
  height: 24px;
  flex: 0 0 auto;
  padding: 0;
  color: var(--text-muted);
  pointer-events: none;
  background: transparent;
  border-radius: 6px;
  opacity: 0;
  place-items: center;
  transition:
    color var(--duration-fast) var(--ease-apple),
    background var(--duration-fast) var(--ease-apple),
    opacity var(--duration-fast) var(--ease-apple);
}

.codex-project-section__header:hover
  > .codex-project-section__create,
.codex-project-section__header:focus-within
  > .codex-project-section__create {
  pointer-events: auto;
  opacity: 1;
}

.codex-project-section__create:hover {
  color: var(--text);
  background: var(--hover-bg);
}

.codex-sidebar-section__heading {
  display: flex;
  width: 100%;
  min-height: 28px;
  align-items: center;
  justify-content: flex-start;
  gap: 6px;
  padding: 0 6px;
  color: var(--text-subtle);
  font-size: var(--font-body);
  text-align: left;
  background: transparent;
  border-radius: 6px;
}

.codex-sidebar-section__heading:hover {
  color: var(--text-muted);
  background: var(--hover-bg);
}

.codex-sidebar-chevron--closed {
  transform: rotate(-90deg);
}

.codex-sidebar-section__heading > svg,
.codex-project-row > svg:last-child {
  transition: transform var(--duration-fast) var(--ease-apple);
}

.codex-session-group,
.codex-project-sessions {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.codex-project-group {
  display: flex;
  flex-direction: column;
  gap: 2px;
  transition: opacity var(--duration-fast) var(--ease-apple);
}

.codex-project-group--dragging {
  opacity: 0.5;
}

.codex-project-group--drop-target .codex-project-row {
  background: var(--accent-soft);
  box-shadow: inset 0 0 0 1px var(--system-blue);
}

.codex-project-row {
  display: flex;
  width: 100%;
  min-height: 30px;
  align-items: center;
  gap: 8px;
  padding: 0 8px;
  color: var(--text);
  font-size: 14px;
  text-align: left;
  cursor: grab;
  background: transparent;
  border-radius: 7px;
}

.codex-project-row:active {
  cursor: grabbing;
}

.codex-project-row:hover {
  background: var(--hover-bg);
}

.codex-project-row > svg {
  flex: 0 0 auto;
  color: var(--text-muted);
}

.codex-project-row > span {
  min-width: 0;
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.codex-project-row > svg:last-child {
  opacity: 0;
}

.codex-project-row__drag {
  opacity: 0;
  cursor: grab;
}

.codex-project-row:hover .codex-project-row__drag,
.codex-project-row:focus-visible .codex-project-row__drag {
  opacity: 1;
}

.codex-project-row:hover > svg:last-child,
.codex-project-row:focus-visible > svg:last-child,
.codex-project-row[aria-expanded="false"] > svg:last-child {
  opacity: 1;
}

.codex-project-sessions {
  padding-left: 44px;
}

.codex-session-row {
  position: relative;
  width: 100%;
  min-height: 30px;
  border-radius: 6px;
}

.codex-session-item {
  display: flex;
  width: 100%;
  min-height: 30px;
  align-items: center;
  padding: 4px 50px 4px 6px;
  text-align: left;
  background: transparent;
  border-radius: 6px;
}

.codex-session-rename {
  display: flex;
  width: 100%;
  min-height: 30px;
  align-items: center;
  gap: 6px;
  padding: 3px 7px;
  color: var(--text-muted);
  background: var(--surface-inset);
  border-radius: 6px;
  box-shadow: inset 0 0 0 1px
    color-mix(in srgb, var(--system-blue) 48%, transparent);
}

.codex-session-rename > svg {
  flex: 0 0 auto;
}

.codex-session-rename > input {
  min-width: 0;
  flex: 1;
  padding: 0;
  color: var(--text);
  font-size: 14px;
  line-height: 20px;
  background: transparent;
  border: 0;
  outline: none;
}

.codex-session-row:hover {
  background: var(--hover-bg);
}

.codex-session-item--active {
  background: var(--codex-session-active);
  border-radius: 8px;
  box-shadow: none;
}

.codex-session-item--active:hover {
  background: var(--codex-session-active);
}

.codex-session-actions {
  position: absolute;
  top: 50%;
  right: 4px;
  display: flex;
  align-items: center;
  gap: 1px;
  opacity: 0;
  transform: translateY(-50%);
  transition: opacity var(--duration-fast) var(--ease-apple);
}

.codex-session-actions > button {
  display: grid;
  width: 20px;
  height: 20px;
  padding: 0;
  color: var(--text-subtle);
  background: transparent;
  border-radius: 5px;
  place-items: center;
}

.codex-session-row:hover .codex-session-actions,
.codex-session-row:focus-within .codex-session-actions,
.codex-session-item--active .codex-session-actions {
  opacity: 1;
}

.codex-session-actions > button:hover:not(:disabled) {
  color: var(--text);
  background: var(--hover-bg);
}

.codex-session-actions > button:disabled {
  opacity: 0.36;
}

.codex-session-delete-confirm {
  padding: 0 var(--space-5) var(--space-4);
}

.codex-session-delete-confirm p {
  margin: 0 0 var(--space-4);
  color: var(--text-muted);
  font-size: var(--font-caption);
  line-height: var(--line-caption);
}

.codex-branch-form {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 0 var(--space-5) var(--space-4);
}

.codex-branch-form > label {
  display: flex;
  flex-direction: column;
  gap: 7px;
  color: var(--text-muted);
  font-size: var(--font-caption);
  font-weight: var(--weight-emphasis);
}

.codex-branch-form__current {
  display: flex;
  align-items: center;
  gap: 7px;
  color: var(--text-muted);
  font-size: var(--font-caption);
}

.codex-branch-form__current > svg {
  color: var(--system-blue);
}

.codex-branch-form__current strong {
  color: var(--text);
  font-family: var(--font-mono);
  font-weight: var(--weight-regular);
}

.codex-branch-form__hint,
.codex-branch-form__error {
  margin: 0;
  color: var(--text-subtle);
  font-size: var(--font-caption);
  line-height: var(--line-caption);
}

.codex-branch-form__error {
  color: var(--system-red);
}

.codex-project-form {
  display: flex;
  min-height: 0;
  flex: 1;
  flex-direction: column;
  gap: 16px;
  padding: 0 var(--space-5) var(--space-3);
}

.codex-project-name {
  display: flex;
  width: 100%;
  height: 42px;
  align-items: center;
  gap: 10px;
  padding: 0 12px;
  color: var(--text-muted);
  background: var(--canvas-raised);
  border: 1.5px solid var(--line-soft);
  border-radius: 10px;
  transition:
    border-color var(--duration-fast) var(--ease-apple),
    box-shadow var(--duration-fast) var(--ease-apple);
}

.codex-project-name:focus-within {
  border-color: var(--system-blue);
  box-shadow: 0 0 0 3px color-mix(in srgb, var(--system-blue) 10%, transparent);
}

.codex-project-name > svg {
  flex: 0 0 auto;
}

.codex-project-name > input {
  min-width: 0;
  flex: 1;
  padding: 0;
  color: var(--text);
  font-size: 14px;
  background: transparent;
  border: 0;
}

.codex-project-name > input:focus,
.codex-project-name > input:focus-visible {
  outline: none;
}

.codex-project-source {
  display: flex;
  min-height: 0;
  flex: 1;
  flex-direction: column;
  gap: 8px;
}

.codex-project-source__label {
  color: var(--text-muted);
  font-size: var(--font-body);
  font-weight: var(--weight-emphasis);
}

.codex-project-source__card {
  display: flex;
  min-height: 0;
  flex: 1;
  flex-direction: column;
  padding: 12px;
  background: color-mix(
    in srgb,
    var(--canvas) 74%,
    var(--canvas-raised)
  );
  border: 1px solid var(--line-soft);
  border-radius: 12px;
}

.codex-project-source__card--compact {
  min-height: 0;
  flex: 0 0 auto;
}

.codex-project-source__card :deep(.ui-segmented) {
  display: grid;
  width: 100%;
  flex: 0 0 auto;
  margin-bottom: 10px;
}

.codex-project-folder {
  display: flex;
  width: 100%;
  height: 104px;
  min-height: 104px;
  flex: 0 0 104px;
  align-items: center;
  gap: 10px;
  padding: 14px;
  color: var(--text);
  text-align: left;
  background: var(--canvas-raised);
  border: 1px solid var(--line-soft);
  border-radius: 10px;
  transition:
    border-color var(--duration-fast) var(--ease-apple),
    background var(--duration-fast) var(--ease-apple);
}

.codex-project-folder:hover:not(:disabled) {
  border-color: var(--line);
  background: var(--surface-secondary);
}

.codex-project-folder--selected {
  border-color: var(--system-blue);
}

.codex-project-folder__icon {
  display: grid;
  width: 32px;
  height: 32px;
  flex: 0 0 auto;
  color: var(--text-muted);
  background: var(--surface-inset);
  border-radius: 8px;
  place-items: center;
}

.codex-project-folder__copy {
  display: flex;
  min-width: 0;
  flex: 1;
  flex-direction: column;
  gap: 2px;
}

.codex-project-folder__copy strong,
.codex-project-folder__copy small,
.codex-project-work-directories strong,
.codex-project-work-directories small {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.codex-project-folder__copy strong {
  font-size: var(--font-body);
  font-weight: var(--weight-emphasis);
}

.codex-project-folder__copy small {
  color: var(--text-subtle);
  font-size: var(--font-caption);
}

.codex-project-folder__action {
  flex: 0 0 auto;
  padding: 4px 8px;
  color: var(--text);
  font-size: var(--font-caption);
  background: var(--canvas-raised);
  border: 1px solid var(--line-soft);
  border-radius: 6px;
  box-shadow: var(--shadow-control);
}

.codex-project-work-directories {
  display: flex;
  min-height: 0;
  flex: 1;
  flex-direction: column;
  gap: 4px;
  overflow-y: auto;
  scrollbar-gutter: stable;
}

.codex-project-work-directories > button {
  display: grid;
  width: 100%;
  min-height: 44px;
  grid-template-columns: 20px minmax(0, 1fr) 16px;
  align-items: center;
  gap: 8px;
  padding: 6px 10px;
  color: var(--text);
  text-align: left;
  background: var(--canvas-raised);
  border: 1px solid var(--line-soft);
  border-radius: 8px;
}

.codex-project-work-directories > button:hover {
  background: var(--surface-secondary);
}

.codex-project-work-directories
  > .codex-project-work-directory--selected {
  border-color: var(--system-blue);
  box-shadow: 0 0 0 2px color-mix(in srgb, var(--system-blue) 9%, transparent);
}

.codex-project-work-directories > button > svg {
  color: var(--text-muted);
}

.codex-project-work-directories > button > span {
  display: flex;
  min-width: 0;
  flex-direction: column;
}

.codex-project-work-directories strong {
  font-size: var(--font-body);
  font-weight: var(--weight-emphasis);
}

.codex-project-work-directories small {
  color: var(--text-subtle);
  font-size: var(--font-caption);
}

.codex-project-work-directories > p {
  margin: 0;
  padding: 24px 12px;
  color: var(--text-subtle);
  font-size: var(--font-caption);
  line-height: var(--line-body);
  text-align: center;
}

.codex-project-error {
  margin: 0;
  color: var(--system-red);
  font-size: var(--font-caption);
  line-height: var(--line-caption);
}

.codex-usage-dialog {
  display: flex;
  flex-direction: column;
  gap: var(--space-3);
  padding: 0 var(--space-5) var(--space-5);
}

.codex-usage-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
}

.codex-usage-source {
  flex: 0 0 auto;
  padding: 3px 7px;
  color: var(--system-green);
  font-size: var(--font-caption);
  background: color-mix(in srgb, var(--system-green) 10%, transparent);
  border-radius: var(--radius-badge);
}

.codex-usage-source--fallback {
  color: var(--system-orange);
  background: color-mix(in srgb, var(--system-orange) 10%, transparent);
}

.codex-usage-loading {
  display: flex;
  min-height: 180px;
  align-items: center;
  justify-content: center;
  gap: var(--space-2);
  color: var(--text-muted);
  font-size: var(--font-caption);
}

.codex-usage-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--space-2);
}

.codex-usage-grid article {
  display: flex;
  min-width: 0;
  min-height: 104px;
  flex-direction: column;
  justify-content: center;
  padding: var(--space-3);
  background: var(--canvas);
  border: 1px solid var(--line-soft);
  border-radius: var(--radius-control);
}

.codex-usage-grid article > span {
  color: var(--text-muted);
  font-size: var(--font-caption);
}

.codex-usage-grid article > strong {
  margin-top: var(--space-2);
  color: var(--text);
  font-family: var(--font-mono);
  font-size: var(--font-metric);
  font-weight: var(--weight-strong);
  line-height: 1;
}

.codex-usage-grid article > small {
  margin-top: var(--space-2);
  color: var(--text-subtle);
  font-size: var(--font-caption);
}

.codex-usage-breakdown {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--space-2);
  padding: var(--space-2) var(--space-3);
  background: var(--surface-inset);
  border-radius: var(--radius-control);
}

.codex-usage-breakdown span {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 2px;
  color: var(--text-subtle);
  font-size: var(--font-caption);
}

.codex-usage-breakdown strong {
  color: var(--text-muted);
  font-family: var(--font-mono);
  font-weight: var(--weight-emphasis);
}

.codex-usage-note,
.codex-usage-updated,
.codex-usage-error {
  margin: 0;
  font-size: var(--font-caption);
  line-height: var(--line-caption);
}

.codex-usage-note {
  color: var(--system-orange);
}

.codex-usage-updated {
  color: var(--text-subtle);
}

.codex-usage-error {
  min-height: 160px;
  color: var(--system-red);
}

.codex-session-item__copy {
  display: flex;
  min-width: 0;
  flex: 1;
  flex-direction: column;
  gap: 1px;
}

.codex-session-item__title {
  display: flex;
  min-width: 0;
  align-items: center;
  gap: 5px;
}

.codex-session-item__copy strong {
  min-width: 0;
  flex: 1;
  overflow: hidden;
  color: var(--text);
  font-size: 14px;
  font-weight: var(--weight-regular);
  line-height: 18px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.codex-session-item--active .codex-session-item__copy strong {
  font-weight: var(--weight-emphasis);
}

.codex-session-running-spinner {
  flex: 0 0 auto;
  color: var(--system-blue);
}

.codex-session-unread-dot {
  width: 6px;
  height: 6px;
  flex: 0 0 auto;
  background: var(--system-blue);
  border-radius: 50%;
}

.codex-session-item__copy small {
  min-width: 0;
  max-width: 100%;
  overflow: hidden;
  color: var(--text-subtle);
  font-size: 12px;
  line-height: 16px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.codex-sessions__empty,
.codex-tasks__empty {
  display: grid;
  flex: 1;
  padding: var(--space-4);
  color: var(--text-subtle);
  font-size: var(--font-caption);
  text-align: center;
  place-items: center;
}

.codex-main {
  display: flex;
  min-width: 0;
  min-height: 0;
  flex-direction: column;
  background: var(--canvas-raised);
}

.codex-main__header {
  display: flex;
  min-height: 58px;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  padding: var(--space-2) var(--space-4);
  border-bottom: 1px solid var(--line-soft);
}

.codex-main__header--new {
  display: none;
}

.codex-main__heading {
  display: flex;
  min-width: 0;
  flex: 1;
  align-items: center;
  gap: var(--space-2);
}

.codex-main__heading > div {
  min-width: 0;
}

.codex-main__heading h2 {
  overflow: hidden;
  margin: 0;
  color: var(--text);
  font-size: var(--font-body);
  font-weight: var(--weight-emphasis);
  line-height: var(--line-body);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.codex-main__heading p {
  overflow: hidden;
  margin: 1px 0 0;
  color: var(--text-subtle);
  font-size: var(--font-caption);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.codex-main__actions {
  display: flex;
  flex: 0 0 auto;
  align-items: center;
  gap: var(--space-2);
}

.codex-task-trigger,
.codex-panel-close {
  display: inline-flex;
  height: 26px;
  align-items: center;
  justify-content: center;
  gap: var(--space-1);
  padding: 0 var(--space-2);
  color: var(--text);
  font-size: var(--font-caption);
  background: var(--control-bg);
  border-radius: var(--radius-control);
  box-shadow: var(--control-shadow);
}

.codex-task-trigger:hover,
.codex-panel-close:hover {
  color: var(--text);
}

.codex-task-trigger small {
  min-width: 14px;
  padding: 0 3px;
  color: var(--text-subtle);
  font-family: var(--font-mono);
  font-size: var(--font-caption);
  line-height: 14px;
  text-align: center;
  background: var(--canvas);
  border-radius: var(--radius-badge);
}

.codex-panel-close {
  width: 26px;
  padding: 0;
}

.codex-unavailable {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  padding: var(--space-2) var(--space-4);
  color: var(--text-muted);
  background: var(--canvas);
  border-bottom: 1px solid var(--line-soft);
}

.codex-unavailable > svg {
  flex: 0 0 auto;
  color: var(--system-orange);
}

.codex-unavailable div {
  display: flex;
  min-width: 0;
  align-items: baseline;
  gap: var(--space-2);
}

.codex-unavailable strong {
  flex: 0 0 auto;
  color: var(--text);
  font-size: var(--font-caption);
  font-weight: var(--weight-emphasis);
}

.codex-unavailable p {
  margin: 0;
  color: var(--text-muted);
  font-size: var(--font-caption);
}

.codex-unavailable small {
  display: none;
  margin-left: auto;
  overflow: hidden;
  color: var(--text-subtle);
  font-family: var(--font-mono);
  font-size: var(--font-caption);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.codex-transcript-shell {
  position: relative;
  display: flex;
  min-height: 0;
  flex: 1;
  overflow: hidden;
}

.codex-transcript {
  display: flex;
  width: 100%;
  min-width: 0;
  min-height: 0;
  flex: 1;
  flex-direction: column;
  gap: var(--space-8);
  padding: var(--space-5) clamp(var(--space-4), 4vw, 48px);
  overflow-x: hidden;
  overflow-y: auto;
  scroll-behavior: auto;
}

.codex-scroll-latest {
  position: absolute;
  right: clamp(var(--space-4), 4vw, 48px);
  bottom: var(--space-4);
  z-index: 4;
  display: inline-flex;
  height: 30px;
  align-items: center;
  gap: var(--space-1);
  padding: 0 var(--space-3);
  color: var(--text);
  font-size: var(--font-caption);
  font-weight: var(--weight-emphasis);
  line-height: 1;
  white-space: nowrap;
  background: var(--dropdown-bg);
  border: 1px solid var(--dropdown-border);
  border-radius: var(--radius-control);
  box-shadow: var(--shadow-popover);
  backdrop-filter: blur(20px) saturate(1.35);
  transition:
    color var(--duration-fast) var(--ease-apple),
    background var(--duration-fast) var(--ease-apple),
    transform var(--duration-fast) var(--ease-apple);
}

.codex-scroll-latest:hover {
  color: var(--accent);
  background: var(--canvas-raised);
  transform: translateY(-1px);
}

.codex-scroll-latest:active {
  transform: translateY(0);
}

.codex-scroll-latest-enter-active,
.codex-scroll-latest-leave-active {
  transition:
    opacity var(--duration-fast) var(--ease-apple),
    transform var(--duration-fast) var(--ease-apple);
}

.codex-scroll-latest-enter-from,
.codex-scroll-latest-leave-to {
  opacity: 0;
  transform: translateY(6px);
}

.codex-welcome {
  display: flex;
  max-width: 760px;
  margin: auto;
  align-items: center;
  text-align: center;
  flex-direction: column;
}

.codex-welcome__avatar {
  display: grid;
  width: 46px;
  height: 46px;
  overflow: hidden;
  align-items: center;
  justify-content: center;
  color: var(--text-subtle);
  background: var(--surface-inset);
  border: 1px solid var(--line-soft);
  border-radius: 14px;
  place-items: center;
}

.codex-welcome__avatar > img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.codex-welcome h3 {
  margin: 18px 0 0;
  color: var(--text);
  font-size: 24px;
  font-weight: var(--weight-regular);
  line-height: 32px;
}

.codex-turn {
  display: flex;
  width: 100%;
  max-width: 840px;
  margin-inline: auto;
  flex-direction: column;
  gap: 18px;
}

.codex-user-turn {
  display: flex;
  align-self: flex-end;
  max-width: min(72%, 580px);
  align-items: flex-end;
  flex-direction: column;
  gap: 5px;
}

.codex-user-turn--inline {
  margin-top: 2px;
}

.codex-user-turn--inline .codex-user-message {
  background: color-mix(
    in srgb,
    var(--system-blue) 8%,
    var(--surface-secondary)
  );
}

.codex-user-message {
  min-width: 0;
  align-self: stretch;
  padding: 10px 14px;
  color: var(--codex-message-text);
  background: var(--surface-secondary);
  border-radius: 18px;
}

.codex-user-steer-label {
  display: flex;
  align-items: center;
  gap: 4px;
  margin-bottom: 4px;
  color: var(--system-blue);
  font-size: var(--font-caption);
  line-height: var(--line-caption);
}

.codex-user-message p {
  margin: 0;
  color: var(--codex-message-text);
  font-size: var(--font-body);
  line-height: var(--line-body);
  overflow-wrap: anywhere;
  white-space: pre-wrap;
  word-break: break-word;
}

.codex-user-message p .codex-inline-bug-link,
.codex-markdown :deep(.codex-inline-bug-link) {
  display: inline;
  padding: 0;
  color: var(--accent);
  font: inherit;
  line-height: inherit;
  text-align: inherit;
  text-decoration: underline;
  text-decoration-color: color-mix(
    in srgb,
    var(--accent) 50%,
    transparent
  );
  text-underline-offset: 2px;
  white-space: inherit;
  background: transparent;
  border: 0;
  cursor: pointer;
}

.codex-user-message p .codex-inline-bug-link:hover,
.codex-markdown :deep(.codex-inline-bug-link:hover) {
  color: var(--accent-strong);
  text-decoration-color: currentColor;
}

.codex-user-message p .codex-inline-bug-link:focus-visible,
.codex-markdown :deep(.codex-inline-bug-link:focus-visible) {
  outline: 2px solid var(--system-blue);
  outline-offset: 2px;
  border-radius: 2px;
}

.codex-user-branch {
  display: flex;
  min-width: 0;
  align-items: center;
  gap: 5px;
  margin-top: 7px;
  color: var(--text-muted);
  font-size: var(--font-caption);
}

.codex-user-branch > svg {
  flex: 0 0 auto;
  color: var(--system-blue);
}

.codex-user-branch code {
  min-width: 0;
  overflow: hidden;
  color: var(--system-blue);
  font-family: var(--font-mono);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.codex-user-message time {
  display: block;
  margin-top: var(--space-1);
  color: var(--text-subtle);
  font-size: var(--font-caption);
  text-align: right;
}

.codex-user-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 4px;
  flex-wrap: wrap;
  opacity: 0;
  pointer-events: none;
  transform: translateY(2px);
  transition:
    opacity var(--duration-fast) var(--ease-apple),
    transform var(--duration-fast) var(--ease-apple);
}

.codex-user-action {
  display: inline-flex;
  height: 24px;
  align-items: center;
  gap: 4px;
  padding: 0 7px;
  color: var(--text-muted);
  font-size: var(--font-caption);
  background: var(--control-bg);
  border: 1px solid var(--line-soft);
  border-radius: var(--radius-badge);
}

.codex-user-turn:hover .codex-user-actions,
.codex-user-turn:focus-within .codex-user-actions {
  opacity: 1;
  pointer-events: auto;
  transform: translateY(0);
}

.codex-user-action:hover:not(:disabled) {
  color: var(--text);
  background: var(--hover-bg);
}

.codex-user-action:disabled {
  cursor: default;
}

.codex-user-note--saved {
  color: var(--system-green);
  background: color-mix(
    in srgb,
    var(--system-green) 9%,
    transparent
  );
  border-color: color-mix(
    in srgb,
    var(--system-green) 16%,
    var(--line-soft)
  );
}

@media (hover: none) {
  .codex-user-actions {
    opacity: 1;
    pointer-events: auto;
    transform: none;
  }
}

.codex-message-work-note {
  display: flex;
  width: fit-content;
  max-width: min(100%, 420px);
  min-height: 30px;
  align-items: center;
  gap: 6px;
  padding: 5px 8px;
  margin: var(--space-2) 0 0 auto;
  color: var(--accent);
  text-align: left;
  background: var(--accent-soft);
  border: 1px solid color-mix(
    in srgb,
    var(--accent) 22%,
    var(--line-soft)
  );
  border-radius: var(--radius-control);
}

.codex-message-work-note > svg {
  flex: 0 0 auto;
}

.codex-message-work-note > span {
  display: flex;
  min-width: 0;
  align-items: baseline;
  gap: 5px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.codex-message-work-note strong {
  flex: 0 0 auto;
  font-size: var(--font-caption);
  font-weight: var(--weight-emphasis);
}

.codex-message-work-note:hover {
  color: var(--accent-strong);
  background: color-mix(
    in srgb,
    var(--accent) 13%,
    var(--canvas-raised)
  );
}

.codex-message-work-note:focus-visible {
  outline: 2px solid var(--system-blue);
  outline-offset: 2px;
}

.codex-message-attachments {
  display: flex;
  justify-content: flex-end;
  gap: var(--space-1);
  margin-top: var(--space-2);
  flex-wrap: wrap;
}

.codex-message-attachment {
  display: inline-flex;
  max-width: 220px;
  height: 24px;
  align-items: center;
  gap: 4px;
  padding: 0 7px;
  color: var(--text-muted);
  font-size: var(--font-caption);
  background: var(--control-bg);
  border: 1px solid var(--line-soft);
  border-radius: var(--radius-badge);
}

.codex-message-attachment > svg {
  flex: 0 0 auto;
  color: var(--icon);
}

.codex-message-attachment > span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.codex-message-attachment--image {
  cursor: zoom-in;
}

.codex-message-attachment--image:hover {
  color: var(--text);
  background: var(--hover-bg);
  border-color: var(--control-border);
}

.codex-message-attachment--image:focus-visible {
  outline: 2px solid var(--system-blue);
  outline-offset: 2px;
}

.codex-message-attachments small {
  flex: 0 0 auto;
  color: var(--text-subtle);
  font-size: var(--font-caption);
}

.codex-message-resources {
  padding-top: var(--space-2);
  margin-top: var(--space-2);
  border-top: 1px solid var(--line-soft);
}

.codex-message-resources__label {
  display: flex;
  align-items: center;
  gap: 4px;
  color: var(--text-subtle);
  font-size: var(--font-caption);
}

.codex-message-resources__list {
  display: flex;
  margin-top: 5px;
  flex-direction: column;
  gap: 4px;
}

.codex-message-resource {
  display: flex;
  min-width: 0;
  align-items: center;
  gap: 7px;
  padding: 6px 8px;
  color: var(--text-muted);
  background: color-mix(
    in srgb,
    var(--system-blue) 6%,
    var(--control-bg)
  );
  border: 1px solid
    color-mix(in srgb, var(--system-blue) 12%, var(--line-soft));
  border-radius: var(--radius-control);
}

.codex-message-resource > svg {
  flex: 0 0 auto;
  color: var(--system-blue);
}

.codex-message-resource > span {
  display: flex;
  min-width: 0;
  flex: 1;
  flex-direction: column;
  gap: 1px;
}

.codex-message-resource strong,
.codex-message-resource small {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.codex-message-resource strong {
  color: var(--text);
  font-size: var(--font-caption);
  font-weight: var(--weight-emphasis);
}

.codex-message-resource small {
  color: var(--text-subtle);
  font-size: var(--font-caption);
}

.codex-image-preview {
  display: grid;
  min-height: 320px;
  overflow: auto;
  padding: var(--space-4);
  background: var(--surface-inset);
  place-items: center;
}

.codex-image-preview img {
  display: block;
  max-width: 100%;
  max-height: calc(100dvh - 260px);
  object-fit: contain;
  border-radius: var(--radius-control);
}

.codex-image-preview__state {
  display: inline-flex;
  align-items: center;
  gap: var(--space-2);
  color: var(--text-muted);
  font-size: var(--font-caption);
}

.codex-image-preview__state.is-error {
  color: var(--system-red);
}

.codex-turn-meta {
  display: flex;
  min-height: 30px;
  align-self: flex-start;
  align-items: center;
  gap: var(--space-2);
  padding: 4px 10px;
  color: var(--text-muted);
  font-size: var(--font-caption);
  line-height: var(--line-caption);
  background: var(--surface-inset);
  border: 1px solid var(--line-soft);
  border-radius: 7px;
}

.codex-turn-meta small {
  overflow: hidden;
  color: var(--text-subtle);
  font-size: var(--font-caption);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.codex-turn-meta__spinner {
  flex: 0 0 auto;
  color: var(--accent);
}

.codex-turn-meta--waiting {
  color: var(--system-orange);
  background: color-mix(
    in srgb,
    var(--system-orange) 7%,
    var(--surface-inset)
  );
  border-color: color-mix(
    in srgb,
    var(--system-orange) 22%,
    transparent
  );
}

.codex-turn-meta--queued {
  color: var(--system-orange);
}

.codex-turn-meta--waiting .codex-turn-meta__spinner {
  color: var(--system-orange);
}

.codex-turn-meta--waiting small {
  color: color-mix(
    in srgb,
    var(--system-orange) 72%,
    var(--text-subtle)
  );
}

.codex-plan {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
  padding: var(--space-3);
  background: var(--surface-inset);
  border: 1px solid var(--line-soft);
  border-radius: 8px;
}

.codex-plan--floating {
  position: relative;
  z-index: 1;
  width: 100%;
  max-width: 840px;
  margin: 0 auto var(--space-2);
  overflow: hidden;
  background: var(--canvas-raised);
  box-shadow:
    0 1px 2px rgb(0 0 0 / 4%),
    0 8px 28px rgb(0 0 0 / 7%);
}

.codex-plan--expanded {
  max-height: min(44vh, 430px);
  overflow-y: auto;
  overscroll-behavior: contain;
}

.codex-plan__heading {
  display: flex;
  width: 100%;
  min-width: 0;
  align-items: center;
  gap: var(--space-2);
  padding-bottom: var(--space-2);
  color: inherit;
  text-align: left;
  background: transparent;
  border-bottom: 1px solid var(--line-soft);
}

.codex-plan--floating .codex-plan__heading {
  cursor: pointer;
  border-radius: 7px 7px 0 0;
  transition: background var(--duration-fast) var(--ease-apple);
}

.codex-plan--floating .codex-plan__heading:hover {
  background: var(--hover-bg);
}

.codex-plan--floating:not(.codex-plan--expanded)
  .codex-plan__heading {
  padding-bottom: 0;
  border-bottom-color: transparent;
}

.codex-plan__identity {
  display: flex;
  min-width: 0;
  flex: 1;
  flex-direction: column;
  gap: 1px;
}

.codex-plan__identity strong,
.codex-plan__identity small {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.codex-plan__identity strong {
  color: var(--text);
  font-size: var(--font-body);
  font-weight: var(--weight-emphasis);
  line-height: var(--line-body);
}

.codex-plan__identity small {
  color: var(--text-subtle);
  font-size: var(--font-caption);
  line-height: var(--line-caption);
}

.codex-plan__avatar {
  display: grid;
  width: 28px;
  height: 28px;
  flex: 0 0 auto;
  overflow: hidden;
  color: var(--accent);
  background: var(--accent-soft);
  border: 1px solid color-mix(
    in srgb,
    var(--accent) 18%,
    transparent
  );
  border-radius: 50%;
  place-items: center;
}

.codex-plan__avatar img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.codex-plan__progress {
  min-width: 34px;
  flex: 0 0 auto;
  padding: 3px 6px;
  color: var(--accent);
  font-family: var(--font-mono);
  font-size: var(--font-caption);
  font-weight: var(--weight-emphasis);
  text-align: center;
  background: var(--accent-soft);
  border-radius: var(--radius-badge);
}

.codex-plan__progress--complete {
  color: var(--system-green);
  background: color-mix(
    in srgb,
    var(--system-green) 10%,
    transparent
  );
}

.codex-plan__toggle {
  flex: 0 0 auto;
  color: var(--text-subtle);
  transition: transform var(--duration-fast) var(--ease-apple);
}

.codex-plan__toggle--expanded {
  transform: rotate(180deg);
}

.codex-plan__steps {
  display: flex;
  margin: 0;
  padding: 0;
  flex-direction: column;
  list-style: none;
}

.codex-plan__step {
  position: relative;
  display: grid;
  align-items: flex-start;
  grid-template-columns: 18px minmax(0, 1fr);
  gap: 8px;
  min-height: 25px;
  padding: 1px 0;
}

.codex-plan__marker {
  position: relative;
  display: grid;
  width: 18px;
  height: 18px;
  color: var(--text-subtle);
  background: var(--canvas-raised);
  border: 1px solid var(--line-soft);
  border-radius: 50%;
  place-items: center;
}

.codex-plan__step:not(:last-child) .codex-plan__marker::after {
  position: absolute;
  top: 18px;
  bottom: -8px;
  left: 50%;
  width: 1px;
  content: "";
  background: var(--line-soft);
  transform: translateX(-50%);
}

.codex-plan__dot {
  width: 4px;
  height: 4px;
  background: var(--text-subtle);
  border-radius: 50%;
}

.codex-plan__step-copy {
  padding-top: 1px;
  color: var(--text-muted);
  font-size: var(--font-body);
  line-height: var(--line-body);
}

.codex-plan__step--completed .codex-plan__marker {
  color: var(--system-green);
  background: color-mix(
    in srgb,
    var(--system-green) 11%,
    var(--canvas-raised)
  );
  border-color: color-mix(
    in srgb,
    var(--system-green) 30%,
    transparent
  );
}

.codex-plan__step--completed .codex-plan__step-copy {
  color: var(--text-subtle);
}

.codex-plan__step--inProgress .codex-plan__marker {
  color: var(--accent);
  background: var(--accent-soft);
  border-color: color-mix(
    in srgb,
    var(--accent) 32%,
    transparent
  );
}

.codex-plan__step--inProgress .codex-plan__step-copy {
  color: var(--text);
  font-weight: var(--weight-emphasis);
}

.codex-floating-plan-enter-active,
.codex-floating-plan-leave-active {
  transition:
    opacity var(--duration-fast) var(--ease-apple),
    transform var(--duration-fast) var(--ease-apple);
}

.codex-floating-plan-enter-from,
.codex-floating-plan-leave-to {
  opacity: 0;
  transform: translateY(6px);
}

.codex-turn-timeline {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 10px;
}

.codex-file-changes {
  overflow: hidden;
  background: var(--canvas-raised);
  border: 1px solid var(--line-soft);
  border-radius: 8px;
}

.codex-file-changes > header {
  display: grid;
  min-height: 66px;
  align-items: center;
  grid-template-columns: 34px minmax(0, 1fr) auto;
  gap: var(--space-3);
  padding: var(--space-3) var(--space-4);
}

.codex-file-changes__icon {
  display: grid;
  width: 32px;
  height: 32px;
  color: var(--text-muted);
  background: var(--surface-inset);
  border: 1px solid var(--line-soft);
  border-radius: 7px;
  place-items: center;
}

.codex-file-changes__copy {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 2px;
}

.codex-file-changes__copy strong {
  color: var(--text);
  font-size: var(--font-body);
  font-weight: var(--weight-emphasis);
}

.codex-file-changes__copy small,
.codex-file-changes__stats {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  font-family: var(--font-mono);
  font-size: var(--font-caption);
}

.codex-file-changes__add {
  color: var(--system-green);
}

.codex-file-changes__delete {
  color: var(--system-red);
}

.codex-file-changes__actions {
  display: flex;
  align-items: center;
  gap: var(--space-2);
}

.codex-file-changes__actions button,
.codex-file-changes__list > button,
.codex-file-changes__more {
  color: var(--text-muted);
  background: transparent;
}

.codex-file-changes__actions button {
  display: inline-flex;
  min-height: 30px;
  align-items: center;
  gap: 5px;
  padding: 0 9px;
  font-size: var(--font-caption);
  border: 1px solid var(--line-soft);
  border-radius: 7px;
}

.codex-file-changes__actions button:hover:not(:disabled),
.codex-file-changes__list > button:hover,
.codex-file-changes__more:hover {
  color: var(--text);
  background: var(--hover-bg);
}

.codex-file-changes__actions button:disabled {
  cursor: default;
  opacity: 0.45;
}

.codex-file-changes__list {
  border-top: 1px solid var(--line-soft);
}

.codex-file-changes__list > button {
  display: grid;
  width: 100%;
  min-height: 38px;
  align-items: center;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: var(--space-3);
  padding: 0 var(--space-4);
  text-align: left;
  border-bottom: 1px solid var(--line-soft);
}

.codex-file-changes__list > button code {
  overflow: hidden;
  color: var(--text-muted);
  font-family: var(--font-mono);
  font-size: var(--font-caption);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.codex-file-changes__stats small {
  font-family: var(--font-mono);
  font-size: var(--font-caption);
}

.codex-file-changes__reverted {
  color: var(--text-subtle);
  font-size: var(--font-caption);
}

.codex-file-changes__more {
  display: flex;
  width: 100%;
  min-height: 36px;
  align-items: center;
  gap: 5px;
  padding: 0 var(--space-4);
  font-size: var(--font-caption);
  text-align: left;
}

.codex-file-changes__more > svg {
  transition: transform var(--duration-fast) var(--ease-apple);
}

.codex-file-changes__more--open {
  transform: rotate(180deg);
}

.codex-file-diff-list {
  display: flex;
  max-height: min(68vh, 760px);
  padding: 0 var(--space-5) var(--space-5);
  flex-direction: column;
  gap: var(--space-3);
  overflow: auto;
}

.codex-file-diff {
  overflow: hidden;
  border: 1px solid var(--line-soft);
  border-radius: 8px;
}

.codex-file-diff > header {
  display: flex;
  min-height: 38px;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  padding: 0 var(--space-3);
  background: var(--surface-inset);
  border-bottom: 1px solid var(--line-soft);
}

.codex-file-diff > header code {
  overflow: hidden;
  color: var(--text);
  font-family: var(--font-mono);
  font-size: var(--font-caption);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.codex-file-diff > header span {
  flex: 0 0 auto;
  color: var(--text-subtle);
  font-size: var(--font-caption);
}

.codex-file-diff > pre {
  max-height: 420px;
  margin: 0;
  padding: var(--space-3) 0;
  overflow: auto;
  color: var(--text-muted);
  font-family: var(--font-mono);
  font-size: 12px;
  line-height: 19px;
  background: var(--canvas);
  tab-size: 2;
}

.codex-file-diff > pre code > span {
  display: block;
  min-width: max-content;
  padding: 0 var(--space-3);
  white-space: pre;
}

.codex-diff-line__marker {
  display: inline-block;
  width: 1ch;
  user-select: none;
}

.codex-diff-line__code {
  white-space: pre;
}

.codex-diff-line--add {
  color: var(--system-green);
  background: color-mix(
    in srgb,
    var(--system-green) 8%,
    transparent
  );
}

.codex-diff-line--delete {
  color: var(--system-red);
  background: color-mix(
    in srgb,
    var(--system-red) 8%,
    transparent
  );
}

.codex-diff-line--hunk {
  color: var(--system-blue);
  background: color-mix(
    in srgb,
    var(--system-blue) 7%,
    transparent
  );
}

.codex-diff-line--meta {
  color: var(--text-subtle);
}

.codex-file-diff :deep(.hljs-keyword),
.codex-file-diff :deep(.hljs-literal),
.codex-file-diff :deep(.hljs-symbol),
.codex-file-diff :deep(.hljs-selector-tag) {
  color: var(--syntax-keyword);
}

.codex-file-diff :deep(.hljs-string),
.codex-file-diff :deep(.hljs-regexp),
.codex-file-diff :deep(.hljs-addition) {
  color: var(--syntax-string);
}

.codex-file-diff :deep(.hljs-number) {
  color: var(--syntax-number);
}

.codex-file-diff :deep(.hljs-comment),
.codex-file-diff :deep(.hljs-quote) {
  color: var(--syntax-comment);
  font-style: italic;
}

.codex-file-diff :deep(.hljs-built_in),
.codex-file-diff :deep(.hljs-function),
.codex-file-diff :deep(.hljs-title.function_) {
  color: var(--syntax-function);
}

.codex-file-diff :deep(.hljs-class),
.codex-file-diff :deep(.hljs-type),
.codex-file-diff :deep(.hljs-title.class_),
.codex-file-diff :deep(.hljs-attr),
.codex-file-diff :deep(.hljs-property),
.codex-file-diff :deep(.hljs-variable),
.codex-file-diff :deep(.hljs-tag),
.codex-file-diff :deep(.hljs-name) {
  color: var(--syntax-type);
}

.codex-file-diff :deep(.hljs-meta),
.codex-file-diff :deep(.hljs-section) {
  color: var(--text-subtle);
}

.codex-file-diff > p,
.codex-file-undo-list {
  margin: 0;
  padding: var(--space-3);
  color: var(--text-muted);
  font-family: var(--font-mono);
  font-size: var(--font-caption);
  line-height: var(--line-caption);
}

.codex-file-undo-list {
  display: block;
  white-space: pre-wrap;
}

.codex-execution-group {
  width: 100%;
}

.codex-execution-group__summary {
  display: inline-grid;
  width: fit-content;
  max-width: 100%;
  min-height: 28px;
  align-items: center;
  grid-template-columns: 18px auto auto 13px;
  column-gap: 6px;
  padding: 2px 7px;
  color: var(--text-subtle);
  font-size: var(--font-caption);
  line-height: var(--line-caption);
  cursor: pointer;
  list-style: none;
  background: color-mix(
    in srgb,
    var(--surface-inset) 34%,
    transparent
  );
  border: 1px solid transparent;
  border-radius: 6px;
  transition:
    color var(--duration-fast) var(--ease-apple),
    background var(--duration-fast) var(--ease-apple),
    border-color var(--duration-fast) var(--ease-apple);
}

.codex-execution-group__summary:hover {
  color: var(--text-muted);
  background: color-mix(
    in srgb,
    var(--surface-inset) 68%,
    transparent
  );
}

.codex-execution-group__summary::-webkit-details-marker {
  display: none;
}

.codex-execution-group__icon {
  display: grid;
  width: 18px;
  height: 18px;
  color: var(--text-subtle);
  background: transparent;
  border-radius: 4px;
  place-items: center;
}

.codex-execution-group__icon > svg {
  width: 12px;
  height: 12px;
  stroke-width: 1.8;
}

.codex-execution-group__summary > span:nth-child(2) {
  min-width: 0;
  overflow: hidden;
  color: inherit;
  font-weight: var(--weight-regular);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.codex-execution-group__count {
  padding: 0 2px;
  color: var(--text-subtle);
  font-family: var(--font-mono);
  font-size: var(--font-caption);
  background: transparent;
}

.codex-execution-group__chevron {
  color: var(--text-subtle);
  transition: transform var(--duration-fast) var(--ease-apple);
}

.codex-execution-group[open] > .codex-execution-group__summary {
  color: var(--text-muted);
  background: color-mix(
    in srgb,
    var(--surface-inset) 54%,
    transparent
  );
}

.codex-execution-group[open]
  > .codex-execution-group__summary
  .codex-execution-group__chevron {
  transform: rotate(90deg);
}

.codex-execution-group__items {
  display: flex;
  margin-top: 3px;
  padding-left: 10px;
  flex-direction: column;
  gap: 4px;
  border-left: 1px solid var(--line-soft);
  transform: translateX(6px);
}

.codex-activity-notice {
  display: flex;
  min-height: 26px;
  align-items: center;
  gap: var(--space-2);
  padding: 0 var(--space-2);
  color: var(--codex-message-muted);
  font-size: var(--font-body);
  line-height: var(--codex-message-line);
}

.codex-activity-notice > svg {
  flex: 0 0 auto;
  color: var(--text-subtle);
}

.codex-activity-group {
  width: 100%;
}

.codex-activity-group__summary {
  display: grid;
  min-height: 34px;
  align-items: center;
  grid-template-columns: 26px minmax(0, 1fr) auto 13px;
  column-gap: 8px;
  padding: 4px 8px;
  color: var(--text-muted);
  font-size: var(--font-body);
  line-height: var(--codex-message-line);
  cursor: pointer;
  list-style: none;
  background: color-mix(
    in srgb,
    var(--surface-inset) 72%,
    transparent
  );
  border: 1px solid transparent;
  border-radius: 7px;
  transition:
    color var(--duration-fast) var(--ease-apple),
    background var(--duration-fast) var(--ease-apple),
    border-color var(--duration-fast) var(--ease-apple);
}

.codex-activity-group__summary:hover {
  color: var(--text);
  background: var(--canvas-raised);
  border-color: var(--line-soft);
}

.codex-activity-group__summary::-webkit-details-marker {
  display: none;
}

.codex-activity-group__icon {
  display: grid;
  width: 24px;
  height: 24px;
  color: var(--icon);
  background: var(--canvas-raised);
  border: 1px solid var(--line-soft);
  border-radius: 6px;
  place-items: center;
}

.codex-activity-group__icon > svg {
  width: 14px;
  height: 14px;
  stroke-width: 1.8;
}

.codex-activity-group__summary > span {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.codex-activity-group__count {
  min-width: 22px;
  padding: 1px 6px;
  color: var(--text-muted);
  font-family: var(--font-mono);
  font-size: var(--font-caption);
  text-align: center;
  background: var(--surface-inset);
  border: 1px solid var(--line-soft);
  border-radius: var(--radius-badge);
}

.codex-activity-group__chevron {
  transition: transform var(--duration-fast) var(--ease-apple);
}

.codex-activity-group[open] > .codex-activity-group__summary {
  color: var(--text);
  background: var(--canvas-raised);
  border-color: var(--line-soft);
}

.codex-activity-group[open]
  > .codex-activity-group__summary
  .codex-activity-group__icon {
  color: var(--accent);
  background: var(--accent-soft);
  border-color: color-mix(
    in srgb,
    var(--accent) 16%,
    transparent
  );
}

.codex-activity-group[open] > .codex-activity-group__summary
  .codex-activity-group__chevron {
  transform: rotate(90deg);
}

.codex-activity-group__items {
  display: flex;
  width: calc(100% - var(--space-6));
  margin: var(--space-2) 0 0 var(--space-6);
  flex-direction: column;
  gap: 2px;
}

.codex-activity {
  width: 100%;
  background: transparent;
}

.codex-activity + .codex-activity {
  border-top: 0;
}

.codex-activity summary {
  display: grid;
  min-height: 32px;
  align-items: center;
  grid-template-columns: 26px minmax(0, 1fr) auto 13px;
  column-gap: 8px;
  padding: 3px 8px;
  color: var(--text-muted);
  font-size: var(--font-body);
  cursor: pointer;
  list-style: none;
  border-radius: 7px;
  transition:
    color var(--duration-fast) var(--ease-apple),
    background var(--duration-fast) var(--ease-apple);
}

.codex-activity summary:hover {
  color: var(--text);
  background: var(--hover-bg);
}

.codex-activity summary::-webkit-details-marker {
  display: none;
}

.codex-activity__icon {
  display: grid;
  width: 24px;
  height: 24px;
  color: var(--icon);
  background: var(--surface-inset);
  border: 1px solid var(--line-soft);
  border-radius: 6px;
  place-items: center;
}

.codex-activity__icon > svg {
  width: 13px;
  height: 13px;
  stroke-width: 1.8;
}

.codex-activity summary > span:not(.codex-activity__icon) {
  min-width: 0;
  overflow: hidden;
  font-size: var(--font-body);
  line-height: var(--codex-message-line);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.codex-activity summary small {
  display: inline-flex;
  flex: 0 0 auto;
  align-items: center;
  gap: 3px;
  color: var(--text-subtle);
  font-family: var(--font-mono);
  font-size: var(--font-caption);
  font-variant-numeric: tabular-nums;
  line-height: var(--line-caption);
}

.codex-activity__chevron {
  width: 13px;
  height: 13px;
  flex: 0 0 auto;
  color: var(--codex-message-subtle);
  opacity: 0;
  transition:
    opacity var(--duration-fast) var(--ease-apple),
    transform var(--duration-fast) var(--ease-apple);
}

.codex-activity summary:hover .codex-activity__chevron,
.codex-activity summary:focus-visible .codex-activity__chevron,
.codex-activity[open] .codex-activity__chevron {
  opacity: 1;
}

.codex-activity[open] .codex-activity__chevron {
  transform: rotate(90deg);
}

.codex-activity__panel {
  margin: 3px 0 8px 22px;
  overflow: hidden;
  background: var(--surface-inset);
  border: 1px solid var(--line-soft);
  border-radius: 7px;
}

.codex-activity__panel > header {
  padding: 7px 10px 6px;
  color: var(--text-muted);
  font-size: 12px;
  line-height: 18px;
  background: color-mix(
    in srgb,
    var(--canvas-raised) 72%,
    transparent
  );
  border-bottom: 1px solid var(--line-soft);
}

.codex-activity__panel > pre {
  max-height: 260px;
  margin: 0;
  padding: var(--space-2) var(--space-3);
  overflow: auto;
  color: var(--text);
  font-family: var(--font-mono);
  font-size: 12px;
  line-height: 19px;
  tab-size: 2;
  white-space: pre-wrap;
  background: transparent;
  border: 0;
}

.codex-activity__image {
  display: flex;
  width: 100%;
  min-width: 0;
  align-items: center;
  gap: var(--space-2);
  padding: var(--space-2) var(--space-3);
  color: var(--text);
  text-align: left;
  background: transparent;
}

.codex-activity__image:hover {
  background: var(--hover-bg);
}

.codex-activity__image:focus-visible {
  outline: 2px solid var(--system-blue);
  outline-offset: -2px;
}

.codex-activity__image > svg {
  flex: 0 0 auto;
  color: var(--accent);
}

.codex-activity__image > span {
  min-width: 0;
  flex: 1;
  overflow: hidden;
  font-size: var(--font-caption);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.codex-activity__image > small {
  flex: 0 0 auto;
  color: var(--accent);
  font-size: var(--font-caption);
  font-weight: var(--weight-emphasis);
}

.codex-assistant-message {
  width: 100%;
  max-width: 100%;
  min-width: 0;
  padding: 2px 0 4px;
  overflow-wrap: anywhere;
}

.codex-markdown {
  margin-left: 5px;
  color: var(--codex-message-text);
  font-size: 14px;
  font-weight: var(--weight-emphasis);
  line-height: 23px;
  overflow-wrap: anywhere;
}

.codex-markdown :deep(p) {
  margin: 0 0 16px;
}

.codex-markdown :deep(p:last-child) {
  margin-bottom: 0;
}

.codex-markdown :deep(.codex-structured-result--conclusion) {
  font-weight: var(--weight-emphasis);
}

.codex-markdown :deep(.codex-structured-result--success) {
  color: color-mix(in srgb, var(--system-green) 65%, var(--text));
}

.codex-markdown :deep(.codex-structured-result--danger) {
  color: color-mix(in srgb, var(--system-red) 62%, var(--text));
}

.codex-markdown :deep(.codex-structured-result--warning) {
  color: color-mix(in srgb, var(--system-orange) 68%, var(--text));
}

.codex-markdown :deep(.codex-structured-result--neutral) {
  color: var(--accent);
}

.codex-markdown :deep(.codex-structured-label) {
  display: inline-flex;
  align-items: center;
  padding: 1px 6px;
  color: var(--accent);
  font-size: 0.94em;
  font-weight: var(--weight-emphasis);
  background: var(--accent-soft);
  border-radius: var(--radius-badge);
}

.codex-markdown :deep(.codex-code-review-result) {
  margin: 6px 0 18px;
  overflow: hidden;
  color: var(--text);
  background: var(--canvas-raised);
  border: 1px solid var(--line-soft);
  border-radius: var(--radius-panel);
}

.codex-markdown :deep(.codex-code-review-result > header) {
  display: flex;
  min-width: 0;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-3);
  padding: var(--space-3);
  background: var(--surface-secondary);
  border-bottom: 1px solid var(--line-soft);
}

.codex-markdown :deep(.codex-code-review-result > header > div) {
  display: flex;
  min-width: 0;
  align-items: center;
  gap: var(--space-2);
}

.codex-markdown :deep(.codex-code-review-result__label) {
  color: var(--text);
  font-size: var(--font-body);
  font-weight: var(--weight-emphasis);
}

.codex-markdown :deep(.codex-code-review-result > header small) {
  color: var(--text-subtle);
  font-size: var(--font-caption);
}

.codex-markdown :deep(.codex-code-review-result__verdict) {
  flex: 0 0 auto;
  padding: 2px 7px;
  font-size: var(--font-caption);
  font-weight: var(--weight-emphasis);
  white-space: nowrap;
  border-radius: var(--radius-badge);
}

.codex-markdown :deep(.codex-code-review-result__verdict--manual) {
  color: var(--system-orange);
  background: color-mix(
    in srgb,
    var(--system-orange) 10%,
    transparent
  );
}

.codex-markdown :deep(.codex-code-review-result__verdict--pass) {
  color: var(--system-green);
  background: color-mix(
    in srgb,
    var(--system-green) 10%,
    transparent
  );
}

.codex-markdown :deep(.codex-code-review-result__summary) {
  margin: 0;
  padding: var(--space-3);
  color: var(--text-muted);
  font-size: var(--font-body);
  line-height: 20px;
}

.codex-markdown :deep(.codex-code-review-result__empty) {
  margin: 0;
  padding: 0 var(--space-3) var(--space-3);
  color: var(--system-green);
  font-size: var(--font-caption);
}

.codex-markdown :deep(.codex-code-review-result__findings) {
  border-top: 1px solid var(--line-soft);
}

.codex-markdown :deep(.codex-code-review-result__finding) {
  padding: var(--space-3);
  border-top: 1px solid var(--line-soft);
}

.codex-markdown
  :deep(.codex-code-review-result__finding:first-child) {
  border-top: 0;
}

.codex-markdown :deep(.codex-code-review-result__finding-title) {
  display: flex;
  min-width: 0;
  align-items: center;
  gap: var(--space-2);
}

.codex-markdown
  :deep(.codex-code-review-result__finding-title > strong) {
  min-width: 0;
  color: var(--text);
  font-size: var(--font-body);
  font-weight: var(--weight-emphasis);
  line-height: 20px;
}

.codex-markdown :deep(.codex-code-review-result__severity) {
  flex: 0 0 auto;
  padding: 1px 5px;
  font-size: var(--font-caption);
  font-weight: var(--weight-emphasis);
  border-radius: var(--radius-badge);
}

.codex-markdown
  :deep(.codex-code-review-result__severity--blocking) {
  color: var(--system-red);
  background: color-mix(
    in srgb,
    var(--system-red) 9%,
    transparent
  );
}

.codex-markdown
  :deep(.codex-code-review-result__severity--warning) {
  color: var(--system-orange);
  background: color-mix(
    in srgb,
    var(--system-orange) 10%,
    transparent
  );
}

.codex-markdown
  :deep(.codex-code-review-result__severity--suggestion) {
  color: var(--text-muted);
  background: var(--surface-inset);
}

.codex-markdown :deep(.codex-code-review-result__manual) {
  flex: 0 0 auto;
  margin-left: auto;
  padding: 1px 5px;
  color: var(--accent);
  font-size: var(--font-caption);
  background: var(--accent-soft);
  border-radius: var(--radius-badge);
}

.codex-markdown :deep(.codex-code-review-result__location) {
  display: block;
  width: fit-content;
  max-width: 100%;
  margin-top: 6px;
  padding: 2px 6px;
  overflow: hidden;
  color: var(--text-subtle);
  font-family: var(--font-mono);
  font-size: var(--font-caption);
  text-overflow: ellipsis;
  white-space: nowrap;
  background: var(--surface-inset);
  border-radius: var(--radius-badge);
}

.codex-markdown :deep(.codex-code-review-result__detail) {
  display: grid;
  grid-template-columns: 32px minmax(0, 1fr);
  gap: var(--space-2);
  margin: var(--space-2) 0 0;
  color: var(--text-muted);
  font-size: 12px;
  line-height: 19px;
}

.codex-markdown :deep(.codex-code-review-result__detail strong) {
  color: var(--text);
  font-size: var(--font-caption);
  font-weight: var(--weight-emphasis);
}

.codex-markdown :deep(.codex-code-review-result__detail span) {
  min-width: 0;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.codex-markdown :deep(h1),
.codex-markdown :deep(h2),
.codex-markdown :deep(h3) {
  margin: var(--space-4) 0 var(--space-2);
  font-weight: var(--weight-emphasis);
  line-height: 1.35;
}

.codex-markdown :deep(h1) {
  font-size: var(--font-title);
}

.codex-markdown :deep(h2),
.codex-markdown :deep(h3) {
  font-size: var(--font-body);
}

.codex-markdown :deep(ul),
.codex-markdown :deep(ol) {
  margin: var(--space-2) 0 var(--space-3);
  padding-left: var(--space-5);
}

.codex-markdown :deep(code) {
  padding: 2px 5px;
  color: var(--codex-message-text);
  font-family: var(--font-mono);
  font-size: var(--codex-inline-font);
  line-height: 18px;
  background: var(--codex-inline-code-bg);
  border-radius: var(--radius-badge);
  overflow-wrap: anywhere;
}

.codex-markdown :deep(pre) {
  max-width: 100%;
  margin: var(--space-3) 0;
  padding: var(--space-3);
  background: var(--canvas);
  border: 1px solid var(--line-soft);
  border-radius: var(--radius-control);
  overflow-wrap: anywhere;
  white-space: pre-wrap;
  word-break: break-word;
}

.codex-markdown :deep(pre code) {
  padding: 0;
  background: transparent;
  white-space: inherit;
}

.codex-markdown :deep(a) {
  color: var(--accent);
  overflow-wrap: anywhere;
  word-break: break-word;
}

.codex-markdown :deep(img),
.codex-markdown :deep(table) {
  max-width: 100%;
}

.codex-markdown :deep(table) {
  width: 100%;
  table-layout: fixed;
}

.codex-markdown :deep(th),
.codex-markdown :deep(td) {
  overflow-wrap: anywhere;
  word-break: break-word;
}

.codex-markdown :deep(blockquote) {
  margin: var(--space-3) 0;
  padding-left: var(--space-3);
  color: var(--text-muted);
  border-left: 2px solid var(--line);
}

.codex-stream-cursor {
  display: inline-block;
  width: 7px;
  height: 15px;
  margin-left: 2px;
  vertical-align: -2px;
  background: var(--accent);
  animation: codex-cursor 0.9s steps(2, start) infinite;
}

.codex-task-error {
  margin: 0;
  color: var(--system-red);
  font-size: var(--font-caption);
  line-height: var(--line-caption);
}

.codex-review-link {
  display: flex;
  justify-content: flex-start;
  margin-top: var(--space-2);
}

.codex-review-link button {
  display: inline-flex;
  height: 28px;
  align-items: center;
  gap: 5px;
  padding: 0 9px;
  color: var(--accent);
  font-size: var(--font-caption);
  background: var(--accent-soft);
  border: 1px solid color-mix(in srgb, var(--accent) 16%, transparent);
  border-radius: var(--radius-control);
}

.codex-review-link button:hover {
  background: color-mix(in srgb, var(--accent) 14%, transparent);
}

.codex-composer {
  position: relative;
  z-index: 2;
  flex: 0 0 auto;
  padding: var(--space-4) var(--space-5) var(--space-5);
  background: var(--canvas-raised);
}

.codex-queue {
  display: flex;
  width: 100%;
  max-width: 840px;
  max-height: 210px;
  margin: 0 auto var(--space-2);
  overflow-y: auto;
  overscroll-behavior: contain;
  scrollbar-gutter: stable;
  flex-direction: column;
  gap: var(--space-1);
}

.codex-queue > header {
  display: flex;
  min-height: 20px;
  align-items: center;
  gap: var(--space-1);
  padding: 0 var(--space-1);
  color: var(--text-subtle);
  font-size: var(--font-caption);
}

.codex-queue > header > svg {
  flex: 0 0 auto;
}

.codex-queue > header small {
  color: var(--text-subtle);
  font-family: var(--font-mono);
  font-variant-numeric: tabular-nums;
}

.codex-queue__item {
  display: grid;
  min-height: 40px;
  grid-template-columns: auto minmax(0, 1fr) auto;
  align-items: center;
  gap: var(--space-2);
  padding: var(--space-1) var(--space-2);
  color: var(--text-muted);
  background: var(--surface-secondary);
  border-radius: var(--radius-panel);
  transition:
    opacity var(--duration-fast) var(--ease-apple),
    box-shadow var(--duration-fast) var(--ease-apple);
}

.codex-queue__item--dragging {
  opacity: 0.45;
}

.codex-queue__item--drop-target {
  box-shadow: inset 0 2px 0 var(--system-blue);
}

.codex-queue__drag {
  display: inline-flex;
  min-width: 28px;
  height: 24px;
  flex: 0 0 auto;
  align-items: center;
  justify-content: center;
  gap: 1px;
  color: var(--text-subtle);
  cursor: grab;
}

.codex-queue__drag:active {
  cursor: grabbing;
}

.codex-queue__drag small {
  font-family: var(--font-mono);
  font-size: var(--font-caption);
}

.codex-queue__prompt {
  min-width: 0;
  flex: 1;
  overflow: hidden;
  font-size: var(--font-body);
  line-height: 20px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.codex-queue__actions {
  display: flex;
  flex: 0 0 auto;
  align-items: center;
  gap: 2px;
}

.codex-queue__actions > button,
.codex-queue__actions :deep(.ui-action-menu__trigger) {
  display: inline-flex;
  width: 24px;
  height: 24px;
  flex: 0 0 auto;
  align-items: center;
  justify-content: center;
  padding: 0;
  color: var(--icon);
  background: transparent;
  border-radius: var(--radius-control);
}

.codex-queue__actions > .codex-queue__steer {
  width: auto;
  gap: 4px;
  padding: 0 7px;
  color: var(--system-blue);
  font-size: var(--font-caption);
  font-weight: var(--weight-emphasis);
  background: var(--accent-soft);
}

.codex-queue__actions > button:hover:not(:disabled),
.codex-queue__actions :deep(.ui-action-menu__trigger:hover) {
  color: var(--icon-hover);
  background: var(--hover-bg);
}

.codex-queue__actions > .codex-queue__steer:hover:not(:disabled) {
  color: var(--system-blue);
  background: color-mix(
    in srgb,
    var(--system-blue) 16%,
    var(--canvas-raised)
  );
}

.codex-queue__actions > button:disabled {
  color: var(--text-subtle);
  background: transparent;
}

.codex-queue-editor {
  padding: var(--space-3) var(--space-5) var(--space-5);
}

.codex-composer__dock {
  position: relative;
  width: 100%;
  max-width: 840px;
  margin: 0 auto;
}

.codex-composer-project {
  position: relative;
  z-index: 0;
  display: flex;
  width: min(calc(100% - 40px), 840px);
  min-height: 30px;
  align-items: center;
  margin: 0 auto -8px;
  padding: 5px 14px 13px 8px;
  color: var(--text-muted);
  font-size: var(--font-body);
  background: var(--surface-secondary);
  border-radius: 12px 12px 0 0;
}

.codex-composer-project__clear {
  position: relative;
  display: grid;
  width: 22px;
  height: 22px;
  flex: 0 0 auto;
  padding: 0;
  color: var(--text-muted);
  background: transparent;
  border-radius: 50%;
  place-items: center;
}

.codex-composer-project__clear:hover {
  color: var(--text);
  background: var(--hover-bg);
}

.codex-composer-project__clear::after {
  position: absolute;
  z-index: 30;
  bottom: calc(100% + 7px);
  left: 50%;
  padding: 5px 9px;
  color: var(--tooltip-text);
  font-size: var(--font-caption);
  line-height: 1.3;
  white-space: nowrap;
  pointer-events: none;
  content: attr(data-tooltip);
  background: var(--tooltip-bg);
  border-radius: 7px;
  opacity: 0;
  transform: translate(-50%, 3px);
  transition:
    opacity var(--duration-fast) var(--ease-apple),
    transform var(--duration-fast) var(--ease-apple);
}

.codex-composer-project__clear:hover::after,
.codex-composer-project__clear:focus-visible::after {
  opacity: 1;
  transform: translate(-50%, 0);
}

.codex-composer-project__select {
  display: flex;
  min-width: 0;
  height: 22px;
  flex: 1;
  align-items: center;
  gap: 6px;
  padding: 0 6px;
  color: inherit;
  text-align: left;
  background: transparent;
  border-radius: var(--radius-control);
}

.codex-composer-project__select:hover {
  color: var(--text);
  background: var(--hover-bg);
}

.codex-composer-project__select:focus-visible,
.codex-composer-project__clear:focus-visible {
  outline: 2px solid var(--system-blue);
  outline-offset: 1px;
}

.codex-composer-project__select > svg {
  flex: 0 0 auto;
  color: var(--text-muted);
}

.codex-composer-project__select > span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.codex-composer-bug-picker {
  position: absolute;
  z-index: 21;
  bottom: calc(100% + 8px);
  left: 50%;
  display: flex;
  width: min(100%, 420px);
  max-height: min(56vh, 440px);
  padding: 10px;
  flex-direction: column;
  background: var(--canvas-raised);
  border: 1px solid var(--line-soft);
  border-radius: 14px;
  box-shadow:
    0 0 0 1px rgb(0 0 0 / 3%),
    0 16px 48px rgb(0 0 0 / 12%),
    0 3px 12px rgb(0 0 0 / 6%);
  transform: translateX(-50%);
}

.codex-composer-bug-picker > header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 3px 4px 8px;
}

.codex-composer-bug-picker > header > span {
  display: inline-flex;
  min-width: 0;
  align-items: center;
  gap: 7px;
}

.codex-composer-bug-picker > header svg {
  flex: 0 0 auto;
  color: var(--system-orange);
}

.codex-composer-bug-picker > header strong {
  overflow: hidden;
  color: var(--text);
  font-size: var(--font-body);
  font-weight: var(--weight-emphasis);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.codex-composer-bug-picker > header small {
  flex: 0 0 auto;
  color: var(--text-subtle);
  font-size: var(--font-caption);
}

.codex-composer-bug-picker__search {
  display: flex;
  height: 34px;
  flex: 0 0 auto;
  align-items: center;
  gap: 7px;
  padding: 0 9px;
  color: var(--text-subtle);
  background: var(--surface-inset);
  border: 1px solid transparent;
  border-radius: 9px;
}

.codex-composer-bug-picker__search:focus-within {
  border-color: color-mix(
    in srgb,
    var(--system-blue) 42%,
    transparent
  );
  box-shadow: var(--focus-ring);
}

.codex-composer-bug-picker__search > svg {
  flex: 0 0 auto;
}

.codex-composer-bug-picker__search > input {
  min-width: 0;
  flex: 1;
  padding: 0;
  color: var(--text);
  font-size: var(--font-body);
  background: transparent;
  border: 0;
  outline: none;
}

.codex-composer-bug-picker__search > input::placeholder {
  color: var(--text-subtle);
}

.codex-composer-bug-picker__list {
  display: flex;
  min-height: 0;
  margin-top: 6px;
  flex-direction: column;
  gap: 1px;
  overflow-y: auto;
}

.codex-composer-bug-picker__list > button {
  display: grid;
  width: 100%;
  min-height: 48px;
  grid-template-columns: auto minmax(0, 1fr) 14px;
  align-items: center;
  gap: 9px;
  padding: 6px 8px;
  color: var(--text-muted);
  text-align: left;
  background: transparent;
  border-radius: 8px;
}

.codex-composer-bug-picker__list > button:hover,
.codex-composer-bug-picker__list > button[aria-selected="true"] {
  color: var(--text);
  background: var(--hover-bg);
}

.codex-composer-bug-picker__list > button > svg {
  color: var(--system-blue);
}

.codex-composer-bug-picker__id {
  color: var(--system-blue);
  font-family: var(--font-mono);
  font-size: var(--font-caption);
}

.codex-composer-bug-picker__copy {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 2px;
}

.codex-composer-bug-picker__copy strong,
.codex-composer-bug-picker__copy small {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.codex-composer-bug-picker__copy strong {
  color: var(--text);
  font-size: var(--font-caption);
  font-weight: var(--weight-emphasis);
}

.codex-composer-bug-picker__copy small {
  color: var(--text-subtle);
  font-size: var(--font-caption);
}

.codex-composer-bug-picker__state,
.codex-composer-bug-picker__error {
  display: flex;
  min-height: 96px;
  align-items: center;
  justify-content: center;
  gap: 6px;
  margin: 0;
  padding: 16px;
  color: var(--text-subtle);
  font-size: var(--font-caption);
  line-height: var(--line-caption);
  text-align: center;
}

.codex-composer-bug-picker__error {
  color: var(--system-red);
}

.codex-composer-bug-picker__clear {
  min-height: 32px;
  margin-top: 6px;
  padding: 6px 8px;
  color: var(--text-muted);
  font-size: var(--font-caption);
  text-align: left;
  background: transparent;
  border-top: 1px solid var(--line-soft);
  border-radius: 0 0 7px 7px;
}

.codex-composer-bug-picker__clear:hover {
  color: var(--text);
  background: var(--hover-bg);
}

.codex-composer-note-picker > header svg,
.codex-composer-note-picker
  .codex-composer-bug-picker__list
  > button
  > svg {
  color: var(--system-blue);
}

.codex-composer-bug-picker__list
  > .codex-composer-note-option {
  min-height: 64px;
}

.codex-composer-note-option__icon {
  display: grid;
  width: 24px;
  height: 24px;
  color: var(--system-blue);
  background: color-mix(
    in srgb,
    var(--system-blue) 8%,
    transparent
  );
  border-radius: 6px;
  place-items: center;
}

.codex-composer-note-option__icon > svg {
  color: var(--system-blue);
}

.codex-composer-note-option
  .codex-composer-bug-picker__copy
  em {
  overflow: hidden;
  color: var(--text-subtle);
  font-size: 11px;
  font-style: normal;
  line-height: 15px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.codex-development-resource-picker > header svg {
  color: #14a38b;
}

.codex-development-resource-picker :deep(.ui-segmented) {
  display: grid;
  width: 100%;
  margin: 0 0 8px;
}

.codex-development-resource-picker__notice {
  margin: 6px 4px 0;
  color: var(--system-orange);
  font-size: 11px;
  line-height: 16px;
}

.codex-composer-bug-picker__list
  > .codex-development-resource-option {
  min-height: 54px;
}

.codex-development-resource-option__icon {
  display: grid;
  width: 24px;
  height: 24px;
  color: #14a38b;
  background: color-mix(in srgb, #14a38b 9%, transparent);
  border-radius: 6px;
  place-items: center;
}

.codex-development-resource-option__icon > svg {
  color: #14a38b;
}

.codex-development-resource-option__asset {
  display: grid;
  width: 24px;
  height: 24px;
  overflow: hidden;
  background: var(--surface-inset);
  border-radius: 6px;
  place-items: center;
}

.codex-development-resource-option__asset > img {
  width: 16px;
  height: 16px;
  object-fit: contain;
}

.codex-development-resource-picker__footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-top: 6px;
  padding: 8px 4px 2px;
  color: var(--text-subtle);
  font-size: var(--font-caption);
  border-top: 1px solid var(--line-soft);
}

.codex-development-resource-picker__footer > button {
  min-width: 58px;
  height: 28px;
  padding: 0 10px;
  color: var(--canvas-raised);
  font-size: var(--font-caption);
  background: var(--label);
  border-radius: 7px;
}

.codex-git-commit-picker > header svg,
.codex-git-commit-picker__icon {
  color: var(--system-blue);
}

.codex-git-commit-picker__select-all {
  height: 24px;
  padding: 0 8px;
  color: var(--system-blue);
  font-size: var(--font-caption);
  background: var(--accent-soft);
  border: 0;
  border-radius: var(--radius-control);
}

.codex-git-commit-picker__select-all:disabled {
  color: var(--text-subtle);
  background: var(--surface-inset);
}

.codex-git-commit-picker
  .codex-development-resource-picker__footer
  > span {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.codex-git-commit-picker__icon {
  display: grid;
  width: 24px;
  height: 24px;
  background: color-mix(
    in srgb,
    var(--system-blue) 9%,
    transparent
  );
  border-radius: 6px;
  place-items: center;
}

.codex-composer-add {
  --codex-add-icon-color: var(--text-muted);

  position: absolute;
  z-index: 18;
  bottom: calc(100% + 8px);
  left: 50%;
  width: 100%;
  max-height: 430px;
  padding: 8px;
  overflow-y: auto;
  background: var(--canvas-raised);
  border: 1px solid var(--line-soft);
  border-radius: 14px;
  box-shadow:
    0 0 0 1px rgb(0 0 0 / 3%),
    0 16px 48px rgb(0 0 0 / 12%),
    0 3px 12px rgb(0 0 0 / 6%);
  transform: translateX(-50%);
}

.codex-composer-add > header {
  padding: 5px 8px 7px;
  color: var(--text-subtle);
  font-size: var(--font-body);
}

.codex-composer-add > button {
  display: grid;
  width: 100%;
  min-height: 34px;
  grid-template-columns: 20px minmax(0, 1fr);
  align-items: center;
  gap: 8px;
  padding: 5px 8px;
  color: var(--text);
  text-align: left;
  background: transparent;
  border-radius: 8px;
}

.codex-composer-add > button:hover,
.codex-composer-add > button:focus-visible {
  background: var(--hover-bg);
}

.codex-composer-add > button > svg {
  color: var(--codex-add-icon-color);
}

.codex-composer-add__directory {
  --codex-add-icon-color: #4c8bf5;
}

.codex-composer-add__branch {
  --codex-add-icon-color: var(--system-blue);
}

.codex-composer-add__commit {
  --codex-add-icon-color: var(--system-blue);
}

.codex-composer-add__user-task {
  --codex-add-icon-color: var(--system-blue);
}

.codex-composer-add__development {
  --codex-add-icon-color: #14a38b;
}

.codex-composer-add__bug {
  --codex-add-icon-color: var(--system-orange);
}

.codex-composer-add__note {
  --codex-add-icon-color: var(--system-blue);
}

.codex-composer-add__mcp {
  --codex-add-icon-color: var(--system-green);
}

.codex-composer-add__mcp > span {
  align-items: center;
}

.codex-composer-add__mcp--selected {
  background: color-mix(
    in srgb,
    var(--system-green) 8%,
    transparent
  );
}

.codex-composer-add__mcp-check {
  flex: 0 0 auto;
  margin-left: auto;
  color: var(--system-green);
}

.codex-composer-add__usage {
  --codex-add-icon-color: var(--system-green);
}

.codex-composer-add__tasks {
  --codex-add-icon-color: #8b5cf6;
}

.codex-composer-add > button > span {
  display: flex;
  min-width: 0;
  align-items: baseline;
  gap: 8px;
}

.codex-composer-add strong {
  flex: 0 0 auto;
  font-size: var(--font-body);
  font-weight: var(--weight-regular);
}

.codex-composer-add small {
  min-width: 0;
  overflow: hidden;
  color: var(--text-subtle);
  font-size: var(--font-caption);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.codex-composer-add__section {
  margin: 7px 0 3px;
  padding: 0 8px;
  color: var(--text-subtle);
  font-size: var(--font-body);
}

.codex-composer-menu-enter-active,
.codex-composer-menu-leave-active {
  transition:
    opacity var(--duration-fast) var(--ease-apple),
    transform var(--duration-fast) var(--ease-apple);
}

.codex-composer-menu-enter-from,
.codex-composer-menu-leave-to {
  opacity: 0;
  transform: translateX(-50%) translateY(6px) scale(0.99);
}

.codex-composer__box {
  position: relative;
  z-index: 1;
  width: 100%;
  overflow: hidden;
  background: var(--canvas-raised);
  border: 0;
  border-radius: 22px;
  box-shadow:
    0 0 0 1px rgb(0 0 0 / 4%),
    0 2px 8px rgb(0 0 0 / 4%),
    0 4px 40px 8px rgb(0 0 0 / 2.4%);
  corner-shape: superellipse(1.1);
  transition:
    background var(--duration-fast) var(--ease-apple),
    box-shadow var(--duration-fast) var(--ease-apple);
}

.codex-composer__box:focus-within {
  box-shadow:
    0 0 0 1px color-mix(in srgb, var(--label) 9%, transparent),
    0 2px 8px rgb(0 0 0 / 5%),
    0 4px 40px 8px rgb(0 0 0 / 3%);
}

.codex-composer__box--dragging {
  background: color-mix(
    in srgb,
    var(--system-blue) 5%,
    var(--canvas-raised)
  );
  box-shadow:
    0 0 0 1px var(--system-blue),
    0 4px 40px 8px rgb(0 0 0 / 4%);
}

.codex-composer__file-input {
  display: none;
}

.codex-composer-bug-context {
  display: flex;
  min-height: 32px;
  align-items: center;
  gap: 7px;
  margin: 10px 10px 0;
  padding: 5px 5px 5px 9px;
  color: var(--text-muted);
  font-size: var(--font-caption);
  line-height: 18px;
  background: var(--surface-inset);
  border: 1px solid var(--line-soft);
  border-radius: 9px;
}

.codex-composer-bug-context > svg {
  flex: 0 0 auto;
  color: var(--system-orange);
}

.codex-composer-bug-context > span {
  min-width: 0;
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.codex-composer-bug-context strong {
  margin-right: 4px;
  color: var(--system-blue);
  font-family: var(--font-mono);
  font-weight: var(--weight-emphasis);
}

.codex-composer-note-context {
  background: color-mix(
    in srgb,
    var(--system-blue) 4%,
    var(--canvas-raised)
  );
  border-color: color-mix(
    in srgb,
    var(--system-blue) 12%,
    var(--line-soft)
  );
}

.codex-composer-note-context > svg {
  color: var(--system-blue);
}

.codex-composer-note-context strong {
  font-family: var(--font-sans);
}

.codex-composer-branch-context {
  background: color-mix(
    in srgb,
    var(--system-blue) 5%,
    var(--canvas-raised)
  );
  border-color: color-mix(
    in srgb,
    var(--system-blue) 16%,
    var(--line-soft)
  );
}

.codex-composer-branch-context > svg {
  color: var(--system-blue);
}

.codex-composer-branch-context strong {
  color: var(--system-blue);
  font-family: var(--font-sans);
}

.codex-composer-user-task-context {
  background: color-mix(
    in srgb,
    var(--system-blue) 4%,
    var(--canvas-raised)
  );
  border-color: color-mix(
    in srgb,
    var(--system-blue) 12%,
    var(--line-soft)
  );
}

.codex-composer-user-task-context > svg {
  color: var(--system-blue);
}

.codex-composer-user-task-context strong {
  font-family: var(--font-sans);
}

.codex-composer-resource-context {
  background: color-mix(in srgb, #14a38b 4%, var(--canvas-raised));
  border-color: color-mix(
    in srgb,
    #14a38b 13%,
    var(--line-soft)
  );
}

.codex-composer-resource-context > svg {
  color: #14a38b;
}

.codex-composer-resource-context strong {
  color: #14a38b;
  font-family: var(--font-sans);
}

.codex-composer-mcp-context {
  background: color-mix(
    in srgb,
    var(--system-green) 7%,
    var(--canvas-raised)
  );
  border-color: color-mix(
    in srgb,
    var(--system-green) 18%,
    var(--line-soft)
  );
}

.codex-composer-mcp-context > svg {
  color: var(--system-green);
}

.codex-composer-mcp-context strong {
  color: var(--system-green);
  font-family: var(--font-sans);
}

.codex-composer-bug-context small {
  margin-left: 4px;
  color: var(--text-subtle);
  font-size: var(--font-caption);
}

.codex-composer-bug-context > button {
  display: grid;
  width: 22px;
  height: 22px;
  flex: 0 0 auto;
  padding: 0;
  color: var(--text-subtle);
  background: transparent;
  border-radius: 6px;
  place-items: center;
}

.codex-composer-bug-context > button:hover:not(:disabled) {
  color: var(--text);
  background: var(--hover-bg);
}

.codex-composer-bug-context > button:disabled {
  opacity: 0.4;
}

.codex-pending-attachments {
  display: flex;
  gap: var(--space-1);
  padding: var(--space-3) var(--space-3) 0;
  flex-wrap: wrap;
}

.codex-pending-attachment {
  display: grid;
  width: min(240px, 100%);
  min-width: 0;
  min-height: 38px;
  grid-template-columns: 28px minmax(0, 1fr) 20px;
  align-items: center;
  gap: var(--space-2);
  padding: 4px 5px;
  color: var(--text-muted);
  background: var(--surface-inset);
  border: 1px solid var(--line-soft);
  border-radius: var(--radius-control);
}

.codex-pending-attachment--error {
  border-color: color-mix(
    in srgb,
    var(--system-red) 34%,
    var(--line-soft)
  );
}

.codex-pending-attachment__preview {
  display: grid;
  width: 28px;
  height: 28px;
  overflow: hidden;
  color: var(--icon);
  background: var(--canvas-raised);
  border-radius: var(--radius-badge);
  place-items: center;
}

.codex-pending-attachment__preview img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.codex-pending-attachment__preview-button {
  padding: 0;
  border: 0;
  cursor: zoom-in;
}

.codex-pending-attachment__preview-button:hover {
  box-shadow: inset 0 0 0 1px var(--system-blue);
}

.codex-pending-attachment__preview-button:focus-visible {
  outline: 2px solid var(--system-blue);
  outline-offset: 1px;
}

.codex-pending-attachment__copy {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 1px;
}

.codex-pending-attachment__copy strong,
.codex-pending-attachment__copy small {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.codex-pending-attachment__copy strong {
  color: var(--text);
  font-size: var(--font-caption);
  font-weight: var(--weight-emphasis);
}

.codex-pending-attachment__copy small {
  color: var(--text-subtle);
  font-size: var(--font-caption);
}

.codex-pending-attachment--error
  .codex-pending-attachment__copy
  small {
  color: var(--system-red);
}

.codex-pending-attachment > svg {
  color: var(--text-subtle);
}

.codex-pending-attachment__remove {
  display: grid;
  width: 20px;
  height: 20px;
  padding: 0;
  color: var(--icon);
  background: transparent;
  border-radius: var(--radius-badge);
  place-items: center;
}

.codex-pending-attachment__remove:hover {
  color: var(--system-red);
  background: var(--hover-bg);
}

.codex-composer textarea {
  display: block;
  width: 100%;
  min-height: 46px;
  max-height: 192px;
  padding: 14px 16px 2px;
  color: var(--text);
  font-size: 14px;
  line-height: 20px;
  resize: none;
  background: transparent;
  border: 0;
}

.codex-composer textarea::placeholder {
  color: var(--text-subtle);
}

.codex-composer textarea:focus-visible {
  outline: none;
}

.codex-composer__footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding: 2px 10px 10px;
  flex-wrap: wrap;
}

.codex-composer__leading {
  display: flex;
  min-width: 0;
  flex: 1;
  align-items: center;
  gap: 6px;
}

.codex-composer-add-trigger {
  display: grid;
  width: 28px;
  height: 28px;
  flex: 0 0 auto;
  padding: 0;
  color: var(--text-muted);
  background: var(--surface-inset);
  border-radius: 50%;
  place-items: center;
}

.codex-composer-add-trigger:hover:not(:disabled) {
  color: var(--text);
  background: var(--hover-bg);
}

.codex-composer-add-trigger:disabled {
  opacity: 0.35;
}

.codex-composer-access {
  display: inline-flex;
  min-width: 0;
  height: 28px;
  align-items: center;
  gap: 5px;
  padding: 0 6px;
  color: var(--system-orange);
  font-size: var(--font-body);
  white-space: nowrap;
  background: transparent;
  border: 0;
  border-radius: 8px;
}

.codex-composer-access > svg {
  flex: 0 0 auto;
}

.codex-composer-access--full {
  color: var(--codex-full-access);
}

.codex-composer-access:hover:not(:disabled),
.codex-composer-access[aria-expanded="true"] {
  background: color-mix(
    in srgb,
    var(--system-orange) 7%,
    transparent
  );
}

.codex-composer-access--full:hover:not(:disabled),
.codex-composer-access--full[aria-expanded="true"] {
  background: color-mix(
    in srgb,
    var(--codex-full-access) 8%,
    transparent
  );
}

.codex-composer-access:disabled {
  opacity: 0.5;
}

.codex-composer__actions {
  display: flex;
  min-width: 0;
  flex: 0 0 auto;
  align-items: center;
  gap: 4px;
}

.codex-run-config {
  display: flex;
  min-width: 0;
  align-items: center;
  gap: 2px;
}

.codex-run-trigger {
  display: inline-flex;
  width: min(220px, 60vw);
  height: 28px;
  min-width: 0;
  align-items: center;
  justify-content: center;
  gap: 3px;
  padding: 0 7px;
  color: var(--text-muted);
  font-size: var(--font-caption);
  background: transparent;
  border: 0;
  border-radius: 8px;
  box-shadow: none;
  transition:
    color var(--duration-fast) var(--ease-apple),
    background var(--duration-fast) var(--ease-apple);
}

.codex-run-trigger:hover:not(:disabled) {
  color: var(--text);
  background: var(--hover-bg);
}

.codex-run-trigger[aria-expanded="true"],
.codex-run-trigger:focus-visible {
  color: var(--text);
  background: var(--hover-bg);
  outline: none;
  box-shadow: none;
}

.codex-run-trigger:disabled {
  opacity: 0.45;
}

.codex-run-trigger__model {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.codex-run-trigger__effort {
  flex: 0 0 auto;
  color: var(--text-subtle);
  white-space: nowrap;
}

.codex-run-trigger > svg {
  flex: 0 0 auto;
  color: var(--text-subtle);
}

.codex-run-settings {
  position: absolute;
  z-index: 20;
  right: clamp(18px, calc(100% - 348px), 46px);
  bottom: 48px;
  width: min(330px, calc(100% - 36px));
  padding: 15px 16px 16px;
  background: var(--canvas-raised);
  border: 0;
  border-radius: 16px;
  box-shadow:
    0 0 0 1px rgb(0 0 0 / 3%),
    0 16px 44px rgb(0 0 0 / 13%),
    0 3px 12px rgb(0 0 0 / 6%);
  corner-shape: superellipse(1.1);
}

.codex-run-settings > strong {
  display: block;
  color: var(--codex-reasoning-blue);
  font-size: var(--font-body);
  font-weight: var(--weight-emphasis);
  line-height: 20px;
  text-align: center;
}

.codex-run-settings__model {
  display: flex;
  width: 100%;
  height: 28px;
  align-items: center;
  justify-content: center;
  gap: 2px;
  padding: 0 8px;
  color: var(--text-muted);
  font-size: var(--font-body);
  background: transparent;
  border-radius: 7px;
}

.codex-run-settings__model:hover {
  color: var(--text);
  background: var(--hover-bg);
}

.codex-run-settings__model > span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.codex-run-settings__models {
  display: flex;
  max-height: 140px;
  margin: 4px 0 8px;
  padding: 4px;
  flex-direction: column;
  gap: 1px;
  overflow-y: auto;
  background: var(--surface-secondary);
  border-radius: 8px;
}

.codex-run-settings__models > button {
  display: flex;
  min-height: 30px;
  align-items: center;
  gap: 8px;
  padding: 0 8px;
  color: var(--text-muted);
  font-size: var(--font-caption);
  text-align: left;
  background: transparent;
  border-radius: 6px;
}

.codex-run-settings__models > button:hover,
.codex-run-settings__models > button[aria-selected="true"] {
  color: var(--text);
  background: var(--canvas-raised);
}

.codex-run-settings__models > button > span {
  min-width: 0;
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.codex-run-settings__models > button > svg {
  flex: 0 0 auto;
  color: var(--codex-reasoning-blue);
}

.codex-effort-slider {
  position: relative;
  height: 28px;
  margin-top: 10px;
}

.codex-effort-slider > input {
  width: 100%;
  height: 28px;
  margin: 0;
  padding: 0;
  appearance: none;
  background: linear-gradient(
    to right,
    var(--codex-reasoning-blue) 0 var(--effort-progress),
    color-mix(in srgb, var(--codex-reasoning-blue) 24%, transparent)
      var(--effort-progress) 100%
  );
  border: 0;
  border-radius: 999px;
  outline: none;
}

.codex-effort-slider > input::-webkit-slider-runnable-track {
  height: 28px;
  background: transparent;
}

.codex-effort-slider > input::-webkit-slider-thumb {
  width: 28px;
  height: 28px;
  appearance: none;
  background: var(--canvas-raised);
  border: 1px solid rgb(0 0 0 / 12%);
  border-radius: 50%;
  box-shadow: 0 1px 3px rgb(0 0 0 / 14%);
}

.codex-effort-slider > input:focus-visible {
  box-shadow: 0 0 0 3px color-mix(in srgb, var(--system-blue) 18%, transparent);
}

.codex-effort-slider > input:disabled {
  opacity: 0.6;
}

.codex-effort-slider__markers {
  position: absolute;
  top: 0;
  right: 14px;
  bottom: 0;
  left: 14px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  pointer-events: none;
}

.codex-effort-slider__markers > i {
  width: 4px;
  height: 4px;
  background: rgb(255 255 255 / 36%);
  border-radius: 50%;
}

.codex-effort-slider__markers > i.active {
  background: rgb(255 255 255 / 52%);
}

.codex-run-settings-enter-active,
.codex-run-settings-leave-active {
  transition:
    opacity var(--duration-fast) var(--ease-apple),
    transform var(--duration-fast) var(--ease-apple);
  transform-origin: right bottom;
}

.codex-run-settings-enter-from,
.codex-run-settings-leave-to {
  opacity: 0;
  transform: translateY(6px) scale(0.98);
}

.codex-access-settings {
  position: absolute;
  z-index: 20;
  bottom: calc(100% + 8px);
  left: clamp(18px, calc(100% - 388px), 44px);
  width: min(370px, calc(100% - 36px));
  padding: 9px;
  background: var(--canvas-raised);
  border: 1px solid var(--line-soft);
  border-radius: 16px;
  box-shadow:
    0 0 0 1px rgb(0 0 0 / 3%),
    0 16px 44px rgb(0 0 0 / 13%),
    0 3px 12px rgb(0 0 0 / 6%);
  corner-shape: superellipse(1.1);
}

.codex-access-settings > header {
  padding: 6px 8px 9px;
  color: var(--text-muted);
  font-size: var(--font-body);
}

.codex-access-options {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.codex-access-options > button {
  display: grid;
  width: 100%;
  min-height: 54px;
  grid-template-columns: 24px minmax(0, 1fr) 18px;
  align-items: center;
  gap: 9px;
  padding: 7px 9px;
  color: var(--text);
  text-align: left;
  background: transparent;
  border-radius: 10px;
}

.codex-access-options > button:hover:not(:disabled) {
  background: var(--hover-bg);
}

.codex-access-options > button:disabled {
  opacity: 0.45;
}

.codex-access-option__icon {
  display: grid;
  color: var(--text-muted);
  place-items: center;
}

.codex-access-option__copy {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 1px;
}

.codex-access-option__copy strong {
  font-size: var(--font-body);
  font-weight: var(--weight-emphasis);
  line-height: 18px;
}

.codex-access-option__copy small {
  color: var(--text-subtle);
  font-size: var(--font-caption);
  line-height: 16px;
}

.codex-access-option__check {
  color: var(--system-blue);
}

.codex-access-options
  > .codex-access-option--full
  .codex-access-option__icon {
  color: var(--codex-full-access);
}

.codex-access-options
  > .codex-access-option--full.codex-access-option--selected {
  color: var(--codex-full-access);
  background: var(--surface-inset);
}

.codex-access-options
  > .codex-access-option--full.codex-access-option--selected
  .codex-access-option__copy
  strong,
.codex-access-options
  > .codex-access-option--full.codex-access-option--selected
  .codex-access-option__check {
  color: var(--codex-full-access);
}

.codex-access-settings-enter-active,
.codex-access-settings-leave-active {
  transition:
    opacity var(--duration-fast) var(--ease-apple),
    transform var(--duration-fast) var(--ease-apple);
  transform-origin: left bottom;
}

.codex-access-settings-enter-from,
.codex-access-settings-leave-to {
  opacity: 0;
  transform: translateY(6px) scale(0.98);
}

.codex-model-loading {
  display: inline-flex;
  height: 28px;
  align-items: center;
  padding: 0 7px;
  color: var(--text-subtle);
  font-size: var(--font-caption);
}

.codex-composer__actions > button {
  display: grid;
  width: 32px;
  height: 32px;
  flex: 0 0 auto;
  padding: 0;
  color: var(--codex-send-foreground);
  background: var(--codex-send-surface);
  border-radius: 50%;
  place-items: center;
  transition:
    filter var(--duration-fast) var(--ease-apple),
    background var(--duration-fast) var(--ease-apple);
}

.codex-composer__actions > button:hover:not(:disabled) {
  filter: brightness(0.9);
}

.codex-composer__actions > button:disabled {
  color: var(--text-subtle);
  background: var(--segmented-track);
}

.codex-task-stats {
  display: flex;
  align-items: center;
  gap: var(--space-5);
  padding: 0 var(--space-4) var(--space-4);
}

.codex-task-stats span {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 3px;
  color: var(--text-subtle);
  font-size: var(--font-caption);
  flex-direction: row-reverse;
}

.codex-task-stats strong {
  color: var(--text);
  font-family: var(--font-mono);
  font-size: var(--font-caption);
  font-weight: var(--weight-emphasis);
}

.codex-task-list {
  display: flex;
  min-height: 0;
  flex: 1;
  flex-direction: column;
  gap: 10px;
  padding: var(--space-1) var(--space-3) var(--space-3);
  overflow-y: auto;
}

.codex-task {
  padding: var(--space-3);
  background: var(--canvas-raised);
  border-radius: 8px;
  box-shadow: var(--shadow-panel);
  cursor: pointer;
  transition:
    background var(--duration-fast) var(--ease-apple),
    box-shadow var(--duration-fast) var(--ease-apple);
}

.codex-task:hover {
  background: var(--hover-bg);
}

.codex-task:focus-visible {
  outline: 2px solid var(--accent);
  outline-offset: 1px;
}

.codex-task-jump-target {
  outline: 2px solid transparent;
  outline-offset: 5px;
  animation: codex-task-jump-pulse 1.4s var(--ease-apple);
}

@keyframes codex-task-jump-pulse {
  15%,
  70% {
    outline-color: var(--accent);
  }

  100% {
    outline-color: transparent;
  }
}

.codex-task header {
  display: flex;
  align-items: center;
  gap: 6px;
  color: var(--text-muted);
}

.codex-task header > svg {
  color: var(--codex-task-status-color, var(--text-muted));
}

.codex-task__header--running {
  --codex-task-status-color: var(--system-blue);
}

.codex-task__header--queued {
  --codex-task-status-color: var(--system-orange);
}

.codex-task__header--completed {
  --codex-task-status-color: var(--system-green);
}

.codex-task__header--failed {
  --codex-task-status-color: var(--system-red);
}

.codex-task__header--interrupted {
  --codex-task-status-color: var(--system-orange);
}

.codex-task header strong {
  flex: 1;
  color: var(
    --codex-task-status-color,
    var(--text-muted)
  );
  font-size: var(--font-body);
  font-weight: var(--weight-emphasis);
}

.codex-task header time {
  color: var(--text-subtle);
  font-family: var(--font-mono);
  font-size: var(--font-caption);
}

.codex-task > p {
  display: -webkit-box;
  margin: 10px 0 12px;
  overflow: hidden;
  color: var(--text);
  font-size: var(--font-caption);
  line-height: var(--line-body);
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 3;
}

.codex-task > div {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.codex-task > div .codex-task-stat,
.codex-task > div .codex-zentao-status {
  --codex-task-stat-color: var(--system-blue);

  display: inline-flex;
  align-items: center;
  padding: 3px 6px;
  color: var(--codex-task-stat-color);
  font-size: var(--font-caption);
  font-weight: var(--weight-emphasis);
  background: color-mix(
    in srgb,
    var(--codex-task-stat-color) 10%,
    transparent
  );
  border-radius: var(--radius-badge);
}

.codex-task > div .codex-task-stat--items {
  --codex-task-stat-color: var(--system-blue);
}

.codex-task > div .codex-task-stat--commands {
  --codex-task-stat-color: var(--system-green);
}

.codex-task > div .codex-task-stat--files {
  --codex-task-stat-color: var(--system-orange);
}

.codex-task > div .codex-task-stat--duration {
  --codex-task-stat-color: color-mix(
    in srgb,
    var(--system-blue) 55%,
    var(--system-red)
  );
}

.codex-task > div .codex-task-stat--tokens {
  --codex-task-stat-color: color-mix(
    in srgb,
    var(--system-blue) 70%,
    var(--system-green)
  );
}

.codex-task > div .codex-task-stat--bugs {
  --codex-task-stat-color: var(--system-red);
}

.codex-task > div .codex-task-stat--automation {
  --codex-task-stat-color: var(--system-blue);
}

.codex-task > div .codex-zentao-status {
  --codex-task-stat-color: var(--system-orange);
}

.codex-task > div .codex-zentao-status--success {
  --codex-task-stat-color: var(--system-green);
}

.codex-task > div .codex-zentao-status--error {
  --codex-task-stat-color: var(--system-red);
}

.codex-task > div .codex-zentao-retry {
  cursor: pointer;
}

.codex-task > div .codex-zentao-retry:hover {
  background: color-mix(in srgb, var(--system-red) 14%, transparent);
}

.codex-task > .codex-task__zentao-actions {
  padding-top: 9px;
  margin-top: 10px;
  border-top: 1px solid var(--line-soft);
}

.codex-task__zentao-actions button {
  display: inline-flex;
  min-height: 26px;
  align-items: center;
  gap: 5px;
  padding: 0 8px;
  color: var(--system-blue);
  font-size: var(--font-caption);
  font-weight: var(--weight-emphasis);
  background: var(--accent-soft);
  border-radius: var(--radius-control);
}

.codex-task__zentao-actions button:hover:not(:disabled) {
  background: color-mix(
    in srgb,
    var(--system-blue) 16%,
    var(--canvas-raised)
  );
}

.codex-task__zentao-actions button:disabled {
  color: var(--text-subtle);
  background: var(--surface-inset);
}

.codex-mobile-panel-button,
.codex-mobile-scrim {
  display: none;
}

@keyframes codex-cursor {
  50% {
    opacity: 0;
  }
}

@media (hover: none) {
  .codex-project-section__create {
    pointer-events: auto;
    opacity: 0.72;
  }
}

@media (max-width: 1100px) {
  .codex-workspace {
    grid-template-columns: 296px minmax(0, 1fr);
  }

  .codex-tasks {
    position: absolute;
    z-index: 12;
    top: 0;
    right: 0;
    bottom: 0;
    width: min(88vw, 310px);
    border-left: 1px solid var(--line);
    box-shadow: var(--shadow-popover);
    transform: translateX(102%);
    transition: transform var(--duration-window) var(--ease-apple);
  }

  .codex-tasks--open {
    transform: translateX(0);
  }

  .codex-mobile-scrim {
    position: absolute;
    z-index: 11;
    inset: 0;
    display: block;
    padding: 0;
    background: rgb(0 0 0 / 18%);
    border-radius: inherit;
  }
}

@media (max-width: 760px) {
  .codex-workspace {
    grid-template-columns: minmax(0, 1fr);
  }

  .codex-composer-project__clear::after {
    left: -4px;
    transform: translateY(3px);
  }

  .codex-composer-project__clear:hover::after,
  .codex-composer-project__clear:focus-visible::after {
    transform: translateY(0);
  }

  .codex-sessions {
    position: absolute;
    z-index: 12;
    top: 0;
    bottom: 0;
    left: 0;
    width: min(82vw, 260px);
    border-right: 1px solid var(--line);
    box-shadow: var(--shadow-popover);
    transform: translateX(-102%);
    transition: transform var(--duration-window) var(--ease-apple);
  }

  .codex-main__header--new {
    display: flex;
    min-height: 44px;
    padding: 8px 12px;
    border-bottom: 0;
  }

  .codex-main__header--new .codex-main__heading > div,
  .codex-main__header--new .codex-main__actions {
    display: none;
  }

  .codex-mobile-panel-button,
  .codex-sessions__actions > .codex-mobile-panel-button {
    display: grid;
    width: 26px;
    height: 26px;
    padding: 0;
    color: var(--text-muted);
    background: var(--control-bg);
    border-radius: var(--radius-control);
    box-shadow: var(--control-shadow);
    place-items: center;
  }

  .codex-sessions--open {
    transform: translateX(0);
  }

  .codex-session-actions {
    opacity: 0.72;
  }

  .codex-main__header {
    padding: var(--space-2) var(--space-3);
  }

  .codex-task-trigger span {
    display: none;
  }

  .codex-task-trigger {
    width: auto;
    padding: 0 var(--space-1);
  }

  .codex-usage-toolbar {
    align-items: flex-start;
    flex-direction: column;
  }

  .codex-usage-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .codex-usage-grid article {
    min-height: 88px;
  }

  .codex-usage-breakdown {
    grid-template-columns: 1fr 1fr;
  }

  .codex-transcript {
    padding: var(--space-4) var(--space-3);
  }

  .codex-user-turn {
    max-width: 88%;
  }

  .codex-file-changes > header {
    grid-template-columns: 32px minmax(0, 1fr);
    padding: var(--space-3);
  }

  .codex-file-changes__actions {
    grid-column: 1 / -1;
    justify-content: flex-end;
  }

  .codex-file-changes__list > button,
  .codex-file-changes__more {
    padding-inline: var(--space-3);
  }

  .codex-composer {
    padding: var(--space-3);
  }

  .codex-composer-bug-picker {
    width: 100%;
  }

  .codex-composer__footer {
    align-items: center;
  }

  .codex-run-config :deep(.ui-select) {
    max-width: min(190px, 54vw);
  }

  .codex-run-config :deep(.ui-select:last-child) {
    max-width: 86px;
  }

  .codex-pending-attachment {
    width: 100%;
  }

  .codex-unavailable {
    align-items: flex-start;
  }

  .codex-unavailable div {
    flex-direction: column;
    align-items: flex-start;
    gap: 2px;
  }
}
</style>
