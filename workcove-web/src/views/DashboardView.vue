<script setup lang="ts">
import {
  AppWindow,
  ArrowLeftRight,
  ArrowUpRight,
  Bell,
  Boxes,
  Bug,
  CalendarDays,
  Check,
  CheckCheck,
  ChevronDown,
  ChevronRight,
  Clock3,
  Code2,
  Copy,
  Database,
  FileText,
  FolderKanban,
  FolderCode,
  FolderOpen,
  FlaskConical,
  GitBranch,
  Globe2,
  HardDrive,
  History,
  Home,
  Inbox,
  Info,
  KeyRound,
  Keyboard,
  ListTodo,
  LogIn,
  LogOut,
  Mail,
  Menu,
  NotebookPen,
  PanelLeft,
  Pause,
  Play,
  Plus,
  Palette,
  RefreshCw,
  Rocket,
  RotateCcw,
  ScanSearch,
  Search,
  Server,
  Settings,
  ShieldCheck,
  Terminal,
  Trash2,
  UserRound,
  WandSparkles,
  Workflow,
  X,
} from '@lucide/vue'
import type { Component } from 'vue'
import {
  computed,
  defineAsyncComponent,
  nextTick,
  onBeforeUnmount,
  onMounted,
  ref,
  watch,
} from 'vue'
import { useRoute, useRouter } from 'vue-router'

import {
  getAutomationCaseSettings,
  getCodexStatus,
} from '@/api/codex'
import { getCcSwitchUsage } from '@/api/ccSwitch'
import {
  getUnreadNotificationCount,
  listCalendarNotifications,
  markAllCalendarNotificationsRead,
  markCalendarNotificationRead,
} from '@/api/calendar'
import {
  getSystemServices,
  type SystemServiceStatus,
} from '@/api/system'
import { prepareZentaoTestRun } from '@/api/zentao'
import { searchMailMessages } from '@/api/mail'
import {
  getVaultSecret,
  getVaultStatus,
  listVaultEntries,
} from '@/api/vault'
import {
  discoverGitRepositories,
  executeGitOperation,
  getGitReviewContext,
  inspectGitRepository,
} from '@/api/gitRepositories'
import ccSwitchIcon from '@/assets/integrations/cc-switch.png'
import clickhouseIcon from '@/assets/integrations/clickhouse.svg'
import codexIcon from '@/assets/integrations/codex.png'
import mysqlIcon from '@/assets/integrations/mysql.svg'
import sogouInputIcon from '@/assets/integrations/sogou-input.png'
import {
  PRODUCT_NAME,
  PRODUCT_TAGLINE,
  PRODUCT_VERSION_LABEL,
} from '@/brand'
import AppTitlebar from '@/components/business/AppTitlebar.vue'
import ApplicationLibrary from '@/components/business/applications/ApplicationLibrary.vue'
import DeploymentLibrary from '@/components/business/development/DeploymentLibrary.vue'
import CodeReviewLibrary from '@/components/business/development/CodeReviewLibrary.vue'
import GitRepositoryLibrary from '@/components/business/development/GitRepositoryLibrary.vue'
import JenkinsLibrary from '@/components/business/development/JenkinsLibrary.vue'
import ServerManagement from '@/components/business/development/ServerManagement.vue'
import TestEnvironmentLibrary from '@/components/business/development/TestEnvironmentLibrary.vue'
import TestEnvironmentPickerDialog from '@/components/business/development/TestEnvironmentPickerDialog.vue'
import WorkDirectoryLibrary from '@/components/business/development/WorkDirectoryLibrary.vue'
import AutomationCaseLibrary from '@/components/business/development/AutomationCaseLibrary.vue'
import ZentaoBugLibrary from '@/components/business/development/ZentaoBugLibrary.vue'
import MailWorkspace from '@/components/business/mail/MailWorkspace.vue'
import CodexFooterProgress from '@/components/business/codex/CodexFooterProgress.vue'
import ProfileEditor from '@/components/business/ProfileEditor.vue'
import AgentEngineSettings from '@/components/business/settings/AgentEngineSettings.vue'
import CodexIdentitySettings from '@/components/business/settings/CodexIdentitySettings.vue'
import AccountSecuritySettings from '@/components/business/settings/AccountSecuritySettings.vue'
import DiskCleanupSettings from '@/components/business/settings/DiskCleanupSettings.vue'
import GlobalSearchHotkeySettings from '@/components/business/settings/GlobalSearchHotkeySettings.vue'
import ScreensaverSettings from '@/components/business/settings/ScreensaverSettings.vue'
import StyleGuidePanel from '@/components/business/settings/StyleGuidePanel.vue'
import TaskLibrary from '@/components/business/tasks/TaskLibrary.vue'
import VaultPasswordPicker from '@/components/business/vault/VaultPasswordPicker.vue'
import EmbeddedBrowserDialog from '@/components/business/websites/EmbeddedBrowserDialog.vue'
import WebsiteLibrary from '@/components/business/websites/WebsiteLibrary.vue'
import ShortcutVisual from '@/components/business/workbench/ShortcutVisual.vue'
import WorkbenchHome from '@/components/business/workbench/WorkbenchHome.vue'
import WellnessReminderBar from '@/components/business/workbench/WellnessReminderBar.vue'
import WellnessQuickActions from '@/components/business/workbench/WellnessQuickActions.vue'
import WorkbenchWellnessPanel from '@/components/business/workbench/WorkbenchWellnessPanel.vue'
import WellnessRestOverlay from '@/components/business/workbench/WellnessRestOverlay.vue'
import WorkspaceSwitcher from '@/components/business/workspaces/WorkspaceSwitcher.vue'
import BrandMark from '@/components/ui/BrandMark.vue'
import CodexMark from '@/components/ui/CodexMark.vue'
import UiButton from '@/components/ui/UiButton.vue'
import UiConfirmDialog from '@/components/ui/UiConfirmDialog.vue'
import UiDialog from '@/components/ui/UiDialog.vue'
import UiPagination from '@/components/ui/UiPagination.vue'
import UiFidgetSpinner from '@/components/ui/UiFidgetSpinner.vue'
import UiSearchInput from '@/components/ui/UiSearchInput.vue'
import UiSegmentedControl from '@/components/ui/UiSegmentedControl.vue'
import UiSelect from '@/components/ui/UiSelect.vue'
import SettingsCard from '@/components/ui/SettingsCard.vue'
import SettingsRow from '@/components/ui/SettingsRow.vue'
import ZentaoMark from '@/components/ui/ZentaoMark.vue'
import { useActivityTracker } from '@/composables/useActivityTracker'
import { usePagination } from '@/composables/usePagination'
import {
  DEFAULT_CODEX_ASSISTANT_NAME,
  loadUserWorkbenchData,
  loadUserWorkbenchSettings,
  saveUserWorkbenchData,
  saveUserWorkbenchSettings,
} from '@/services/userWorkbench'
import {
  applyWorkTaskExecutionUpdate,
  normalizeWorkTask,
  workTaskListSummary,
} from '@/services/userTasks'
import {
  canSearchWorkFiles,
  copyAbsolutePath,
  openWorkFile,
  searchWorkFiles,
  showWorkFileInFolder,
  type WorkFileSearchItem,
} from '@/services/workFileSearch'
import { zentaoAutomationCasePrompt } from '@/utils/zentaoAutomationCase'
import { shortcutIconUrls } from '@/services/localShortcuts'
import {
  loadSearchHistory,
  saveSearchHistory,
  type SearchHistoryEntry,
} from '@/services/searchHistory'
import {
  DEFAULT_VAULT_UNLOCK_MINUTES,
  normalizeVaultUnlockMinutes,
  VAULT_UNLOCK_MINUTE_OPTIONS,
} from '@/services/vaultPreferences'
import {
  DEFAULT_GLOBAL_SEARCH_SHORTCUT,
  globalSearchShortcutLabel,
  matchesGlobalSearchShortcut,
  normalizeGlobalSearchShortcut,
} from '@/services/globalSearchShortcuts'
import {
  checkMailNotifications,
  loadMailNotifications,
  markAllMailNotificationsRead,
  markMailNotificationRead,
  unreadMailNotificationCount,
  type MailInboxNotification,
} from '@/services/mailNotifications'
import { zentaoTestRepairPrompt } from '@/services/zentaoTestRepair'
import { publishZentaoTestResultComment } from '@/services/zentaoTestComment'
import { useAuthStore } from '@/stores/useAuthStore'
import { useActivityStore } from '@/stores/useActivityStore'
import { useCodexStore } from '@/stores/useCodexStore'
import { useCodeReviewStore } from '@/stores/useCodeReviewStore'
import { useDatabaseStore } from '@/stores/useDatabaseStore'
import { useDeploymentStore } from '@/stores/useDeploymentStore'
import { useGitRepositoryStore } from '@/stores/useGitRepositoryStore'
import { useManagedServerStore } from '@/stores/useManagedServerStore'
import { useShortcutStore } from '@/stores/useShortcutStore'
import { useScreensaverStore } from '@/stores/useScreensaverStore'
import { useTestEnvironmentStore } from '@/stores/useTestEnvironmentStore'
import { useWorkDirectoryStore } from '@/stores/useWorkDirectoryStore'
import { useWorkspaceStore } from '@/stores/useWorkspaceStore'
import { useWorkNoteStore } from '@/stores/useWorkNoteStore'
import { useWellnessStore } from '@/stores/useWellnessStore'
import { useZentaoStore } from '@/stores/useZentaoStore'
import { useZentaoPlanStore } from '@/stores/useZentaoPlanStore'
import { useZentaoTestStore } from '@/stores/useZentaoTestStore'
import {
  useThemeStore,
  type FontPreference,
  type ThemePreference,
} from '@/stores/theme'
import type {
  WorkNote,
  WorkProject,
  WorkTask,
  WorkTaskExecutionUpdate,
  WorkTaskInput,
  WorkTaskProjectOption,
} from '@/types/workbench'
import type {
  CodexTask,
  CodexTaskAttachment,
  CodexTestRepairTaskPayload,
} from '@/types/codex'
import type { WorkNote as StoredWorkNote } from '@/types/workNote'
import type { CalendarNotification } from '@/types/calendar'
import type { DeploymentConfig } from '@/types/deployment'
import type {
  GitCommitInfo,
  GitRepository,
  GitReviewContext,
  GitRepositoryStatus,
} from '@/types/gitRepository'
import { buildCodexQuickCommitPrompt } from '@/utils/codexCommitPrompt'
import type { PageSearchRequest } from '@/types/pageSearch'
import type {
  MailOpenRequest,
  MailSearchResult,
} from '@/types/mail'
import type { TestEnvironment } from '@/types/testEnvironment'
import {
  DEFAULT_VAULT_CATEGORY,
  type VaultEntry,
} from '@/types/vault'
import type { ZentaoBug } from '@/types/zentao'
import type { ZentaoTestResult } from '@/types/zentaoTest'
import type {
  ZentaoPlanDeployment,
  ZentaoPlanProject,
  ZentaoPlanRun,
  ZentaoPlanStage,
  ZentaoPlanTaskContext,
} from '@/types/zentaoPlan'
import { codexProjectsForWorkspace } from '@/utils/codexProjects'
import { codexTaskDisplayText } from '@/utils/codexTaskDisplay'
import {
  codeReviewPatchFromTask,
  codeReviewPrompt,
} from '@/utils/codeReview'
import {
  deploymentTriggerPaths,
  deploymentsForPlanTest,
} from '@/utils/deploymentScope'
import { openWebsiteUrl } from '@/utils/openWebsite'
import { extractZentaoResolution } from '@/utils/zentaoResolution'
import {
  canMarkZentaoBugResolved,
  isZentaoBugFinished,
  zentaoBugStatusMeta,
  zentaoBugsReadyToAutoResolve,
} from '@/utils/zentaoBugWorkflow'
import { autoSelectVaultCredential } from '@/utils/vaultCredentialMatch'
import {
  hasNewPlanCommit,
  isPathWithinProject,
  parseZentaoVerification,
  planCodeReviewEnabled,
  planChangedPathDirectory,
  planReviewFilesForCommit,
  relatedFilesFromCodexTask,
  reusableZentaoPlanSessionId,
  nextZentaoPlanBug,
  zentaoPlanBugProcessingSignature,
  zentaoPlanBugForRun,
  zentaoPlanCommitPrompt,
  zentaoPlanRepairLimitReached,
  zentaoPlanRepairLimitReason,
  zentaoPlanResumeMode,
  zentaoPlanResumeStage,
  zentaoPlanSolvePrompt,
  zentaoPlanVerificationPrompt,
} from '@/utils/zentaoPlan'
import { runZentaoPlanDeploymentBatch } from '@/utils/zentaoPlanDeployment'
import { presentZentaoPlanError } from '@/utils/zentaoPlanError'
import {
  findZentaoPlanStageTask,
  zentaoPlanStageLabels,
} from '@/utils/zentaoPlanHistory'
import { zentaoTestResultPassed } from '@/utils/zentaoTestResult'
import { zentaoManualReviewPrompt } from '@/utils/zentaoManualReview'
import {
  formatWellnessDuration,
  localDateKey,
  wellnessClockMode,
  wellnessClockOutConfirmation,
  wellnessDaySummary,
} from '@/utils/wellness'

type DashboardNotification =
  | CalendarNotification
  | MailInboxNotification

type ViewId =
  | 'overview'
  | 'websites'
  | 'codex'
  | 'apps'
  | 'workDirectories'
  | 'gitRepositories'
  | 'databases'
  | 'deployments'
  | 'jenkins'
  | 'zentaoBugs'
  | 'codeReviews'
  | 'automationCases'
  | 'testEnvironments'
  | 'servers'
  | 'tasks'
  | 'notes'
  | 'vault'
  | 'mail'
  | 'calendar'
  | 'projects'
  | 'profile'
  | 'settings'

type NavigationMode = 'normal' | 'accordion'
type NavigationGroup = 'daily' | 'development' | 'resource'
type SettingsSection =
  | 'general'
  | 'security'
  | 'appearance'
  | 'shortcuts'
  | 'assistant'
  | 'integrations'
  | 'services'
  | 'storage'
  | 'about'

interface SettingsNavigationItem {
  id: SettingsSection
  label: string
  description: string
  icon: Component
}

interface SettingsNavigationGroup {
  id: string
  label: string
  items: SettingsNavigationItem[]
}

type LocalIntegrationStatus =
  | 'checking'
  | 'ready'
  | 'missing'
  | 'unavailable'
  | 'offline'

interface NavigationItem {
  id: ViewId
  label: string
  icon: Component
}

type GlobalSearchKind =
  | 'view'
  | 'website'
  | 'application'
  | 'task'
  | 'workbenchNote'
  | 'project'
  | 'note'
  | 'codexSession'
  | 'file'
  | 'workDirectory'
  | 'git'
  | 'database'
  | 'deployment'
  | 'bug'
  | 'codeReview'
  | 'testEnvironment'
  | 'server'
  | 'mail'

interface GlobalSearchResult {
  key: string
  kind: GlobalSearchKind
  targetId: string
  targetView: ViewId
  group: string
  title: string
  subtitle: string
  icon: Component
  iconUrls?: string[]
  mailAccountId?: number
  mailFolderPath?: string
  mailUid?: string
}

const viewIds: ViewId[] = [
  'overview',
  'websites',
  'codex',
  'apps',
  'workDirectories',
  'gitRepositories',
  'databases',
  'deployments',
  'jenkins',
  'zentaoBugs',
  'codeReviews',
  'automationCases',
  'testEnvironments',
  'servers',
  'tasks',
  'notes',
  'vault',
  'mail',
  'calendar',
  'projects',
  'profile',
  'settings',
]

const route = useRoute()
const router = useRouter()
const CodexWorkspace = defineAsyncComponent(
  () => import('@/components/business/codex/CodexWorkspace.vue'),
)
const WorkNotes = defineAsyncComponent(
  () => import('@/components/business/notes/WorkNotes.vue'),
)
const CalendarPage = defineAsyncComponent(
  () => import('@/components/business/calendar/CalendarPage.vue'),
)
const DatabaseWorkspace = defineAsyncComponent(
  () => import('@/components/business/development/DatabaseWorkspace.vue'),
)
const WorkVault = defineAsyncComponent(
  () => import('@/components/business/vault/WorkVault.vue'),
)
const session = useAuthStore()
const activityStore = useActivityStore()
const shortcutStore = useShortcutStore()
const workspaceStore = useWorkspaceStore()
const workDirectoryStore = useWorkDirectoryStore()
const gitRepositoryStore = useGitRepositoryStore()
const databaseStore = useDatabaseStore()
const deploymentStore = useDeploymentStore()
const managedServerStore = useManagedServerStore()
const zentaoStore = useZentaoStore()
const zentaoTestStore = useZentaoTestStore()
const zentaoPlanStore = useZentaoPlanStore()
const codeReviewStore = useCodeReviewStore()
const testEnvironmentStore = useTestEnvironmentStore()
const codexStore = useCodexStore()
const noteLibraryStore = useWorkNoteStore()
const wellnessStore = useWellnessStore()
const screensaverStore = useScreensaverStore()
const themeStore = useThemeStore()
const now = ref(new Date())
useActivityTracker()

function routeView(): ViewId {
  const value = route.query.view
  return typeof value === 'string' &&
    viewIds.includes(value as ViewId)
    ? (value as ViewId)
    : 'overview'
}

const activeView = ref<ViewId>(routeView())
const contentScroll = ref<HTMLElement | null>(null)
const settingsSection = ref<SettingsSection>('general')
const settingsSearchQuery = ref('')
const settingsContent = ref<HTMLElement | null>(null)
const mobileNavOpen = ref(false)
const sidebarCollapsed = ref(false)
const profileMenuOpen = ref(false)
const notificationCenterOpen = ref(false)
const notifications = ref<DashboardNotification[]>([])
const mailNotifications = ref<MailInboxNotification[]>([])
const unreadCalendarNotificationCount = ref(0)
const unreadNotificationCount = computed(
  () =>
    unreadCalendarNotificationCount.value +
    unreadMailNotificationCount(mailNotifications.value),
)
const notificationsLoading = ref(false)
const searchQuery = ref('')
const searchInput = ref<HTMLInputElement | null>(null)
const searchHistoryOpen = ref(false)
const searchHistoryEntries = ref<SearchHistoryEntry[]>([])
const workFileResults = ref<WorkFileSearchItem[]>([])
const workFileSearchLoading = ref(false)
const mailSearchResults = ref<MailSearchResult[]>([])
const mailSearchLoading = ref(false)
const mailOpenRequest = ref<MailOpenRequest | null>(null)
const workFileContextMenu = ref<{
  result: GlobalSearchResult
  x: number
  y: number
} | null>(null)
const workFileContextMenuElement = ref<HTMLElement | null>(null)
let workFileSearchTimer: number | null = null
let mailSearchTimer: number | null = null
let systemServicesSequence = 0
let workFileSearchSequence = 0
let mailSearchSequence = 0
let lastShiftPressAt = 0
const notesWorkspace = ref<{ startComposer: () => void } | null>(null)
const notesQuickCapturePending = ref(false)
const launchOnLogin = ref(true)
const compactSidebar = ref(false)
const navigationMode = ref<NavigationMode>('normal')
const vaultUnlockMinutes = ref(DEFAULT_VAULT_UNLOCK_MINUTES)
const globalSearchShortcut = ref(DEFAULT_GLOBAL_SEARCH_SHORTCUT)
const doubleShiftSearchEnabled = ref(true)
const codexDisplayName = ref(DEFAULT_CODEX_ASSISTANT_NAME)
const codexIconDataUrl = ref<string | null>(null)
const systemServices = ref<SystemServiceStatus[]>([])
const systemServicesLoading = ref(false)
const systemServicesError = ref('')
const systemServicesCheckedAt = ref('')
const codexStatus = ref<LocalIntegrationStatus>('checking')
const codexDetail = ref('正在检测本地 Codex CLI')
const dshStatus = ref<LocalIntegrationStatus>('checking')
const dshDetail = ref('正在检测本地 DSH')
const ccSwitchStatus = ref<LocalIntegrationStatus>('checking')
const ccSwitchDetail = ref('正在检测本地 CC Switch')
const styleGuideOpen = ref(false)
const codeReviewSelectionId = ref('')
const codexMounted = ref(activeView.value === 'codex')
const serverManagementMounted = ref(activeView.value === 'servers')
const supportsEmbeddedBrowser = Boolean(
  window.workCoveDesktop?.openEmbeddedBrowser,
)
const embeddedBrowserRequest =
  ref<EmbeddedBrowserAutomationOpenRequest | null>(null)
const embeddedBrowserRef = ref<{
  openUrlInNewTab: (url: string) => Promise<void>
  restoreBrowser: () => Promise<void>
} | null>(null)
const automationCredentialRequest =
  ref<EmbeddedBrowserCredentialFillRequest | null>(null)
const automationCredentialEntryId = ref<number | null>(null)
const automationCredentialVaultBusy = ref(false)
const automationCredentialFillBusy = ref(false)
const automationCredentialVaultOverlayOpen = ref(false)
const automationCredentialBusy = computed(
  () =>
    automationCredentialVaultBusy.value ||
    automationCredentialFillBusy.value,
)
const automationCredentialDefaultCategory = computed(() => {
  const request = automationCredentialRequest.value
  if (!request) return DEFAULT_VAULT_CATEGORY
  try {
    const origin = new URL(request.url).origin
    return (
      shortcutStore.websites.find((website) => {
        if (website.workspaceId !== workspaceStore.activeWorkspaceId) {
          return false
        }
        try {
          return new URL(website.url).origin === origin
        } catch {
          return false
        }
      })?.category || DEFAULT_VAULT_CATEGORY
    )
  } catch {
    return DEFAULT_VAULT_CATEGORY
  }
})
const automationCredentialError = ref('')
const automationBrowserSurface = ref<HTMLElement | null>(null)
let automationBrowserResizeObserver: ResizeObserver | null = null
let automationBrowserSyncFrame = 0
const testEnvironmentPickerBug = ref<ZentaoBug | null>(null)
const zentaoBugOpenRequest = ref<{
  bugId: number
  remoteId: string
  nonce: number
  searchText?: string
  filter?: 'processing' | 'verification' | 'blocked' | 'completed' | 'all'
  openDetails?: boolean
} | null>(null)
const pageSearchRequest = ref<
  (PageSearchRequest & { targetView: ViewId }) | null
>(null)
const testEnvironmentLaunching = ref(false)
const developmentViews = new Set<ViewId>([
  'workDirectories',
  'gitRepositories',
  'databases',
  'deployments',
  'jenkins',
  'zentaoBugs',
  'codeReviews',
  'automationCases',
  'testEnvironments',
  'servers',
])
const dailyViews = new Set<ViewId>([
  'tasks',
  'codex',
  'notes',
  'calendar',
  'mail',
])
const resourceViews = new Set<ViewId>(['websites', 'apps', 'vault'])
const dailyMenuOpen = ref(true)
const developmentMenuOpen = ref(false)
const resourceMenuOpen = ref(true)
const toastMessage = ref('')
const defaultTasks: WorkTask[] = [
  {
    id: 1,
    title: '梳理本周产品优先级',
    project: PRODUCT_NAME,
    time: '09:30',
    done: false,
    priority: 'high',
  },
  {
    id: 2,
    title: '回复团队评审意见',
    project: '工作沟通',
    time: '11:20',
    done: false,
    priority: 'medium',
  },
  {
    id: 3,
    title: '整理客户需求记录',
    project: '需求池',
    time: '14:00',
    done: false,
    priority: 'high',
  },
  {
    id: 4,
    title: '完成首页交互细节',
    project: PRODUCT_NAME,
    time: '16:30',
    done: true,
    priority: 'medium',
  },
  {
    id: 5,
    title: '准备明日周会材料',
    project: '工作沟通',
    time: '17:30',
    done: false,
    priority: 'low',
  },
]
const defaultNotes: WorkNote[] = [
  {
    id: 1,
    title: '设计评审随手记',
    excerpt: '主区域保持安静，减少容器层级；导航和窗口控件沿用 macOS 的空间关系。',
    updatedAt: '12 分钟前',
    tone: 'sage',
  },
  {
    id: 2,
    title: '下一步实现顺序',
    excerpt: '登录校验 → 数据库连接 → 任务模块 → 今日聚合 → 全局搜索。',
    updatedAt: '今天 09:18',
    tone: 'sand',
  },
  {
    id: 3,
    title: '产品想法',
    excerpt: '快速记录不需要切换到笔记页面，写完即可回到当前任务。',
    updatedAt: '昨天',
    tone: 'rose',
  },
]
const defaultProjects: WorkProject[] = [
  {
    id: 1,
    name: `${PRODUCT_NAME} 1.0`,
    description: '个人工作台',
    progress: 62,
    color: 'green',
  },
  {
    id: 2,
    name: '知识库整理',
    description: '归纳与归档',
    progress: 28,
    color: 'coral',
  },
  {
    id: 3,
    name: '个人自动化',
    description: '快捷工作流',
    progress: 14,
    color: 'amber',
  },
]
const tasks = ref<WorkTask[]>(
  defaultTasks.map((task) => ({ ...task })),
)
const notes = ref<WorkNote[]>(
  defaultNotes.map((note) => ({ ...note })),
)
const projects = ref<WorkProject[]>(
  defaultProjects.map((project) => ({ ...project })),
)
const {
  currentPage: projectPage,
  pageItems: pagedProjects,
  setPage: setProjectPage,
} = usePagination(projects)
const navigationPrimary: NavigationItem[] = [
  { id: 'overview', label: '工作台', icon: Home },
]
const dailyNavigation: NavigationItem[] = [
  { id: 'tasks', label: '任务', icon: ListTodo },
  { id: 'codex', label: 'Codex', icon: CodexMark },
  { id: 'notes', label: '速记', icon: NotebookPen },
  { id: 'calendar', label: '日历', icon: CalendarDays },
  { id: 'mail', label: '邮件', icon: Mail },
]
const developmentNavigation: NavigationItem[] = [
  { id: 'workDirectories', label: '工作目录', icon: FolderCode },
  { id: 'zentaoBugs', label: '禅道', icon: ZentaoMark },
  { id: 'gitRepositories', label: 'Git 仓库', icon: GitBranch },
  { id: 'codeReviews', label: '代码评审', icon: ScanSearch },
  {
    id: 'automationCases',
    label: '自动化用例',
    icon: WandSparkles,
  },
  {
    id: 'testEnvironments',
    label: '测试环境',
    icon: FlaskConical,
  },
  { id: 'deployments', label: '部署', icon: Rocket },
  { id: 'jenkins', label: 'Jenkins', icon: Workflow },
  { id: 'servers', label: '服务器管理', icon: Server },
  { id: 'databases', label: '数据库', icon: Database },
]
const resourceNavigation: NavigationItem[] = [
  { id: 'websites', label: '网址', icon: Globe2 },
  { id: 'apps', label: 'App', icon: AppWindow },
  { id: 'vault', label: '密码库', icon: KeyRound },
]

const themeOptions: Array<{ value: ThemePreference; label: string }> = [
  { value: 'light', label: '浅色' },
  { value: 'dark', label: '深色' },
  { value: 'system', label: '跟随系统' },
]
const fontOptions: Array<{
  value: FontPreference
  label: string
  description: string
}> = [
  {
    value: 'system',
    label: '苹方（系统默认）',
    description: 'macOS 原生字形，克制清晰',
  },
  {
    value: 'misans',
    label: 'MiSans',
    description: '柔和现代，推荐作为全局界面字体',
  },
  {
    value: 'noto-sans',
    label: '思源黑体',
    description: '清晰稳重，适合长时间阅读',
  },
  {
    value: 'hiragino',
    label: '冬青黑体',
    description: '字形偏窄，适合高密度信息',
  },
  {
    value: 'wenkai',
    label: '霞鹜文楷',
    description: '阅读感和书写感更强，适合随笔',
  },
  {
    value: 'noto-serif',
    label: '思源宋体',
    description: '衬线字形，适合标题和沉浸阅读',
  },
  {
    value: 'codex',
    label: 'Codex Inter',
    description: '英文和数字更现代，中文使用苹方兜底',
  },
  {
    value: 'avenir',
    label: 'Avenir',
    description: '几何感更强，英文界面更精致',
  },
]
const navigationModeOptions: Array<{
  value: NavigationMode
  label: string
}> = [
  { value: 'normal', label: '正常模式' },
  { value: 'accordion', label: '手风琴模式' },
]
const settingsNavigation: SettingsNavigationGroup[] = [
  {
    id: 'personal',
    label: '个人',
    items: [
      {
        id: 'general',
        label: '通用',
        description: '启动、侧边栏与密码库',
        icon: Settings,
      },
      {
        id: 'security',
        label: '账号安全',
        description: '登录密码与账号保护',
        icon: ShieldCheck,
      },
      {
        id: 'appearance',
        label: '外观',
        description: '主题、字体、导航与屏保',
        icon: Palette,
      },
      {
        id: 'shortcuts',
        label: '快捷键',
        description: '全局搜索热键与双击 Shift',
        icon: Keyboard,
      },
      {
        id: 'assistant',
        label: 'AI 助手',
        description: '执行引擎、昵称与头像',
        icon: CodexMark,
      },
    ],
  },
  {
    id: 'integrations',
    label: '集成',
    items: [
      {
        id: 'integrations',
        label: '数据与集成',
        description: 'Codex、CC Switch 与输入法',
        icon: Boxes,
      },
    ],
  },
  {
    id: 'system',
    label: '系统',
    items: [
      {
        id: 'services',
        label: '服务监控',
        description: '运行状态、版本与启动时间',
        icon: Server,
      },
      {
        id: 'storage',
        label: '存储空间',
        description: '容量、缓存与大文件清理',
        icon: HardDrive,
      },
      {
        id: 'about',
        label: '版本与设计',
        description: '产品版本与界面规范',
        icon: Info,
      },
    ],
  },
]
const settingsSectionMeta: Record<
  SettingsSection,
  { title: string; description: string }
> = {
  general: {
    title: '通用',
    description: '管理启动行为、导航密度和密码库安全周期。',
  },
  security: {
    title: '账号安全',
    description: '修改登录密码并管理账号安全状态。',
  },
  appearance: {
    title: '外观',
    description: '调整颜色、字体、导航和休息屏保。',
  },
  shortcuts: {
    title: '快捷键',
    description: '设置全局搜索热键和双击 Shift 行为。',
  },
  assistant: {
    title: 'AI 助手',
    description: '选择 AI 执行引擎，并自定义工作区显示的名称与图标。',
  },
  integrations: {
    title: '数据与集成',
    description: '查看本地开发工具和输入法的连接状态。',
  },
  services: {
    title: '服务监控',
    description: '查看本地服务是否运行、当前版本和最近启动时间。',
  },
  storage: {
    title: '存储空间',
    description: '检查磁盘容量、可清理缓存和大文件。',
  },
  about: {
    title: '版本与设计',
    description: '查看产品版本、设计规范和界面基础规则。',
  },
}
const filteredSettingsNavigation = computed(() => {
  const keyword = settingsSearchQuery.value
    .trim()
    .toLocaleLowerCase('zh-CN')
  if (!keyword) return settingsNavigation
  return settingsNavigation
    .map((group) => ({
      ...group,
      items: group.items.filter((item) =>
        `${group.label} ${item.label} ${item.description}`
          .toLocaleLowerCase('zh-CN')
          .includes(keyword),
      ),
    }))
    .filter((group) => group.items.length > 0)
})
const activeSettingsMeta = computed(
  () => settingsSectionMeta[settingsSection.value],
)
const globalSearchShortcutDisplay = computed(() =>
  globalSearchShortcutLabel(
    globalSearchShortcut.value,
    window.workCoveDesktop?.platform ?? '',
  ),
)
const runningSystemServiceCount = computed(
  () =>
    systemServices.value.filter(
      (service) => service.status === 'UP',
    ).length,
)
const systemServicesSummary = computed(() => {
  if (systemServicesLoading.value && !systemServices.value.length) {
    return '正在检测本地服务'
  }
  return `${runningSystemServiceCount.value}/${systemServices.value.length} 个服务运行中`
})

function systemServiceVersionLabel(service: SystemServiceStatus) {
  if (service.status !== 'UP') return '未运行'
  if (!service.version.trim()) return '未记录'
  return service.releaseCode
    ? `${service.version} · ${service.releaseCode}`
    : service.version
}

function formatSystemServiceStartedAt(service: SystemServiceStatus) {
  if (service.status !== 'UP') return '未启动'
  if (!service.startedAt) return '未记录'
  const startedAt = new Date(service.startedAt)
  if (Number.isNaN(startedAt.getTime())) return '未记录'
  return new Intl.DateTimeFormat('zh-CN', {
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hour12: false,
  }).format(startedAt)
}

function formatSystemServicesCheckedAt() {
  if (!systemServicesCheckedAt.value) return '尚未检查'
  const checkedAt = new Date(systemServicesCheckedAt.value)
  if (Number.isNaN(checkedAt.getTime())) return '尚未检查'
  return `${new Intl.DateTimeFormat('zh-CN', {
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hour12: false,
  }).format(checkedAt)} 更新`
}

const sogouStatus = computed<LocalIntegrationStatus>(() => {
  if (activityStore.sogou.loading) return 'checking'
  if (activityStore.sogou.serviceAvailable) return 'ready'
  if (activityStore.sogou.installed) return 'missing'
  return 'missing'
})

const sogouStatusText = computed(() => {
  if (activityStore.sogou.loading) return '检测中'
  if (activityStore.sogou.serviceAvailable) return '统计可用'
  if (activityStore.sogou.installed) return '服务未运行'
  return activityStore.sogou.checkedAt ? '未安装' : '未检测'
})

const sogouDetail = computed(() => {
  if (activityStore.sogou.loading) {
    return '正在检查本机搜狗输入法统计服务'
  }
  if (activityStore.sogou.serviceAvailable) {
    return `全系统字数与速度 · 当前 ${activityStore.sogou.currentSpeed} 字/分`
  }
  if (activityStore.sogou.message) {
    return activityStore.sogou.message
  }
  return '全系统字数与速度来源；不可用时自动回退到页面内计数'
})
const codexStatusText = computed(() =>
  localIntegrationStatusText(codexStatus.value),
)
const ccSwitchStatusText = computed(() =>
  localIntegrationStatusText(ccSwitchStatus.value),
)

function localIntegrationStatusText(status: LocalIntegrationStatus) {
  if (status === 'ready') return '已就绪'
  if (status === 'missing') return '未检测到'
  if (status === 'unavailable') return '桌面版可用'
  if (status === 'offline') return '服务未启动'
  return '检测中'
}

function localIntegrationStatusClass(status: LocalIntegrationStatus) {
  return {
    'setting-status--success': status === 'ready',
    'setting-status--neutral':
      status === 'checking' ||
      status === 'unavailable' ||
      status === 'offline',
  }
}

const viewMeta: Record<
  ViewId,
  { label: string; description: string }
> = {
  overview: {
    label: '工作台',
    description: '时间、常用网址和本地软件集中在这里。',
  },
  websites: {
    label: '网址',
    description: '按分类整理网址，工作台会展示点击量最高的 Top 10。',
  },
  codex: {
    label: 'Codex',
    description: '与本地 Codex 对话，并记录每个会话执行的任务。',
  },
  apps: {
    label: 'App',
    description: '集中管理本地应用，工作台会展示使用频率最高的 Top 5。',
  },
  workDirectories: {
    label: '工作目录',
    description: '集中管理日常项目路径，快速回到正在处理的工作。',
  },
  gitRepositories: {
    label: 'Git 仓库',
    description: '集中查看本地仓库的分支、远端、提交和工作区状态。',
  },
  databases: {
    label: '数据库',
    description: '集中管理 MySQL 和 ClickHouse 连接，执行 SQL 并查看结果。',
  },
  deployments: {
    label: '部署',
    description: '保存部署脚本，在研发服务器上执行并查看运行结果。',
  },
  jenkins: {
    label: 'Jenkins',
    description:
      '连接 Jenkins 项目，填写动态参数并查看构建进度、记录和日志。',
  },
  zentaoBugs: {
    label: '禅道',
    description:
      '管理禅道连接与同步项目，查看 Bug、确认状态并交给 Codex。',
  },
  codeReviews: {
    label: '代码评审',
    description:
      '选择组员分支，由 Codex 先做异常初审，仅人工处理风险项和修改要求。',
  },
  automationCases: {
    label: '自动化用例',
    description:
      '配置自动化项目工作目录，并为 Web 和接口自动化选择 Git 仓库与固定开发分支。',
  },
  testEnvironments: {
    label: '测试环境',
    description:
      '保存 Codex 测试使用的地址与登录信息，可从已有网址快速创建。',
  },
  servers: {
    label: '服务器管理',
    description: `集中保存研发服务器，在${PRODUCT_NAME}内连接 SSH 终端和管理 SFTP 文件。`,
  },
  tasks: {
    label: '任务',
    description:
      '管理任务内容与状态，可选择任务交给 Codex 执行，并在任务中查看结果。',
  },
  notes: {
    label: '速记',
    description: '快速记录工作中的重要事情、决定和结论。',
  },
  vault: {
    label: '密码库',
    description: '集中管理账号密码，解锁有效期可在设置中调整。',
  },
  mail: {
    label: '邮件',
    description: '在一个安静的工作区里收取、阅读并回复邮件。',
  },
  calendar: {
    label: '日历',
    description: '按月查看速记和日程，快速安排每天的工作。',
  },
  projects: {
    label: '项目',
    description: '从更长的周期观察工作进展。',
  },
  profile: {
    label: '个人资料',
    description: '管理头像、昵称和只属于你的工作台信息。',
  },
  settings: {
    label: '设置',
    description: '配置你的本地工作台。',
  },
}

const codexAssistantName = computed(
  () =>
    codexDisplayName.value.trim() ||
    DEFAULT_CODEX_ASSISTANT_NAME,
)
const displayName = computed(() => {
  const name = session.userName.trim() || 'Yong'
  return name.charAt(0).toUpperCase() + name.slice(1)
})
const displayInitial = computed(() => displayName.value.charAt(0).toUpperCase())
const accountLabel = computed(() => session.email || '本地账号')
const greeting = computed(() => {
  const hour = now.value.getHours()
  if (hour < 6) return '夜深了'
  if (hour < 11) return '早上好'
  if (hour < 14) return '中午好'
  if (hour < 18) return '下午好'
  return '晚上好'
})
const dateLabel = computed(() =>
  new Intl.DateTimeFormat('zh-CN', {
    month: 'long',
    day: 'numeric',
    weekday: 'long',
  }).format(now.value),
)
const titlebarTimeLabel = computed(() =>
  new Intl.DateTimeFormat('zh-CN', {
    hour: '2-digit',
    minute: '2-digit',
    hour12: false,
  }).format(now.value),
)
const titlebarDateLabel = computed(() => {
  const weekdays = [
    '周日',
    '周一',
    '周二',
    '周三',
    '周四',
    '周五',
    '周六',
  ]
  return `${now.value.getMonth() + 1}月${now.value.getDate()}日 ${weekdays[now.value.getDay()]}`
})
const titlebarDateTime = computed(() =>
  new Intl.DateTimeFormat('zh-CN', {
    year: 'numeric',
    month: 'long',
    day: 'numeric',
    weekday: 'long',
    hour: '2-digit',
    minute: '2-digit',
    hour12: false,
  }).format(now.value),
)
const currentView = computed(() => viewMeta[activeView.value])
const pageTitle = computed(() =>
  activeView.value === 'overview'
    ? `${greeting.value}，${displayName.value}`
    : currentView.value.label,
)
const pageDescription = computed(() =>
  activeView.value === 'overview'
    ? `今天是 ${dateLabel.value}，从这里开始今天的工作。`
    : currentView.value.description,
)
const workspaceTasks = computed(() =>
  tasks.value.filter(
    (task) =>
      !task.workspaceId ||
      task.workspaceId === workspaceStore.activeWorkspaceId,
  ),
)
const activeWorkDirectoryRoots = computed(() => [
  ...new Set(
    workDirectoryStore.directories
      .filter(
        (directory) =>
          directory.workspaceId === workspaceStore.activeWorkspaceId &&
          directory.path.trim(),
      )
      .map((directory) => directory.path.trim()),
  ),
])
const codexProjectOptions = computed<WorkTaskProjectOption[]>(() => {
  const projects = new Map<string, WorkTaskProjectOption>()
  for (const session of codexStore.sessions) {
    if (session.workspaceId !== workspaceStore.activeWorkspaceId) continue
    const rawPath = session.cwd.trim()
    const path =
      rawPath === '/'
        ? rawPath
        : rawPath.replace(/[\\/]+$/, '')
    if (!path || projects.has(path)) continue
    projects.set(path, {
      id: path,
      name: path.split(/[\\/]/).filter(Boolean).at(-1) || path,
      path,
    })
  }
  return [...projects.values()].sort((left, right) =>
    left.name.localeCompare(right.name, 'zh-CN'),
  )
})

function projectForTask(task: WorkTask) {
  const taskPath = task.projectPath?.trim()
  const normalizedTaskPath = taskPath
    ? taskPath === '/'
      ? taskPath
      : taskPath.replace(/[\\/]+$/, '')
    : ''
  return (
    codexProjectOptions.value.find(
      (project) =>
        project.path === normalizedTaskPath ||
        (!task.projectPath && project.name === task.project),
    ) ?? null
  )
}

function taskProjectKey(task: WorkTask) {
  const project = projectForTask(task)
  return project?.path || task.projectPath || `unlinked:${task.project}`
}
const calendarDateQuery = computed(() => {
  const value = route.query.date
  return typeof value === 'string' &&
    /^\d{4}-\d{2}-\d{2}$/.test(value)
    ? value
    : ''
})

function setThemePreference(value: string) {
  themeStore.setPreference(value as ThemePreference)
}
function setFontPreference(value: string) {
  themeStore.setFontPreference(value as FontPreference)
}
const viewSearchIcons: Record<ViewId, Component> = {
  overview: Home,
  codex: CodexMark,
  websites: Globe2,
  apps: AppWindow,
  workDirectories: FolderCode,
  gitRepositories: GitBranch,
  databases: Database,
  deployments: Rocket,
  jenkins: Workflow,
  zentaoBugs: ZentaoMark,
  codeReviews: ScanSearch,
  automationCases: WandSparkles,
  testEnvironments: FlaskConical,
  servers: Server,
  tasks: ListTodo,
  mail: Mail,
  notes: NotebookPen,
  vault: KeyRound,
  calendar: CalendarDays,
  projects: FolderKanban,
  profile: UserRound,
  settings: Settings,
}

const searchHistoryIcons: Record<GlobalSearchKind, Component> = {
  view: Search,
  website: Globe2,
  application: AppWindow,
  task: Check,
  workbenchNote: NotebookPen,
  project: FolderKanban,
  note: NotebookPen,
  codexSession: CodexMark,
  file: FileText,
  workDirectory: FolderCode,
  git: GitBranch,
  database: Database,
  deployment: Rocket,
  bug: Bug,
  codeReview: ScanSearch,
  testEnvironment: FlaskConical,
  server: Server,
  mail: Mail,
}

function searchHistoryIconUrls(entry: SearchHistoryEntry) {
  if (entry.workspaceId !== workspaceStore.activeWorkspaceId) return []
  if (entry.kind === 'application') {
    const application = shortcutStore.applications.find(
      (item) => item.id === entry.targetId,
    )
    return application ? shortcutIconUrls(application) : []
  }
  if (entry.kind === 'website') {
    const website = shortcutStore.websites.find(
      (item) => item.id === entry.targetId,
    )
    return website ? shortcutIconUrls(website) : []
  }
  if (entry.kind === 'database') {
    const connection = databaseStore.connections.find(
      (item) => String(item.id) === entry.targetId,
    )
    if (!connection) return []
    return [
      connection.type === 'CLICKHOUSE'
        ? clickhouseIcon
        : mysqlIcon,
    ]
  }
  return []
}

const visibleSearchHistory = computed(() =>
  searchHistoryEntries.value
    .filter(
      (entry) =>
        entry.workspaceId === workspaceStore.activeWorkspaceId,
    )
    .slice(0, 30),
)

function mailSearchTime(value: string) {
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  return new Intl.DateTimeFormat('zh-CN', {
    month: 'numeric',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  }).format(date)
}

const searchResults = computed<GlobalSearchResult[]>(() => {
  const query = searchQuery.value.trim().toLocaleLowerCase('zh-CN')
  if (!query) return []
  const matches = (...values: Array<string | number | null | undefined>) =>
    values
      .filter((value) => value !== null && value !== undefined)
      .join(' ')
      .toLocaleLowerCase('zh-CN')
      .includes(query)
  const workspaceId = workspaceStore.activeWorkspaceId

  const pages = (
    Object.entries(viewMeta) as Array<
      [ViewId, (typeof viewMeta)[ViewId]]
    >
  )
    .filter(([id, meta]) => matches(id, meta.label, meta.description))
    .slice(0, 5)
    .map<GlobalSearchResult>(([id, meta]) => ({
      key: `view:${id}`,
      kind: 'view',
      targetId: id,
      targetView: id,
      group: '页面',
      title: meta.label,
      subtitle: meta.description,
      icon: viewSearchIcons[id],
    }))

  const websites = shortcutStore.websites
    .filter((website) => website.workspaceId === workspaceId)
    .filter((website) =>
      matches(website.name, website.url, website.category),
    )
    .slice(0, 3)
    .map<GlobalSearchResult>((website) => ({
      key: `website:${website.id}`,
      kind: 'website',
      targetId: website.id,
      targetView: 'websites',
      group: '网址',
      title: website.name,
      subtitle: `${website.category} · ${website.url}`,
      icon: Globe2,
      iconUrls: shortcutIconUrls(website),
    }))

  const applications = shortcutStore.applications
    .filter((application) => application.workspaceId === workspaceId)
    .filter((application) => matches(application.name, application.path))
    .slice(0, 3)
    .map<GlobalSearchResult>((application) => ({
      key: `application:${application.id}`,
      kind: 'application',
      targetId: application.id,
      targetView: 'apps',
      group: 'App',
      title: application.name,
      subtitle: application.path,
      icon: AppWindow,
      iconUrls: shortcutIconUrls(application),
    }))

  const workTasks = workspaceTasks.value
    .filter((task) =>
      matches(
        task.title,
        task.project,
        task.description,
        task.executionResult,
        task.executionError,
      ),
    )
    .slice(0, 3)
    .map<GlobalSearchResult>((task) => ({
      key: `task:${task.id}`,
      kind: 'task',
      targetId: String(task.id),
      targetView: 'tasks',
      group: '任务',
      title: workTaskListSummary(task),
      subtitle: `${task.project} · ${taskExecutionLabel(task)}`,
      icon: Check,
    }))

  const workbenchNotes = notes.value
    .filter((note) => matches(note.title, note.excerpt))
    .slice(0, 3)
    .map<GlobalSearchResult>((note) => ({
      key: `workbench-note:${note.id}`,
      kind: 'workbenchNote',
      targetId: String(note.id),
      targetView: 'notes',
      group: '速记',
      title: note.title,
      subtitle: note.excerpt,
      icon: NotebookPen,
    }))

  const workProjects = projects.value
    .filter((project) => matches(project.name, project.description))
    .slice(0, 3)
    .map<GlobalSearchResult>((project) => ({
      key: `project:${project.id}`,
      kind: 'project',
      targetId: String(project.id),
      targetView: 'projects',
      group: '项目',
      title: project.name,
      subtitle: project.description,
      icon: FolderKanban,
    }))

  const libraryNotes = noteLibraryStore.notes
    .filter((note) => note.workspaceId === workspaceId)
    .filter((note) =>
      matches(note.title, note.content, note.tags.join(' ')),
    )
    .slice(0, 3)
    .map<GlobalSearchResult>((note) => ({
      key: `note:${note.id}`,
      kind: 'note',
      targetId: note.id,
      targetView: 'notes',
      group: '速记',
      title: note.title,
      subtitle: note.content.replace(/\s+/g, ' ').trim().slice(0, 120),
      icon: NotebookPen,
    }))

  const codexSessions = codexStore.sessions
    .filter((item) => item.workspaceId === workspaceId)
    .filter((item) => !item.archived)
    .filter((item) =>
      matches(
        item.title,
        item.cwd,
        item.tasks.map((task) => codexTaskDisplayText(task)).join(' '),
      ),
    )
    .slice(0, 3)
    .map<GlobalSearchResult>((item) => ({
      key: `codex:${item.id}`,
      kind: 'codexSession',
      targetId: item.id,
      targetView: 'codex',
      group: 'Codex',
      title: item.title,
      subtitle: `${item.tasks.length} 个任务 · ${item.cwd || '未关联目录'}`,
      icon: CodexMark,
    }))

  const workDirectories = workDirectoryStore.directories
    .filter((directory) => directory.workspaceId === workspaceId)
    .filter((directory) =>
      matches(
        directory.name,
        directory.path,
        directory.category,
        directory.description,
      ),
    )
    .slice(0, 3)
    .map<GlobalSearchResult>((directory) => ({
      key: `directory:${directory.id}`,
      kind: 'workDirectory',
      targetId: directory.id,
      targetView: 'workDirectories',
      group: '工作目录',
      title: directory.name,
      subtitle: `${directory.category} · ${directory.path}`,
      icon: FolderCode,
    }))

  const gitRepositories = gitRepositoryStore.repositories
    .filter((repository) => repository.workspaceId === workspaceId)
    .filter((repository) =>
      matches(
        repository.name,
        repository.path,
        repository.remoteUrl,
        repository.category,
      ),
    )
    .slice(0, 3)
    .map<GlobalSearchResult>((repository) => ({
      key: `git:${repository.id}`,
      kind: 'git',
      targetId: repository.id,
      targetView: 'gitRepositories',
      group: 'Git 仓库',
      title: repository.name,
      subtitle: repository.path || repository.remoteUrl,
      icon: GitBranch,
    }))

  const databases = databaseStore.connections
    .filter((connection) => connection.workspaceId === workspaceId)
    .filter((connection) =>
      matches(
        connection.name,
        connection.type,
        connection.host,
        connection.databaseName,
        connection.username,
      ),
    )
    .slice(0, 3)
    .map<GlobalSearchResult>((connection) => ({
      key: `database:${connection.id}`,
      kind: 'database',
      targetId: String(connection.id),
      targetView: 'databases',
      group: '数据库',
      title: connection.name,
      subtitle: `${connection.type} · ${connection.host}:${connection.port}/${connection.databaseName}`,
      icon: Database,
      iconUrls: [
        connection.type === 'CLICKHOUSE'
          ? clickhouseIcon
          : mysqlIcon,
      ],
    }))

  const testEnvironments = testEnvironmentStore.environments
    .filter(
      (environment) =>
        environment.workspaceId === workspaceId,
    )
    .filter((environment) =>
      matches(
        environment.name,
        environment.url,
        environment.username,
      ),
    )
    .slice(0, 3)
    .map<GlobalSearchResult>((environment) => ({
      key: `test-environment:${environment.id}`,
      kind: 'testEnvironment',
      targetId: String(environment.id),
      targetView: 'testEnvironments',
      group: '测试环境',
      title: environment.name,
      subtitle: environment.url,
      icon: FlaskConical,
    }))

  const deployments = deploymentStore.deployments
    .filter((deployment) => deployment.workspaceId === workspaceId)
    .filter((deployment) =>
      matches(
        deployment.name,
        deployment.serverName,
        deployment.remoteDirectory,
        deployment.scriptFilename,
      ),
    )
    .slice(0, 3)
    .map<GlobalSearchResult>((deployment) => ({
      key: `deployment:${deployment.id}`,
      kind: 'deployment',
      targetId: deployment.id,
      targetView: 'deployments',
      group: '部署',
      title: deployment.name,
      subtitle: `${deployment.serverName || '未关联服务器'} · ${deployment.remoteDirectory}`,
      icon: Rocket,
    }))

  const bugs = zentaoStore.bugs
    .filter((bug) => !bug.localDeleted)
    .filter((bug) =>
      matches(
        bug.remoteId,
        bug.title,
        bug.productName,
        bug.projectName,
        bug.openedBy,
        bug.assignedTo,
        bug.resolvedBy,
      ),
    )
    .slice(0, 3)
    .map<GlobalSearchResult>((bug) => ({
      key: `bug:${bug.id}`,
      kind: 'bug',
      targetId: String(bug.id),
      targetView: 'zentaoBugs',
      group: 'Bug',
      title: `#${bug.remoteId} ${bug.title}`,
      subtitle: `${bug.productName || bug.projectName || '未分类'} · ${bug.assignedTo || '未指派'}`,
      icon: Bug,
    }))

  const mail = mailSearchResults.value.map<GlobalSearchResult>(
    (message) => ({
      key: `mail:${message.accountId}:${message.folderPath}:${message.uid}`,
      kind: 'mail',
      targetId: `${message.accountId}:${message.folderPath}:${message.uid}`,
      targetView: 'mail',
      group: '邮件',
      title: message.subject.trim() || '(无主题)',
      subtitle: [
        message.accountName || message.accountEmail,
        message.fromName || message.fromAddress || '未知发件人',
        message.folderPath,
        mailSearchTime(message.receivedAt),
      ].join(' · '),
      icon: Mail,
      mailAccountId: message.accountId,
      mailFolderPath: message.folderPath,
      mailUid: message.uid,
    }),
  )

  const codeReviews = codeReviewStore.records
    .filter((review) => review.workspaceId === workspaceId)
    .filter((review) =>
      matches(
        review.repositoryName,
        review.branchLabel,
        review.baseBranch,
        review.summary,
        review.manualNote,
      ),
    )
    .slice(0, 3)
    .map<GlobalSearchResult>((review) => ({
      key: `code-review:${review.id}`,
      kind: 'codeReview',
      targetId: review.id,
      targetView: 'codeReviews',
      group: '代码评审',
      title: `${review.repositoryName} · ${review.branchLabel}`,
      subtitle: review.summary || `第 ${review.iteration} 次评审`,
      icon: ScanSearch,
    }))

  const servers = managedServerStore.servers
    .filter((server) => server.workspaceId === workspaceId)
    .filter((server) =>
      matches(server.name, server.host, server.username),
    )
    .slice(0, 3)
    .map<GlobalSearchResult>((server) => ({
      key: `server:${server.id}`,
      kind: 'server',
      targetId: String(server.id),
      targetView: 'servers',
      group: '服务器',
      title: server.name,
      subtitle: `${server.host}:${server.port} · ${server.username}`,
      icon: Server,
    }))

  const workFiles = workFileResults.value.map<GlobalSearchResult>(
    (file) => ({
      key: `file:${file.path}`,
      kind: 'file',
      targetId: file.path,
      targetView: 'workDirectories',
      group: '文件',
      title: file.name,
      subtitle: `${file.rootName} · ${file.relativePath}`,
      icon: FileText,
    }),
  )

  return [
    ...pages,
    ...websites,
    ...applications,
    ...workTasks,
    ...workbenchNotes,
    ...workProjects,
    ...libraryNotes,
    ...codexSessions,
    ...workFiles,
    ...workDirectories,
    ...gitRepositories,
    ...databases,
    ...testEnvironments,
    ...deployments,
    ...bugs,
    ...mail,
    ...codeReviews,
    ...servers,
  ]
})

function scheduleWorkFileSearch() {
  const sequence = ++workFileSearchSequence
  if (workFileSearchTimer !== null) {
    window.clearTimeout(workFileSearchTimer)
    workFileSearchTimer = null
  }
  workFileResults.value = []

  const query = searchQuery.value.trim()
  const roots = activeWorkDirectoryRoots.value
  if (!query || roots.length === 0 || !canSearchWorkFiles()) {
    workFileSearchLoading.value = false
    return
  }

  workFileSearchLoading.value = true
  workFileSearchTimer = window.setTimeout(async () => {
    try {
      const results = await searchWorkFiles(roots, query)
      if (sequence === workFileSearchSequence) {
        workFileResults.value = results
      }
    } catch {
      if (sequence === workFileSearchSequence) {
        workFileResults.value = []
      }
    } finally {
      if (sequence === workFileSearchSequence) {
        workFileSearchLoading.value = false
      }
    }
  }, 180)
}

function scheduleMailSearch() {
  const sequence = ++mailSearchSequence
  if (mailSearchTimer !== null) {
    window.clearTimeout(mailSearchTimer)
    mailSearchTimer = null
  }
  mailSearchResults.value = []
  const query = searchQuery.value.trim()
  const workspaceId = workspaceStore.activeWorkspaceId
  if (!query || !workspaceId) {
    mailSearchLoading.value = false
    return
  }
  mailSearchLoading.value = true
  mailSearchTimer = window.setTimeout(async () => {
    try {
      const results = await searchMailMessages({
        workspaceId,
        query,
        limit: 8,
      })
      if (sequence === mailSearchSequence) {
        mailSearchResults.value = results
      }
    } catch {
      if (sequence === mailSearchSequence) {
        mailSearchResults.value = []
      }
    } finally {
      if (sequence === mailSearchSequence) {
        mailSearchLoading.value = false
      }
    }
  }, 260)
}

const todayWellnessDate = computed(() => localDateKey(now.value))
const activeWorkToday = computed(() => {
  const active = wellnessStore.data.activeWork
  return active &&
    localDateKey(active.startedAt) === todayWellnessDate.value
    ? active
    : null
})
const todayWorkSession = computed(() => {
  const date = todayWellnessDate.value
  return (
    wellnessStore.data.workSessions
      .filter((work) => localDateKey(work.startedAt) === date)
      .sort(
        (left, right) =>
          new Date(right.startedAt).getTime() -
          new Date(left.startedAt).getTime(),
      )[0] ?? null
  )
})
const clockActionMode = computed(() => {
  return wellnessClockMode(
    wellnessStore.data,
    now.value,
  )
})
const clockOutConfirmation = computed(() =>
  wellnessClockOutConfirmation(
    wellnessStore.data.reminderSettings,
    now.value,
  ),
)
const clockOutConfirmOpen = ref(false)

let toastTimer: number | null = null
let notificationPollTimer: number | null = null
let mailNotificationPollTimer: number | null = null
let systemServicesTimer: number | null = null
let dayClockTimer: number | null = null
let titlebarClockTimer: number | null = null
let zentaoPlanTimer: number | null = null
let zentaoPlanAdvancing = false
let zentaoPlanAdvanceStartedAt = 0
const zentaoPlanResolutionRetryAt = new Map<number, number>()
const autoRetriedPlanTestRuns = new Set<string>()
let notificationRequestInFlight = false
let notificationGeneration = 0
let mailNotificationCheckInFlight = false
let mailNotificationGeneration = 0
let workbenchOwnerEmail = ''

const MAIL_NOTIFICATION_POLL_MS = 120_000
const ZENTAO_PLAN_TICK_MS = 2_000
const ZENTAO_PLAN_STALE_IDLE_ADVANCE_MS = 120_000
const ZENTAO_PLAN_STALE_RUN_ADVANCE_MS = 15 * 60_000

function notify(message: string) {
  toastMessage.value = message
  if (toastTimer) window.clearTimeout(toastTimer)
  toastTimer = window.setTimeout(() => {
    toastMessage.value = ''
  }, 2200)
}

function refreshCurrentPage() {
  window.location.reload()
}

function syncWellnessClock(value = new Date()) {
  now.value = value
  if (!wellnessStore.ownerEmail) return
  wellnessStore.ensureDay(value)
  wellnessStore.closeStaleSessions(value)
}

function clockInFromFooter() {
  syncWellnessClock()
  if (todayWorkSession.value) {
    notify('今天已经完成上班打卡，一天只能打卡一次')
    return
  }
  if (!wellnessStore.clockIn()) {
    notify('当前无法完成上班打卡，请稍后重试')
    return
  }
  notify('打卡成功，已开始记录工作时间')
}

function requestClockOutFromFooter() {
  syncWellnessClock()
  if (!activeWorkToday.value) {
    notify('当前没有进行中的上下班记录，请先完成上班打卡')
    return
  }
  if (!clockOutConfirmation.value.early) {
    clockOutFromFooter()
    return
  }
  clockOutConfirmOpen.value = true
}

function clockOutFromFooter() {
  syncWellnessClock()
  clockOutConfirmOpen.value = false
  if (!activeWorkToday.value) return
  wellnessStore.clockOut()
  const summary = wellnessDaySummary(
    wellnessStore.data,
    localDateKey(new Date()),
  )
  notify(
    `已下班，今日净工作 ${formatWellnessDuration(summary.focusMs)}`,
  )
}

function updateClockOutFromFooter() {
  syncWellnessClock()
  if (!todayWorkSession.value) return
  wellnessStore.updateClockOut()
  const summary = wellnessDaySummary(
    wellnessStore.data,
    localDateKey(new Date()),
  )
  const clockOut = new Intl.DateTimeFormat('zh-CN', {
    hour: '2-digit',
    minute: '2-digit',
    hour12: false,
  }).format(new Date())
  notify(
    `下班时间已更新为 ${clockOut}，今日净工作 ${formatWellnessDuration(summary.focusMs)}`,
  )
}

function continueRestFromFooter() {
  const duration = wellnessStore.endRest()
  notify(
    duration < 60_000
      ? '已继续工作'
      : `已继续工作，本次休息 ${formatWellnessDuration(duration)}`,
  )
}

function isMailNotification(
  notification: DashboardNotification,
): notification is MailInboxNotification {
  return (
    'source' in notification &&
    notification.source === 'mail'
  )
}

function mergeDashboardNotifications(
  mailItems = mailNotifications.value,
  calendarItems = notifications.value.filter(
    (notification) => !isMailNotification(notification),
  ),
) {
  return [...mailItems, ...calendarItems].sort(
    (left, right) =>
      new Date(right.createdAt).getTime() -
      new Date(left.createdAt).getTime(),
  )
}

function currentWorkspaceMailNotifications(
  items: MailInboxNotification[],
) {
  const workspaceId = workspaceStore.activeWorkspaceId
  return items.filter(
    (notification) => notification.workspaceId === workspaceId,
  )
}

async function refreshMailNotifications() {
  const email = session.email.trim().toLocaleLowerCase('en-US')
  const workspaceId = workspaceStore.activeWorkspaceId
  if (!email || !workspaceId) {
    mailNotifications.value = []
    notifications.value = mergeDashboardNotifications([])
    return
  }

  const existing = loadMailNotifications(email, workspaceId)
  mailNotifications.value = existing
  if (notificationCenterOpen.value) {
    notifications.value = mergeDashboardNotifications(existing)
  }
  if (mailNotificationCheckInFlight) return

  const generation = mailNotificationGeneration
  mailNotificationCheckInFlight = true
  try {
    const items = await checkMailNotifications(email, workspaceId)
    if (
      generation !== mailNotificationGeneration ||
      session.email.trim().toLocaleLowerCase('en-US') !== email ||
      workspaceStore.activeWorkspaceId !== workspaceId
    ) {
      return
    }
    mailNotifications.value = items
    if (notificationCenterOpen.value) {
      notifications.value = mergeDashboardNotifications(items)
    }
  } catch {
    // Mail notification checks stay silent; mailbox errors surface in Mail.
  } finally {
    if (
      generation === mailNotificationGeneration &&
      workspaceStore.activeWorkspaceId === workspaceId
    ) {
      mailNotificationCheckInFlight = false
    }
  }
}

function handleVisibilityChange() {
  if (document.visibilityState !== 'visible') return
  void refreshUnreadNotifications()
  void refreshMailNotifications()
  void advanceZentaoPlan()
}

async function refreshUnreadNotifications() {
  const workspaceId = workspaceStore.activeWorkspaceId
  const generation = notificationGeneration
  if (!workspaceId) {
    unreadCalendarNotificationCount.value = 0
    return
  }
  try {
    const result = await getUnreadNotificationCount(workspaceId)
    if (
      generation !== notificationGeneration ||
      workspaceStore.activeWorkspaceId !== workspaceId
    ) {
      return
    }
    unreadCalendarNotificationCount.value = result.count
  } catch {
    // Calendar data stays usable while the notification service is offline.
  }
}

async function refreshNotificationCenter() {
  if (notificationRequestInFlight) return
  const workspaceId = workspaceStore.activeWorkspaceId
  if (!workspaceId) return
  const generation = notificationGeneration
  notificationRequestInFlight = true
  notificationsLoading.value = true
  try {
    const [items, unread] = await Promise.all([
      listCalendarNotifications(workspaceId, 30),
      getUnreadNotificationCount(workspaceId),
    ])
    if (
      generation !== notificationGeneration ||
      workspaceStore.activeWorkspaceId !== workspaceId
    ) {
      return
    }
    unreadCalendarNotificationCount.value = unread.count
    notifications.value = mergeDashboardNotifications(
      mailNotifications.value,
      items,
    )
  } catch (error) {
    if (
      generation === notificationGeneration &&
      workspaceStore.activeWorkspaceId === workspaceId &&
      notificationCenterOpen.value
    ) {
      notify(
        error instanceof Error
          ? `通知加载失败：${error.message}`
          : '通知加载失败',
      )
    }
  } finally {
    if (
      generation === notificationGeneration &&
      workspaceStore.activeWorkspaceId === workspaceId
    ) {
      notificationsLoading.value = false
      notificationRequestInFlight = false
    }
  }
}

async function toggleNotificationCenter() {
  notificationCenterOpen.value = !notificationCenterOpen.value
  profileMenuOpen.value = false
  searchHistoryOpen.value = false
  if (notificationCenterOpen.value) {
    await Promise.all([
      refreshNotificationCenter(),
      refreshMailNotifications(),
    ])
  }
}

async function openNotification(
  notification: DashboardNotification,
) {
  if (isMailNotification(notification)) {
    if (!notification.readAt) {
      const email = session.email.trim().toLocaleLowerCase('en-US')
      if (email) {
        mailNotifications.value = currentWorkspaceMailNotifications(
          markMailNotificationRead(email, notification.id),
        )
        notifications.value = mergeDashboardNotifications()
      }
    }
    notificationCenterOpen.value = false
    selectView('mail')
    return
  }
  if (!notification.readAt) {
    try {
      await markCalendarNotificationRead(
        notification.id,
        workspaceStore.activeWorkspaceId,
      )
      notification.readAt = new Date().toISOString()
      unreadCalendarNotificationCount.value = Math.max(
        0,
        unreadCalendarNotificationCount.value - 1,
      )
    } catch {
      // Navigation remains useful if marking a notification read fails.
    }
  }
  notificationCenterOpen.value = false
  if (
    notification.linkView === 'calendar' ||
    notification.linkView === ''
  ) {
    selectView('calendar')
  }
}

async function markAllNotificationsRead() {
  if (unreadNotificationCount.value === 0) return
  try {
    if (unreadCalendarNotificationCount.value > 0) {
      await markAllCalendarNotificationsRead(
        workspaceStore.activeWorkspaceId,
      )
    }
    const email = session.email.trim().toLocaleLowerCase('en-US')
    if (email) {
      mailNotifications.value = currentWorkspaceMailNotifications(
        markAllMailNotificationsRead(
          email,
          workspaceStore.activeWorkspaceId,
        ),
      )
    }
    const readAt = new Date().toISOString()
    const calendarItems = notifications.value
      .filter(
        (item): item is CalendarNotification =>
          !isMailNotification(item),
      )
      .map((item) => ({
        ...item,
        readAt: item.readAt ?? readAt,
      }))
    notifications.value = mergeDashboardNotifications(
      mailNotifications.value,
      calendarItems,
    )
    unreadCalendarNotificationCount.value = 0
  } catch (error) {
    notify(
      error instanceof Error
        ? `通知标记失败：${error.message}`
        : '通知标记失败',
    )
  }
}

function notificationTime(value: string) {
  const timestamp = new Date(value)
  if (Number.isNaN(timestamp.getTime())) return ''
  const now = new Date()
  const sameDay =
    timestamp.getFullYear() === now.getFullYear() &&
    timestamp.getMonth() === now.getMonth() &&
    timestamp.getDate() === now.getDate()
  if (sameDay) {
    return new Intl.DateTimeFormat('zh-CN', {
      hour: '2-digit',
      minute: '2-digit',
      hour12: false,
    }).format(timestamp)
  }
  return new Intl.DateTimeFormat('zh-CN', {
    month: 'numeric',
    day: 'numeric',
  }).format(timestamp)
}

function taskExecutionLabel(task: WorkTask) {
  const status = task.executionStatus ?? (task.done ? 'completed' : 'todo')
  if (status === 'running') return '执行中'
  if (status === 'completed') return '已完成'
  if (status === 'failed') return '执行失败'
  if (status === 'interrupted') return '已中断'
  return '待执行'
}

function restoreUserWorkbench(email: string) {
  const normalizedEmail = email.trim().toLocaleLowerCase('en-US')
  workbenchOwnerEmail = normalizedEmail
  if (!normalizedEmail) return

  const data = loadUserWorkbenchData(normalizedEmail)
  tasks.value = (data ? data.tasks : defaultTasks).map(
    (task) =>
      normalizeWorkTask(
        { ...task },
        workspaceStore.activeWorkspaceId,
      ),
  )
  notes.value = (
    data
      ? data.notes
      : defaultNotes
  ).map((note) => ({ ...note }))
  projects.value = (
    data
      ? data.projects
      : defaultProjects
  ).map((project) => ({ ...project }))

  const settings = loadUserWorkbenchSettings(normalizedEmail)
  launchOnLogin.value = settings?.launchOnLogin ?? true
  compactSidebar.value = settings?.compactSidebar ?? false
  navigationMode.value = settings?.navigationMode ?? 'normal'
  vaultUnlockMinutes.value =
    settings?.vaultUnlockMinutes ?? DEFAULT_VAULT_UNLOCK_MINUTES
  globalSearchShortcut.value = normalizeGlobalSearchShortcut(
    settings?.globalSearchShortcut ?? DEFAULT_GLOBAL_SEARCH_SHORTCUT,
  )
  doubleShiftSearchEnabled.value =
    settings?.doubleShiftSearchEnabled ?? true
  codexDisplayName.value =
    settings?.codexName ?? DEFAULT_CODEX_ASSISTANT_NAME
  codexIconDataUrl.value = settings?.codexIconDataUrl ?? null

  if (!data) {
    saveUserWorkbenchData(normalizedEmail, {
      tasks: tasks.value,
      notes: notes.value,
      projects: projects.value,
    })
  }
  if (!settings) {
    saveUserWorkbenchSettings(normalizedEmail, {
      launchOnLogin: launchOnLogin.value,
      compactSidebar: compactSidebar.value,
      navigationMode: navigationMode.value,
      vaultUnlockMinutes: vaultUnlockMinutes.value,
      globalSearchShortcut: globalSearchShortcut.value,
      doubleShiftSearchEnabled: doubleShiftSearchEnabled.value,
      codexName: codexDisplayName.value,
      codexIconDataUrl: codexIconDataUrl.value,
    })
  }
}

function persistUserWorkbench() {
  if (!workbenchOwnerEmail) return
  saveUserWorkbenchData(workbenchOwnerEmail, {
    tasks: tasks.value,
    notes: notes.value,
    projects: projects.value,
  })
}

function persistUserWorkbenchSettings() {
  if (!workbenchOwnerEmail) return
  saveUserWorkbenchSettings(workbenchOwnerEmail, {
    launchOnLogin: launchOnLogin.value,
    compactSidebar: compactSidebar.value,
    navigationMode: navigationMode.value,
    vaultUnlockMinutes: vaultUnlockMinutes.value,
    globalSearchShortcut: globalSearchShortcut.value,
    doubleShiftSearchEnabled: doubleShiftSearchEnabled.value,
    codexName: codexDisplayName.value,
    codexIconDataUrl: codexIconDataUrl.value,
  })
}

function handleStorageError(event: Event) {
  const detail = (event as CustomEvent<{ message?: string }>).detail
  notify(
    detail?.message
      ? `MySQL 保存失败：${detail.message}`
      : 'MySQL 保存失败，请稍后重试',
  )
}

function toggleTask(id: number) {
  const task = tasks.value.find((item) => item.id === id)
  if (!task) return

  task.done = !task.done
  task.updatedAt = new Date().toISOString()
  persistUserWorkbench()
}

function createTask(input: WorkTaskInput) {
  const now = new Date().toISOString()
  tasks.value.unshift({
    id: Date.now() * 1000 + Math.floor(Math.random() * 1000),
    workspaceId: workspaceStore.activeWorkspaceId,
    title: input.title,
    description: input.description,
    attachments: input.attachments ?? [],
    project: input.project,
    projectPath: input.projectPath ?? '',
    time: new Intl.DateTimeFormat('zh-CN', {
      hour: '2-digit',
      minute: '2-digit',
      hour12: false,
    }).format(new Date()),
    done: false,
    priority: input.priority,
    executionStatus: 'todo',
    createdAt: now,
    updatedAt: now,
  })
  persistUserWorkbench()
  notify('任务已创建')
}

function createCodexTestRepairTask(
  payload: CodexTestRepairTaskPayload,
) {
  if (
    tasks.value.some(
      (task) => task.codexTaskId === payload.codexTaskId,
    )
  ) {
    return
  }
  const now = new Date().toISOString()
  const taskId =
    Date.now() * 1000 + Math.floor(Math.random() * 1000)
  tasks.value.unshift({
    id: taskId,
    workspaceId:
      payload.workspaceId ||
      workspaceStore.activeWorkspaceId ||
      workspaceStore.workspaces[0]?.id,
    title: payload.title,
    description: payload.description,
    project: payload.project,
    projectPath: payload.projectPath,
    time: new Intl.DateTimeFormat('zh-CN', {
      hour: '2-digit',
      minute: '2-digit',
      hour12: false,
    }).format(new Date()),
    done: false,
    priority: 'high',
    executionStatus: 'running',
    codexSessionId: payload.codexSessionId,
    codexTaskId: payload.codexTaskId,
    lastExecutedAt: now,
    createdAt: now,
    updatedAt: now,
  })
  const codexTask = codexStore.sessions
    .flatMap((codexSession) => codexSession.tasks)
    .find((task) => task.id === payload.codexTaskId)
  if (codexTask) {
    codexTask.userTaskId = taskId
    codexStore.persist()
  }
  persistUserWorkbench()
}

function updateTask(id: number, input: WorkTaskInput) {
  const task = tasks.value.find((item) => item.id === id)
  if (!task) return
  task.title = input.title
  task.description = input.description
  task.attachments = input.attachments ?? []
  task.project = input.project
  task.projectPath = input.projectPath ?? ''
  task.priority = input.priority
  task.updatedAt = new Date().toISOString()
  persistUserWorkbench()
  notify('任务已更新')
}

function deleteTask(id: number) {
  tasks.value = tasks.value.filter((task) => task.id !== id)
  persistUserWorkbench()
  notify('任务已删除')
}

function executeWorkTask(task: WorkTask) {
  executeWorkTasks([task])
}

function executeWorkTasks(batch: WorkTask[]) {
  const taskIds = [...new Set(batch.map((task) => task.id))]
  if (taskIds.length === 0) return
  if (!workspaceStore.activeWorkspaceId) {
    notify('工作空间尚未初始化')
    return
  }
  const projectKeys = new Set(batch.map(taskProjectKey))
  if (projectKeys.size > 1) {
    notify('不同项目的任务请分批交给 Codex')
    return
  }
  const project = batch[0] ? projectForTask(batch[0]) : null
  const cwd = project?.path ?? batch[0]?.projectPath ?? ''
  codexStore.load(session.email)
  codexStore.requestPrefill(
    workspaceStore.activeWorkspaceId,
    cwd,
    '',
    { userTaskIds: taskIds },
  )
  selectView('codex')
  notify(
    taskIds.length > 1
      ? `${taskIds.length} 个任务已带入${project ? `「${project.name}」` : ' Codex'}，确认后批量执行`
      : `任务已带入${project ? `「${project.name}」` : ' Codex'}，确认后发送执行`,
  )
}

function applyUserTaskExecution(update: WorkTaskExecutionUpdate) {
  const nextTasks = applyWorkTaskExecutionUpdate(tasks.value, update)
  if (nextTasks === tasks.value) return
  tasks.value = nextTasks
  persistUserWorkbench()
}

function openCodexSession(sessionId = '') {
  if (sessionId) codexStore.selectSession(sessionId)
  selectView('codex')
}

function openCodeReview(reviewId = '') {
  codeReviewSelectionId.value = reviewId
  selectView('codeReviews')
}

function handleCodexTaskPanelVisibility(open: boolean) {
  if (!open) return
  searchHistoryOpen.value = false
  notificationCenterOpen.value = false
  profileMenuOpen.value = false
}

function toggleSidebar() {
  profileMenuOpen.value = false
  notificationCenterOpen.value = false
  searchHistoryOpen.value = false
  if (window.matchMedia('(max-width: 900px)').matches) {
    sidebarCollapsed.value = false
    mobileNavOpen.value = !mobileNavOpen.value
    return
  }
  sidebarCollapsed.value = !sidebarCollapsed.value
}

function selectView(
  view: ViewId,
  query: Record<string, string> = {},
) {
  if (view === 'codex') codexMounted.value = true
  if (view === 'servers') serverManagementMounted.value = true
  activeView.value = view
  syncNavigationMenus(view)
  mobileNavOpen.value = false
  profileMenuOpen.value = false
  notificationCenterOpen.value = false
  searchHistoryOpen.value = false
  const routeNeedsUpdate =
    route.query.view !== view ||
    Object.entries(query).some(
      ([key, value]) => route.query[key] !== value,
    )
  if (routeNeedsUpdate) {
    void router.replace({
      name: 'dashboard',
      query: {
        ...route.query,
        view,
        ...query,
      },
    })
  }
}

function openCalendarDate(date: string) {
  selectView('calendar', { date })
}

function syncNavigationMenus(view: ViewId) {
  if (dailyViews.has(view)) {
    setNavigationGroupOpen('daily', true)
  }
  if (developmentViews.has(view)) {
    setNavigationGroupOpen('development', true)
  }
  if (resourceViews.has(view)) {
    setNavigationGroupOpen('resource', true)
  }
}

function toggleDailyMenu() {
  toggleNavigationGroup('daily')
}

function toggleDevelopmentMenu() {
  toggleNavigationGroup('development')
}

function toggleResourceMenu() {
  toggleNavigationGroup('resource')
}

function navigationGroupOpen(group: NavigationGroup) {
  if (group === 'daily') return dailyMenuOpen.value
  if (group === 'development') return developmentMenuOpen.value
  return resourceMenuOpen.value
}

function setNavigationGroupOpen(
  group: NavigationGroup,
  open: boolean,
) {
  if (navigationMode.value === 'accordion' && open) {
    dailyMenuOpen.value = group === 'daily'
    developmentMenuOpen.value = group === 'development'
    resourceMenuOpen.value = group === 'resource'
    return
  }
  if (group === 'daily') dailyMenuOpen.value = open
  if (group === 'development') developmentMenuOpen.value = open
  if (group === 'resource') resourceMenuOpen.value = open
}

function toggleNavigationGroup(group: NavigationGroup) {
  setNavigationGroupOpen(group, !navigationGroupOpen(group))
}

function activeNavigationGroup(view: ViewId): NavigationGroup | null {
  if (dailyViews.has(view)) return 'daily'
  if (developmentViews.has(view)) return 'development'
  if (resourceViews.has(view)) return 'resource'
  return null
}

function normalizeAccordionNavigation() {
  if (navigationMode.value !== 'accordion') return
  const activeGroup = activeNavigationGroup(activeView.value)
  const openGroup =
    activeGroup ??
    (dailyMenuOpen.value
      ? 'daily'
      : developmentMenuOpen.value
        ? 'development'
        : resourceMenuOpen.value
          ? 'resource'
          : 'daily')
  setNavigationGroupOpen(openGroup, true)
}

function setNavigationMode(mode: NavigationMode) {
  navigationMode.value = mode
  normalizeAccordionNavigation()
}

function selectSettingsSection(section: SettingsSection) {
  settingsSection.value = section
  void nextTick(() => {
    settingsContent.value?.scrollIntoView({ block: 'start' })
  })
}

function openAccountSecuritySettings() {
  selectView('settings')
  selectSettingsSection('security')
}

function openAssistantSettings() {
  selectView('settings')
  selectSettingsSection('assistant')
}

function setVaultUnlockMinutes(value: string) {
  vaultUnlockMinutes.value = normalizeVaultUnlockMinutes(value)
}

function solveZentaoBug(bug: ZentaoBug) {
  solveZentaoBugs(
    [bug],
    `请分析并解决当前关联的 Bug #${bug.remoteId}：${bug.title}。请先定位根因，完成代码修复和必要验证；任务完成后更新该 Bug 单的解决方案与问题原因。`,
  )
}

function continueManualZentaoBug(payload: {
  bug: ZentaoBug
  opinion: string
  attachments: CodexTaskAttachment[]
}) {
  const existingSession = codexStore.sessions
    .filter(
      (item) =>
        item.workspaceId === workspaceStore.activeWorkspaceId &&
        item.tasks.some(
          (task) =>
            task.zentaoBugId === payload.bug.id ||
            task.zentaoBugIds?.includes(payload.bug.id),
        ),
    )
    .sort(
      (left, right) =>
        new Date(right.updatedAt).getTime() -
        new Date(left.updatedAt).getTime(),
    )[0]
  if (existingSession) {
    codexStore.selectSession(existingSession.id)
  }
  const prompt = zentaoManualReviewPrompt(payload.bug, payload.opinion)
  zentaoStore.requestCodexPrefill(
    [payload.bug.id],
    prompt,
    [payload.bug],
    {
      displayPrompt: [
        `Bug #${payload.bug.remoteId}：${payload.bug.title}`,
        '人工复核意见：',
        payload.opinion.trim(),
      ].join('\n'),
      attachments: payload.attachments,
    },
  )
  selectView('codex')
}

function testZentaoBug(bug: ZentaoBug) {
  testEnvironmentPickerBug.value = bug
}

async function developZentaoAutomationCase(bug: ZentaoBug) {
  const activeTask = codexStore.sessions
    .filter(
      (session) =>
        session.workspaceId === workspaceStore.activeWorkspaceId,
    )
    .flatMap((session) =>
      session.tasks
        .filter(
          (task) =>
            task.zentaoAutomationCase?.bugId === bug.id &&
            (task.status === 'running' || task.status === 'queued'),
        )
        .map((task) => ({ session, task })),
    )[0]
  if (activeTask) {
    openCodexSession(activeTask.session.id)
    notify(`Bug #${bug.remoteId} 的自动化用例任务正在执行`)
    return
  }

  try {
    const settings = await getAutomationCaseSettings()
    if (!settings.complete) {
      openAssistantSettings()
      notify('请先补全 Web 与接口自动化仓库配置')
      return
    }
    const session = codexStore.createSession(
      workspaceStore.activeWorkspaceId,
      settings.workspacePath,
      `自动化用例 · Bug #${bug.remoteId}`,
    )
    codexMounted.value = true
    const projectName =
      settings.workspacePath
        .split(/[\\/]/)
        .filter(Boolean)
        .at(-1) || '自动化用例'
    codexStore.requestPrefill(
      workspaceStore.activeWorkspaceId,
      settings.workspacePath,
      zentaoAutomationCasePrompt(bug, settings),
      {
        sessionId: session.id,
        autoSend: true,
        accessMode: 'workspace',
        displayPrompt: `开发自动化用例：Bug #${bug.remoteId} · ${bug.title}`,
        automationCase: {
          bugId: bug.id,
          bugRemoteId: bug.remoteId,
          bugTitle: bug.title,
          workspacePath: settings.workspacePath,
          projectName,
        },
      },
    )
    selectView('codex')
    notify(`已开始自动判断并开发 Bug #${bug.remoteId} 的自动化用例`)
  } catch (error) {
    notify(
      error instanceof Error
        ? error.message
        : '无法启动自动化用例开发任务',
    )
  }
}

function repairFailedZentaoTest(payload: {
  bug: ZentaoBug
  result: ZentaoTestResult
}) {
  const prompt = zentaoTestRepairPrompt(payload.bug, payload.result)
  zentaoStore.requestCodexPrefill(
    [payload.bug.id],
    prompt,
    [payload.bug],
    {
      displayPrompt:
        `修复测试未通过：Bug #${payload.bug.remoteId}`,
    },
  )
  selectView('codex')
}

function openZentaoBugFromCodex(payload: {
  bugId: number
  remoteId: string
}) {
  zentaoBugOpenRequest.value = {
    ...payload,
    nonce: Date.now() + Math.random(),
    searchText: payload.remoteId,
    filter: 'all',
    openDetails: true,
  }
  selectView('zentaoBugs')
}

function clearZentaoBugOpenRequest(nonce: number) {
  if (zentaoBugOpenRequest.value?.nonce === nonce) {
    zentaoBugOpenRequest.value = null
  }
}

async function startZentaoTest(
  environment: TestEnvironment,
) {
  const bug = testEnvironmentPickerBug.value
  if (!workspaceStore.activeWorkspaceId) {
    notify('工作空间尚未初始化')
    return
  }
  if (!bug || testEnvironmentLaunching.value) return
  testEnvironmentLaunching.value = true
  try {
    const run = await prepareZentaoTestRun(
      bug.id,
      workspaceStore.activeWorkspaceId,
    )
    zentaoStore.requestCodexTest(
      bug.id,
      run.runId,
      run.evidenceDirectory,
      environment,
      { bug },
    )
    testEnvironmentPickerBug.value = null
    selectView('codex')
  } catch (error) {
    notify(
      error instanceof Error
        ? error.message
        : '无法创建 Codex 测试任务',
    )
  } finally {
    testEnvironmentLaunching.value = false
  }
}

function manageTestEnvironmentsFromPicker() {
  testEnvironmentPickerBug.value = null
  selectView('testEnvironments')
}

function solveZentaoBugs(bugs: ZentaoBug[], plan: string) {
  if (bugs.length === 0) return
  zentaoStore.requestCodexPrefill(
    bugs.map((bug) => bug.id),
    plan,
    bugs,
    {
      displayPrompt:
        bugs.length === 1
          ? `Bug #${bugs[0].remoteId}：${bugs[0].title}`
          : `一次性处理 ${bugs.length} 个禅道 Bug`,
    },
  )
  selectView('codex')
}

function availablePlanProjects() {
  return codexProjectsForWorkspace(
    codexStore.sessions,
    workspaceStore.activeWorkspaceId,
  )
}

function planProjects(run: ZentaoPlanRun | null = null) {
  if (run?.projects?.length) {
    return run.projects.map((project) => ({ ...project }))
  }
  const projectIds = run?.projectIds?.length
    ? run.projectIds
    : zentaoPlanStore.config.projectIds
  const projects = availablePlanProjects()
  return projectIds.flatMap((projectId) => {
    const project = projects.find((item) => item.id === projectId)
    return project ? [project] : []
  })
}

function requirePlanProjects(run: ZentaoPlanRun | null = null) {
  const projects = planProjects(run)
  if (projects.length === 0) {
    throw new Error('计划模式没有可用的 Codex 项目')
  }
  return projects
}

function planDeployments(run: ZentaoPlanRun | null = null) {
  const deploymentIds = run?.deploymentIds?.length
    ? run.deploymentIds
    : zentaoPlanStore.config.deploymentIds
  const deployments = deploymentStore.deployments.filter(
    (deployment) =>
      deployment.workspaceId === workspaceStore.activeWorkspaceId,
  )
  return deploymentIds.flatMap((deploymentId) => {
    const deployment = deployments.find(
      (item) => item.id === deploymentId,
    )
    return deployment ? [deployment] : []
  })
}

function planDeploymentReferences(
  deployments: DeploymentConfig[],
): ZentaoPlanDeployment[] {
  return deployments.map((deployment) => ({
    id: deployment.id,
    name: deployment.name,
    serverName: deployment.serverName,
  }))
}

function requirePrimaryPlanProject(projects: ZentaoPlanProject[]) {
  const project = projects[0]
  if (!project) {
    throw new Error('计划模式没有可用的主 Codex 项目')
  }
  return project
}

async function resumeZentaoPlanVerification(
  run: ZentaoPlanRun,
  bug: ZentaoBug,
) {
  if (canMarkZentaoBugResolved(bug)) {
    const resolved = await zentaoStore.markBugResolved(bug.id)
    zentaoPlanStore.log(
      'success',
      `Bug #${bug.remoteId} 已存在通过的测试结果和验证备注，直接标记为平台已完成`,
    )
    await finishPlanDelivery(run, resolved)
    return
  }
  const resumedRun: ZentaoPlanRun = {
    ...run,
    stage: 'starting-test',
    resumeStage: null,
    taskId: '',
    testRunId: '',
    repairTaskId: '',
    error: '',
  }
  zentaoPlanStore.updateRun(resumedRun)
  zentaoPlanStore.log(
    'info',
    `Bug #${bug.remoteId} 当前为待验证状态，跳过修复并先部署最新构建再验证`,
  )
  await deployPlanTestEnvironment(resumedRun, bug)
}

async function restartZentaoPlan() {
  const previousRun = zentaoPlanStore.run
  if (!previousRun) {
    notify('当前没有可重新执行的计划任务')
    return
  }
  const bug = planBug(previousRun)
  const projects = planProjects(previousRun)
  if (!bug) {
    notify(`未找到 Bug #${previousRun.remoteId}`)
    return
  }
  if (projects.length === 0) {
    notify('当前计划任务没有可用的 Codex 项目')
    return
  }
  const resumeStage = zentaoPlanResumeStage(previousRun, bug)
  if (resumeStage === 'verifying') {
    const verify = planTask(previousRun, 'verify')
    if (
      !verify ||
      verify.task.status === 'failed' ||
      verify.task.status === 'interrupted'
    ) {
      const retryRun: ZentaoPlanRun = {
        ...previousRun,
        stage: 'verifying',
        resumeStage: null,
        taskId: 'pending',
        error: '',
      }
      zentaoPlanStore.updateRun(retryRun)
      zentaoPlanStore.log(
        'warning',
        `Bug #${bug.remoteId} 上一轮验证任务已${
          verify?.task.status === 'interrupted' ? '中断' : '失败'
        }，重新发起验证`,
      )
      notify(`Bug #${bug.remoteId} 正在重新发起确认 Bug 验证`)
      startPlanCodexTask(
        retryRun,
        'verify',
        zentaoPlanVerificationPrompt(bug, projects),
        `计划模式验证 Bug #${bug.remoteId}`,
        projects,
      )
      return
    }
  }
  if (resumeStage === 'waiting-repair') {
    const repair = planTask(previousRun, 'repair')
    if (
      repair &&
      (repair.task.status === 'failed' ||
        repair.task.status === 'interrupted')
    ) {
      const testResult = zentaoTestStore.results.find(
        (result) => result.runId === previousRun.testRunId,
      )
      if (!testResult) {
        notify('找不到本轮测试结果，无法重新发起自动修复')
        return
      }
      const retryRun: ZentaoPlanRun = {
        ...previousRun,
        stage: 'waiting-repair',
        resumeStage: null,
        taskId: 'pending',
        repairTaskId: '',
        error: '',
      }
      zentaoPlanStore.updateRun(retryRun)
      zentaoPlanStore.log(
        'warning',
        `Bug #${bug.remoteId} 上一轮自动修复任务已${
          repair.task.status === 'interrupted' ? '中断' : '失败'
        }，重新发起修复`,
      )
      notify(`Bug #${bug.remoteId} 正在重新发起自动修复`)
      await startPlanRepair(retryRun, bug, testResult)
      return
    }
  }
  if (resumeStage === 'testing') {
    const testing = planTask(previousRun, 'test')
    const testResult = zentaoTestStore.results.find(
      (result) => result.runId === previousRun.testRunId,
    )
    if (
      !testResult &&
      (!testing ||
        testing.task.status === 'failed' ||
        testing.task.status === 'interrupted')
    ) {
      const retryRun: ZentaoPlanRun = {
        ...previousRun,
        stage: 'testing',
        resumeStage: null,
        taskId: 'pending',
        testRunId: '',
        repairTaskId: '',
        error: '',
      }
      zentaoPlanStore.updateRun(retryRun)
      zentaoPlanStore.log(
        'warning',
        `Bug #${bug.remoteId} 上一轮测试任务已${
          testing?.task.status === 'interrupted' ? '中断' : '失败'
        }，重新发起测试`,
      )
      notify(`Bug #${bug.remoteId} 正在重新发起测试`)
      await startPlanTest(retryRun, bug, true)
      return
    }
  }
  const resumedRun: ZentaoPlanRun = {
    ...previousRun,
    stage: resumeStage,
    resumeStage: null,
    error: '',
  }
  zentaoPlanStore.updateRun(resumedRun)
  zentaoPlanStore.log(
    'info',
    `Bug #${bug.remoteId} 从暂停阶段继续，不新建执行记录`,
  )
  notify(
    `已从暂停位置继续 Bug #${bug.remoteId}，不会重复执行前序阶段`,
  )
  await advanceZentaoPlan()
}

function planTaskContext(
  run: ZentaoPlanRun,
  stage: ZentaoPlanTaskContext['stage'],
  projects: ZentaoPlanProject[],
): ZentaoPlanTaskContext {
  const primary = requirePrimaryPlanProject(projects)
  return {
    runId: run.id,
    bugId: run.bugId,
    remoteId: run.remoteId,
    title: run.title,
    stage,
    attempt: run.attempt,
    projectId: primary.id,
    projectIds: projects.map((project) => project.id),
    projects: projects.map((project) => ({ ...project })),
  }
}

function setPlanRunStage(
  run: ZentaoPlanRun,
  stage: ZentaoPlanStage,
) {
  zentaoPlanStore.updateRun({
    ...run,
    stage,
    updatedAt: new Date().toISOString(),
  })
}

function ensurePlanSession(
  run: ZentaoPlanRun,
  primary: ZentaoPlanProject,
) {
  const current = run.sessionId
    ? codexStore.sessions.find(
        (session) =>
          session.id === run.sessionId &&
          session.workspaceId === workspaceStore.activeWorkspaceId,
      )
    : null
  if (current) {
    if (current.archived) codexStore.unarchiveSession(current.id)
    return current.id
  }

  const reusableId = reusableZentaoPlanSessionId(
    codexStore.sessions,
    workspaceStore.activeWorkspaceId,
    run.bugId,
    run.remoteId,
  )
  const reusable = reusableId
    ? codexStore.sessions.find(
        (session) =>
          session.id === reusableId,
      )
    : null
  if (reusable) {
    if (reusable.archived) codexStore.unarchiveSession(reusable.id)
    zentaoPlanStore.updateRun({
      ...run,
      sessionId: reusable.id,
    })
    return reusable.id
  }

  const session = codexStore.createSession(
    workspaceStore.activeWorkspaceId,
    primary.path,
    `计划模式 · Bug #${run.remoteId}`,
  )
  zentaoPlanStore.updateRun({
    ...run,
    sessionId: session.id,
  })
  return session.id
}

function startPlanCodexTask(
  run: ZentaoPlanRun,
  stage: 'verify' | 'solve' | 'commit',
  prompt: string,
  title: string,
  projects: ZentaoPlanProject[],
) {
  const primary = requirePrimaryPlanProject(projects)
  const sessionId = ensurePlanSession(run, primary)
  codexMounted.value = true
  const nextStage: ZentaoPlanStage =
    stage === 'verify'
      ? 'verifying'
      : stage === 'solve'
        ? 'solving'
        : 'committing'
  zentaoPlanStore.updateRun({
    ...run,
    stage: nextStage,
    sessionId,
    taskId: 'pending',
    error: '',
  })
  codexStore.requestPrefill(
    workspaceStore.activeWorkspaceId,
    primary.path,
    prompt,
    {
      autoSend: true,
      sessionId,
      planTask: planTaskContext(run, stage, projects),
      codeReviewTitle: title,
      displayPrompt: `Bug #${run.remoteId}：${run.title}`,
    },
  )
}

function planTestEnvironment() {
  const environmentId =
    zentaoPlanStore.config.testEnvironmentId
  if (!environmentId) return null
  return (
    testEnvironmentStore.environments.find(
      (environment) => environment.id === environmentId,
    ) ?? null
  )
}

async function deployPlanTestEnvironment(
  run: ZentaoPlanRun,
  bug: ZentaoBug,
) {
  const deployments = planDeployments(run)
  if (deployments.length === 0) {
    zentaoPlanStore.log(
      'info',
      `Bug #${bug.remoteId} 未选择部署脚本，将由 Codex 根据项目说明自行部署并验证`,
    )
    await startPlanTest(run, bug, true)
    return
  }
  const recordedFiles = [
    ...new Set(
      run.relatedFiles
        .map((file) => file.trim().replace(/\\/g, '/'))
        .filter(Boolean),
    ),
  ]
  const projects = requirePlanProjects(run)
  const changedFiles = new Set<string>(recordedFiles)
  const changedProjects = new Set<string>()
  const repositoryPaths = new Set<string>()
  for (const project of projects) {
    if (project.path.startsWith('/')) {
      repositoryPaths.add(project.path)
    }
  }
  for (const deployment of deployments) {
    for (const path of deploymentTriggerPaths(deployment)) {
      if (path.startsWith('/') && !path.includes('*')) {
        repositoryPaths.add(path)
      }
    }
  }
  for (const repositoryPath of repositoryPaths) {
    try {
      const status = await inspectGitRepository(repositoryPath)
      if (status.changedFiles.length === 0) continue
      changedProjects.add(status.name || status.rootPath)
      for (const change of status.changedFiles) {
        changedFiles.add(`${status.rootPath}/${change.path}`)
        changedFiles.add(change.path)
      }
    } catch {
      // The selected Codex project can be a parent directory containing
      // multiple repositories, so not every inspected path is a Git root.
    }
  }
  for (const project of projects) {
    const projectFiles = recordedFiles.filter(
      (file) =>
        file.startsWith(`${project.path}/`) ||
        (projects.length === 1 && !file.startsWith('/')),
    )
    if (projectFiles.length === 0) continue
    changedProjects.add(project.name)
    for (const file of projectFiles) {
      changedFiles.add(file)
      if (!file.startsWith('/')) {
        changedFiles.add(`${project.path}/${file}`)
      }
    }
  }
  const matchedDeployments = deploymentsForPlanTest(
    deployments,
    [...changedFiles],
  )
  const skippedDeployments = deployments.filter(
    (deployment) => !matchedDeployments.includes(deployment),
  )
  if (matchedDeployments.length === 0) {
    throw new Error(
      `代码改动未匹配任何部署配置：${[...changedFiles]
        .slice(0, 8)
        .join('、')}`,
    )
  }
  if (changedFiles.size === 0) {
    zentaoPlanStore.log(
      'warning',
      `Bug #${bug.remoteId} 未识别到明确代码改动，但测试前仍执行全部已选部署，避免使用旧测试环境`,
    )
  }
  zentaoPlanStore.log(
    'info',
    `检测到改动项目：${[...changedProjects].join('、') || '实时工作区构建产物'}；匹配部署：${matchedDeployments
      .map((deployment) => deployment.name)
      .join('、')}`,
  )
  for (const deployment of skippedDeployments) {
    zentaoPlanStore.log(
      'info',
      `跳过部署「${deployment.name}」：本次改动未涉及 ${deploymentTriggerPaths(
        deployment,
      ).join('、') || '其配置路径'}`,
    )
  }
  setPlanRunStage(run, 'deploying')
  zentaoPlanStore.log(
    'info',
    `Bug #${bug.remoteId} 第 ${run.attempt} 轮开始部署 ${matchedDeployments.length} 个受影响的测试环境任务`,
  )

  const result = await runZentaoPlanDeploymentBatch(
    matchedDeployments,
    (deploymentId) =>
      deploymentStore.executeDeployment(deploymentId),
    () =>
      zentaoPlanStore.config.enabled &&
      zentaoPlanStore.run?.stage === 'deploying',
  )
  for (const deploymentName of result.succeeded) {
    zentaoPlanStore.log(
      'success',
      `测试环境部署「${deploymentName}」执行成功`,
    )
  }
  if (!result.completed) return
  await startPlanTest(run, bug)
}

function planBug(run: ZentaoPlanRun) {
  return zentaoPlanBugForRun(run, zentaoStore.bugs)
}

function allPlanTasks() {
  return codexStore.sessions.flatMap((session) =>
    session.tasks.map((task) => ({ session, task })),
  )
}

function planTask(
  run: ZentaoPlanRun,
  stage: ZentaoPlanTaskContext['stage'],
) {
  const tasks = allPlanTasks()
  if (run.taskId && run.taskId !== 'pending') {
    for (const entry of tasks) {
      if (entry.task.id === run.taskId) return entry
    }
  }
  const contextual = tasks
    .filter(
      (entry) =>
        entry.task.zentaoPlanTask?.runId === run.id &&
        entry.task.zentaoPlanTask.stage === stage,
    )
    .sort(
      (left, right) =>
        new Date(right.task.startedAt).getTime() -
        new Date(left.task.startedAt).getTime(),
    )[0]
  if (contextual) return contextual

  const planStage = planStageForTaskStage(stage)
  const stageEvents = [...run.stageHistory]
    .reverse()
    .filter((event) => event.stage === planStage)
  if (stageEvents.length === 0) {
    stageEvents.push({
      stage: planStage,
      enteredAt: run.updatedAt,
      taskId: run.taskId,
      attempt: run.attempt,
    })
  }
  const recovered = stageEvents
    .map((event) =>
      findZentaoPlanStageTask(
        run,
        event,
        codexStore.sessions,
        { allowPreviousTask: false },
      ),
    )
    .find((task) => task !== null)
  if (!recovered) return null
  const session = codexStore.sessions.find((item) =>
    item.tasks.some((task) => task.id === recovered.id),
  )
  return session ? { session, task: recovered } : null
}

function planStageForTaskStage(
  stage: ZentaoPlanTaskContext['stage'],
): ZentaoPlanStage {
  if (stage === 'verify') return 'verifying'
  if (stage === 'solve') return 'solving'
  if (stage === 'repair') return 'waiting-repair'
  if (stage === 'test') return 'testing'
  return 'committing'
}

function planTaskKindForStage(
  stage: ZentaoPlanStage,
): ZentaoPlanTaskContext['stage'] | null {
  if (stage === 'verifying') return 'verify'
  if (stage === 'solving') return 'solve'
  if (stage === 'waiting-repair') return 'repair'
  if (stage === 'testing') return 'test'
  if (stage === 'committing') return 'commit'
  return null
}

const currentPlanTaskSignature = computed(() => {
  const run = zentaoPlanStore.run
  if (!run) return ''
  const kind = planTaskKindForStage(run.stage)
  if (!kind) return ''
  const entry = planTask(run, kind)
  return [
    run.id,
    run.stage,
    run.taskId,
    entry?.task.id ?? '',
    entry?.task.status ?? '',
    entry?.task.error ?? '',
  ].join(':')
})

watch(currentPlanTaskSignature, () => {
  const run = zentaoPlanStore.run
  if (!run || run.stage === 'paused' || run.stage === 'failed') return
  const kind = planTaskKindForStage(run.stage)
  if (!kind) return
  const entry = planTask(run, kind)
  if (
    !entry ||
    (entry.task.status !== 'failed' &&
      entry.task.status !== 'interrupted')
  ) {
    return
  }
  if (
    run.taskId === 'pending' &&
    Date.now() - new Date(run.updatedAt).getTime() < 30_000
  ) {
    return
  }
  const status =
    entry.task.status === 'interrupted' ? '中断' : '失败'
  if (
    run.stage === 'testing' &&
    !autoRetriedPlanTestRuns.has(run.id)
  ) {
    autoRetriedPlanTestRuns.add(run.id)
    void retryFailedPlanTest(run, entry.task, status)
    return
  }
  zentaoPlanStore.pause(
    `计划任务${status}：${
      entry.task.error.trim() || '未返回错误详情'
    }`,
  )
})

async function retryFailedPlanTest(
  run: ZentaoPlanRun,
  task: CodexTask,
  status: string,
) {
  const bug = planBug(run)
  if (!bug) {
    zentaoPlanStore.pause(`计划任务${status}：未找到 Bug #${run.remoteId}`)
    return
  }
  const retryRun: ZentaoPlanRun = {
    ...run,
    stage: 'testing',
    resumeStage: null,
    taskId: 'pending',
    testRunId: '',
    repairTaskId: '',
    error: '',
  }
  zentaoPlanStore.updateRun(retryRun)
  zentaoPlanStore.log(
    'warning',
    `Bug #${bug.remoteId} 的测试任务${status}：${
      task.error.trim() || '未返回错误详情'
    }；正在使用当前执行引擎自动重试`,
  )
  notify(`Bug #${bug.remoteId} 测试任务失败，正在自动重试`)
  try {
    await startPlanTest(retryRun, bug, true)
  } catch (error) {
    zentaoPlanStore.pause(
      `自动重试测试失败：${
        error instanceof Error ? error.message : '未知错误'
      }`,
    )
  }
}

const automaticPlanReviewTaskSignature = computed(() => {
  const tasks = allPlanTasks()
  return codeReviewStore.records
    .filter(
      (record) =>
        record.origin === 'zentao-plan' &&
        record.workspaceId === workspaceStore.activeWorkspaceId,
    )
    .map((record) => {
      const entry = tasks.find(
        (item) =>
          item.task.codeReviewId === record.id &&
          item.task.codeReviewMode !== 'repair',
      )
      return [
        record.id,
        record.status,
        record.codexTaskId,
        entry?.task.id ?? '',
        entry?.task.status ?? '',
        entry?.task.response.length ?? 0,
        entry?.task.error.length ?? 0,
      ].join(':')
    })
    .join('|')
})

function syncAutomaticPlanReviewTasks() {
  const tasks = allPlanTasks()
  for (const record of codeReviewStore.records) {
    if (
      record.origin !== 'zentao-plan' ||
      record.workspaceId !== workspaceStore.activeWorkspaceId
    ) {
      continue
    }
    const entry = tasks.find(
      (item) =>
        item.task.codeReviewId === record.id &&
        item.task.codeReviewMode !== 'repair',
    )
    if (!entry) continue
    const patch: Partial<typeof record> = {}
    if (entry.task.id !== record.codexTaskId) {
      patch.codexTaskId = entry.task.id
      patch.codexSessionId = entry.session.id
    }
    if (
      record.status === 'reviewing' &&
      ['completed', 'failed', 'interrupted'].includes(
        entry.task.status,
      )
    ) {
      Object.assign(
        patch,
        codeReviewPatchFromTask(record, entry.task),
      )
    }
    if (Object.keys(patch).length > 0) {
      codeReviewStore.update(record.id, patch)
    }
  }
}

watch(
  automaticPlanReviewTaskSignature,
  syncAutomaticPlanReviewTasks,
  { immediate: true },
)

async function startPlanTest(
  run: ZentaoPlanRun,
  bug: ZentaoBug,
  deploymentHandledByCodex = false,
) {
  const environment = planTestEnvironment()
  const projects = requirePlanProjects(run)
  const primary = requirePrimaryPlanProject(projects)
  const sessionId = ensurePlanSession(run, primary)
  if (!environment) {
    throw new Error('计划模式没有可用的测试环境')
  }
  const testRun = await prepareZentaoTestRun(
    bug.id,
    workspaceStore.activeWorkspaceId,
  )
  codexMounted.value = true
  zentaoPlanStore.updateRun({
    ...run,
    stage: 'testing',
    sessionId,
    taskId: 'pending',
    testRunId: testRun.runId,
    repairTaskId: '',
    error: '',
  })
  zentaoStore.requestCodexTest(
    bug.id,
    testRun.runId,
    testRun.evidenceDirectory,
    environment,
    {
      cwd: primary.path,
      sessionId,
      autoSend: true,
      planTask: planTaskContext(
        run,
        'test',
        projects,
      ),
      bug,
      deploymentHandledByCodex,
    },
  )
  zentaoPlanStore.log(
    'info',
    `Bug #${bug.remoteId} 第 ${run.attempt} 轮测试已启动`,
  )
}

function codeDeliveryFailureReason(error: unknown) {
  return error instanceof Error
    ? error.message
    : '未能识别或推送代码提交'
}

async function finishPlanAfterCodeDeliveryFailure(
  run: ZentaoPlanRun,
  bug: ZentaoBug,
  error: unknown,
) {
  const reason = codeDeliveryFailureReason(error)
  zentaoPlanStore.log(
    'warning',
    `代码提交未完成：${reason}。计划继续，请手动在对应仓库提交并 Push，或按提示修正后自行提交。`,
  )
  notify(
    `代码提交未完成，计划继续：${presentZentaoPlanError(reason).summary}`,
  )
  await finishPlanDelivery(run, bug)
}

async function startPlanCommitWithoutBlocking(
  run: ZentaoPlanRun,
  bug: ZentaoBug,
) {
  try {
    await startPlanCommit(run, bug)
  } catch (error) {
    await finishPlanAfterCodeDeliveryFailure(run, bug, error)
  }
}

async function pushPlanCommitWithoutBlocking(
  run: ZentaoPlanRun,
  bug: ZentaoBug,
) {
  try {
    await pushPlanCommit(run, bug)
  } catch (error) {
    await finishPlanAfterCodeDeliveryFailure(run, bug, error)
  }
}

async function advancePlanTask(
  run: ZentaoPlanRun,
  stage: ZentaoPlanTaskContext['stage'],
) {
  const entry = planTask(run, stage)
  if (!entry) {
    const pendingSince = new Date(run.updatedAt).getTime()
    const stale = Date.now() - pendingSince > 30_000
    if (
      run.taskId === 'pending' &&
      stale
    ) {
      if (stage === 'commit') {
        const bug = planBug(run)
        if (bug) {
          await finishPlanAfterCodeDeliveryFailure(
            run,
            bug,
            new Error('Codex 提交任务未能在 30 秒内创建'),
          )
          return
        }
      }
      throw new Error('Codex 计划任务未能在 30 秒内创建')
    }
    if (run.taskId !== 'pending' && stale) {
      const bug = planBug(run)
      const projects = planProjects(run)
      if (bug && projects.length > 0 && stage === 'verify') {
        zentaoPlanStore.log(
          'warning',
          `Bug #${bug.remoteId} 的原验证任务已丢失，正在重新发起验证`,
        )
        startPlanCodexTask(
          run,
          'verify',
          zentaoPlanVerificationPrompt(bug, projects),
          `计划模式重新验证 Bug #${bug.remoteId}`,
          projects,
        )
        return
      }
      if (bug && projects.length > 0 && stage === 'solve') {
        const verification = planTask(run, 'verify')
        zentaoPlanStore.log(
          'warning',
          `Bug #${bug.remoteId} 的关联修复任务已丢失，正在重新发起修复`,
        )
        startPlanCodexTask(
          run,
          'solve',
          zentaoPlanSolvePrompt(
            bug,
            projects,
            verification?.task.response.trim().slice(-6_000) ||
              'Bug 当前处于修复中，请基于当前工作区和已有修改继续完成修复。',
          ),
          `计划模式重新修复 Bug #${bug.remoteId}`,
          projects,
        )
        return
      }
      throw new Error('计划关联的 Codex 任务已丢失，请点击“继续执行”重试')
    }
    return
  }
  if (entry.task.id !== run.taskId) {
    zentaoPlanStore.updateRun({ ...run, taskId: entry.task.id })
  }
  if (
    entry.task.status === 'queued' ||
    entry.task.status === 'running'
  ) {
    return
  }
  if (
    entry.task.status === 'failed' ||
    entry.task.status === 'interrupted'
  ) {
    if (stage === 'commit') {
      const bug = planBug(run)
      if (bug) {
        await finishPlanAfterCodeDeliveryFailure(
          run,
          bug,
          new Error(entry.task.error || 'Codex 提交任务执行失败'),
        )
        return
      }
    }
    throw new Error(
      entry.task.error || 'Codex 计划任务执行失败',
    )
  }
  if (entry.task.status !== 'completed') return

  const bug = planBug(run)
  if (!bug) throw new Error(`未找到 Bug #${run.remoteId}`)
  const projects = requirePlanProjects(run)

  if (stage === 'verify') {
    const verdict = parseZentaoVerification(entry.task.response)
    if (verdict === 'not-bug') {
      await zentaoStore.markBugManualRequired(
        bug.id,
        'Codex 验证结论为非 Bug，等待人工确认处理方式和禅道解决原因。',
      )
      zentaoPlanStore.skipBug(
        bug.id,
        bug.remoteId,
        'Codex 验证结论为非 Bug，已转待人工处理',
        zentaoPlanBugProcessingSignature(bug),
      )
      zentaoPlanStore.log(
        'warning',
        `Bug #${bug.remoteId} 验证结论为非 Bug，已转待人工处理`,
      )
      zentaoPlanStore.clearRun()
      return
    }
    if (verdict !== 'bug') {
      await zentaoStore.markBugManualRequired(
        bug.id,
        verdict === 'need-human'
          ? 'Codex 无法确认 Bug，需要人工判断。'
          : 'Codex 没有返回可解析的验证结论，需要人工处理。',
      )
      throw new Error(
        verdict === 'need-human'
          ? 'Codex 无法确认 Bug，需要人工判断'
          : 'Codex 没有返回可解析的 Bug 验证结论',
      )
    }
    setPlanRunStage(run, 'confirming')
    if (!bug.confirmed) {
      await zentaoStore.confirmBug(bug.id)
      zentaoPlanStore.log(
        'success',
        `Bug #${bug.remoteId} 已确认并更新禅道`,
      )
    }
    const verificationEvidence =
      entry.task.response.trim().slice(-6_000)
    await zentaoStore.markBugFixing(bug.id)
    startPlanCodexTask(
      run,
      'solve',
      zentaoPlanSolvePrompt(
        bug,
        projects,
        verificationEvidence,
      ),
      `计划模式修复 Bug #${bug.remoteId}`,
      projects,
    )
    return
  }

  if (stage === 'solve') {
    const relatedFiles = relatedFilesFromCodexTask(entry.task)
    const solvedRun: ZentaoPlanRun = {
      ...run,
      relatedFiles: [
        ...new Set([...run.relatedFiles, ...relatedFiles]),
      ],
    }
    zentaoPlanStore.updateRun(solvedRun)
    const resolution = extractZentaoResolution(
      entry.task.response,
      bug.remoteId,
      false,
    )
    if (!resolution?.solution.trim() || !resolution.reason.trim()) {
      throw new Error('Codex 没有返回可回写禅道的解决方案和定位原因')
    }
    setPlanRunStage(solvedRun, 'updating-resolution')
    await zentaoStore.completeBugFix(bug.id, {
      solution: resolution.solution.trim().slice(0, 4_000),
      reason: resolution.reason.trim().slice(0, 4_000),
    })
    await zentaoStore.publishBugSolution(bug.id)
    zentaoPlanStore.log(
      'success',
      `Bug #${bug.remoteId} 的修复备注已上传，进入待验证`,
    )
    await deployPlanTestEnvironment(solvedRun, bug)
    return
  }

  if (stage === 'commit') {
    await pushPlanCommitWithoutBlocking(run, bug)
  }
}

async function pushPlanCommit(
  run: ZentaoPlanRun,
  bug: ZentaoBug,
) {
  const projects = requirePlanProjects(run)
  setPlanRunStage(run, 'pushing')
  const changes: Array<{
    project: ZentaoPlanProject
    status: GitRepositoryStatus
    baseCommit: string
  }> = []
  for (const project of projects) {
    const status = await inspectGitRepository(project.path)
    const baseHash = run.commitBaseHashes[project.id]
    if (!hasNewPlanCommit(baseHash, status.latestCommitHash)) {
      continue
    }
    changes.push({
      project,
      status,
      baseCommit: baseHash,
    })
  }
  if (changes.length === 0) {
    throw new Error('Codex 未创建可推送的本地提交')
  }
  if (!planCodeReviewEnabled(zentaoPlanStore.config)) {
    zentaoPlanStore.log(
      'info',
      '计划模式已关闭代码评审，跳过提交后评审',
    )
  } else {
    const reviewChanges =
      await collectPlanReviewChanges(changes)
    if (reviewChanges.length === 0) {
      zentaoPlanStore.log(
        'info',
        '本轮没有产生实际代码差异，已跳过提交后代码评审',
      )
    } else {
      try {
        queuePlanCommitReviews(run, bug, reviewChanges)
      } catch (error) {
        zentaoPlanStore.log(
          'warning',
          `提交后代码审核创建失败，继续交付：${
            error instanceof Error ? error.message : '未知错误'
          }`,
        )
      }
    }
  }
  for (const change of changes) {
    const { project, status } = change
    if (
      ['main', 'master', 'develop'].includes(
        status.branch.toLowerCase(),
      )
    ) {
      throw new Error(
        `项目「${project.name}」当前分支 ${status.branch} 是保护分支，已停止自动 push`,
      )
    }
    if (status.ahead < 1) {
      zentaoPlanStore.log(
        'success',
        `项目「${project.name}」的相关提交已在远端`,
      )
      continue
    }
    const pushed = await executeGitOperation({
      path: project.path,
      type: 'PUSH',
      branchName: status.branch,
      setUpstream: true,
    })
    if (!pushed.success) {
      throw new Error(
        pushed.message ||
          `项目「${project.name}」推送代码到远端失败`,
      )
    }
    zentaoPlanStore.log(
      'success',
      `项目「${project.name}」相关代码已提交并 push`,
    )
  }
  await finishPlanDelivery(run, bug)
}

async function collectPlanReviewChanges(
  changes: Array<{
    project: ZentaoPlanProject
    status: GitRepositoryStatus
    baseCommit: string
  }>,
) {
  const reviewChanges: Array<{
    project: ZentaoPlanProject
    status: GitRepositoryStatus
    baseCommit: string
    reviewContext: GitReviewContext
    changedFiles: string[]
  }> = []
  for (const change of changes) {
    try {
      const reviewContext = await getGitReviewContext({
        path: change.project.path,
        branch: change.status.branch,
        baseBranch: change.status.branch,
        fromCommit: change.baseCommit,
      })
      const changedFiles =
        planReviewFilesForCommit(reviewContext)
      if (changedFiles.length === 0) {
        zentaoPlanStore.log(
          'info',
          `项目「${change.project.name}」本次没有实际代码差异，已跳过代码评审`,
        )
        continue
      }
      reviewChanges.push({
        ...change,
        reviewContext,
        changedFiles,
      })
    } catch (error) {
      zentaoPlanStore.log(
        'warning',
        `项目「${change.project.name}」无法确认本次实际代码差异，已跳过代码评审：${
          error instanceof Error ? error.message : '未知错误'
        }`,
      )
    }
  }
  return reviewChanges
}

function queuePlanCommitReviews(
  run: ZentaoPlanRun,
  bug: ZentaoBug,
  changes: Array<{
    project: ZentaoPlanProject
    status: GitRepositoryStatus
    baseCommit: string
    reviewContext: GitReviewContext
    changedFiles: string[]
  }>,
) {
  const now = new Date().toISOString()
  const reviewDate = now.slice(0, 10)
  for (const {
    project,
    status,
    baseCommit,
    reviewContext,
    changedFiles,
  } of changes) {
    const record = codeReviewStore.create({
      workspaceId: workspaceStore.activeWorkspaceId,
      repositoryId: project.id,
      repositoryName: project.name,
      repositoryPath: project.path,
      branch: status.branch,
      branchLabel: status.branch,
      branchAuthor: '',
      branchAuthorEmail: '',
      reviewSince: reviewDate,
      reviewUntil: reviewDate,
      baseBranch: status.branch,
      baseCommit,
      headCommit: reviewContext.headCommit,
      fromCommit: baseCommit,
      commitCount: reviewContext.commitCount,
      fileCount: changedFiles.length,
      changedFiles,
      additions: reviewContext.additions,
      deletions: reviewContext.deletions,
      focus: [
        `禅道计划模式已提交 Bug #${bug.remoteId}：${bug.title}。`,
        '这是提交后的异步代码审核，只记录需要人工事后确认的问题，不阻断提交、push 或后续计划任务。',
        `请检查 ${baseCommit}..${reviewContext.headCommit} 的实际差异。`,
      ].join('\n'),
      origin: 'zentao-plan',
      zentaoBugId: bug.id,
      zentaoBugRemoteId: bug.remoteId,
      iteration: 1,
      previousReviewId: null,
    })
    codexStore.requestPrefill(
      workspaceStore.activeWorkspaceId,
      project.path,
      codeReviewPrompt(record),
      {
        codeReviewId: record.id,
        codeReviewMode: 'initial',
        codeReviewTitle: `计划模式代码审核：${project.name} · Bug #${bug.remoteId}`,
        displayPrompt: `代码审核：Bug #${bug.remoteId}`,
        sessionId: run.sessionId || undefined,
        autoSend: true,
      },
    )
    zentaoPlanStore.log(
      'info',
      `已为项目「${project.name}」生成提交后代码审核，审核结果不影响提交`,
    )
  }
}

async function finishPlanDelivery(
  run: ZentaoPlanRun,
  bug: ZentaoBug,
) {
  const buildId = zentaoPlanStore.config.buildId
  if (!buildId) {
    zentaoPlanStore.log(
      'info',
      `Bug #${bug.remoteId} 未关联目标构建，跳过自动关联`,
    )
    zentaoPlanStore.completeRun()
    return
  }
  try {
    setPlanRunStage(run, 'pushing-build')
    await zentaoStore.pushBuild(buildId, [bug.id])
    zentaoPlanStore.log(
      'success',
      `Bug #${bug.remoteId} 已关联目标构建，禅道已标记解决并指派创建者`,
    )
  } catch (error) {
    const reason =
      error instanceof Error ? error.message : '构建关联失败'
    zentaoPlanStore.log(
      'warning',
      `Bug #${bug.remoteId} 构建关联未完成：${reason}。计划继续，请手动在禅道关联目标构建。`,
    )
    notify(
      `构建关联未完成，计划继续：${presentZentaoPlanError(reason).summary}`,
    )
  }
  zentaoPlanStore.completeRun()
}

async function startPlanCommit(run: ZentaoPlanRun, bug: ZentaoBug) {
  if (!zentaoPlanStore.config.autoPush) {
    const projects = requirePlanProjects(run)
    zentaoPlanStore.log(
      'warning',
      `Bug #${bug.remoteId} 已通过测试，但计划模式未启用自动 push`,
    )
    await finishPlanDelivery(run, bug)
    return
  }
  const selectedProjects = requirePlanProjects(run)
  const discoveredProjects = new Map<string, ZentaoPlanProject>()
  const matchedRepositories = new Map<
    string,
    {
      project: ZentaoPlanProject
      matchedCommits: GitCommitInfo[]
      matchedFiles: string[]
    }
  >()
  const changeDirectories = new Map<string, ZentaoPlanProject>()
  for (const changedPath of run.relatedFiles) {
    for (const project of selectedProjects) {
      const directory = planChangedPathDirectory(
        project.path,
        changedPath,
      )
      if (
        !directory ||
        !isPathWithinProject(project.path, directory)
      ) {
        continue
      }
      changeDirectories.set(directory, project)
    }
  }
  for (const [directory, project] of changeDirectories) {
    try {
      const status = await inspectGitRepository(directory)
      if (!isPathWithinProject(project.path, status.rootPath)) continue
      discoveredProjects.set(status.rootPath, {
        id: status.rootPath,
        name: status.name,
        path: status.rootPath,
      })
    } catch {
      // Relative change paths can belong to another selected project.
    }
  }
  if (discoveredProjects.size === 0) {
    for (const project of selectedProjects) {
      const matches = await discoverGitRepositories(
        project.path,
        `${run.remoteId} ${run.title}`,
      )
      for (const match of matches) {
        if (match.matchedCommits.length === 0) continue
        const actualProject: ZentaoPlanProject = {
          id: match.status.rootPath,
          name: match.status.name,
          path: match.status.rootPath,
        }
        discoveredProjects.set(actualProject.id, actualProject)
        matchedRepositories.set(actualProject.id, {
          project: actualProject,
          matchedCommits: match.matchedCommits,
          matchedFiles: match.matchedFiles,
        })
      }
    }
  }
  const projects =
    discoveredProjects.size > 0
      ? [...discoveredProjects.values()]
      : selectedProjects
  const matchedFiles = [
    ...new Set(
      [...matchedRepositories.values()].flatMap(
        (match) => match.matchedFiles,
      ),
    ),
  ]
  const commitRun: ZentaoPlanRun = {
    ...run,
    projectIds: projects.map((project) => project.id),
    projects,
    relatedFiles: [
      ...new Set([...run.relatedFiles, ...matchedFiles]),
    ],
  }
  if (
    projects.some(
      (project, index) => project.id !== run.projects[index]?.id,
    ) ||
    projects.length !== run.projects.length
  ) {
    zentaoPlanStore.updateRun(commitRun)
    zentaoPlanStore.log(
      'info',
      `根据改动文件定位到实际 Git 仓库：${projects
        .map((project) => project.name)
        .join('、')}`,
    )
  }
  const commitBaseHashes: Record<string, string> = {}
  if (matchedRepositories.size > 0) {
    for (const [projectId, match] of matchedRepositories) {
      const oldestCommit = match.matchedCommits.at(-1)
      commitBaseHashes[projectId] =
        oldestCommit?.parents.trim().split(/\s+/)[0] ?? ''
      const latestCommit = match.matchedCommits[0]
      zentaoPlanStore.log(
        'success',
        `识别到 Bug #${run.remoteId} 的实际仓库「${match.project.name}」，提交 ${latestCommit.shortHash}：${latestCommit.subject}`,
      )
      if (match.matchedFiles.length > 0) {
        zentaoPlanStore.log(
          'info',
          `相关代码文件：${match.matchedFiles.slice(0, 20).join('、')}`,
        )
      }
    }
    const identifiedRun: ZentaoPlanRun = {
      ...commitRun,
      commitBaseHashes,
    }
    zentaoPlanStore.updateRun(identifiedRun)
    await pushPlanCommitWithoutBlocking(identifiedRun, bug)
    return
  }
  const projectStatuses: Array<{
    project: ZentaoPlanProject
    status: GitRepositoryStatus
  }> = []
  for (const project of projects) {
    const status = await inspectGitRepository(project.path)
    commitBaseHashes[project.id] = status.latestCommitHash
    projectStatuses.push({ project, status })
    if (!status.latestCommitHash) {
      zentaoPlanStore.log(
        'warning',
        `项目「${project.name}」没有 Git 提交历史，无法识别本次修复的首个提交`,
      )
    }
  }
  if (projectStatuses.every(({ status }) => !status.latestCommitHash)) {
    throw new Error(
      '所选 Codex 项目均没有 Git 提交历史，无法识别本次修复提交。请选择具体的代码仓库，不要选择包含多个仓库的父目录。',
    )
  }
  const result = zentaoTestStore.results.find(
    (item) => item.runId === run.testRunId,
  )
  startPlanCodexTask(
    {
      ...commitRun,
      commitBaseHashes,
    },
    'commit',
    zentaoPlanCommitPrompt(
      projects,
      bug,
      commitRun.relatedFiles,
      result?.proof ?? '测试已通过',
    ),
    `计划模式提交 Bug #${bug.remoteId}`,
    projects,
  )
}

async function advancePlanTest(run: ZentaoPlanRun) {
  const bug = planBug(run)
  if (!bug) throw new Error(`未找到 Bug #${run.remoteId}`)
  const result = zentaoTestStore.results.find(
    (item) => item.runId === run.testRunId,
  )
  if (!result) {
    const testing = planTask(run, 'test')
    if (testing && testing.task.id !== run.taskId) {
      zentaoPlanStore.updateRun({ ...run, taskId: testing.task.id })
    }
    if (
      testing &&
      (testing.task.status === 'failed' ||
        testing.task.status === 'interrupted')
    ) {
      throw new Error(
        testing.task.error || 'Codex 测试任务执行失败',
      )
    }
    return
  }

  if (result.status === 'passed') {
    setPlanRunStage(run, 'publishing-test')
    const published = await publishZentaoTestResultComment(
      result,
      { force: true },
    )
    zentaoTestStore.saveResult(published.result)
    zentaoStore.replaceBug(published.bug)
    if (!published.result.zentaoNoteAt) {
      throw new Error('测试结果尚未成功写入禅道')
    }
    let resolvedBug = published.bug
    if (
      resolvedBug.platformStatus !== 'verified_completed' &&
      resolvedBug.platformStatus !== 'verified_resolved'
    ) {
      if (!canMarkZentaoBugResolved(resolvedBug)) {
        throw new Error('测试通过，但尚未上传验证截图和说明')
      }
      resolvedBug = await zentaoStore.markBugResolved(bug.id)
    }
    zentaoPlanStore.log(
      'success',
      `Bug #${bug.remoteId} 验证通过并已在平台标记为完成`,
    )
    const testTask = planTask(run, 'test')
    let deliveredRun = run
    if (testTask) {
      deliveredRun = {
        ...run,
        relatedFiles: [
          ...new Set([
            ...run.relatedFiles,
            ...relatedFilesFromCodexTask(testTask.task),
          ]),
        ],
      }
      zentaoPlanStore.updateRun(deliveredRun)
    }
    await startPlanCommitWithoutBlocking(deliveredRun, resolvedBug)
    return
  }

  if (result.status === 'blocked') {
    if (bug.platformStatus === 'pending_verification') {
      try {
        await zentaoStore.recordBugVerification(
          bug.id,
          'blocked',
        )
      } catch (error) {
        zentaoPlanStore.log(
          'warning',
          `Bug #${bug.remoteId} 验证受阻，但状态更新失败：${
            error instanceof Error ? error.message : '未知错误'
          }`,
        )
      }
    }
    const reason =
      result.problemDescription.trim() ||
      result.proof.trim().slice(0, 500) ||
      '测试环境或前置条件不满足，需要人工处理'
    const skipReason = `验证受阻：${reason}`
    zentaoPlanStore.log(
      'warning',
      `Bug #${bug.remoteId} ${skipReason}，已跳过并继续处理下一个 Bug`,
    )
    zentaoPlanStore.skipBug(
      bug.id,
      bug.remoteId,
      skipReason,
      zentaoPlanBugProcessingSignature(bug),
    )
    notify(
      `Bug #${bug.remoteId} 验证受阻，已跳过并继续下一个 Bug：${reason}`,
    )
    zentaoPlanStore.clearRun()
    await startNextPlanBug()
    return
  }

  if (
    zentaoPlanRepairLimitReached(
      run.attempt,
      zentaoPlanStore.config.maxRepairAttempts,
    )
  ) {
    const reason = zentaoPlanRepairLimitReason(
      zentaoPlanStore.config.maxRepairAttempts,
    )
    await zentaoStore.markBugManualRequired(bug.id, reason)
    zentaoPlanStore.skipBug(
      bug.id,
      bug.remoteId,
      reason,
      zentaoPlanBugProcessingSignature(bug),
    )
    notify(`Bug #${bug.remoteId}：${reason}`)
    zentaoPlanStore.clearRun()
    return
  }
  await startPlanRepair(run, bug, result)
}

async function startPlanRepair(
  run: ZentaoPlanRun,
  bug: ZentaoBug,
  result: ZentaoTestResult,
) {
  const projects = requirePlanProjects(run)
  const primary = requirePrimaryPlanProject(projects)
  const sessionId = ensurePlanSession(run, primary)
  codexMounted.value = true
  zentaoPlanStore.updateRun({
    ...run,
    stage: 'waiting-repair',
    sessionId,
    taskId: 'pending',
    repairTaskId: '',
    error: '',
  })
  await zentaoStore.markBugFixing(bug.id)
  codexStore.requestPrefill(
    workspaceStore.activeWorkspaceId,
    primary.path,
    zentaoTestRepairPrompt(bug, result, projects),
    {
      autoSend: true,
      sessionId,
      planTask: planTaskContext(
        run,
        'repair',
        projects,
      ),
      codeReviewTitle: `计划模式修复测试失败：Bug #${bug.remoteId}`,
      displayPrompt: `Bug #${bug.remoteId}：${bug.title}`,
    },
  )
  zentaoPlanStore.log(
    'warning',
    `Bug #${bug.remoteId} 测试未通过，已创建第 ${run.attempt} 次自动修复任务`,
  )
}

async function advancePlanRepair(run: ZentaoPlanRun) {
  const bug = planBug(run)
  if (!bug) throw new Error(`未找到 Bug #${run.remoteId}`)
  const repair = planTask(run, 'repair')
  if (!repair) {
    if (
      run.taskId === 'pending' &&
      Date.now() - new Date(run.updatedAt).getTime() > 30_000
    ) {
      throw new Error('自动修复任务未能在 30 秒内创建')
    }
    return
  }
  if (repair.task.id !== run.taskId || repair.task.id !== run.repairTaskId) {
    zentaoPlanStore.updateRun({
      ...run,
      taskId: repair.task.id,
      repairTaskId: repair.task.id,
    })
  }
  if (
    repair.task.status === 'queued' ||
    repair.task.status === 'running'
  ) {
    return
  }
  if (
    repair.task.status === 'failed' ||
    repair.task.status === 'interrupted'
  ) {
    throw new Error(repair.task.error || '自动修复任务执行失败')
  }
  if (repair.task.status !== 'completed') return
  const resolution = extractZentaoResolution(
    repair.task.response,
    bug.remoteId,
    false,
  )
  if (!resolution?.solution.trim() || !resolution.reason.trim()) {
    if (!zentaoTestResultPassed(repair.task.response)) {
      throw new Error('自动修复任务没有返回解决方案和定位原因')
    }
    zentaoPlanStore.log(
      'warning',
      `Bug #${bug.remoteId} 的自动修复已报告测试通过，但未返回新的解决方案和定位原因；保留上次修复备注并继续复测`,
    )
  } else {
    await zentaoStore.completeBugFix(bug.id, {
      solution: resolution.solution.trim().slice(0, 4_000),
      reason: resolution.reason.trim().slice(0, 4_000),
    })
    await zentaoStore.publishBugSolution(bug.id)
    zentaoPlanStore.log(
      'success',
      `Bug #${bug.remoteId} 的修复备注已再次上传，等待验证`,
    )
  }
  const nextRun: ZentaoPlanRun = {
    ...run,
    attempt: run.attempt + 1,
    taskId: '',
    repairTaskId: '',
    relatedFiles: [
      ...new Set([
        ...run.relatedFiles,
        ...relatedFilesFromCodexTask(repair.task),
      ]),
    ],
  }
  zentaoPlanStore.updateRun(nextRun)
  await deployPlanTestEnvironment(nextRun, bug)
}

async function startNextPlanBug() {
  if (!zentaoPlanStore.config.enabled) return
  await reconcilePassedZentaoPlanBugs()
  let bug = nextZentaoPlanBug(
    zentaoStore.bugs,
    zentaoPlanStore.processedBugIds,
    zentaoPlanStore.processedBugSignatures,
  )
  if (!bug) {
    const lastPull = zentaoPlanStore.lastPullAt
    if (
      !lastPull ||
      Date.now() - new Date(lastPull).getTime() > 60_000
    ) {
      await zentaoStore.sync()
      zentaoPlanStore.setLastPullAt()
    }
    bug = nextZentaoPlanBug(
      zentaoStore.bugs,
      zentaoPlanStore.processedBugIds,
      zentaoPlanStore.processedBugSignatures,
    )
  }
  if (!bug) return
  const projects = requirePlanProjects()
  const deployments = planDeployments()
  if (
    !zentaoPlanStore.config.testEnvironmentId ||
    !planTestEnvironment()
  ) {
    throw new Error('请先在计划模式中选择测试环境')
  }
  const run = zentaoPlanStore.startRun({
    bugId: bug.id,
    remoteId: bug.remoteId,
    title: bug.title,
    projectIds: projects.map((project) => project.id),
    projects,
    deploymentIds: deployments.map(
      (deployment) => deployment.id,
    ),
    deployments: planDeploymentReferences(deployments),
    sessionId: '',
  })
  const resumeMode = zentaoPlanResumeMode(bug)
  if (resumeMode === 'fixing') {
    zentaoPlanStore.log(
      'info',
      `Bug #${bug.remoteId} 当前处于修复中，继续已有 Codex 会话完成修复`,
    )
    startPlanCodexTask(
      run,
      'solve',
      zentaoPlanSolvePrompt(
        bug,
        projects,
        'Bug 当前处于修复中。请先检查当前工作区已有的未完成修改和之前的会话上下文，继续完成修复、部署前验证和结构化结果输出，不要重新走确认 Bug 阶段。',
      ),
      `计划模式继续修复 Bug #${bug.remoteId}`,
      projects,
    )
    return
  }
  if (resumeMode === 'verification') {
    await resumeZentaoPlanVerification(run, bug)
    return
  }
  startPlanCodexTask(
    run,
    'verify',
    zentaoPlanVerificationPrompt(bug, projects),
    `计划模式验证 Bug #${bug.remoteId}`,
    projects,
  )
}

async function reconcilePassedZentaoPlanBugs() {
  const now = Date.now()
  const candidates = zentaoBugsReadyToAutoResolve(
    zentaoStore.bugs,
  ).filter(
    (bug) =>
      (zentaoPlanResolutionRetryAt.get(bug.id) ?? 0) <= now,
  )
  let resolvedCount = 0
  for (const bug of candidates) {
    try {
      const resolved = await zentaoStore.markBugResolved(bug.id)
      zentaoPlanResolutionRetryAt.delete(bug.id)
      resolvedCount += 1
      zentaoPlanStore.log(
        'success',
        `Bug #${resolved.remoteId} 已有通过验证与备注，已自动标记为平台完成`,
      )
    } catch (error) {
      zentaoPlanResolutionRetryAt.set(
        bug.id,
        now + 60_000,
      )
      zentaoPlanStore.log(
        'warning',
        `Bug #${bug.remoteId} 自动标记平台完成失败：${
          error instanceof Error ? error.message : '未知错误'
        }`,
      )
    }
  }
  if (resolvedCount > 0) {
    notify(`已将 ${resolvedCount} 个验证通过的 Bug 标记为平台完成`)
  }
}

async function advanceZentaoPlan() {
  if (!zentaoPlanStore.config.enabled || !workspaceStore.activeWorkspaceId) {
    return
  }
  if (
    zentaoStore.loading ||
    !zentaoStore.workspaceId
  ) {
    return
  }
  const persistedRun = zentaoPlanStore.run
  if (
    persistedRun &&
    persistedRun.stage !== 'completed' &&
    persistedRun.stage !== 'failed'
  ) {
    const currentBug = planBug(persistedRun)
    if (currentBug && isZentaoBugFinished(currentBug)) {
      zentaoPlanStore.log(
        'success',
        `Bug #${currentBug.remoteId} 已回归或已完成，旧计划已自动结束`,
      )
      zentaoPlanStore.completeRun()
      zentaoPlanStore.clearRun()
      return
    }
  }
  if (
    persistedRun?.stage === 'paused' &&
    persistedRun.resumeStage &&
    persistedRun.error.startsWith('未找到 Bug #') &&
    planBug(persistedRun)
  ) {
    const resumeStage = persistedRun.resumeStage
    zentaoPlanStore.updateRun({
      ...persistedRun,
      stage: resumeStage,
      resumeStage: null,
      error: '',
    })
    zentaoPlanStore.syncCurrentRecord({
      status: 'running',
      finishedAt: null,
    })
    zentaoPlanStore.log(
      'info',
      `Bug #${persistedRun.remoteId} 的禅道数据已加载，自动恢复 ${zentaoPlanStageLabels[resumeStage]} 阶段`,
    )
  }
  if (zentaoPlanAdvancing) {
    const staleAfter = zentaoPlanStore.run
      ? ZENTAO_PLAN_STALE_RUN_ADVANCE_MS
      : ZENTAO_PLAN_STALE_IDLE_ADVANCE_MS
    if (
      zentaoPlanAdvanceStartedAt > 0 &&
      Date.now() - zentaoPlanAdvanceStartedAt < staleAfter
    ) {
      return
    }
    zentaoPlanStore.log(
      'warning',
      '计划模式调度锁等待超时，已自动恢复调度',
    )
    zentaoPlanAdvancing = false
  }
  const run = zentaoPlanStore.run
  if (run?.stage === 'failed') return
  if (run?.stage === 'paused') {
    const failedTest = planTask(run, 'test')
    if (
      run.resumeStage === 'testing' &&
      run.error.startsWith('计划任务失败') &&
      failedTest &&
      (failedTest.task.status === 'failed' ||
        failedTest.task.status === 'interrupted') &&
      !autoRetriedPlanTestRuns.has(run.id)
    ) {
      autoRetriedPlanTestRuns.add(run.id)
      await retryFailedPlanTest(
        run,
        failedTest.task,
        failedTest.task.status === 'interrupted' ? '中断' : '失败',
      )
      return
    }
    return
  }
  zentaoPlanAdvancing = true
  zentaoPlanAdvanceStartedAt = Date.now()
  try {
    if (!run) {
      await startNextPlanBug()
      return
    }
    if (run.stage === 'completed') {
      zentaoPlanStore.clearRun()
      await startNextPlanBug()
      return
    }
    if (run.stage === 'verifying') {
      await advancePlanTask(run, 'verify')
      return
    }
    if (run.stage === 'confirming') {
      const bug = planBug(run)
      const projects = planProjects(run)
      const verify = planTask(run, 'verify')
      if (!bug || projects.length === 0 || !verify) {
        throw new Error('无法恢复确认 Bug 阶段')
      }
      const verificationEvidence =
        verify.task.response.trim().slice(-6_000)
      startPlanCodexTask(
        run,
        'solve',
        zentaoPlanSolvePrompt(
          bug,
          projects,
          verificationEvidence,
        ),
        `计划模式修复 Bug #${bug.remoteId}`,
        projects,
      )
      return
    }
    if (run.stage === 'solving') {
      await advancePlanTask(run, 'solve')
      return
    }
    if (run.stage === 'deploying') {
      const bug = planBug(run)
      if (!bug) throw new Error(`未找到 Bug #${run.remoteId}`)
      await deployPlanTestEnvironment(run, bug)
      return
    }
    if (run.stage === 'testing') {
      await advancePlanTest(run)
      return
    }
    if (run.stage === 'waiting-repair') {
      await advancePlanRepair(run)
      return
    }
    if (run.stage === 'committing') {
      await advancePlanTask(run, 'commit')
      return
    }
    if (run.stage === 'updating-resolution') {
      await advancePlanTask(run, 'solve')
      return
    }
    if (run.stage === 'starting-test') {
      const bug = planBug(run)
      if (!bug) throw new Error(`未找到 Bug #${run.remoteId}`)
      await deployPlanTestEnvironment(run, bug)
      return
    }
    if (run.stage === 'publishing-test') {
      await advancePlanTest(run)
      return
    }
    if (run.stage === 'pushing') {
      const bug = planBug(run)
      if (!bug) throw new Error(`未找到 Bug #${run.remoteId}`)
      await pushPlanCommitWithoutBlocking(run, bug)
      return
    }
    if (run.stage === 'pushing-build') {
      const bug = planBug(run)
      if (!bug) throw new Error(`未找到 Bug #${run.remoteId}`)
      await finishPlanDelivery(run, bug)
      return
    }
    if (run.stage === 'pulling') {
      zentaoPlanStore.clearRun()
      await startNextPlanBug()
    }
  } catch (error) {
    const rawError =
      error instanceof Error ? error.message : '计划模式执行失败'
    zentaoPlanStore.pause(rawError)
    notify(presentZentaoPlanError(rawError).summary)
  } finally {
    zentaoPlanAdvancing = false
    zentaoPlanAdvanceStartedAt = 0
  }
}

function solveGitConflicts(payload: {
  repository: {
    name: string
    path: string
    workspaceId: string
  }
  conflictFiles: string[]
}) {
  const { repository, conflictFiles } = payload
  if (conflictFiles.length === 0) return
  const fileList = conflictFiles
    .map((file) => `- ${file}`)
    .join('\n')
  const prompt = [
    `请解决 Git 仓库「${repository.name}」当前的合并冲突。`,
    '',
    `仓库路径：${repository.path}`,
    '冲突文件：',
    fileList,
    '',
    '要求：',
    '1. 查看冲突文件及相关的提交差异，定位双方改动意图。',
    '2. 保留双方正确逻辑，删除所有冲突标记，并检查是否还有语法或引用问题。',
    '3. 运行与改动相关的测试或构建验证。',
    '4. 不要自动提交，也不要执行 git merge --continue；完成后说明你的解决思路。',
  ].join('\n')
  codexStore.load(session.email)
  codexStore.createSession(
    repository.workspaceId,
    repository.path,
  )
  codexStore.requestPrefill(
    repository.workspaceId,
    repository.path,
    prompt,
    {
      displayPrompt: `解决合并冲突：${repository.name}`,
    },
  )
  selectView('codex')
}

function commitGitRepository(repository: GitRepository) {
  if (!workspaceStore.activeWorkspaceId) {
    notify('工作空间尚未初始化')
    return
  }
  const title = `提交代码 · ${repository.name}`
  const existingSession = codexStore.sessions
    .filter(
      (session) =>
        session.workspaceId === workspaceStore.activeWorkspaceId &&
        session.cwd === repository.path &&
        session.title === title,
    )
    .sort(
      (left, right) =>
        new Date(right.updatedAt).getTime() -
        new Date(left.updatedAt).getTime(),
    )[0]
  const session =
    existingSession ??
    codexStore.createSession(
      workspaceStore.activeWorkspaceId,
      repository.path,
      title,
    )
  codexMounted.value = true
  codexStore.requestPrefill(
    workspaceStore.activeWorkspaceId,
    repository.path,
    buildCodexQuickCommitPrompt(repository),
    {
      sessionId: session.id,
      autoSend: true,
      accessMode: 'full',
      displayPrompt: title,
    },
  )
  void gitRepositoryStore
    .refreshRepository(repository.id)
    .catch(() => undefined)
  selectView('codex')
}

function solveNoteWithCodex(note: StoredWorkNote) {
  const content = note.content.trim()
  if (!content) return

  const prompt = [
    '请分析并解决这条速记中记录的问题。',
    '',
    '执行要求：',
    '1. 先判断这条速记是否描述了明确的问题、故障、待办或决策。',
    '2. 如果存在需要修复的问题，请定位根因，完成必要的代码修改和验证。',
    '3. 如果内容只是信息记录，请整理结论、风险和后续行动，不要做无关改动。',
    '4. 最后说明分析结论、实际修改和验证结果。',
  ].join('\n')

  codexStore.load(session.email)
  codexStore.createSession(workspaceStore.activeWorkspaceId, '')
  codexStore.requestPrefill(
    workspaceStore.activeWorkspaceId,
    '',
    prompt,
    {
      displayPrompt:
        `解决速记：${note.title || '未命名速记'}`,
      noteId: note.id,
    },
  )
  selectView('codex')
}

function openCalendarNote(noteId: string) {
  noteLibraryStore.requestOpen(noteId)
  selectView('notes')
}

function historyEntryToResult(
  entry: SearchHistoryEntry,
): GlobalSearchResult | null {
  if (!(entry.kind in searchHistoryIcons)) return null
  const kind = entry.kind as GlobalSearchKind
  const targetView = viewIds.includes(entry.targetView as ViewId)
    ? (entry.targetView as ViewId)
    : 'overview'
  return {
    key: entry.id,
    kind,
    targetId: entry.targetId,
    targetView,
    group: entry.group,
    title: entry.title,
    subtitle: entry.subtitle,
    mailAccountId: entry.mailAccountId,
    mailFolderPath: entry.mailFolderPath,
    mailUid: entry.mailUid,
    icon:
      kind === 'view'
        ? viewSearchIcons[targetView]
        : searchHistoryIcons[kind],
  }
}

function persistSearchHistory(entries: SearchHistoryEntry[]) {
  searchHistoryEntries.value = entries.slice(0, 60)
  if (session.email) {
    saveSearchHistory(session.email, searchHistoryEntries.value)
  }
}

function recordSearchHistory(
  result: GlobalSearchResult,
  rawQuery: string,
) {
  const workspaceId = workspaceStore.activeWorkspaceId
  if (!workspaceId) return
  const query = rawQuery.trim() || result.title
  const createdAt = new Date().toISOString()
  const entry: SearchHistoryEntry = {
    id: window.crypto.randomUUID(),
    workspaceId,
    query,
    kind: result.kind,
    targetId: result.targetId,
    targetView: result.targetView,
    group: result.group,
    title: result.title,
    subtitle: result.subtitle,
    createdAt,
    mailAccountId: result.mailAccountId,
    mailFolderPath: result.mailFolderPath,
    mailUid: result.mailUid,
  }
  persistSearchHistory([
    entry,
    ...searchHistoryEntries.value.filter(
      (item) =>
        !(
          item.workspaceId === workspaceId &&
          item.kind === result.kind &&
          item.targetId === result.targetId &&
          item.query === query
        ),
    ),
  ])
}

function toggleSearchHistory() {
  searchHistoryOpen.value = !searchHistoryOpen.value
  profileMenuOpen.value = false
  notificationCenterOpen.value = false
  if (searchHistoryOpen.value) {
    searchQuery.value = ''
  }
}

function clearCurrentWorkspaceSearchHistory() {
  persistSearchHistory(
    searchHistoryEntries.value.filter(
      (entry) =>
        entry.workspaceId !== workspaceStore.activeWorkspaceId,
    ),
  )
}

function historyTimeLabel(value: string) {
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return ''
  const today = new Date()
  const start = new Date(today)
  start.setHours(0, 0, 0, 0)
  const dayDifference = Math.floor(
    (start.getTime() -
      new Date(
        date.getFullYear(),
        date.getMonth(),
        date.getDate(),
      ).getTime()) /
      86_400_000,
  )
  const time = new Intl.DateTimeFormat('zh-CN', {
    hour: '2-digit',
    minute: '2-digit',
  }).format(date)
  if (dayDifference === 0) return time
  if (dayDifference === 1) return `昨天 ${time}`
  return `${date.getMonth() + 1}/${date.getDate()} ${time}`
}

function openWorkFileContextMenu(
  event: MouseEvent,
  result: GlobalSearchResult,
) {
  if (result.kind !== 'file') return
  const width = 220
  const height = 112
  workFileContextMenu.value = {
    result,
    x: Math.min(event.clientX, window.innerWidth - width - 8),
    y: Math.min(event.clientY, window.innerHeight - height - 8),
  }
}

function closeWorkFileContextMenu() {
  workFileContextMenu.value = null
}

async function revealSearchFile(result: GlobalSearchResult) {
  closeWorkFileContextMenu()
  const error = await showWorkFileInFolder(
    result.targetId,
    activeWorkDirectoryRoots.value,
  )
  if (error) {
    notify(`无法在文件夹中打开：${error}`)
    return
  }
  recordSearchHistory(result, searchQuery.value.trim())
  notify('已在文件夹中显示文件')
}

async function copySearchFileAbsolutePath(
  result: GlobalSearchResult,
) {
  closeWorkFileContextMenu()
  const error = await copyAbsolutePath(result.targetId)
  if (error) {
    notify(`复制绝对路径失败：${error}`)
    return
  }
  recordSearchHistory(result, searchQuery.value.trim())
  notify('已复制绝对路径')
}

function queuePageSearch(
  result: GlobalSearchResult,
  requestedSearchText: string,
) {
  pageSearchRequest.value = {
    targetView: result.targetView,
    targetId: result.targetId,
    text: requestedSearchText.trim() || result.title.trim(),
    nonce: Date.now() + Math.random(),
  }
}

function clearPageSearchRequest(nonce: number) {
  if (pageSearchRequest.value?.nonce === nonce) {
    pageSearchRequest.value = null
  }
}

function clearMailOpenRequest(nonce: number) {
  if (mailOpenRequest.value?.nonce === nonce) {
    mailOpenRequest.value = null
  }
}

async function performSearchResult(
  result: GlobalSearchResult,
  requestedSearchText = searchQuery.value.trim(),
) {
  if (result.kind === 'file') {
    const error = await openWorkFile(
      result.targetId,
      activeWorkDirectoryRoots.value,
    )
    if (error) {
      notify(`无法打开文件：${error}`)
      return false
    }
  } else if (result.kind === 'website') {
    const website = shortcutStore.websites.find(
      (item) => item.id === result.targetId,
    )
    if (!website) {
      notify('网址已不存在，请重新搜索')
      return false
    }
    if (supportsEmbeddedBrowser) {
      if (embeddedBrowserRequest.value) {
        await nextTick()
        if (embeddedBrowserRef.value) {
          try {
            await embeddedBrowserRef.value.openUrlInNewTab(website.url)
          } catch {
            return false
          }
        } else {
          embeddedBrowserRequest.value = {
            requestId: `search-${website.id}-${Date.now()}`,
            url: website.url,
            title: website.name,
          }
        }
      } else {
        embeddedBrowserRequest.value = {
          requestId: `search-${website.id}-${Date.now()}`,
          url: website.url,
          title: website.name,
        }
      }
    } else {
      const error = await openWebsiteUrl(website.url)
      if (error) {
        notify(`无法打开网址：${error}`)
        return false
      }
    }
    shortcutStore.recordWebsiteClick(website.id)
  } else if (result.kind === 'note') {
    if (
      !noteLibraryStore.notes.some(
        (note) => note.id === result.targetId,
      )
    ) {
      notify('速记已不存在，请重新搜索')
      return false
    }
    queuePageSearch(result, requestedSearchText)
    noteLibraryStore.requestOpen(result.targetId)
    selectView('notes')
  } else if (result.kind === 'codexSession') {
    if (
      !codexStore.sessions.some(
        (sessionItem) => sessionItem.id === result.targetId,
      )
    ) {
      notify('Codex 会话已不存在，请重新搜索')
      return false
    }
    queuePageSearch(result, requestedSearchText)
    codexStore.selectSession(result.targetId)
    selectView('codex')
  } else if (result.kind === 'bug') {
    const bug = zentaoStore.bugs.find(
      (item) => String(item.id) === result.targetId,
    )
    if (!bug) {
      notify('Bug 已不存在或尚未同步')
      return false
    }
    const localQuery = requestedSearchText.replace(/^#/, '')
    zentaoBugOpenRequest.value = {
      bugId: bug.id,
      remoteId: bug.remoteId,
      nonce: Date.now() + Math.random(),
      searchText: localQuery || bug.remoteId,
      filter: zentaoBugStatusMeta(bug).filter,
      openDetails: false,
    }
    selectView('zentaoBugs')
  } else if (result.kind === 'mail') {
    if (
      !result.mailAccountId ||
      !result.mailFolderPath ||
      !result.mailUid
    ) {
      notify('邮件搜索结果信息不完整，请重新搜索')
      return false
    }
    mailOpenRequest.value = {
      accountId: result.mailAccountId,
      folderPath: result.mailFolderPath,
      uid: result.mailUid,
      title: result.title,
      nonce: Date.now() + Math.random(),
    }
    selectView('mail')
  } else if (result.kind === 'codeReview') {
    codeReviewSelectionId.value = result.targetId
    selectView(result.targetView)
  } else {
    if (
      result.kind === 'application' ||
      result.kind === 'task' ||
      result.kind === 'workbenchNote' ||
      result.kind === 'workDirectory' ||
      result.kind === 'git' ||
      result.kind === 'database' ||
      result.kind === 'deployment' ||
      result.kind === 'testEnvironment' ||
      result.kind === 'server'
    ) {
      queuePageSearch(result, requestedSearchText)
    }
    selectView(result.targetView)
  }
  return true
}

async function handleSearchSelection(result: GlobalSearchResult) {
  closeWorkFileContextMenu()
  const query = searchQuery.value.trim()
  const completed = await performSearchResult(result, query)
  if (completed) {
    recordSearchHistory(result, query)
  }
  searchQuery.value = ''
}

async function openSearchHistoryEntry(entry: SearchHistoryEntry) {
  searchHistoryOpen.value = false
  closeWorkFileContextMenu()
  const result = historyEntryToResult(entry)
  if (!result) {
    notify('这条历史记录已无法打开')
    return
  }
  const completed = await performSearchResult(result, entry.query)
  if (!completed) return
  persistSearchHistory([
    { ...entry, createdAt: new Date().toISOString() },
    ...searchHistoryEntries.value.filter(
      (item) => item.id !== entry.id,
    ),
  ])
}

function focusGlobalSearch() {
  const input = searchInput.value
  if (!input) return
  input.focus()
  input.select()
}

function handleGlobalShortcut(event: KeyboardEvent) {
  if (event.key === 'Shift') {
    if (event.type === 'keydown' && !event.repeat) {
      const now = Date.now()
      if (
        doubleShiftSearchEnabled.value &&
        lastShiftPressAt > 0 &&
        now - lastShiftPressAt <= 360
      ) {
        event.preventDefault()
        lastShiftPressAt = 0
        focusGlobalSearch()
      } else {
        lastShiftPressAt = now
      }
    }
    return
  }
  if (event.type !== 'keydown') return
  lastShiftPressAt = 0

  if (
    matchesGlobalSearchShortcut(event, globalSearchShortcut.value)
  ) {
    event.preventDefault()
    focusGlobalSearch()
    return
  }

  if (
    (event.metaKey || event.ctrlKey) &&
    event.shiftKey &&
    event.key.toLowerCase() === 'n'
  ) {
    event.preventDefault()
    selectView('notes')
    notesQuickCapturePending.value = true
    void nextTick(() => {
      if (!notesWorkspace.value) return
      notesQuickCapturePending.value = false
      notesWorkspace.value.startComposer()
    })
    return
  }

  if (event.key === 'Escape') {
    closeWorkFileContextMenu()
    searchQuery.value = ''
    mobileNavOpen.value = false
    profileMenuOpen.value = false
    notificationCenterOpen.value = false
    searchHistoryOpen.value = false
  }
}

function handleDocumentPointerDown(event: PointerEvent) {
  if (!(event.target instanceof Element)) return
  if (
    workFileContextMenu.value &&
    !event.target.closest('.work-file-context-menu')
  ) {
    closeWorkFileContextMenu()
  }
  if (
    profileMenuOpen.value &&
    !event.target.closest('.profile-area')
  ) {
    profileMenuOpen.value = false
  }
  if (
    notificationCenterOpen.value &&
    !event.target.closest('.notification-area')
  ) {
    notificationCenterOpen.value = false
  }
  if (
    searchHistoryOpen.value &&
    !event.target.closest('.search-history-area')
  ) {
    searchHistoryOpen.value = false
  }
}

async function handleSignOut() {
  try {
    await session.logout()
  } finally {
    await router.push({ name: 'login' })
  }
}

async function handleSwitchAccount() {
  profileMenuOpen.value = false
  await handleSignOut()
}

async function refreshSystemServices() {
  const sequence = ++systemServicesSequence
  systemServicesLoading.value = true
  systemServicesError.value = ''
  try {
    const result = await getSystemServices()
    if (sequence !== systemServicesSequence) return
    systemServices.value = result.services
    systemServicesCheckedAt.value = result.checkedAt
  } catch (error) {
    if (sequence !== systemServicesSequence) return
    systemServicesError.value =
      error instanceof Error
        ? error.message
        : '无法读取本地服务状态'
  } finally {
    if (sequence === systemServicesSequence) {
      systemServicesLoading.value = false
    }
  }
}

async function refreshCodexStatus() {
  codexStatus.value = 'checking'
  codexDetail.value = '正在检测本地 Codex CLI'
  try {
    const status = await getCodexStatus()
    codexStatus.value = status.available ? 'ready' : 'missing'
    codexDetail.value = status.available
      ? status.executable
      : '未找到可用的 Codex CLI'
    dshStatus.value = status.dshAvailable ? 'ready' : 'missing'
    dshDetail.value = status.dshAvailable
      ? `DSH · ${status.dshResolvedExecutable ?? ''}`.trim()
      : '未找到 dsh 可执行文件，可在“AI 助手”设置中填写路径'
  } catch {
    codexStatus.value = 'offline'
    codexDetail.value = `${PRODUCT_NAME}后端服务未启动`
  }
}

async function refreshCcSwitchStatus() {
  ccSwitchStatus.value = 'checking'
  ccSwitchDetail.value = '正在检测本地 CC Switch'
  if (window.workCoveDesktop?.ccSwitchStatus) {
    try {
      const status = await window.workCoveDesktop.ccSwitchStatus()
      ccSwitchStatus.value = status.available ? 'ready' : 'missing'
      if (!status.available) {
        ccSwitchDetail.value = '未检测到 CC Switch 或本地数据'
        return
      }
      ccSwitchDetail.value = status.dataPath
        ? `${status.appPath ? 'CC Switch · ' : ''}${status.dataPath.replace(/^.*\.cc-switch$/, '~/.cc-switch')}`
        : status.appPath ?? 'CC Switch 已安装'
      return
    } catch {
      // Fall through to the local backend bridge.
    }
  }

  try {
    const start = new Date()
    start.setHours(0, 0, 0, 0)
    const usage = await getCcSwitchUsage(
      Math.floor(start.getTime() / 1000),
    )
    ccSwitchStatus.value = usage.available ? 'ready' : 'missing'
    ccSwitchDetail.value = usage.available
      ? 'CC Switch · 本机数据库桥接'
      : usage.reason || '未检测到 CC Switch 本地数据'
  } catch {
    ccSwitchStatus.value = 'unavailable'
    ccSwitchDetail.value = 'CC Switch 本机桥接不可用'
  }
}

async function refreshSogouStatus() {
  await activityStore.refreshSogouStats()
}

watch(
  () => session.email,
  (email) => {
    workspaceStore.load(email)
    shortcutStore.load(email)
    workDirectoryStore.load(email)
    gitRepositoryStore.load(email)
    deploymentStore.load(email)
    noteLibraryStore.load(email)
    codexStore.load(email)
    codeReviewStore.load(email)
    wellnessStore.load(email)
    screensaverStore.load(email)
    zentaoPlanStore.load(email, workspaceStore.activeWorkspaceId)
    searchHistoryEntries.value = email ? loadSearchHistory(email) : []
    if (!email) testEnvironmentStore.clear()
    restoreUserWorkbench(email)
    const workspaceId = workspaceStore.activeWorkspaceId
    if (workspaceId) {
      void databaseStore.load(workspaceId).catch(() => {})
      void managedServerStore.load().catch(() => {})
      void zentaoStore.load(email, workspaceId).catch(() => {})
      void testEnvironmentStore
        .load(workspaceId)
        .catch(() => {})
    }
    notifications.value = []
    mailNotifications.value =
      email && workspaceId
        ? loadMailNotifications(email, workspaceId)
        : []
    unreadCalendarNotificationCount.value = 0
    notificationGeneration += 1
    mailNotificationGeneration += 1
    notificationRequestInFlight = false
    mailNotificationCheckInFlight = false
    notificationsLoading.value = false
    notificationCenterOpen.value = false
    searchHistoryOpen.value = false
    if (email) {
      void refreshUnreadNotifications()
      void refreshMailNotifications()
    }
  },
  { immediate: true },
)

watch(
  () => workspaceStore.activeWorkspaceId,
  (workspaceId) => {
    if (!workspaceId) {
      databaseStore.clear()
      testEnvironmentStore.clear()
      mailNotifications.value = []
      notifications.value = []
      unreadCalendarNotificationCount.value = 0
      mailNotificationGeneration += 1
      mailNotificationCheckInFlight = false
      return
    }
    void databaseStore.load(workspaceId).catch(() => {})
    void managedServerStore.load().catch(() => {})
    void zentaoStore.load(session.email, workspaceId).catch(() => {})
    void testEnvironmentStore.load(workspaceId).catch(() => {})
    zentaoPlanStore.load(session.email, workspaceId)
    notifications.value = []
    mailNotifications.value = session.email
      ? loadMailNotifications(session.email, workspaceId)
      : []
    unreadCalendarNotificationCount.value = 0
    notificationGeneration += 1
    mailNotificationGeneration += 1
    notificationRequestInFlight = false
    mailNotificationCheckInFlight = false
    notificationsLoading.value = false
    notificationCenterOpen.value = false
    if (session.email) {
      void refreshUnreadNotifications()
      void refreshMailNotifications()
    }
  },
)

watch(notesWorkspace, (component) => {
  if (!component || !notesQuickCapturePending.value) return
  notesQuickCapturePending.value = false
  component.startComposer()
})

watch(
  [tasks, notes, projects],
  persistUserWorkbench,
  { deep: true },
)

watch(
  [
    launchOnLogin,
    compactSidebar,
    navigationMode,
    vaultUnlockMinutes,
    globalSearchShortcut,
    doubleShiftSearchEnabled,
    codexDisplayName,
    codexIconDataUrl,
  ],
  persistUserWorkbenchSettings,
)

watch(navigationMode, normalizeAccordionNavigation)

watch(
  () => zentaoPlanStore.config.enabled,
  (enabled) => {
    if (enabled) {
      codexMounted.value = true
      void advanceZentaoPlan()
    }
  },
  { immediate: true },
)

watch(activeView, (view) => {
  void nextTick(() => {
    contentScroll.value?.scrollTo({ top: 0 })
  })
  if (view !== 'settings') return
  void refreshSystemServices()
  void refreshCodexStatus()
  void refreshCcSwitchStatus()
  void refreshSogouStatus()
})

watch(
  () => route.query.view,
  (value) => {
    const next =
      typeof value === 'string' &&
      viewIds.includes(value as ViewId)
        ? (value as ViewId)
        : 'overview'
    if (next === activeView.value) return
    if (next === 'codex') codexMounted.value = true
    if (next === 'servers') serverManagementMounted.value = true
    activeView.value = next
    syncNavigationMenus(next)
    mobileNavOpen.value = false
    profileMenuOpen.value = false
    notificationCenterOpen.value = false
    searchHistoryOpen.value = false
  },
)

watch(
  [
    searchQuery,
    activeWorkDirectoryRoots,
    () => workspaceStore.activeWorkspaceId,
  ],
  () => {
    scheduleWorkFileSearch()
    scheduleMailSearch()
  },
)

async function openEmbeddedBrowserInNewTab(
  url: string,
  title = '内置浏览器',
) {
  if (!supportsEmbeddedBrowser) {
    notify('内置浏览器仅支持桌面客户端')
    return
  }
  if (embeddedBrowserRequest.value) {
    await nextTick()
    if (embeddedBrowserRef.value) {
      await embeddedBrowserRef.value.openUrlInNewTab(url)
      return
    }
  }
  embeddedBrowserRequest.value = {
    requestId: `browser-${Date.now()}-${Math.random()}`,
    url,
    title,
  }
}

async function openStandaloneEmbeddedBrowser() {
  if (!supportsEmbeddedBrowser) {
    notify('内置浏览器仅支持桌面客户端')
    return
  }
  if (embeddedBrowserRequest.value) {
    await nextTick()
    if (embeddedBrowserRef.value) {
      await embeddedBrowserRef.value.restoreBrowser()
      return
    }
  }
  embeddedBrowserRequest.value = {
    requestId: `manual-${Date.now()}`,
    url: 'about:blank',
    title: '内置浏览器',
  }
}

function handleOpenEmbeddedBrowser(payload: {
  url: string
  title?: string
}) {
  const url = payload.url?.trim()
  if (!url) return
  void openEmbeddedBrowserInNewTab(
    url,
    payload.title?.trim() || '内置浏览器',
  ).catch((error) => {
    notify(
      error instanceof Error
        ? error.message
        : '无法在内置浏览器中打开链接',
    )
  })
}

async function openCodexLink(url: string) {
  if (supportsEmbeddedBrowser) {
    try {
      await openEmbeddedBrowserInNewTab(url, 'Codex 链接')
    } catch (error) {
      notify(
        error instanceof Error
          ? error.message
          : '无法在内置浏览器中打开链接',
      )
    }
    return
  }
  const error = await openWebsiteUrl(url)
  if (error) notify(`无法打开网址：${error}`)
}

function automationBrowserBounds() {
  const surface = automationBrowserSurface.value
  if (!surface) return null
  const rect = surface.getBoundingClientRect()
  if (rect.width < 1 || rect.height < 1) return null
  return {
    x: Math.round(rect.left),
    y: Math.round(rect.top),
    width: Math.round(rect.width),
    height: Math.round(rect.height),
  }
}

function scheduleAutomationBrowserBounds() {
  if (!automationCredentialRequest.value) return
  if (automationBrowserSyncFrame) {
    window.cancelAnimationFrame(automationBrowserSyncFrame)
  }
  automationBrowserSyncFrame = window.requestAnimationFrame(() => {
    automationBrowserSyncFrame = 0
    const bounds = automationBrowserBounds()
    if (!bounds) return
    window.workCoveDesktop?.setAutomationBrowserBounds(bounds)
  })
}

async function showAutomationBrowserSurface() {
  await nextTick()
  const surface = automationBrowserSurface.value
  if (!surface) return
  automationBrowserResizeObserver?.disconnect()
  automationBrowserResizeObserver = new ResizeObserver(
    scheduleAutomationBrowserBounds,
  )
  automationBrowserResizeObserver.observe(surface)
  const bounds = automationBrowserBounds()
  if (!bounds) return
  await window.workCoveDesktop?.showAutomationBrowser(bounds)
}

async function hideAutomationBrowserSurface() {
  automationBrowserResizeObserver?.disconnect()
  automationBrowserResizeObserver = null
  if (automationBrowserSyncFrame) {
    window.cancelAnimationFrame(automationBrowserSyncFrame)
    automationBrowserSyncFrame = 0
  }
  await window.workCoveDesktop?.hideAutomationBrowser()
}

async function handleAutomationVaultOverlay(open: boolean) {
  automationCredentialVaultOverlayOpen.value = open
  if (open) {
    await hideAutomationBrowserSurface()
    return
  }
  if (automationCredentialRequest.value) {
    await showAutomationBrowserSurface()
  }
}

async function completeAutomationCredentialFillForRequest(
  requestId: string,
  payload: {
    result?: EmbeddedBrowserCredentialFillResult
    cancelled?: boolean
    error?: string
    message?: string
  },
) {
  if (!requestId) return
  await window.workCoveDesktop?.completeEmbeddedBrowserCredentialFill({
    requestId,
    ...payload,
  })
}

async function completeAutomationCredentialFill(payload: {
  result?: EmbeddedBrowserCredentialFillResult
  cancelled?: boolean
  error?: string
  message?: string
}) {
  const request = automationCredentialRequest.value
  if (!request?.requestId) return
  await completeAutomationCredentialFillForRequest(
    request.requestId,
    payload,
  )
}

async function tryFillAutomationCredentialInBackground(
  request: EmbeddedBrowserCredentialFillRequest,
) {
  const workspaceId = workspaceStore.activeWorkspaceId
  const desktop = window.workCoveDesktop
  if (!workspaceId || !desktop) return false

  try {
    const status = await getVaultStatus()
    if (!status.unlocked) return false
    const entries = await listVaultEntries(workspaceId)
    const entry = autoSelectVaultCredential(entries, {
      url: request.url,
      credentialName: request.credentialName,
    })
    if (!entry) return false
    const secret = await getVaultSecret(entry.id, workspaceId)
    const result = await desktop.fillEmbeddedBrowserCredentials({
      origin: request.origin,
      username: entry.username,
      password: secret.password,
      target: 'automation',
      submit: true,
    })
    await desktop.hideAutomationBrowser()
    await completeAutomationCredentialFillForRequest(
      request.requestId,
      { result },
    )
    notify(`已自动使用密码库「${entry.name}」完成登录`)
    return true
  } catch {
    return false
  }
}

async function handleAutomationCredentialFillRequest(
  request: EmbeddedBrowserCredentialFillRequest,
) {
  if (!request?.requestId || !request.origin) {
    return
  }
  if (automationCredentialRequest.value) {
    await completeAutomationCredentialFill({
      cancelled: true,
      message: '新的 MCP 后台登录请求已替代旧请求',
    })
  }
  if (await tryFillAutomationCredentialInBackground(request)) {
    return
  }
  automationCredentialEntryId.value = null
  automationCredentialVaultBusy.value = false
  automationCredentialFillBusy.value = false
  automationCredentialVaultOverlayOpen.value = false
  automationCredentialError.value = ''
  automationCredentialRequest.value = request
  notify('Codex 正在请求从密码库填充网站登录信息')
  await showAutomationBrowserSurface()
}

async function closeAutomationCredentialPicker() {
  if (automationCredentialBusy.value) return
  await hideAutomationBrowserSurface()
  await completeAutomationCredentialFill({
    cancelled: true,
    message: '用户取消了密码库填充',
  })
  automationCredentialRequest.value = null
  automationCredentialEntryId.value = null
  automationCredentialError.value = ''
}

async function continueAutomationCredentialLogin() {
  const request = automationCredentialRequest.value
  if (!request || automationCredentialBusy.value) return
  await hideAutomationBrowserSurface()
  await completeAutomationCredentialFill({
    result: {
      filledUsername: true,
      filledPassword: true,
      submitted: true,
      loginAdvanced: true,
      loginError: '',
      url: request.url,
      active: true,
      title: request.title,
      loading: false,
      canGoBack: false,
      canGoForward: false,
      fullscreen: false,
      error: '',
    },
  })
  automationCredentialRequest.value = null
  automationCredentialEntryId.value = null
  automationCredentialError.value = ''
  notify('已确认页面登录完成，Codex 将继续执行验证')
}

async function fillAutomationCredential(
  selection: { entry: VaultEntry; password: string } | null,
) {
  const request = automationCredentialRequest.value
  const desktop = window.workCoveDesktop
  if (!request || !desktop) {
    return
  }
  if (!selection) {
    automationCredentialEntryId.value = null
    automationCredentialError.value = ''
    return
  }
  if (automationCredentialFillBusy.value) return
  automationCredentialEntryId.value = selection.entry.id
  automationCredentialFillBusy.value = true
  automationCredentialError.value = ''
  try {
    const result = await desktop.fillEmbeddedBrowserCredentials({
      origin: request.origin,
      username: selection.entry.username,
      password: selection.password,
      target: 'automation',
      submit: true,
    })
    if (result.loginAdvanced === false) {
      automationCredentialError.value =
        result.loginError ||
        '登录信息已填充，但页面仍停留在登录页。请检查账号、验证码或登录接口后重试。'
      automationCredentialEntryId.value = null
      return
    }
    await hideAutomationBrowserSurface()
    await completeAutomationCredentialFill({ result })
    automationCredentialRequest.value = null
    automationCredentialEntryId.value = null
    notify(
      result.filledUsername
        ? '已从密码库填充 MCP 后台登录信息'
        : '已填充密码，但页面未识别到用户名输入框',
    )
  } catch (error) {
    automationCredentialError.value =
      error instanceof Error
        ? error.message
        : '无法填充 MCP 后台登录信息'
  } finally {
    automationCredentialFillBusy.value = false
  }
}

function handleEmbeddedBrowserAutomationOpen(
  request: EmbeddedBrowserAutomationOpenRequest,
) {
  if (
    !request ||
    typeof request.url !== 'string' ||
    !request.url.trim()
  ) {
    return
  }
  if (embeddedBrowserRequest.value && embeddedBrowserRef.value) {
    void embeddedBrowserRef.value
      .openUrlInNewTab(request.url)
      .catch(() => undefined)
    return
  }
  embeddedBrowserRequest.value = {
    requestId: request.requestId || String(Date.now()),
    url: request.url,
    title: request.title || 'Codex 内置浏览器',
  }
}

async function restoreEmbeddedBrowserAfterReload() {
  const desktop = window.workCoveDesktop
  if (
    !desktop?.getEmbeddedBrowserState ||
    embeddedBrowserRequest.value
  ) {
    return
  }
  try {
    const state = await desktop.getEmbeddedBrowserState()
    if (
      !state.active ||
      !Array.isArray(state.tabs) ||
      state.tabs.length === 0 ||
      embeddedBrowserRequest.value
    ) {
      return
    }
    const activeTab =
      state.tabs.find((tab) => tab.id === state.activeTabId) ??
      state.tabs[0]
    embeddedBrowserRequest.value = {
      requestId: `restore-${activeTab.id || Date.now()}`,
      url: activeTab.url || state.url || 'about:blank',
      title:
        activeTab.title ||
        state.title ||
        '内置浏览器',
    }
  } catch {
    // Renderer reload should not surface a transient bridge error.
  }
}

onMounted(() => {
  syncNavigationMenus(activeView.value)
  window.addEventListener('keydown', handleGlobalShortcut)
  window.addEventListener('resize', scheduleAutomationBrowserBounds)
  window.addEventListener(
    'scroll',
    scheduleAutomationBrowserBounds,
    true,
  )
  window.addEventListener('workcove:storage-error', handleStorageError)
  document.addEventListener('pointerdown', handleDocumentPointerDown)
  document.addEventListener(
    'visibilitychange',
    handleVisibilityChange,
  )
  window.workCoveDesktop?.onEmbeddedBrowserAutomationOpen(
    handleEmbeddedBrowserAutomationOpen,
  )
  window.workCoveDesktop?.onAutomationBrowserCredentialFillRequest(
    handleAutomationCredentialFillRequest,
  )
  void restoreEmbeddedBrowserAfterReload()
  void refreshSystemServices()
  void refreshCodexStatus()
  void refreshCcSwitchStatus()
  void refreshSogouStatus()
  void refreshUnreadNotifications()
  void refreshMailNotifications()
  syncWellnessClock()
  dayClockTimer = window.setInterval(
    () => syncWellnessClock(),
    30_000,
  )
  titlebarClockTimer = window.setInterval(() => {
    now.value = new Date()
  }, 1000)
  notificationPollTimer = window.setInterval(() => {
    if (document.visibilityState === 'visible') {
      void refreshUnreadNotifications()
    }
  }, 45_000)
  mailNotificationPollTimer = window.setInterval(() => {
    if (document.visibilityState === 'visible') {
      void refreshMailNotifications()
    }
  }, MAIL_NOTIFICATION_POLL_MS)
  systemServicesTimer = window.setInterval(() => {
    if (
      activeView.value === 'settings' &&
      document.visibilityState === 'visible'
    ) {
      void refreshSystemServices()
    }
  }, 30_000)
  zentaoPlanTimer = window.setInterval(() => {
    if (document.visibilityState === 'visible') {
      void advanceZentaoPlan()
    }
  }, ZENTAO_PLAN_TICK_MS)
  void advanceZentaoPlan()
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', handleGlobalShortcut)
  window.removeEventListener('resize', scheduleAutomationBrowserBounds)
  window.removeEventListener(
    'scroll',
    scheduleAutomationBrowserBounds,
    true,
  )
  window.removeEventListener(
    'workcove:storage-error',
    handleStorageError,
  )
  document.removeEventListener('pointerdown', handleDocumentPointerDown)
  document.removeEventListener(
    'visibilitychange',
    handleVisibilityChange,
  )
  window.workCoveDesktop?.offEmbeddedBrowserAutomationOpen()
  window.workCoveDesktop?.offAutomationBrowserCredentialFillRequest()
  void hideAutomationBrowserSurface()
  if (automationCredentialRequest.value) {
    void completeAutomationCredentialFill({
      cancelled: true,
      message: '工作台已关闭，密码库填充已取消',
    })
  }
  if (toastTimer) window.clearTimeout(toastTimer)
  if (notificationPollTimer) {
    window.clearInterval(notificationPollTimer)
  }
  if (mailNotificationPollTimer) {
    window.clearInterval(mailNotificationPollTimer)
  }
  if (systemServicesTimer) {
    window.clearInterval(systemServicesTimer)
  }
  if (dayClockTimer) {
    window.clearInterval(dayClockTimer)
  }
  if (titlebarClockTimer) {
    window.clearInterval(titlebarClockTimer)
  }
  if (zentaoPlanTimer) {
    window.clearInterval(zentaoPlanTimer)
  }
  if (workFileSearchTimer !== null) {
    window.clearTimeout(workFileSearchTimer)
  }
  workFileSearchSequence += 1
  if (mailSearchTimer !== null) {
    window.clearTimeout(mailSearchTimer)
  }
  mailSearchSequence += 1
})
</script>

<template>
  <main class="desktop-stage">
    <section class="workbench-window">
      <AppTitlebar :title="currentView.label">
        <template #actions>
          <time
            class="titlebar-clock"
            :datetime="now.toISOString()"
            :title="titlebarDateTime"
          >
            <strong>{{ titlebarTimeLabel }}</strong>
            <small>{{ titlebarDateLabel }}</small>
          </time>
          <button
            class="mobile-menu-trigger"
            type="button"
            aria-label="打开导航"
            @click="mobileNavOpen = !mobileNavOpen"
          >
            <Menu :size="16" />
          </button>
        </template>
      </AppTitlebar>

      <div class="workspace">
        <button
          v-if="mobileNavOpen"
          class="sidebar-scrim"
          type="button"
          aria-label="关闭导航"
          @click="mobileNavOpen = false"
        />

        <aside
          class="workbench-sidebar"
          :class="{
            'workbench-sidebar--open': mobileNavOpen,
            'workbench-sidebar--collapsed': sidebarCollapsed,
            'workbench-sidebar--compact': compactSidebar,
          }"
        >
          <div class="sidebar-brand">
            <BrandMark :size="32" />
            <div class="sidebar-brand__copy">
              <span>{{ PRODUCT_NAME }}</span>
              <small>{{ PRODUCT_TAGLINE }}</small>
            </div>
          </div>

          <nav class="sidebar-navigation" aria-label="主导航">
            <button
              v-for="item in navigationPrimary"
              :key="item.id"
              class="nav-item"
              :class="{ 'nav-item--active': activeView === item.id }"
              type="button"
              :aria-current="activeView === item.id ? 'page' : undefined"
              @click="selectView(item.id)"
            >
              <component
                :is="item.icon"
                :size="17"
                :stroke-width="1.85"
              />
              <span>{{ item.label }}</span>
            </button>

            <button
              class="nav-item nav-item--group nav-item--group-start"
              :class="{
                'nav-item--group-active':
                  activeView === 'tasks' ||
                  activeView === 'codex' ||
                  activeView === 'notes' ||
                  activeView === 'calendar' ||
                  activeView === 'mail',
              }"
              type="button"
              :aria-expanded="dailyMenuOpen"
              aria-controls="daily-submenu"
              @click="toggleDailyMenu"
            >
              <CalendarDays :size="17" :stroke-width="1.85" />
              <span>日常</span>
              <ChevronDown
                class="nav-item__chevron"
                :class="{ 'nav-item__chevron--closed': !dailyMenuOpen }"
                :size="15"
              />
            </button>
            <div
              v-show="dailyMenuOpen"
              id="daily-submenu"
              class="nav-submenu"
            >
              <button
                v-for="item in dailyNavigation"
                :key="item.id"
                class="nav-item nav-item--sub"
                :class="{ 'nav-item--active': activeView === item.id }"
                type="button"
                :aria-current="activeView === item.id ? 'page' : undefined"
                @click="selectView(item.id)"
              >
                <component
                  :is="item.icon"
                  :size="16"
                  :stroke-width="1.85"
                />
                <span>{{ item.label }}</span>
              </button>
            </div>

            <button
              class="nav-item nav-item--group nav-item--group-start"
              :class="{
                'nav-item--group-active':
                  activeView === 'workDirectories' ||
                  activeView === 'gitRepositories' ||
                  activeView === 'databases' ||
                  activeView === 'servers' ||
                  activeView === 'deployments' ||
                  activeView === 'jenkins' ||
                  activeView === 'zentaoBugs' ||
                  activeView === 'codeReviews' ||
                  activeView === 'automationCases' ||
                  activeView === 'testEnvironments',
              }"
              type="button"
              :aria-expanded="developmentMenuOpen"
              aria-controls="development-submenu"
              @click="toggleDevelopmentMenu"
            >
              <Code2 :size="17" :stroke-width="1.85" />
              <span>研发</span>
              <ChevronDown
                class="nav-item__chevron"
                :class="{ 'nav-item__chevron--closed': !developmentMenuOpen }"
                :size="15"
              />
            </button>
            <div
              v-show="developmentMenuOpen"
              id="development-submenu"
              class="nav-submenu"
            >
              <button
                v-for="item in developmentNavigation"
                :key="item.id"
                class="nav-item nav-item--sub"
                :class="{ 'nav-item--active': activeView === item.id }"
                type="button"
                :aria-current="activeView === item.id ? 'page' : undefined"
                @click="selectView(item.id)"
              >
                <component
                  :is="item.icon"
                  :size="16"
                  :stroke-width="1.85"
                />
                <span>{{ item.label }}</span>
              </button>
            </div>

            <button
              class="nav-item nav-item--group nav-item--group-start"
              :class="{
                'nav-item--group-active':
                  activeView === 'websites' ||
                  activeView === 'apps' ||
                  activeView === 'vault',
              }"
              type="button"
              :aria-expanded="resourceMenuOpen"
              aria-controls="resource-submenu"
              @click="toggleResourceMenu"
            >
              <Boxes :size="17" :stroke-width="1.85" />
              <span>资源</span>
              <ChevronDown
                class="nav-item__chevron"
                :class="{ 'nav-item__chevron--closed': !resourceMenuOpen }"
                :size="15"
              />
            </button>
            <div
              v-show="resourceMenuOpen"
              id="resource-submenu"
              class="nav-submenu"
            >
              <button
                v-for="item in resourceNavigation"
                :key="item.id"
                class="nav-item nav-item--sub"
                :class="{ 'nav-item--active': activeView === item.id }"
                type="button"
                :aria-current="activeView === item.id ? 'page' : undefined"
                @click="selectView(item.id)"
              >
                <component
                  :is="item.icon"
                  :size="16"
                  :stroke-width="1.85"
                />
                <span>{{ item.label }}</span>
              </button>
            </div>
          </nav>

          <div class="sidebar-account">
            <div class="profile-area sidebar-profile-area">
              <button
                class="profile-trigger sidebar-profile-trigger"
                type="button"
                aria-label="账户菜单"
                aria-haspopup="menu"
                :aria-expanded="profileMenuOpen"
                :title="`${displayName} · ${accountLabel}`"
                @click="profileMenuOpen = !profileMenuOpen"
              >
                <span class="profile-avatar sidebar-profile-avatar">
                  <img
                    v-if="session.profile?.avatarDataUrl"
                    :src="session.profile.avatarDataUrl"
                    alt=""
                  />
                  <template v-else>{{ displayInitial }}</template>
                </span>
                <span class="sidebar-profile-copy">
                  <strong>{{ displayName }}</strong>
                  <small>{{ accountLabel }}</small>
                </span>
                <ChevronDown
                  class="sidebar-profile-chevron"
                  :size="14"
                  aria-hidden="true"
                />
              </button>

              <div
                v-if="profileMenuOpen"
                class="profile-popover sidebar-profile-popover"
                role="menu"
              >
                <div class="profile-popover__heading">
                  <span class="profile-avatar profile-avatar--large">
                    <img
                      v-if="session.profile?.avatarDataUrl"
                      :src="session.profile.avatarDataUrl"
                      alt=""
                    />
                    <template v-else>{{ displayInitial }}</template>
                  </span>
                  <div>
                    <strong>{{ displayName }}</strong>
                    <small>{{ session.email || 'macOS 本地工作台' }}</small>
                  </div>
                </div>
                <button
                  type="button"
                  role="menuitem"
                  @click="selectView('profile')"
                >
                  <UserRound :size="15" />
                  个人资料
                </button>
                <button
                  type="button"
                  role="menuitem"
                  @click="selectView('settings')"
                >
                  <Settings :size="15" />
                  设置
                </button>
                <button
                  type="button"
                  role="menuitem"
                  @click="openAccountSecuritySettings"
                >
                  <KeyRound :size="15" />
                  修改密码
                </button>
                <button
                  type="button"
                  role="menuitem"
                  @click="handleSwitchAccount"
                >
                  <ArrowLeftRight :size="15" />
                  切换账号
                </button>
                <button
                  type="button"
                  role="menuitem"
                  @click="handleSignOut"
                >
                  <LogOut :size="15" />
                  退出登录
                </button>
              </div>
            </div>

            <button
              class="sidebar-settings-button"
              type="button"
              aria-label="打开设置"
              title="设置"
              @click="selectView('settings')"
            >
              <Settings :size="17" />
            </button>
          </div>
        </aside>

        <section class="workspace-main">
          <header
            class="workspace-toolbar"
          >
            <div class="toolbar-leading">
              <WorkspaceSwitcher @notify="notify" />

              <div class="global-search">
                <Search :size="15" aria-hidden="true" />
                <input
                  ref="searchInput"
                  v-model="searchQuery"
                  type="search"
                  aria-label="全局搜索"
                  placeholder="搜索页面、任务、邮件、文件…"
                />
                <kbd :aria-label="`快捷键 ${globalSearchShortcutDisplay}`">
                  {{ globalSearchShortcutDisplay }}
                </kbd>

                <div v-if="searchQuery.trim()" class="search-results">
                  <p
                    v-if="
                      searchResults.length === 0 &&
                      !workFileSearchLoading &&
                      !mailSearchLoading
                    "
                    class="search-empty"
                  >
                    没有找到相关页面、资源、邮件或文件
                  </p>
                  <div
                    v-if="workFileSearchLoading"
                    class="search-results__status"
                  >
                    <UiFidgetSpinner :size="13" />
                    正在搜索工作目录…
                  </div>
                  <div
                    v-if="mailSearchLoading"
                    class="search-results__status"
                  >
                    <UiFidgetSpinner :size="13" />
                    正在搜索邮件…
                  </div>
                  <button
                    v-for="result in searchResults"
                    :key="result.key"
                    type="button"
                    :title="
                      result.kind === 'file'
                        ? result.targetId
                        : undefined
                    "
                    @click="handleSearchSelection(result)"
                    @contextmenu.prevent.stop="
                      openWorkFileContextMenu($event, result)
                    "
                  >
                    <ShortcutVisual
                      v-if="result.iconUrls?.length"
                      :sources="result.iconUrls"
                      :mode="
                        result.kind === 'application' ||
                        result.kind === 'database'
                          ? 'application'
                          : 'website'
                      "
                      :size="22"
                    />
                    <component v-else :is="result.icon" :size="15" />
                    <span class="search-result__copy">
                      <strong>{{ result.title }}</strong>
                      <small>{{ result.subtitle }}</small>
                    </span>
                    <small class="search-result__group">
                      {{ result.group }}
                    </small>
                  </button>
                </div>
              </div>
            </div>

            <div class="toolbar-actions">
              <button
                class="toolbar-icon browser-launch-button"
                type="button"
                aria-label="打开内置浏览器"
                title="打开内置浏览器"
                :disabled="!supportsEmbeddedBrowser"
                @click="openStandaloneEmbeddedBrowser"
              >
                <Globe2 :size="16" />
              </button>

              <button
                class="toolbar-icon page-refresh-button"
                type="button"
                aria-label="刷新页面"
                title="刷新页面"
                @click="refreshCurrentPage"
              >
                <RefreshCw :size="16" />
              </button>

              <div class="search-history-area">
                <button
                  class="toolbar-icon"
                  type="button"
                  aria-label="搜索与操作历史"
                  title="搜索与操作历史"
                  aria-haspopup="dialog"
                  :aria-expanded="searchHistoryOpen"
                  @click="toggleSearchHistory"
                >
                  <History :size="16" />
                </button>

                <section
                  v-if="searchHistoryOpen"
                  class="notification-center search-history-panel"
                  aria-label="搜索与操作历史"
                >
                  <header class="notification-center__header">
                    <div>
                      <strong>搜索与操作历史</strong>
                      <small>
                        {{ visibleSearchHistory.length }} 条当前工作区记录
                      </small>
                    </div>
                    <button
                      v-if="visibleSearchHistory.length"
                      type="button"
                      title="清空当前工作区历史"
                      @click="clearCurrentWorkspaceSearchHistory"
                    >
                      <Trash2 :size="13" />
                      清空
                    </button>
                  </header>

                  <div class="search-history-list">
                    <p
                      v-if="visibleSearchHistory.length === 0"
                      class="notification-center__empty"
                    >
                      <span><History :size="18" /></span>
                      暂无搜索与操作记录
                    </p>
                    <template v-else>
                      <button
                        v-for="entry in visibleSearchHistory"
                        :key="entry.id"
                        class="search-history-item"
                        type="button"
                        :title="entry.subtitle"
                        @click="openSearchHistoryEntry(entry)"
                      >
                        <span
                          class="search-history-item__icon"
                          :class="{
                            'search-history-item__icon--visual':
                              searchHistoryIconUrls(entry).length > 0,
                          }"
                        >
                          <ShortcutVisual
                            v-if="searchHistoryIconUrls(entry).length"
                            :sources="searchHistoryIconUrls(entry)"
                            :mode="
                              entry.kind === 'application' ||
                              entry.kind === 'database'
                                ? 'application'
                                : 'website'
                            "
                            :size="24"
                          />
                          <component
                            v-else
                            :is="
                              entry.kind === 'view'
                                ? viewSearchIcons[
                                    entry.targetView as ViewId
                                  ] || Home
                                : searchHistoryIcons[
                                    entry.kind as GlobalSearchKind
                                  ] || Search
                            "
                            :size="15"
                          />
                        </span>
                        <span class="search-history-item__copy">
                          <strong>{{ entry.title }}</strong>
                          <small>
                            搜索「{{ entry.query }}」· {{ entry.group }}
                          </small>
                          <span>{{ entry.subtitle }}</span>
                        </span>
                        <time>{{ historyTimeLabel(entry.createdAt) }}</time>
                      </button>
                    </template>
                  </div>
                </section>
              </div>

              <div class="notification-area">
                <button
                  class="toolbar-icon"
                  type="button"
                  aria-label="通知"
                  title="通知"
                  aria-haspopup="dialog"
                  :aria-expanded="notificationCenterOpen"
                  @click="toggleNotificationCenter"
                >
                  <Bell :size="16" />
                  <span
                    v-if="unreadNotificationCount > 0"
                    class="notification-badge"
                  >
                    {{
                      unreadNotificationCount > 99
                        ? '99+'
                        : unreadNotificationCount
                    }}
                  </span>
                </button>

                <section
                  v-if="notificationCenterOpen"
                  class="notification-center"
                  aria-label="通知中心"
                >
                  <header class="notification-center__header">
                    <div>
                      <strong>通知</strong>
                      <small>
                        {{
                          unreadNotificationCount > 0
                            ? `${unreadNotificationCount} 条未读`
                            : '暂无未读通知'
                        }}
                      </small>
                    </div>
                    <button
                      v-if="unreadNotificationCount > 0"
                      type="button"
                      @click="markAllNotificationsRead"
                    >
                      <CheckCheck :size="13" />
                      全部已读
                    </button>
                  </header>

                  <div class="notification-center__list">
                    <p
                      v-if="notificationsLoading"
                      class="notification-center__empty"
                    >
                      正在加载通知…
                    </p>
                    <p
                      v-else-if="notifications.length === 0"
                      class="notification-center__empty"
                    >
                      <span>
                        <Inbox :size="18" />
                      </span>
                      日程提醒和新邮件会出现在这里
                    </p>
                    <template v-else>
                      <button
                        v-for="notification in notifications"
                        :key="notification.id"
                        type="button"
                        class="notification-item"
                        :class="{
                          'notification-item--unread':
                            !notification.readAt,
                        }"
                        @click="openNotification(notification)"
                      >
                        <span class="notification-item__icon">
                          <Mail
                            v-if="isMailNotification(notification)"
                            :size="15"
                          />
                          <CalendarDays v-else :size="15" />
                        </span>
                        <span class="notification-item__copy">
                          <span>
                            <strong>{{ notification.title }}</strong>
                            <time>
                              {{
                                notificationTime(
                                  notification.createdAt,
                                )
                              }}
                            </time>
                          </span>
                          <small>{{ notification.body }}</small>
                        </span>
                        <i
                          v-if="!notification.readAt"
                          aria-label="未读"
                        />
                      </button>
                    </template>
                  </div>
                </section>
              </div>

              <button
                class="toolbar-icon sidebar-toggle-button"
                type="button"
                :aria-label="
                  sidebarCollapsed ? '展开侧边栏' : '收起侧边栏'
                "
                :aria-expanded="!sidebarCollapsed"
                :title="
                  sidebarCollapsed ? '展开侧边栏' : '收起侧边栏'
                "
                @click="toggleSidebar"
              >
                <PanelLeft :size="16" />
              </button>
            </div>
          </header>

          <div
            ref="contentScroll"
            class="content-scroll"
            :class="{ 'content-scroll--codex': activeView === 'codex' }"
          >
            <div
              class="content-frame"
              :class="{
                'content-frame--codex': activeView === 'codex',
                'content-frame--database': activeView === 'databases',
                'content-frame--codeReviews':
                  activeView === 'codeReviews',
                'content-frame--mail': activeView === 'mail',
                'content-frame--jenkins': activeView === 'jenkins',
              }"
            >
              <header
                v-if="
                  activeView !== 'codex' &&
                  activeView !== 'settings'
                "
                class="page-heading"
                :class="{ 'page-heading--workbench': activeView === 'overview' }"
              >
                <div class="page-heading__copy">
                  <h1>{{ pageTitle }}</h1>
                  <p>{{ pageDescription }}</p>
                </div>
                <WorkbenchWellnessPanel
                  v-if="activeView === 'overview'"
                  class="page-heading__wellness"
                  @notify="notify"
                />
              </header>

              <CodexWorkspace
                v-if="codexMounted"
                v-show="activeView === 'codex'"
                :active="activeView === 'codex'"
                :assistant-name="codexAssistantName"
                :assistant-icon="codexIconDataUrl"
                :user-tasks="workspaceTasks"
                :search-history-open="searchHistoryOpen"
                :search-request="
                  pageSearchRequest?.targetView === 'codex'
                    ? pageSearchRequest
                    : null
                "
                @notify="notify"
                @user-task-update="applyUserTaskExecution"
                @repair-task-created="createCodexTestRepairTask"
                @open-zentao-bug="openZentaoBugFromCodex"
                @open-code-review="openCodeReview"
                @open-work-note="openCalendarNote"
                @open-url="openCodexLink"
                @task-panel-visibility="handleCodexTaskPanelVisibility"
                @search-request-handled="clearPageSearchRequest"
              />

              <ServerManagement
                v-if="serverManagementMounted"
                v-show="activeView === 'servers'"
                :search-request="
                  pageSearchRequest?.targetView === 'servers'
                    ? pageSearchRequest
                    : null
                "
                @notify="notify"
                @search-request-handled="clearPageSearchRequest"
              />

              <WorkbenchHome
                v-if="activeView === 'overview'"
                @notify="notify"
                @open-calendar="openCalendarDate"
                @open-git-repositories="selectView('gitRepositories')"
              />

              <WebsiteLibrary
                v-else-if="activeView === 'websites'"
                @notify="notify"
                @open-embedded-browser="handleOpenEmbeddedBrowser"
              />

              <ApplicationLibrary
                v-else-if="activeView === 'apps'"
                :search-request="
                  pageSearchRequest?.targetView === 'apps'
                    ? pageSearchRequest
                    : null
                "
                @notify="notify"
                @search-request-handled="clearPageSearchRequest"
              />

              <WorkDirectoryLibrary
                v-else-if="activeView === 'workDirectories'"
                :search-request="
                  pageSearchRequest?.targetView === 'workDirectories'
                    ? pageSearchRequest
                    : null
                "
                @notify="notify"
                @search-request-handled="clearPageSearchRequest"
              />

              <GitRepositoryLibrary
                v-else-if="activeView === 'gitRepositories'"
                :search-request="
                  pageSearchRequest?.targetView === 'gitRepositories'
                    ? pageSearchRequest
                    : null
                "
                @notify="notify"
                @commit-repository="commitGitRepository"
                @solve-conflicts="solveGitConflicts"
                @search-request-handled="clearPageSearchRequest"
              />

              <DatabaseWorkspace
                v-else-if="activeView === 'databases'"
                :search-request="
                  pageSearchRequest?.targetView === 'databases'
                    ? pageSearchRequest
                    : null
                "
                @notify="notify"
                @search-request-handled="clearPageSearchRequest"
              />

              <DeploymentLibrary
                v-else-if="activeView === 'deployments'"
                :search-request="
                  pageSearchRequest?.targetView === 'deployments'
                    ? pageSearchRequest
                    : null
                "
                @notify="notify"
                @search-request-handled="clearPageSearchRequest"
              />

              <JenkinsLibrary
                v-else-if="activeView === 'jenkins'"
                :search-request="
                  pageSearchRequest?.targetView === 'jenkins'
                    ? pageSearchRequest
                    : null
                "
                @notify="notify"
                @search-request-handled="clearPageSearchRequest"
              />

              <AutomationCaseLibrary
                v-else-if="activeView === 'automationCases'"
                @notify="notify"
                @open-git-repositories="selectView('gitRepositories')"
                @open-platform="
                  handleOpenEmbeddedBrowser({
                    url: $event,
                    title: 'NTAP 通用自动化测试平台',
                  })
                "
              />

              <TestEnvironmentLibrary
                v-else-if="activeView === 'testEnvironments'"
                :search-request="
                  pageSearchRequest?.targetView === 'testEnvironments'
                    ? pageSearchRequest
                    : null
                "
                @notify="notify"
                @search-request-handled="clearPageSearchRequest"
              />

              <ZentaoBugLibrary
                v-else-if="activeView === 'zentaoBugs'"
                :open-bug-request="zentaoBugOpenRequest"
                @notify="notify"
                @solve-bug="solveZentaoBug"
                @solve-bugs="solveZentaoBugs"
                @continue-manual-bug="continueManualZentaoBug"
                @test-bug="testZentaoBug"
                @develop-automation-case="developZentaoAutomationCase"
                @repair-failed-test="repairFailedZentaoTest"
                @open-codex="openCodexSession"
                @open-embedded-browser="handleOpenEmbeddedBrowser"
                @open-bug-handled="clearZentaoBugOpenRequest"
                @restart-plan="restartZentaoPlan"
              />

              <CodeReviewLibrary
                v-else-if="activeView === 'codeReviews'"
                :focus-id="codeReviewSelectionId"
                @notify="notify"
                @open-codex="openCodexSession"
              />

              <template v-else-if="activeView === 'servers'" />

              <TaskLibrary
                v-else-if="activeView === 'tasks'"
                :tasks="workspaceTasks"
                :projects="codexProjectOptions"
                :search-request="
                  pageSearchRequest?.targetView === 'tasks'
                    ? pageSearchRequest
                    : null
                "
                @create="createTask"
                @update="updateTask"
                @delete="deleteTask"
                @toggle="toggleTask"
                @execute="executeWorkTask"
                @execute-batch="executeWorkTasks"
                @open-codex="openCodexSession"
                @search-request-handled="clearPageSearchRequest"
              />

              <WorkNotes
                v-else-if="activeView === 'notes'"
                ref="notesWorkspace"
                :search-request="
                  pageSearchRequest?.targetView === 'notes'
                    ? pageSearchRequest
                    : null
                "
                @notify="notify"
                @send-to-codex="solveNoteWithCodex"
                @search-request-handled="clearPageSearchRequest"
              />

              <WorkVault
                v-else-if="activeView === 'vault'"
                :unlock-minutes="vaultUnlockMinutes"
                @notify="notify"
              />

              <MailWorkspace
                v-else-if="activeView === 'mail'"
                :search-request="mailOpenRequest"
                @notify="notify"
                @search-request-handled="clearMailOpenRequest"
              />

              <CalendarPage
                v-else-if="activeView === 'calendar'"
                :date="calendarDateQuery"
                @notify="notify"
                @open-note="openCalendarNote"
              />

              <section v-else-if="activeView === 'projects'" class="projects-page">
                <div class="projects-header">
                  <div>
                    <h2>正在进行</h2>
                  </div>
                  <span>{{ projects.length }} 个项目</span>
                </div>

                <div class="project-list">
                  <article
                    v-for="project in pagedProjects"
                    :key="project.id"
                    class="project-row"
                  >
                    <span
                      class="project-row__mark"
                      :class="`project-row__mark--${project.color}`"
                    >
                      {{ project.name.charAt(0) }}
                    </span>
                    <div class="project-row__copy">
                      <h3>{{ project.name }}</h3>
                      <p>{{ project.description }}</p>
                    </div>
                    <div class="project-row__progress">
                      <div>
                        <span
                          :style="{ width: `${project.progress}%` }"
                        />
                      </div>
                      <strong>{{ project.progress }}%</strong>
                    </div>
                    <button type="button" aria-label="打开项目">
                      <ArrowUpRight :size="15" />
                    </button>
                  </article>
                </div>

                <UiPagination
                  :page="projectPage"
                  :total="projects.length"
                  label="项目分页"
                  @update:page="setProjectPage"
                />
              </section>

              <ProfileEditor
                v-else-if="activeView === 'profile'"
                @saved="notify('个人资料已保存')"
              />

              <section v-else-if="activeView === 'settings'" class="settings-page">
                <aside class="settings-sidebar" aria-label="设置分类">
                  <header class="settings-sidebar__heading">
                    <h1>设置</h1>
                  </header>
                  <UiSearchInput
                    v-model="settingsSearchQuery"
                    label="搜索设置"
                    placeholder="搜索设置"
                    clearable
                  />
                  <nav class="settings-sidebar__groups">
                    <section
                      v-for="group in filteredSettingsNavigation"
                      :key="group.id"
                      class="settings-sidebar__group"
                    >
                      <h2>{{ group.label }}</h2>
                      <button
                        v-for="item in group.items"
                        :key="item.id"
                        type="button"
                        :aria-current="
                          settingsSection === item.id
                            ? 'page'
                            : undefined
                        "
                        :class="{
                          'settings-sidebar__item--active':
                            settingsSection === item.id,
                        }"
                        @click="selectSettingsSection(item.id)"
                      >
                        <component :is="item.icon" :size="16" />
                        <span>
                          <strong>{{ item.label }}</strong>
                        </span>
                      </button>
                    </section>
                    <p
                      v-if="filteredSettingsNavigation.length === 0"
                      class="settings-sidebar__empty"
                    >
                      没有匹配的设置分类
                    </p>
                  </nav>
                </aside>

                <main ref="settingsContent" class="settings-content">
                  <header class="settings-content__heading">
                    <h2>{{ activeSettingsMeta.title }}</h2>
                    <p>{{ activeSettingsMeta.description }}</p>
                  </header>

                <SettingsCard
                  v-show="settingsSection === 'appearance'"
                  title="外观"
                >
                  <SettingsRow
                    title="颜色模式"
                    description="选择工作台使用浅色或深色外观。"
                  >
                    <UiSegmentedControl
                      :model-value="themeStore.preference"
                      :items="themeOptions"
                      aria-label="颜色模式"
                      @update:model-value="setThemePreference"
                    />
                  </SettingsRow>
                  <SettingsRow
                    title="字体风格"
                    description="字体选择会全局生效，并同步保存到当前账号。"
                    control-width="form"
                  >
                    <div class="appearance-font-control">
                      <UiSelect
                        :model-value="themeStore.fontPreference"
                        :options="fontOptions"
                        aria-label="全局字体"
                        searchable
                        :menu-height="360"
                        @update:model-value="setFontPreference"
                      />
                      <span class="appearance-font-preview">
                        检查当前分支、工作区与通知去重实现
                      </span>
                    </div>
                  </SettingsRow>
                  <SettingsRow
                    title="导航展开方式"
                    description="正常模式可同时展开多个分组，手风琴模式一次只展开一个。"
                  >
                    <UiSegmentedControl
                      :model-value="navigationMode"
                      :items="navigationModeOptions"
                      aria-label="导航展开方式"
                      @update:model-value="
                        setNavigationMode($event as NavigationMode)
                      "
                    />
                  </SettingsRow>
                </SettingsCard>

                <ScreensaverSettings
                  v-show="settingsSection === 'appearance'"
                  @notify="notify"
                />

                <SettingsCard
                  v-show="settingsSection === 'shortcuts'"
                  title="全局搜索"
                >
                  <GlobalSearchHotkeySettings
                    :model-value="globalSearchShortcut"
                    :double-shift-enabled="doubleShiftSearchEnabled"
                    @update:model-value="
                      globalSearchShortcut =
                        normalizeGlobalSearchShortcut($event)
                    "
                    @update:double-shift-enabled="
                      doubleShiftSearchEnabled = $event
                    "
                  />
                </SettingsCard>

                <SettingsCard
                  v-show="settingsSection === 'general'"
                  title="通用"
                >
                  <SettingsRow
                    as="label"
                    title="登录后打开工作台"
                    description="每次进入工作台时先显示今天的工作。"
                  >
                    <input
                      v-model="launchOnLogin"
                      data-settings-switch
                      type="checkbox"
                    />
                  </SettingsRow>
                  <SettingsRow
                    as="label"
                    title="紧凑侧边栏"
                    description="压缩导航宽度与间距，同时保留图标和名称。"
                  >
                    <input
                      v-model="compactSidebar"
                      data-settings-switch
                      type="checkbox"
                    />
                  </SettingsRow>
                  <SettingsRow
                    title="密码库自动上锁"
                    description="解锁密码库后，达到所选时间自动重新上锁，默认 1 小时。"
                    control-width="form"
                  >
                    <UiSelect
                      class="setting-row__select"
                      :model-value="String(vaultUnlockMinutes)"
                      :options="VAULT_UNLOCK_MINUTE_OPTIONS"
                      aria-label="密码库自动上锁时间"
                      @update:model-value="setVaultUnlockMinutes"
                    />
                  </SettingsRow>
                </SettingsCard>

                <AccountSecuritySettings
                  v-show="settingsSection === 'security'"
                  :email="session.email"
                  @notify="notify"
                />

                <AgentEngineSettings
                  v-show="settingsSection === 'assistant'"
                  @notify="notify"
                  @saved="refreshCodexStatus"
                />

                <CodexIdentitySettings
                  v-show="settingsSection === 'assistant'"
                  v-model:name="codexDisplayName"
                  v-model:icon-data-url="codexIconDataUrl"
                />

                <SettingsCard
                  v-show="settingsSection === 'services'"
                  title="服务监控"
                  :description="
                    `${systemServicesSummary} · ${formatSystemServicesCheckedAt()}`
                  "
                >
                  <template #actions>
                    <UiButton
                      size="sm"
                      :loading="systemServicesLoading"
                      :disabled="systemServicesLoading"
                      @click="refreshSystemServices"
                    >
                      <RefreshCw
                        v-if="!systemServicesLoading"
                        :size="13"
                      />
                      刷新
                    </UiButton>
                  </template>
                  <p
                    v-if="systemServicesError"
                    class="service-monitor__error"
                    role="alert"
                  >
                    <CircleAlert :size="13" />
                    {{ systemServicesError }}
                  </p>
                  <div
                    v-if="
                      systemServicesLoading &&
                      systemServices.length === 0
                    "
                    class="service-monitor__state"
                  >
                    <UiFidgetSpinner :size="16" />
                    正在检测本地服务
                  </div>
                  <div
                    v-else-if="systemServices.length"
                    class="service-monitor__list"
                    aria-live="polite"
                  >
                    <article
                      v-for="service in systemServices"
                      :key="service.id"
                      class="service-monitor__row"
                    >
                      <span
                        class="service-monitor__status"
                        :class="{
                          'service-monitor__status--up':
                            service.status === 'UP',
                          'service-monitor__status--down':
                            service.status !== 'UP',
                        }"
                      >
                        <i aria-hidden="true" />
                        {{
                          service.status === 'UP'
                            ? '已启动'
                            : '未启动'
                        }}
                      </span>
                      <div class="service-monitor__copy">
                        <strong>{{ service.name }}</strong>
                        <span>{{ service.endpoint }}</span>
                      </div>
                      <dl class="service-monitor__meta">
                        <div>
                          <dt>版本</dt>
                          <dd>
                            {{ systemServiceVersionLabel(service) }}
                          </dd>
                        </div>
                        <div>
                          <dt>最近启动</dt>
                          <dd>
                            {{ formatSystemServiceStartedAt(service) }}
                          </dd>
                        </div>
                      </dl>
                    </article>
                  </div>
                  <p v-else class="service-monitor__state">
                    暂无监控数据
                  </p>
                </SettingsCard>

                <DiskCleanupSettings
                  v-show="settingsSection === 'storage'"
                />

                <SettingsCard
                  v-show="settingsSection === 'integrations'"
                  title="数据与集成"
                >
                  <SettingsRow>
                    <template #leading>
                      <span
                        class="setting-integration-icon setting-integration-icon--asset"
                        aria-hidden="true"
                      >
                        <img :src="codexIcon" alt="" />
                      </span>
                    </template>
                    <template #copy>
                      <strong>Codex</strong>
                      <span :title="codexDetail">{{ codexDetail }}</span>
                    </template>
                    <span
                      class="setting-status"
                      :class="localIntegrationStatusClass(codexStatus)"
                    >
                      {{ codexStatusText }}
                    </span>
                  </SettingsRow>
                  <SettingsRow>
                    <template #leading>
                      <span
                        class="setting-integration-icon setting-integration-icon--glyph"
                        aria-hidden="true"
                      >
                        <Terminal :size="16" />
                      </span>
                    </template>
                    <template #copy>
                      <strong>DSH</strong>
                      <span :title="dshDetail">{{ dshDetail }}</span>
                    </template>
                    <span
                      class="setting-status"
                      :class="localIntegrationStatusClass(dshStatus)"
                    >
                      {{ localIntegrationStatusText(dshStatus) }}
                    </span>
                  </SettingsRow>
                  <SettingsRow>
                    <template #leading>
                      <span
                        class="setting-integration-icon setting-integration-icon--asset"
                        aria-hidden="true"
                      >
                        <img :src="ccSwitchIcon" alt="" />
                      </span>
                    </template>
                    <template #copy>
                      <strong>CC Switch</strong>
                      <span :title="ccSwitchDetail">
                        {{ ccSwitchDetail }}
                      </span>
                    </template>
                    <span
                      class="setting-status"
                      :class="localIntegrationStatusClass(ccSwitchStatus)"
                    >
                      {{ ccSwitchStatusText }}
                    </span>
                  </SettingsRow>
                  <SettingsRow>
                    <template #leading>
                      <span
                        class="setting-integration-icon setting-integration-icon--asset"
                        aria-hidden="true"
                      >
                        <img :src="sogouInputIcon" alt="" />
                      </span>
                    </template>
                    <template #copy>
                      <strong>搜狗输入法</strong>
                      <span :title="sogouDetail">{{ sogouDetail }}</span>
                    </template>
                    <div class="setting-integration-actions">
                      <UiButton
                        size="sm"
                        :disabled="activityStore.sogou.loading"
                        @click="refreshSogouStatus"
                      >
                        <RotateCcw :size="13" />
                        重新检测
                      </UiButton>
                      <span
                        class="setting-status"
                        :class="localIntegrationStatusClass(sogouStatus)"
                      >
                        {{ sogouStatusText }}
                      </span>
                    </div>
                  </SettingsRow>
                </SettingsCard>

                <SettingsCard
                  v-show="settingsSection === 'about'"
                  title="版本信息"
                >
                  <SettingsRow
                    :title="PRODUCT_NAME"
                    description="本地优先的个人工作平台"
                  >
                    <span class="setting-version">
                      {{ PRODUCT_VERSION_LABEL }}
                    </span>
                  </SettingsRow>
                </SettingsCard>

                <SettingsCard
                  v-show="settingsSection === 'about'"
                  title="设计系统"
                >
                  <button
                    class="settings-navigation"
                    type="button"
                    :aria-expanded="styleGuideOpen"
                    aria-controls="style-guide-panel"
                    @click="styleGuideOpen = !styleGuideOpen"
                  >
                    <span class="settings-navigation__icon">
                      <Palette :size="17" />
                    </span>
                    <span class="settings-navigation__copy">
                      <strong>样式规范</strong>
                      <small>颜色、字体、设置卡片、控件、弹窗和图标规则</small>
                    </span>
                    <ChevronRight
                      class="settings-navigation__chevron"
                      :class="{ 'settings-navigation__chevron--open': styleGuideOpen }"
                      :size="16"
                    />
                  </button>
                </SettingsCard>
                <Transition name="style-guide">
                  <StyleGuidePanel
                    v-if="styleGuideOpen"
                    v-show="settingsSection === 'about'"
                    id="style-guide-panel"
                  />
                </Transition>
                </main>
              </section>
            </div>
          </div>
        </section>
      </div>

      <WellnessReminderBar />

      <footer class="app-footer">
        <div class="app-footer__codex-progress">
          <CodexFooterProgress
            :sessions="codexStore.sessions"
            @open-task="openCodexSession"
          />
        </div>
        <div class="app-footer__meta">
          <span
            class="app-footer__copyright"
            title="Copyright © 2026 Aiocloud"
          >
            Copyright © 2026 Aiocloud
          </span>
          <span
            class="app-footer__version"
            title="产品版本"
          >
            v{{ PRODUCT_VERSION_LABEL }}
          </span>
        </div>
        <div class="app-footer__actions">
          <button
            v-if="clockActionMode === 'clockIn'"
            class="app-footer__clock-action app-footer__clock-action--in"
            type="button"
            aria-label="打卡上班"
            title="打卡上班"
            @click="clockInFromFooter"
          >
            <LogIn :size="14" />
            打卡
          </button>
          <button
            v-else-if="clockActionMode === 'clockOut'"
            class="app-footer__clock-action app-footer__clock-action--out"
            type="button"
            aria-label="下班"
            title="结束今天的工作"
            @click="requestClockOutFromFooter"
          >
            <LogOut :size="14" />
            下班
          </button>
          <button
            v-else
            class="app-footer__clock-action app-footer__clock-action--update"
            type="button"
            aria-label="更新下班打卡"
            title="更新今天下班时间"
            @click="updateClockOutFromFooter"
          >
            <Clock3 :size="14" />
            更新打卡
          </button>
          <WellnessQuickActions @notify="notify" />
        </div>
      </footer>

      <UiConfirmDialog
        v-if="clockOutConfirmOpen"
        :title="
          clockOutConfirmation.early
            ? '还未到计划下班时间，确认下班？'
            : '确认结束今天的工作？'
        "
        description="下班后会停止今天的工作计时，之后仍可更新下班时间。"
        :warning="clockOutConfirmation.warning"
        confirm-label="确认下班"
        @close="clockOutConfirmOpen = false"
        @confirm="clockOutFromFooter"
      />

      <WellnessRestOverlay
        v-if="wellnessStore.data.activeRest"
        :started-at="wellnessStore.data.activeRest.startedAt"
        @continue="continueRestFromFooter"
      />

      <UiDialog
        v-if="automationCredentialRequest"
        title="Codex 正在登录网站"
        description="登录期间会显示内置浏览器；解锁或选择密码库条目后自动登录，并收回后台继续操作。"
        size="wide"
        height="tall"
        scroll-mode="body"
        @close="closeAutomationCredentialPicker"
      >
        <div class="automation-login">
          <section class="automation-login__browser">
            <header>
              <Globe2 :size="14" />
              <div>
                <strong>
                  {{ automationCredentialRequest.title || '网站登录' }}
                </strong>
                <span>{{ automationCredentialRequest.url }}</span>
              </div>
            </header>
            <div
              ref="automationBrowserSurface"
              class="automation-login__surface"
              aria-label="Codex 登录浏览器"
            >
              <UiFidgetSpinner :size="18" />
              正在显示登录页面
            </div>
          </section>

          <aside class="automation-login__credentials">
            <div class="automation-login__site">
              <KeyRound :size="15" />
              <div>
                <strong>登录凭据</strong>
                <span>{{ automationCredentialRequest.origin }}</span>
              </div>
            </div>
            <VaultPasswordPicker
              :workspace-id="workspaceStore.activeWorkspaceId"
              :selected-entry-id="automationCredentialEntryId"
              :preferred-url="automationCredentialRequest.url"
              :preferred-name="automationCredentialRequest.credentialName"
              :default-category="automationCredentialDefaultCategory"
              :default-entry-name="
                automationCredentialRequest.title ||
                automationCredentialRequest.origin
              "
              label="网站登录信息"
              description="密码库会按条目关联的网址匹配当前网站；一个密码可以关联多个网站。"
              :required="true"
              auto-select
              match-only
              @select="fillAutomationCredential"
              @busy="automationCredentialVaultBusy = $event"
              @overlay="handleAutomationVaultOverlay"
            />
            <p
              v-if="automationCredentialError"
              class="automation-login__error"
              role="alert"
            >
              {{ automationCredentialError }}
            </p>
          </aside>
        </div>

        <template #footer>
          <div class="automation-login__footer">
            <UiButton
              size="lg"
              :disabled="automationCredentialBusy"
              @click="closeAutomationCredentialPicker"
            >
              取消登录
            </UiButton>
            <UiButton
              v-if="automationCredentialError"
              variant="primary"
              size="lg"
              :disabled="automationCredentialBusy"
              @click="continueAutomationCredentialLogin"
            >
              已登录，继续
            </UiButton>
          </div>
        </template>
      </UiDialog>

      <EmbeddedBrowserDialog
        v-if="embeddedBrowserRequest"
        ref="embeddedBrowserRef"
        :key="embeddedBrowserRequest.requestId"
        :url="embeddedBrowserRequest.url"
        :title="embeddedBrowserRequest.title"
        :workspace-id="workspaceStore.activeWorkspaceId"
        @close="embeddedBrowserRequest = null"
        @notify="notify"
      />

      <TestEnvironmentPickerDialog
        v-if="
          testEnvironmentPickerBug &&
          workspaceStore.activeWorkspaceId
        "
        :bug="testEnvironmentPickerBug"
        :workspace-id="workspaceStore.activeWorkspaceId"
        :launching="testEnvironmentLaunching"
        @close="testEnvironmentPickerBug = null"
        @manage="manageTestEnvironmentsFromPicker"
        @start="startZentaoTest"
      />

      <Teleport to="body">
        <div
          v-if="workFileContextMenu"
          ref="workFileContextMenuElement"
          class="work-file-context-menu"
          role="menu"
          aria-label="文件操作"
          :style="{
            left: `${workFileContextMenu.x}px`,
            top: `${workFileContextMenu.y}px`,
          }"
          @contextmenu.prevent
        >
          <header>
            <FileText :size="14" aria-hidden="true" />
            <span>
              <strong>{{ workFileContextMenu.result.title }}</strong>
              <small :title="workFileContextMenu.result.targetId">
                {{ workFileContextMenu.result.targetId }}
              </small>
            </span>
          </header>
          <button
            type="button"
            role="menuitem"
            @click="
              revealSearchFile(workFileContextMenu.result)
            "
          >
            <FolderOpen :size="14" />
            在文件夹中打开
          </button>
          <button
            type="button"
            role="menuitem"
            @click="
              copySearchFileAbsolutePath(
                workFileContextMenu.result,
              )
            "
          >
            <Copy :size="14" />
            复制绝对路径
          </button>
        </div>
      </Teleport>

      <Transition name="toast">
        <div v-if="toastMessage" class="app-toast" role="status">
          <Check :size="14" />
          {{ toastMessage }}
        </div>
      </Transition>
    </section>
  </main>
</template>

<style scoped>
/* Main workbench layout */
.desktop-stage {
  display: grid;
  width: 100%;
  height: 100%;
  padding: 0;
  overflow: hidden;
  background: var(--canvas);
  place-items: center;
}

.workbench-window {
  position: relative;
  display: flex;
  width: 100%;
  height: 100%;
  overflow: hidden;
  flex-direction: column;
  background: var(--canvas);
  border: 0;
  border-radius: 0;
  box-shadow: none;
}

.titlebar-clock {
  display: inline-flex;
  align-items: baseline;
  gap: 6px;
  color: var(--text-subtle);
  white-space: nowrap;
  pointer-events: none;
}

.titlebar-clock strong {
  color: var(--text);
  font-family: var(--font-mono);
  font-size: var(--font-body);
  font-variant-numeric: tabular-nums;
  font-weight: var(--weight-emphasis);
}

.titlebar-clock small {
  font-size: var(--font-caption);
}

@media (max-width: 720px) {
  .titlebar-clock small {
    display: none;
  }
}

.workspace {
  position: relative;
  display: flex;
  min-height: 0;
  flex: 1;
}

.workbench-sidebar {
  z-index: 10;
  display: flex;
  width: 248px;
  min-height: 0;
  min-width: 248px;
  flex-direction: column;
  overflow: hidden;
  padding: 22px 14px 16px;
  background: var(--sidebar);
  border-right: 1px solid var(--line);
  backdrop-filter: blur(26px) saturate(1.15);
  transition:
    width var(--duration-window) var(--ease-apple),
    min-width var(--duration-window) var(--ease-apple),
    padding var(--duration-window) var(--ease-apple),
    opacity var(--duration-fast) var(--ease-apple),
    transform var(--duration-window) var(--ease-apple);
}

.workbench-sidebar.workbench-sidebar--compact {
  width: 188px;
  min-width: 188px;
  padding: 18px 8px 12px;
}

.workbench-sidebar--compact .sidebar-brand {
  gap: 8px;
  padding: 0 5px;
  margin-bottom: 18px;
}

.workbench-sidebar--compact .sidebar-brand__copy span {
  font-size: 16px;
}

.workbench-sidebar--compact .sidebar-brand__copy small {
  display: none;
}

.workbench-sidebar--compact .sidebar-navigation {
  gap: 1px;
  padding-right: 4px;
  padding-bottom: 6px;
}

.workbench-sidebar--compact .nav-item {
  height: 32px;
  flex-basis: 32px;
  gap: 9px;
  padding: 0 8px;
  font-size: 13px;
}

.workbench-sidebar--compact .nav-item--group-start {
  margin-top: 8px;
}

.workbench-sidebar--compact .nav-item--sub {
  height: 30px;
  flex-basis: 30px;
  padding-left: 8px;
  font-size: 12px;
}

.workbench-sidebar--compact .nav-submenu {
  padding-left: 8px;
  margin-left: 10px;
}

.workbench-sidebar--compact .sidebar-profile-trigger {
  padding-right: 4px;
  padding-left: 4px;
}

.workbench-sidebar.workbench-sidebar--collapsed {
  width: 0;
  min-width: 0;
  padding-right: 0;
  padding-left: 0;
  pointer-events: none;
  border-right-width: 0;
  border-right-color: transparent;
  opacity: 0;
  transform: translateX(-12px);
}

.sidebar-brand {
  display: flex;
  height: 38px;
  align-items: center;
  gap: 12px;
  padding: 0 var(--space-2);
  margin-bottom: 26px;
}

.sidebar-brand__copy {
  display: flex;
  min-width: 0;
  height: 100%;
  flex-direction: column;
  justify-content: center;
}

.sidebar-brand__copy span {
  overflow: hidden;
  color: var(--text);
  font-size: 17px;
  font-weight: var(--weight-strong);
  line-height: 23px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.sidebar-brand__copy small {
  color: var(--text-subtle);
  font-size: 11px;
  font-weight: var(--weight-emphasis);
  line-height: var(--line-caption);
  letter-spacing: normal;
  white-space: nowrap;
}

.sidebar-navigation {
  display: flex;
  min-height: 0;
  flex: 1;
  flex-direction: column;
  gap: 3px;
  padding-right: 8px;
  padding-bottom: 8px;
  overflow-y: auto;
  overscroll-behavior: contain;
  scrollbar-color: var(--scrollbar-thumb) transparent;
  scrollbar-gutter: stable;
  scrollbar-width: thin;
  scroll-behavior: smooth;
}

.sidebar-navigation::-webkit-scrollbar {
  width: 8px;
}

.sidebar-navigation::-webkit-scrollbar-track {
  background: transparent;
}

.sidebar-navigation::-webkit-scrollbar-thumb {
  min-height: var(--space-8);
  background: color-mix(
    in srgb,
    var(--scrollbar-thumb) 68%,
    transparent
  );
  background-clip: padding-box;
  border: 2px solid transparent;
  border-radius: 999px;
}

.sidebar-navigation::-webkit-scrollbar-thumb:hover {
  background: var(--scrollbar-thumb);
  background-clip: padding-box;
  border: 2px solid transparent;
}

.nav-item {
  display: flex;
  width: 100%;
  height: 36px;
  flex: 0 0 36px;
  align-items: center;
  gap: 12px;
  padding: 0 11px;
  color: #626963;
  font-size: 14px;
  font-weight: 500;
  line-height: 20px;
  text-align: left;
  background: transparent;
  border-radius: 8px;
  transition:
    color 120ms ease,
    background 120ms ease;
}

.nav-item > span {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.nav-item:hover {
  color: #343a36;
  background: rgb(31 41 38 / 4%);
}

.nav-item--active {
  color: var(--text);
  font-weight: var(--weight-emphasis);
  background: color-mix(in srgb, var(--text) 6%, transparent);
  box-shadow: none;
}

.nav-item--active:hover {
  color: var(--text);
  background: color-mix(in srgb, var(--text) 6%, transparent);
}

.nav-item--group-active {
  color: var(--text);
  font-weight: var(--weight-emphasis);
}

.nav-item--group {
  font-weight: var(--weight-emphasis);
}

.nav-item--group-start {
  margin-top: 12px;
}

.nav-item--group-active > svg:first-child {
  color: var(--text-muted);
}

.nav-item__chevron {
  margin-left: auto;
  color: var(--text-subtle);
  transition: transform var(--duration-fast) var(--ease-apple);
}

.nav-item__chevron--closed {
  transform: rotate(-90deg);
}

.nav-submenu {
  display: flex;
  flex: 0 0 auto;
  padding-left: var(--space-3);
  margin: 1px 0 0 12px;
  flex-direction: column;
  gap: 2px;
  border-left: 1px solid var(--line-soft);
}

.nav-item--sub {
  height: 34px;
  flex: 0 0 34px;
  padding-left: 10px;
  font-size: 13px;
}

.nav-badge {
  min-width: 18px;
  margin-left: auto;
  padding: 1px 5px;
  color: #7e857f;
  font-size: 11px;
  font-variant-numeric: tabular-nums;
  text-align: center;
  background: rgb(31 41 38 / 6%);
  border-radius: 4px;
}

.app-footer {
  position: relative;
  z-index: 40;
  display: flex;
  min-height: var(--app-footer-height);
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  padding: 0 var(--space-4);
  background: var(--material);
  border-top: 1px solid var(--line-soft);
  backdrop-filter: blur(24px) saturate(1.25);
}

.app-footer__copyright {
  overflow: hidden;
  color: var(--text-subtle);
  font-size: var(--font-caption);
  text-align: center;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.app-footer__codex-progress {
  position: absolute;
  top: 50%;
  left: var(--space-4);
  z-index: 30;
  max-width: min(340px, calc(50% - 120px));
  min-width: 0;
  transform: translateY(-50%);
}

.app-footer__meta {
  display: flex;
  max-width: calc(100% - 460px);
  min-width: 0;
  align-items: baseline;
  justify-content: center;
  gap: var(--space-4);
}

.app-footer__version {
  flex: 0 0 auto;
  overflow: hidden;
  color: var(--text-subtle);
  font-family: var(--font-mono);
  font-size: var(--font-caption);
  font-variant-numeric: tabular-nums;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.app-footer__actions {
  position: absolute;
  top: 50%;
  right: var(--space-4);
  display: flex;
  align-items: center;
  gap: 6px;
  transform: translateY(-50%);
}

.app-footer__clock-action {
  display: inline-flex;
  height: 28px;
  align-items: center;
  gap: 5px;
  padding: 0 9px;
  font-size: var(--font-caption);
  font-weight: var(--weight-emphasis);
  border-radius: var(--radius-control);
  transition:
    color var(--duration-fast) var(--ease-apple),
    background var(--duration-fast) var(--ease-apple);
}

.app-footer__clock-action--in {
  color: var(--accent);
  background: color-mix(
    in srgb,
    var(--accent) 13%,
    transparent
  );
  box-shadow: inset 0 0 0 0.5px
    color-mix(in srgb, var(--accent) 30%, transparent);
}

.app-footer__clock-action--in:hover {
  color: var(--accent-strong);
  background: color-mix(
    in srgb,
    var(--accent) 20%,
    transparent
  );
}

.app-footer__clock-action--out {
  color: var(--system-red);
  background: color-mix(
    in srgb,
    var(--system-red) 8%,
    transparent
  );
  box-shadow: inset 0 0 0 0.5px
    color-mix(in srgb, var(--system-red) 20%, transparent);
}

.app-footer__clock-action--out:hover {
  color: var(--system-red);
  background: color-mix(
    in srgb,
    var(--system-red) 14%,
    transparent
  );
}

.app-footer__clock-action--update {
  color: var(--text-muted);
  background: var(--control-bg);
  box-shadow: var(--control-shadow);
}

.app-footer__clock-action--update:hover {
  color: var(--text);
  background: var(--hover-bg);
}

@media (max-width: 620px) {
  .app-footer {
    justify-content: flex-end;
    padding-inline: var(--space-3);
  }

  .app-footer__meta {
    display: none;
  }

  .app-footer__codex-progress {
    left: var(--space-3);
    max-width: 40px;
  }

  .app-footer__actions {
    position: static;
    margin-left: auto;
    transform: none;
  }
}

@media (max-width: 1100px) {
  .app-footer:has(.codex-footer-progress__summary)
    .app-footer__meta {
    display: none;
  }
}

.workspace-main {
  display: flex;
  min-width: 0;
  min-height: 0;
  flex: 1;
  flex-direction: column;
  background: var(--canvas-raised);
}

.workspace-toolbar {
  position: relative;
  z-index: 9;
  display: flex;
  height: 54px;
  flex: 0 0 54px;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  padding: 0 22px 0 24px;
  background: rgb(251 250 248 / 83%);
  border-bottom: 1px solid var(--line-soft);
  backdrop-filter: blur(22px);
}

.toolbar-leading {
  display: flex;
  min-width: 0;
  flex: 1;
  align-items: center;
  gap: 12px;
}

.global-search {
  position: relative;
  display: flex;
  width: min(100%, 340px);
  height: calc(var(--control-md) + var(--space-2));
  align-items: center;
  gap: var(--space-2);
  padding: 0 var(--space-2) 0 var(--space-3);
  color: var(--text-subtle);
  background: var(--control-bg);
  border: 1px solid var(--control-border);
  border-radius: var(--radius-control);
  box-shadow: var(--control-shadow);
  transition:
    width 180ms ease,
    background 150ms ease,
    border-color 150ms ease,
    box-shadow 150ms ease;
}

.global-search:focus-within {
  width: min(100%, 390px);
  background: var(--canvas-raised);
  border-color: var(--system-blue);
  box-shadow: var(--focus-ring);
}

.global-search input:focus-visible,
.task-composer input:focus-visible,
.note-composer textarea:focus-visible {
  outline: none;
}

.global-search input {
  width: 100%;
  min-width: 0;
  height: 100%;
  padding: 0;
  font-size: var(--font-body);
  background: transparent;
  border: 0;
}

.global-search input::-webkit-search-cancel-button {
  display: none;
}

.global-search kbd {
  display: inline-flex;
  height: var(--control-sm);
  min-width: calc(var(--space-8) + var(--space-1));
  flex: 0 0 auto;
  align-items: center;
  justify-content: center;
  gap: var(--space-1);
  padding: 0 var(--space-1);
  color: var(--text-muted);
  font-size: var(--font-caption);
  font-weight: var(--weight-emphasis);
  line-height: 1;
  white-space: nowrap;
  background: var(--canvas-raised);
  border: 1px solid var(--line);
  border-radius: var(--radius-badge);
  box-shadow: var(--shadow-control);
}

.search-results {
  position: absolute;
  top: calc(100% + 7px);
  left: 0;
  display: flex;
  width: 100%;
  max-height: min(62vh, 430px);
  overflow-x: hidden;
  overflow-y: auto;
  flex-direction: column;
  padding: 5px;
  background: rgb(253 252 250 / 97%);
  border: 1px solid rgb(31 41 38 / 10%);
  border-radius: 8px;
  box-shadow: 0 18px 40px rgb(31 41 38 / 14%);
  backdrop-filter: blur(20px);
}

.search-results button {
  display: grid;
  min-height: 46px;
  grid-template-columns: 24px minmax(0, 1fr) auto;
  align-items: center;
  gap: 8px;
  padding: 6px 9px;
  color: #535a55;
  font-size: 11px;
  text-align: left;
  background: transparent;
  border-radius: 5px;
}

.search-results button:hover {
  color: #24322b;
  background: rgb(47 111 94 / 7%);
}

.search-result__copy {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 1px;
}

.search-result__copy strong,
.search-result__copy small {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.search-result__copy strong {
  color: var(--text);
  font-size: 12px;
  font-weight: var(--weight-emphasis);
}

.search-result__copy small {
  color: #9ba19c;
  font-size: 11px;
}

.search-results button .search-result__group {
  color: var(--text-subtle);
  font-size: 11px;
  white-space: nowrap;
}

.work-file-context-menu {
  position: fixed;
  z-index: 200;
  display: flex;
  width: 220px;
  padding: 5px;
  color: var(--text);
  background: var(--dropdown-bg);
  border: 1px solid var(--dropdown-border);
  border-radius: var(--dropdown-radius);
  box-shadow: var(--dropdown-shadow);
  backdrop-filter: blur(20px) saturate(1.3);
  flex-direction: column;
}

.work-file-context-menu > header {
  display: flex;
  min-width: 0;
  align-items: center;
  gap: var(--space-2);
  padding: 7px 8px 8px;
  color: var(--text-subtle);
  border-bottom: 1px solid var(--line-soft);
}

.work-file-context-menu > header > span {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 1px;
}

.work-file-context-menu > header strong,
.work-file-context-menu > header small {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.work-file-context-menu > header strong {
  color: var(--text);
  font-size: var(--font-caption);
  font-weight: var(--weight-emphasis);
}

.work-file-context-menu > header small {
  color: var(--text-subtle);
  font-family: var(--font-mono);
  font-size: 11px;
}

.work-file-context-menu > button {
  display: flex;
  min-height: 32px;
  align-items: center;
  gap: var(--space-2);
  padding: 0 8px;
  color: var(--text-muted);
  font-size: var(--font-caption);
  text-align: left;
  background: transparent;
  border-radius: var(--radius-control);
}

.work-file-context-menu > button:hover,
.work-file-context-menu > button:focus-visible {
  color: var(--text);
  background: var(--hover-bg);
  outline: none;
}

.search-empty {
  margin: 0;
  padding: 15px 10px;
  color: #999f9a;
  font-size: 11px;
  text-align: center;
}

.search-results__status {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  padding: var(--space-2) var(--space-3);
  color: var(--text-subtle);
  font-size: var(--font-caption);
}

.toolbar-actions {
  display: flex;
  flex: 0 0 auto;
  align-items: center;
  gap: 8px;
}

.toolbar-icon {
  position: relative;
  display: grid;
  width: 30px;
  height: 30px;
  padding: 0;
  color: #737a74;
  background: transparent;
  border-radius: 7px;
  place-items: center;
}

.toolbar-icon:hover:not(:disabled) {
  color: #3e4540;
  background: rgb(31 41 38 / 5%);
}

.toolbar-icon:disabled {
  opacity: 0.38;
}

.sidebar-toggle-button {
  color: var(--text);
}

.notification-dot {
  position: absolute;
  top: 7px;
  right: 7px;
  width: 4px;
  height: 4px;
  background: var(--coral);
  border: 1px solid var(--canvas-raised);
  border-radius: 50%;
}

.notification-area {
  position: relative;
}

.search-history-area {
  position: relative;
}

.search-history-panel {
  right: -42px;
  width: min(390px, calc(100vw - 24px));
}

.search-history-list {
  display: flex;
  min-height: 0;
  padding: 6px;
  overflow-y: auto;
  flex-direction: column;
}

.search-history-item {
  display: grid;
  width: 100%;
  grid-template-columns: 32px minmax(0, 1fr) auto;
  align-items: start;
  gap: var(--space-2);
  padding: var(--space-2);
  color: var(--text);
  text-align: left;
  background: transparent;
  border-radius: var(--radius-control);
}

.search-history-item:hover {
  background: var(--hover-bg);
}

.search-history-item__icon {
  display: grid;
  width: 30px;
  height: 30px;
  color: var(--accent);
  background: var(--accent-soft);
  border-radius: var(--radius-control);
  place-items: center;
}

.search-history-item__icon--visual {
  background: transparent;
}

.search-history-item__copy {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 2px;
}

.search-history-item__copy strong,
.search-history-item__copy small,
.search-history-item__copy > span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.search-history-item__copy strong {
  color: var(--text);
  font-size: var(--font-caption);
  font-weight: var(--weight-emphasis);
}

.search-history-item__copy small {
  color: var(--accent);
  font-size: var(--font-caption);
}

.search-history-item__copy > span {
  color: var(--text-subtle);
  font-size: var(--font-caption);
}

.search-history-item time {
  color: var(--text-subtle);
  font-family: var(--font-mono);
  font-size: var(--font-caption);
  white-space: nowrap;
}

.notification-badge {
  position: absolute;
  top: 1px;
  right: -2px;
  display: grid;
  min-width: 15px;
  height: 15px;
  padding: 0 4px;
  color: #ffffff;
  font-family: var(--font-mono);
  font-size: 11px;
  font-weight: var(--weight-emphasis);
  line-height: 1;
  background: var(--system-red);
  border: 1.5px solid var(--canvas-raised);
  border-radius: 999px;
  place-items: center;
}

.notification-center {
  position: absolute;
  z-index: 90;
  top: calc(100% + 9px);
  right: -42px;
  display: flex;
  width: min(370px, calc(100vw - 24px));
  max-height: min(480px, calc(100vh - 120px));
  flex-direction: column;
  overflow: hidden;
  color: var(--text);
  background: color-mix(
    in srgb,
    var(--canvas-raised) 97%,
    transparent
  );
  border: 1px solid var(--line);
  border-radius: 12px;
  box-shadow:
    0 22px 56px rgb(0 0 0 / 18%),
    0 2px 8px rgb(0 0 0 / 6%);
  backdrop-filter: blur(24px) saturate(1.15);
}

.notification-center__header {
  display: flex;
  min-height: 58px;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  padding: 10px 14px 9px 16px;
  border-bottom: 1px solid var(--line-soft);
}

.notification-center__header > div {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 2px;
}

.notification-center__header strong {
  color: var(--text);
  font-size: var(--font-body);
  font-weight: var(--weight-emphasis);
}

.notification-center__header small {
  color: var(--text-subtle);
  font-size: var(--font-caption);
}

.notification-center__header button {
  display: inline-flex;
  height: 26px;
  flex: 0 0 auto;
  align-items: center;
  gap: 5px;
  padding: 0 8px;
  color: var(--system-blue);
  font-size: var(--font-caption);
  background: transparent;
  border-radius: 6px;
}

.notification-center__header button:hover {
  background: color-mix(
    in srgb,
    var(--system-blue) 8%,
    transparent
  );
}

.notification-center__list {
  min-height: 0;
  padding: 6px;
  overflow-y: auto;
}

.notification-center__empty {
  display: flex;
  min-height: 150px;
  align-items: center;
  justify-content: center;
  flex-direction: column;
  gap: 9px;
  margin: 0;
  color: var(--text-subtle);
  font-size: var(--font-caption);
}

.notification-center__empty > span {
  display: grid;
  width: 38px;
  height: 38px;
  color: var(--text-subtle);
  background: var(--canvas);
  border: 1px solid var(--line-soft);
  border-radius: 10px;
  place-items: center;
}

.notification-item {
  position: relative;
  display: grid;
  width: 100%;
  grid-template-columns: 34px minmax(0, 1fr) 8px;
  align-items: start;
  gap: 10px;
  padding: 10px;
  color: var(--text);
  text-align: left;
  background: transparent;
  border-radius: 8px;
}

.notification-item:hover {
  background: var(--hover-bg);
}

.notification-item--unread {
  background: color-mix(
    in srgb,
    var(--system-blue) 5%,
    transparent
  );
}

.notification-item__icon {
  display: grid;
  width: 34px;
  height: 34px;
  color: var(--system-blue);
  background: color-mix(
    in srgb,
    var(--system-blue) 10%,
    var(--canvas-raised)
  );
  border-radius: 9px;
  place-items: center;
}

.notification-item__copy {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 4px;
}

.notification-item__copy > span {
  display: flex;
  min-width: 0;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px;
}

.notification-item__copy strong {
  overflow: hidden;
  color: var(--text);
  font-size: var(--font-caption);
  font-weight: var(--weight-emphasis);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.notification-item__copy time {
  flex: 0 0 auto;
  color: var(--text-subtle);
  font-family: var(--font-mono);
  font-size: 11px;
}

.notification-item__copy small {
  display: -webkit-box;
  overflow: hidden;
  color: var(--text-muted);
  font-size: var(--font-caption);
  line-height: var(--line-caption);
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.notification-item > i {
  width: 6px;
  height: 6px;
  margin-top: 5px;
  background: var(--system-blue);
  border-radius: 50%;
}

.profile-area {
  position: relative;
}

.profile-trigger {
  display: grid;
  width: 34px;
  height: 34px;
  padding: 0;
  color: #667069;
  background: transparent;
  border-radius: 50%;
  place-items: center;
}

.profile-trigger:hover {
  background: rgb(31 41 38 / 4%);
}

.profile-avatar {
  display: grid;
  width: 28px;
  height: 28px;
  overflow: hidden;
  flex: 0 0 auto;
  color: #eaf0ec;
  font-size: 11px;
  font-weight: 700;
  background:
    linear-gradient(145deg, #477564, #2c5143);
  border-radius: 50%;
  box-shadow: inset 0 0 0 1px rgb(255 255 255 / 12%);
  place-items: center;
}

.profile-avatar img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.profile-avatar--large {
  width: 34px;
  height: 34px;
  font-size: 12px;
}

.profile-popover {
  position: absolute;
  top: calc(100% + 7px);
  right: 0;
  display: flex;
  width: 190px;
  flex-direction: column;
  padding: 5px;
  background: rgb(253 252 250 / 98%);
  border: 1px solid rgb(31 41 38 / 10%);
  border-radius: 8px;
  box-shadow: 0 18px 42px rgb(31 41 38 / 15%);
  backdrop-filter: blur(20px);
}

.profile-popover__heading {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 8px 12px;
  margin-bottom: 4px;
  border-bottom: 1px solid var(--line-soft);
}

.profile-popover__heading div {
  display: flex;
  min-width: 0;
  flex: 1;
  flex-direction: column;
}

.profile-popover__heading strong {
  color: #393f3b;
  font-size: 11px;
}

.profile-popover__heading small {
  overflow: hidden;
  color: #979d98;
  font-size: 11px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.profile-popover > button {
  display: flex;
  height: 32px;
  align-items: center;
  gap: 9px;
  padding: 0 8px;
  color: #5d655f;
  font-size: 11px;
  text-align: left;
  background: transparent;
  border-radius: 5px;
}

.profile-popover > button:hover {
  color: #27312b;
  background: rgb(31 41 38 / 5%);
}

.profile-popover > button:last-child {
  color: #9c5040;
}

.sidebar-account {
  position: relative;
  display: grid;
  min-width: 0;
  flex: 0 0 auto;
  grid-template-columns: minmax(0, 1fr) 34px;
  align-items: center;
  gap: 4px;
  margin-top: 12px;
  padding: 6px;
  background: color-mix(
    in srgb,
    var(--text) 4%,
    transparent
  );
  border: 1px solid var(--line-soft);
  border-radius: 12px;
}

.sidebar-profile-area {
  position: static;
  min-width: 0;
}

.profile-trigger.sidebar-profile-trigger {
  display: flex;
  width: 100%;
  height: 42px;
  align-items: center;
  justify-content: flex-start;
  gap: 9px;
  padding: 4px 6px;
  text-align: left;
  border-radius: 9px;
}

.profile-trigger.sidebar-profile-trigger:hover {
  background: color-mix(
    in srgb,
    var(--text) 4%,
    transparent
  );
}

.sidebar-profile-avatar {
  width: 34px;
  height: 34px;
  font-size: 12px;
}

.sidebar-profile-copy {
  display: flex;
  min-width: 0;
  flex: 1;
  flex-direction: column;
  gap: 1px;
}

.sidebar-profile-copy strong,
.sidebar-profile-copy small {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.sidebar-profile-copy strong {
  color: var(--text);
  font-size: 13px;
  font-weight: var(--weight-emphasis);
  line-height: 18px;
}

.sidebar-profile-copy small {
  color: var(--text-subtle);
  font-size: 11px;
  line-height: 15px;
}

.sidebar-profile-chevron {
  flex: 0 0 auto;
  color: var(--text-subtle);
}

.profile-popover.sidebar-profile-popover {
  z-index: 30;
  top: auto;
  right: 0;
  bottom: calc(100% + 8px);
  left: 0;
  width: auto;
}

.sidebar-settings-button {
  display: grid;
  width: 34px;
  height: 34px;
  padding: 0;
  color: var(--text-muted);
  background: transparent;
  border-radius: 8px;
  place-items: center;
}

.sidebar-settings-button:hover {
  color: var(--text);
  background: color-mix(
    in srgb,
    var(--text) 5%,
    transparent
  );
}

.mobile-menu-trigger {
  display: none;
  width: 28px;
  height: 28px;
  padding: 0;
  color: var(--text-muted);
  background: transparent;
  border-radius: 6px;
  place-items: center;
  -webkit-app-region: no-drag;
}

.content-scroll {
  min-height: 0;
  flex: 1;
  overflow-y: auto;
  overscroll-behavior: contain;
}

.content-scroll--codex {
  overflow: hidden;
}

.content-frame {
  width: min(100%, 1130px);
  padding: 34px 38px 48px;
  margin: 0 auto;
}

.content-frame.content-frame--codex {
  width: 100%;
  height: 100%;
  padding: 0;
}

.content-frame.content-frame--database {
  width: 100%;
  max-width: none;
  padding: 26px 24px 40px;
}

.content-frame.content-frame--mail {
  display: flex;
  height: 100%;
  flex-direction: column;
  padding: 20px 38px;
  overflow: hidden;
}

.content-frame.content-frame--mail .page-heading {
  display: none;
}

.content-frame.content-frame--mail .mail-workspace {
  min-height: 0;
  flex: 1;
  height: auto;
}

.content-frame.content-frame--jenkins {
  display: flex;
  height: 100%;
  flex-direction: column;
  overflow: hidden;
}

.content-frame.content-frame--codeReviews {
  display: flex;
  height: 100%;
  flex-direction: column;
  overflow: hidden;
  padding-bottom: 24px;
}

/* Page heading */
.page-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 28px;
  padding-bottom: 24px;
}

.page-heading--workbench {
  align-items: center;
  gap: var(--space-6);
  padding-bottom: 19px;
}

.page-heading__wellness {
  width: 100%;
  min-width: 0;
  margin-left: auto;
}

.page-heading--workbench h1 {
  font-size: clamp(27px, 2.5vw, 32px);
}

.page-heading--workbench .page-heading__copy > p:last-child {
  margin-top: 8px;
}

.page-heading__copy {
  min-width: 0;
}

.page-eyebrow {
  margin: 0 0 9px;
  color: #829188;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.13em;
}

.page-heading h1 {
  margin: 0;
  color: #1f2722;
  font-family: var(--font-sans);
  font-size: clamp(27px, 2.8vw, 36px);
  font-weight: 620;
  letter-spacing: 0;
  line-height: 1.18;
}

.page-heading__copy > p:last-child {
  margin: 10px 0 0;
  color: #777e78;
  font-size: 12px;
}

.page-heading__actions {
  display: flex;
  flex: 0 0 auto;
  align-items: center;
  gap: 8px;
}

@media (max-width: 1180px) {
  .page-heading--workbench {
    align-items: stretch;
    flex-direction: column;
    gap: var(--space-3);
  }

  .page-heading__wellness {
    margin-left: 0;
  }
}

.ghost-action,
.primary-action {
  display: inline-flex;
  height: 34px;
  align-items: center;
  justify-content: center;
  gap: 7px;
  padding: 0 12px;
  font-size: 11px;
  font-weight: 600;
  border-radius: 7px;
  transition:
    background 140ms ease,
    transform 140ms ease,
    box-shadow 140ms ease;
}

.ghost-action {
  color: #6f7771;
  background: transparent;
  border: 1px solid rgb(31 41 38 / 10%);
}

.ghost-action:hover {
  color: #424944;
  background: rgb(31 41 38 / 3%);
}

.primary-action {
  padding: 0 14px;
  color: #f6f9f7;
  background: #2e5345;
  box-shadow:
    0 1px 2px rgb(22 44 35 / 15%),
    inset 0 1px 0 rgb(255 255 255 / 9%);
}

.primary-action:hover {
  background: #24473a;
  box-shadow:
    0 4px 12px rgb(22 44 35 / 12%),
    inset 0 1px 0 rgb(255 255 255 / 9%);
  transform: translateY(-1px);
}

/* Overview */
.overview {
  animation: content-arrive 260ms ease both;
}

.day-summary {
  display: grid;
  min-height: 68px;
  grid-template-columns: repeat(3, auto) minmax(180px, 1fr);
  align-items: center;
  gap: 30px;
  padding: 13px 18px;
  background: #f2f1ed;
  border: 1px solid rgb(31 41 38 / 6%);
  border-radius: 8px;
}

.summary-metric {
  display: flex;
  align-items: baseline;
  gap: 7px;
  white-space: nowrap;
}

.summary-metric strong {
  color: #303934;
  font-family: var(--font-sans);
  font-size: 22px;
  font-weight: 580;
  font-variant-numeric: tabular-nums;
}

.summary-metric span {
  color: #818882;
  font-size: 11px;
}

.task-progress {
  display: flex;
  min-width: 0;
  align-items: center;
  gap: 13px;
  padding-left: 24px;
  border-left: 1px solid rgb(31 41 38 / 9%);
}

.task-progress__copy {
  display: flex;
  align-items: baseline;
  gap: 6px;
  white-space: nowrap;
}

.task-progress__copy span {
  color: #7e8580;
  font-size: 11px;
}

.task-progress__copy strong {
  color: #4d5a53;
  font-size: 11px;
  font-variant-numeric: tabular-nums;
}

.task-progress__track {
  width: 100%;
  height: 4px;
  overflow: hidden;
  background: rgb(31 41 38 / 8%);
  border-radius: 999px;
}

.task-progress__track span {
  display: block;
  height: 100%;
  background: var(--accent);
  border-radius: inherit;
  transition: width 300ms ease;
}

.overview-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 306px;
  align-items: start;
  gap: 38px;
  margin-top: 29px;
}

.overview-primary {
  min-width: 0;
}

.dashboard-section {
  padding-bottom: 29px;
  border-bottom: 1px solid var(--line);
}

.dashboard-section + .dashboard-section {
  padding-top: 27px;
}

.section-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  margin-bottom: 12px;
}

.section-eyebrow {
  margin: 0 0 6px;
  color: #97a098;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.13em;
}

.section-heading h2,
.rail-heading h2,
.notes-editor h2,
.calendar-board__header h2,
.projects-header h2,
.favorites-heading h2 {
  margin: 0;
  color: #29302c;
  font-family: var(--font-sans);
  font-size: 16px;
  font-weight: 620;
  letter-spacing: 0;
  line-height: 1.3;
}

.section-link {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 5px 0;
  color: #89908a;
  font-size: 11px;
  background: transparent;
}

.section-link:hover {
  color: var(--accent);
}

.task-list {
  display: flex;
  flex-direction: column;
}

.task-composer {
  display: flex;
  height: 36px;
  align-items: center;
  gap: 9px;
  padding: 0 10px;
  margin-top: 9px;
  color: #9aa09b;
  border: 1px dashed rgb(31 41 38 / 14%);
  border-radius: 7px;
  transition:
    background 140ms ease,
    border-color 140ms ease;
}

.task-composer:focus-within {
  background: rgb(255 255 255 / 50%);
  border-color: rgb(47 111 94 / 38%);
}

.task-composer input {
  width: 100%;
  height: 100%;
  padding: 0;
  font-size: 11px;
  background: transparent;
  border: 0;
}

.task-composer kbd {
  color: #a8ada9;
  font-family: inherit;
  font-size: 11px;
}

.recent-notes {
  display: flex;
  flex-direction: column;
}

.recent-note {
  display: grid;
  min-height: 65px;
  grid-template-columns: 3px minmax(0, 1fr) auto;
  align-items: center;
  gap: 13px;
  padding: 10px 2px;
  border-bottom: 1px solid var(--line-soft);
}

.recent-note:last-child {
  border-bottom: 0;
}

.note-tone {
  width: 3px;
  height: 28px;
  border-radius: 999px;
}

.note-tone--sage {
  background: #86a792;
}

.note-tone--sand {
  background: #c7a66b;
}

.note-tone--rose {
  background: #cf8a77;
}

.recent-note div {
  min-width: 0;
}

.recent-note h3 {
  margin: 0;
  color: #3c433e;
  font-size: 11px;
  font-weight: 620;
}

.recent-note p {
  overflow: hidden;
  margin: 4px 0 0;
  color: #8d948e;
  font-size: 11px;
  line-height: 1.5;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.recent-note time {
  align-self: start;
  padding-top: 3px;
  color: #a2a8a3;
  font-size: 11px;
  white-space: nowrap;
}

.note-composer {
  position: relative;
  margin-top: 11px;
}

.note-composer textarea {
  display: block;
  width: 100%;
  min-height: 66px;
  resize: vertical;
  padding: 11px 82px 11px 12px;
  color: #4b534d;
  font-size: 11px;
  line-height: 1.6;
  background: #f5f4f1;
  border: 1px solid transparent;
  border-radius: 7px;
  transition:
    background 140ms ease,
    border-color 140ms ease;
}

.note-composer textarea:focus {
  background: #fff;
  border-color: rgb(47 111 94 / 25%);
  box-shadow: var(--focus-ring);
}

.note-composer button {
  position: absolute;
  right: 9px;
  bottom: 9px;
  height: 27px;
  padding: 0 10px;
  color: #fff;
  font-size: 11px;
  font-weight: 600;
  background: var(--accent);
  border-radius: 5px;
}

.note-composer button:disabled {
  background: #b5bbb6;
}

.overview-rail {
  min-width: 0;
}

.focus-card {
  padding: 19px 20px 17px;
  color: #edf3ef;
  background:
    linear-gradient(145deg, rgb(255 255 255 / 5%), transparent 58%),
    #263f35;
  border-radius: 8px;
  box-shadow:
    0 8px 24px rgb(34 58 48 / 12%),
    inset 0 1px 0 rgb(255 255 255 / 7%);
}

.focus-card__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  color: #c6d4cc;
  font-size: 11px;
  font-weight: 600;
}

.focus-card__state {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  color: #9db8a9;
  font-size: 11px;
  font-weight: 500;
}

.focus-card__state span {
  width: 5px;
  height: 5px;
  background: #8bb69f;
  border-radius: 50%;
}

.focus-clock {
  display: grid;
  padding: 19px 0 15px;
  place-items: center;
}

.focus-dial {
  display: grid;
  width: 122px;
  height: 122px;
  padding: 5px;
  border-radius: 50%;
  place-items: center;
}

.focus-dial__inner {
  display: flex;
  width: 100%;
  height: 100%;
  align-items: center;
  justify-content: center;
  flex-direction: column;
  background: #263f35;
  border-radius: 50%;
  box-shadow: inset 0 0 0 1px rgb(255 255 255 / 3%);
}

.focus-dial__inner strong {
  font-family: var(--font-sans);
  font-size: 27px;
  font-weight: 480;
  font-variant-numeric: tabular-nums;
  letter-spacing: 0;
}

.focus-dial__inner span {
  margin-top: 4px;
  color: #91a79b;
  font-size: 11px;
}

.focus-controls {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 9px;
}

.focus-controls button {
  display: grid;
  width: 31px;
  height: 31px;
  padding: 0;
  color: #bdcec4;
  background: rgb(255 255 255 / 7%);
  border-radius: 50%;
  place-items: center;
}

.focus-controls button:hover {
  color: #fff;
  background: rgb(255 255 255 / 12%);
}

.focus-controls .focus-controls__primary {
  width: 39px;
  height: 39px;
  color: #263f35;
  background: #e1ece5;
}

.focus-controls .focus-controls__primary:hover {
  color: #1c3128;
  background: #f2f7f4;
}

.focus-card > p {
  overflow: hidden;
  margin: 13px 0 0;
  color: #99ad9f;
  font-size: 11px;
  text-align: center;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.rail-section {
  padding: 25px 1px 0;
  margin-top: 23px;
  border-top: 1px solid var(--line);
}

.rail-heading {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: 15px;
}

.rail-heading p {
  margin: 0 0 5px;
  color: #9aa19b;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.1em;
}

.rail-heading h2 {
  font-size: 13px;
}

.rail-heading > svg {
  color: #8d948e;
}

.rail-icon {
  display: grid;
  width: 25px;
  height: 25px;
  padding: 0;
  color: #929993;
  background: transparent;
  border-radius: 6px;
  place-items: center;
}

.rail-icon:hover {
  color: #464e48;
  background: rgb(31 41 38 / 5%);
}

.week-strip {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  gap: 4px;
}

.week-strip button {
  display: flex;
  min-width: 0;
  height: 55px;
  align-items: center;
  justify-content: center;
  flex-direction: column;
  gap: 6px;
  padding: 0;
  color: #8d948f;
  background: transparent;
  border-radius: 7px;
}

.week-strip button:hover {
  background: rgb(31 41 38 / 4%);
}

.week-strip span {
  font-size: 11px;
}

.week-strip strong {
  color: #555d57;
  font-size: 11px;
  font-weight: 560;
  font-variant-numeric: tabular-nums;
}

.week-strip .week-day--today {
  color: #f2f7f4;
  background: var(--accent);
}

.week-strip .week-day--today:hover {
  background: var(--accent-strong);
}

.week-strip .week-day--today strong {
  color: #fff;
}

.agenda-list {
  display: flex;
  flex-direction: column;
}

.agenda-item {
  display: grid;
  min-height: 54px;
  grid-template-columns: 36px 2px minmax(0, 1fr);
  align-items: start;
  gap: 11px;
  padding: 8px 0;
}

.agenda-item time {
  padding-top: 2px;
  color: #8b928c;
  font-size: 11px;
  font-variant-numeric: tabular-nums;
}

.agenda-item__line {
  width: 2px;
  height: 30px;
  border-radius: 999px;
}

.agenda-item__line--green {
  background: #80a58f;
}

.agenda-item__line--coral {
  background: #d38b77;
}

.agenda-item__line--amber {
  background: #c7a266;
}

.agenda-item h3 {
  margin: 0;
  color: #414944;
  font-size: 11px;
  font-weight: 600;
  line-height: 1.4;
}

.agenda-item p {
  margin: 3px 0 0;
  color: #949b95;
  font-size: 11px;
  line-height: 1.4;
}

.project-mini-list {
  display: flex;
  flex-direction: column;
  gap: 13px;
}

.project-mini-list > div {
  display: grid;
  grid-template-columns: 7px minmax(0, 1fr) auto;
  align-items: center;
  gap: 9px;
}

.project-color {
  width: 7px;
  height: 7px;
  border-radius: 2px;
}

.project-color--green {
  background: #729884;
}

.project-color--coral {
  background: #ce816c;
}

.project-color--amber {
  background: #c4a05f;
}

.project-mini-list > div > div {
  min-width: 0;
}

.project-mini-list span:not(.project-color) {
  display: block;
  overflow: hidden;
  color: #5b635d;
  font-size: 11px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.project-mini-list strong {
  color: #888f89;
  font-size: 11px;
  font-weight: 560;
  font-variant-numeric: tabular-nums;
}

.mini-progress {
  height: 2px;
  margin-top: 6px;
  overflow: hidden;
  background: rgb(31 41 38 / 8%);
  border-radius: 999px;
}

.mini-progress span {
  height: 100%;
  background: #718e7f;
  border-radius: inherit;
}

/* Tasks */
.content-section {
  min-height: 390px;
  padding-top: 4px;
  animation: content-arrive 260ms ease both;
}

.section-heading--bordered {
  padding-bottom: 17px;
  border-bottom: 1px solid var(--line);
}

.segmented-control {
  display: flex;
  gap: 2px;
  padding: 2px;
  background: #efefeb;
  border-radius: 7px;
}

.segmented-control button {
  height: 25px;
  padding: 0 10px;
  color: #8a918b;
  font-size: 11px;
  background: transparent;
  border-radius: 5px;
}

.segmented-control button.active {
  color: #38413b;
  font-weight: 600;
  background: #fff;
  box-shadow: 0 1px 2px rgb(31 41 38 / 8%);
}

.task-list--roomy {
  padding-top: 3px;
}

.task-composer--roomy {
  height: 42px;
  margin-top: 18px;
  padding: 0 8px 0 12px;
  border-style: solid;
}

.task-composer--roomy button {
  height: 27px;
  padding: 0 11px;
  margin-left: auto;
  color: #fff;
  font-size: 11px;
  font-weight: 600;
  background: var(--accent);
  border-radius: 5px;
}

.task-composer--roomy button:disabled {
  background: #b5bbb6;
}

.empty-state {
  display: flex;
  min-height: 180px;
  align-items: center;
  justify-content: center;
  flex-direction: column;
  gap: 10px;
  color: #a0a7a1;
}

.empty-state p {
  margin: 0;
  font-size: 11px;
}

/* Notes */
.notes-page {
  animation: content-arrive 260ms ease both;
}

.notes-editor {
  overflow: hidden;
  background: #f2f1ed;
  border: 1px solid rgb(31 41 38 / 6%);
  border-radius: 8px;
}

.notes-editor__heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px 18px 3px;
  color: #89928b;
}

.notes-editor h2 {
  font-size: 14px;
}

.notes-editor textarea {
  display: block;
  width: 100%;
  min-height: 92px;
  resize: vertical;
  padding: 13px 18px;
  color: #424a44;
  font-size: 11px;
  line-height: 1.7;
  background: transparent;
  border: 0;
}

.notes-editor__footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 14px;
  border-top: 1px solid rgb(31 41 38 / 6%);
}

.notes-editor__footer > span {
  color: #9ca29d;
  font-size: 11px;
}

.notes-editor__footer button {
  display: inline-flex;
  height: 29px;
  align-items: center;
  gap: 5px;
  padding: 0 11px;
  color: #fff;
  font-size: 11px;
  font-weight: 600;
  background: var(--accent);
  border-radius: 6px;
}

.notes-editor__footer button:disabled {
  background: #b6bcb7;
}

.notes-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
  margin-top: 18px;
}

.note-card {
  position: relative;
  min-height: 154px;
  padding: 17px;
  overflow: hidden;
  background: #f4f3ef;
  border: 1px solid transparent;
  border-radius: 8px;
  transition:
    border-color 150ms ease,
    transform 150ms ease,
    box-shadow 150ms ease;
}

.note-card::after {
  position: absolute;
  top: 0;
  bottom: 0;
  left: 0;
  width: 3px;
  content: "";
}

.note-card--sage::after {
  background: #86a792;
}

.note-card--sand::after {
  background: #c7a66b;
}

.note-card--rose::after {
  background: #cf8a77;
}

.note-card:hover {
  background: #f8f7f4;
  border-color: rgb(31 41 38 / 8%);
  box-shadow: 0 6px 18px rgb(31 41 38 / 6%);
  transform: translateY(-1px);
}

.note-card__top {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.note-card__type {
  color: #99a09a;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.12em;
}

.note-card time {
  color: #a1a7a2;
  font-size: 11px;
}

.note-card h3 {
  margin: 15px 0 7px;
  color: #3d463f;
  font-size: 12px;
  font-weight: 620;
}

.note-card p {
  display: -webkit-box;
  overflow: hidden;
  margin: 0;
  color: #79817a;
  font-size: 11px;
  line-height: 1.65;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 3;
}

.note-card > button {
  position: absolute;
  right: 13px;
  bottom: 12px;
  display: grid;
  width: 25px;
  height: 25px;
  padding: 0;
  color: #909791;
  background: transparent;
  border-radius: 5px;
  place-items: center;
}

.note-card > button:hover {
  color: var(--accent);
  background: rgb(47 111 94 / 7%);
}

/* Calendar */
.calendar-page {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 280px;
  gap: 28px;
  animation: content-arrive 260ms ease both;
}

.calendar-board {
  overflow: hidden;
  background: #f2f1ed;
  border: 1px solid rgb(31 41 38 / 6%);
  border-radius: 8px;
}

.calendar-board__header {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  padding: 18px 18px 14px;
}

.calendar-board__header span {
  color: #929993;
  font-size: 11px;
  font-variant-numeric: tabular-nums;
}

.calendar-week-head {
  display: grid;
  grid-template-columns: repeat(7, minmax(40px, 1fr));
  padding: 0 8px;
}

.calendar-week-head > div {
  display: flex;
  height: 51px;
  align-items: center;
  justify-content: center;
  flex-direction: column;
  gap: 4px;
  color: #979e98;
  border-bottom: 1px solid rgb(31 41 38 / 7%);
}

.calendar-week-head span {
  font-size: 11px;
}

.calendar-week-head strong {
  display: grid;
  width: 23px;
  height: 23px;
  color: #5e665f;
  font-size: 11px;
  font-weight: 560;
  border-radius: 50%;
  place-items: center;
}

.calendar-week-head .calendar-day--today {
  color: var(--accent);
}

.calendar-week-head .calendar-day--today strong {
  color: white;
  background: var(--accent);
}

.calendar-grid {
  display: grid;
  min-height: 260px;
  grid-template-columns: repeat(7, minmax(40px, 1fr));
  padding: 0 8px 8px;
}

.calendar-grid > div {
  min-width: 0;
  padding: 7px 4px;
  border-right: 1px solid rgb(31 41 38 / 5%);
}

.calendar-grid > div:last-child {
  border-right: 0;
}

.calendar-grid > div.calendar-day--today {
  background: rgb(255 255 255 / 36%);
}

.calendar-event {
  display: block;
  overflow: hidden;
  padding: 5px 6px;
  margin-bottom: 5px;
  font-size: 11px;
  line-height: 1.4;
  text-overflow: ellipsis;
  white-space: nowrap;
  border-left: 2px solid;
  border-radius: 3px;
}

.calendar-event--green {
  color: #476c59;
  background: #dfe9e2;
  border-color: #71977f;
}

.calendar-event--coral {
  color: #915846;
  background: #f0e1dc;
  border-color: #cc7d66;
}

.calendar-event--amber {
  color: #826430;
  background: #ede4d3;
  border-color: #b8924e;
}

.calendar-agenda {
  padding-top: 4px;
}

.calendar-agenda .section-heading {
  padding-bottom: 16px;
  border-bottom: 1px solid var(--line);
}

.calendar-agenda__count {
  display: grid;
  width: 23px;
  height: 23px;
  color: #788079;
  font-size: 11px;
  background: #efefeb;
  border-radius: 5px;
  place-items: center;
}

.agenda-list--large .agenda-item {
  min-height: 69px;
  padding-top: 14px;
}

.agenda-list--large .agenda-item__line {
  height: 37px;
}

/* Projects */
.projects-page {
  animation: content-arrive 260ms ease both;
}

.projects-header,
.favorites-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  padding: 5px 0 17px;
  border-bottom: 1px solid var(--line);
}

.projects-header > span {
  color: #989f99;
  font-size: 11px;
}

.project-list {
  display: flex;
  flex-direction: column;
}

.project-row {
  display: grid;
  min-height: 80px;
  grid-template-columns: 38px minmax(0, 1fr) minmax(120px, 210px) 28px;
  align-items: center;
  gap: 13px;
  padding: 10px 2px;
  border-bottom: 1px solid var(--line-soft);
}

.project-row__mark {
  display: grid;
  width: 36px;
  height: 36px;
  font-size: 12px;
  font-weight: 650;
  border-radius: 7px;
  place-items: center;
}

.project-row__mark--green {
  color: #3d6552;
  background: #dfeae3;
}

.project-row__mark--coral {
  color: #935a48;
  background: #f0e1dc;
}

.project-row__mark--amber {
  color: #80632e;
  background: #ede4d3;
}

.project-row__copy {
  min-width: 0;
}

.project-row__copy h3 {
  margin: 0;
  color: #3b433d;
  font-size: 11px;
  font-weight: 600;
}

.project-row__copy p {
  margin: 4px 0 0;
  color: #959c96;
  font-size: 11px;
}

.project-row__progress {
  display: flex;
  align-items: center;
  gap: 10px;
}

.project-row__progress > div {
  width: 100%;
  height: 4px;
  overflow: hidden;
  background: rgb(31 41 38 / 8%);
  border-radius: 999px;
}

.project-row__progress > div span {
  display: block;
  height: 100%;
  background: #73907f;
  border-radius: inherit;
}

.project-row__progress strong {
  color: #7f8781;
  font-size: 11px;
  font-weight: 550;
  font-variant-numeric: tabular-nums;
}

.project-row > button {
  display: grid;
  width: 27px;
  height: 27px;
  padding: 0;
  color: #979e98;
  background: transparent;
  border-radius: 5px;
  place-items: center;
}

.project-row > button:hover {
  color: var(--accent);
  background: rgb(47 111 94 / 7%);
}

/* Favorites */
.favorites-page {
  animation: content-arrive 260ms ease both;
}

.favorites-heading button {
  display: inline-flex;
  height: 30px;
  align-items: center;
  gap: 6px;
  padding: 0 10px;
  color: #657068;
  font-size: 11px;
  background: #efefeb;
  border-radius: 6px;
}

.bookmark-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
  margin-top: 18px;
}

.bookmark-card {
  position: relative;
  display: flex;
  min-height: 120px;
  align-items: flex-start;
  gap: 12px;
  padding: 16px;
  color: inherit;
  text-decoration: none;
  background: #f2f1ed;
  border: 1px solid transparent;
  border-radius: 8px;
  transition:
    border-color 150ms ease,
    transform 150ms ease,
    background 150ms ease;
}

.bookmark-card:hover {
  background: #f7f6f3;
  border-color: rgb(31 41 38 / 8%);
  transform: translateY(-1px);
}

.bookmark-card__icon {
  display: grid;
  width: 32px;
  height: 32px;
  flex: 0 0 auto;
  color: #557264;
  background: #e3ebe6;
  border-radius: 7px;
  place-items: center;
}

.bookmark-card h3 {
  margin: 1px 0 5px;
  color: #3d453f;
  font-size: 11px;
  font-weight: 600;
}

.bookmark-card p {
  margin: 0;
  color: #929993;
  font-size: 11px;
}

.bookmark-card__category {
  position: absolute;
  bottom: 14px;
  left: 16px;
  color: #9ca29d;
  font-size: 11px;
}

/* Settings */
.settings-page {
  display: grid;
  width: 100%;
  max-width: 1120px;
  margin: 0 auto;
  grid-template-columns: minmax(190px, 220px) minmax(0, 1fr);
  align-items: start;
  gap: var(--space-6);
  animation: content-arrive var(--duration-window) var(--ease-apple) both;
}

.settings-sidebar {
  position: sticky;
  top: var(--space-4);
  display: flex;
  max-height: calc(100dvh - 120px);
  padding: var(--space-4);
  overflow: hidden;
  flex-direction: column;
  gap: var(--space-4);
  background: var(--canvas-raised);
  border: 1px solid var(--line-soft);
  border-radius: var(--radius-panel);
  box-shadow: var(--shadow-panel);
}

.settings-sidebar__heading h1 {
  margin: 0;
  color: var(--text);
  font-size: 20px;
  font-weight: var(--weight-strong);
  line-height: 1.25;
}

.settings-sidebar :deep(.ui-search-input) {
  width: 100%;
}

.settings-sidebar__groups {
  display: flex;
  min-height: 0;
  padding-right: 2px;
  overflow-y: auto;
  flex-direction: column;
  gap: var(--space-4);
  scrollbar-width: thin;
}

.settings-sidebar__group {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.settings-sidebar__group h2 {
  padding: 0 8px;
  margin: 0 0 4px;
  color: var(--text-subtle);
  font-size: 11px;
  font-weight: var(--weight-emphasis);
  line-height: 16px;
}

.settings-sidebar__group button {
  display: grid;
  width: 100%;
  min-height: 36px;
  grid-template-columns: 18px minmax(0, 1fr);
  align-items: center;
  gap: 8px;
  padding: 5px 8px;
  color: var(--text-muted);
  text-align: left;
  background: transparent;
  border: 0;
  border-radius: 7px;
  transition:
    color var(--duration-fast) var(--ease-apple),
    background var(--duration-fast) var(--ease-apple);
}

.settings-sidebar__group button:hover {
  color: var(--text);
  background: var(--hover-bg);
}

.settings-sidebar__group button > svg {
  color: var(--text-subtle);
}

.settings-sidebar__group button > span {
  display: block;
  min-width: 0;
}

.settings-sidebar__group button strong {
  display: block;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.settings-sidebar__group button strong {
  color: inherit;
  font-size: var(--font-body);
  font-weight: var(--weight-emphasis);
}

.settings-sidebar__group .settings-sidebar__item--active {
  color: var(--text);
  background: var(--selection-bg);
}

.settings-sidebar__group
  .settings-sidebar__item--active
  > svg {
  color: var(--accent);
}

.settings-sidebar__empty {
  padding: var(--space-3) 8px;
  margin: 0;
  color: var(--text-subtle);
  font-size: var(--font-caption);
  text-align: center;
}

.settings-content {
  display: flex;
  min-width: 0;
  max-width: 860px;
  scroll-margin-top: var(--space-4);
  flex-direction: column;
  gap: var(--space-4);
}

.settings-content__heading {
  padding: 0 2px var(--space-1);
}

.settings-content__heading h2 {
  margin: 0;
  color: var(--text);
  font-size: 28px;
  font-weight: var(--weight-strong);
  line-height: 1.25;
}

.settings-content__heading p {
  margin: var(--space-2) 0 0;
  color: var(--text-muted);
  font-size: var(--font-body);
  line-height: var(--line-body);
}

@media (max-width: 900px) {
  .settings-page {
    grid-template-columns: minmax(0, 1fr);
    gap: var(--space-4);
  }

  .settings-sidebar {
    position: static;
    max-height: none;
    padding: var(--space-3);
    gap: var(--space-3);
  }

  .settings-sidebar__heading h1 {
    font-size: 18px;
  }

  .settings-sidebar__groups {
    padding: 0 0 2px;
    overflow-x: auto;
    overflow-y: hidden;
    flex-direction: row;
    gap: 4px;
  }

  .settings-sidebar__group {
    display: contents;
  }

  .settings-sidebar__group h2 {
    display: none;
  }

  .settings-sidebar__group button {
    width: auto;
    min-width: max-content;
    min-height: 36px;
    grid-template-columns: 16px auto;
    padding: 5px 8px;
  }

  .settings-content {
    max-width: none;
  }
}

@media (max-width: 600px) {
  .settings-page {
    gap: var(--space-3);
  }

  .settings-sidebar {
    padding: 10px;
  }

  .settings-content__heading h2 {
    font-size: 24px;
  }
}

.service-monitor__error,
.service-monitor__state {
  display: flex;
  min-height: 64px;
  align-items: center;
  justify-content: center;
  gap: var(--space-2);
  padding: var(--space-3) var(--space-4);
  margin: 0;
  color: var(--text-subtle);
  font-size: var(--font-caption);
}

.service-monitor__error {
  justify-content: flex-start;
  color: var(--system-red);
  background: color-mix(
    in srgb,
    var(--system-red) 5%,
    transparent
  );
  border-bottom: 1px solid var(--line-soft);
}

.service-monitor__list {
  display: flex;
  flex-direction: column;
}

.service-monitor__row {
  display: grid;
  min-height: 70px;
  align-items: center;
  grid-template-columns:
    auto minmax(140px, 1fr)
    minmax(300px, auto);
  gap: var(--space-4);
  padding: var(--space-3) var(--space-4);
  border-bottom: 1px solid var(--line-soft);
}

.service-monitor__row:last-child {
  border-bottom: 0;
}

.service-monitor__status {
  display: inline-flex;
  min-width: 64px;
  align-items: center;
  gap: 5px;
  color: var(--text-subtle);
  font-size: var(--font-caption);
}

.service-monitor__status i {
  width: 6px;
  height: 6px;
  flex: 0 0 auto;
  background: currentColor;
  border-radius: 50%;
}

.service-monitor__status--up {
  color: var(--system-green);
}

.service-monitor__copy {
  display: flex;
  min-width: 0;
  flex-direction: column;
}

.service-monitor__copy strong {
  color: var(--text);
  font-size: var(--font-body);
  font-weight: var(--weight-emphasis);
}

.service-monitor__copy span {
  margin-top: var(--space-1);
  overflow: hidden;
  color: var(--text-subtle);
  font-family: var(--font-mono);
  font-size: var(--font-caption);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.service-monitor__meta {
  display: grid;
  min-width: 0;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-4);
  margin: 0;
}

.service-monitor__meta > div {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 3px;
}

.service-monitor__meta dt {
  color: var(--text-subtle);
  font-size: var(--font-caption);
}

.service-monitor__meta dd {
  overflow: hidden;
  margin: 0;
  color: var(--text-muted);
  font-family: var(--font-mono);
  font-size: var(--font-caption);
  font-variant-numeric: tabular-nums;
  text-overflow: ellipsis;
  white-space: nowrap;
}

@media (max-width: 760px) {
  .service-monitor__row {
    grid-template-columns: auto minmax(0, 1fr);
    gap: var(--space-2) var(--space-3);
  }

  .service-monitor__meta {
    grid-column: 1 / -1;
    grid-template-columns: minmax(0, 1fr) minmax(0, 1.3fr);
  }
}

.setting-row__select {
  display: flex;
  width: 100%;
  flex-direction: row;
}

.setting-integration-icon {
  display: grid;
  width: 30px;
  height: 30px;
  flex: 0 0 auto;
  margin-top: 0;
  overflow: hidden;
  color: var(--asset-tile-icon);
  background: var(--asset-tile-bg);
  border: 1px solid var(--asset-tile-border);
  border-radius: var(--radius-control);
  place-items: center;
}

.setting-integration-icon--asset {
  background: transparent;
  border-color: transparent;
}

.setting-integration-icon--glyph {
  padding: 1px;
}

.setting-integration-icon img {
  display: block;
  width: 100%;
  height: 100%;
  border-radius: inherit;
  object-fit: contain;
}

.setting-integration-actions {
  flex: 0 0 auto;
  align-items: center;
  gap: var(--space-2);
  flex-direction: row;
}

.setting-integration-actions .setting-status {
  margin-top: 0;
  overflow: visible;
  text-overflow: clip;
}

.setting-version {
  flex: 0 0 auto;
  color: var(--text-muted) !important;
  font-family: var(--font-mono);
  font-size: var(--font-caption) !important;
  font-variant-numeric: tabular-nums;
}

.setting-status {
  flex: 0 0 auto;
  padding: 3px 7px;
  margin-top: 0 !important;
  color: var(--amber) !important;
  font-size: 11px !important;
  background: color-mix(in srgb, var(--system-orange) 12%, transparent);
  border-radius: 5px;
}

.setting-status--neutral {
  color: #69726b !important;
  background: #eceeeb;
}

.setting-status--success {
  color: var(--system-green) !important;
  background: color-mix(in srgb, var(--system-green) 11%, transparent);
}

/* Global feedback */
.app-toast {
  position: absolute;
  z-index: 50;
  bottom: calc(var(--app-footer-height) + var(--space-4));
  left: 50%;
  display: flex;
  height: 34px;
  align-items: center;
  gap: 7px;
  padding: 0 13px;
  color: #edf4ef;
  font-size: 11px;
  font-weight: 520;
  background: rgb(37 54 46 / 94%);
  border: 1px solid rgb(255 255 255 / 9%);
  border-radius: 8px;
  box-shadow: 0 10px 30px rgb(31 41 38 / 20%);
  backdrop-filter: blur(16px);
  transform: translateX(-50%);
}

.toast-enter-active,
.toast-leave-active {
  transition:
    opacity 170ms ease,
    transform 170ms ease;
}

.toast-enter-from,
.toast-leave-to {
  opacity: 0;
  transform: translate(-50%, 6px);
}

.sidebar-scrim {
  display: none;
}

@keyframes content-arrive {
  from {
    opacity: 0;
    transform: translateY(5px);
  }

  to {
    opacity: 1;
    transform: translateY(0);
  }
}

@media (max-width: 1100px) {
  .content-frame {
    padding-right: 28px;
    padding-left: 28px;
  }

  .overview-layout {
    grid-template-columns: minmax(0, 1fr) 270px;
    gap: 27px;
  }

  .day-summary {
    gap: 20px;
  }

  .calendar-page {
    grid-template-columns: minmax(0, 1fr) 250px;
    gap: 20px;
  }
}

@media (max-width: 900px) {
  .desktop-stage {
    padding: 0;
  }

  .workbench-window {
    height: 100%;
    border: 0;
    border-radius: 0;
    box-shadow: none;
  }

  .workbench-sidebar {
    position: absolute;
    top: 0;
    bottom: 0;
    left: 0;
    width: 248px;
    transform: translateX(-102%);
    transition: transform 210ms cubic-bezier(0.2, 0.75, 0.3, 1);
  }

  .workbench-sidebar.workbench-sidebar--compact {
    width: 248px;
    min-width: 248px;
    padding: 22px 14px 16px;
  }

  .workbench-sidebar--open {
    transform: translateX(0);
    box-shadow: 18px 0 42px rgb(31 41 38 / 16%);
  }

  .sidebar-scrim {
    position: absolute;
    z-index: 14;
    inset: 0;
    display: block;
    padding: 0;
    background: rgb(28 35 31 / 16%);
    border-radius: 0;
    backdrop-filter: blur(1px);
  }

  .workbench-sidebar {
    z-index: 15;
  }

  .mobile-menu-trigger {
    display: grid;
  }

  .overview-layout {
    grid-template-columns: minmax(0, 1fr) 280px;
  }

  .page-heading__actions .ghost-action {
    display: none;
  }
}

@media (max-width: 760px) {
  .workspace-toolbar {
    padding: 0 16px;
  }

  .content-frame {
    padding: 25px 20px 40px;
  }

  .content-frame.content-frame--mail {
    height: auto;
    padding: 16px 20px 24px;
    overflow: visible;
  }

  .content-frame.content-frame--mail .mail-workspace {
    min-height: 560px;
  }

  .content-frame.content-frame--jenkins {
    height: auto;
    min-height: 100%;
    overflow: visible;
  }

  .page-heading {
    align-items: flex-start;
    flex-direction: column;
    gap: 17px;
    padding-bottom: 21px;
  }

  .page-heading__actions {
    width: 100%;
  }

  .page-heading__actions .primary-action {
    margin-left: 0;
  }

  .day-summary {
    grid-template-columns: repeat(3, 1fr);
    gap: 10px;
  }

  .summary-metric {
    justify-content: center;
    flex-direction: column;
    gap: 1px;
  }

  .summary-metric strong {
    font-size: 19px;
  }

  .task-progress {
    grid-column: 1 / -1;
    padding: 11px 0 0;
    border-top: 1px solid rgb(31 41 38 / 8%);
    border-left: 0;
  }

  .overview-layout {
    grid-template-columns: 1fr;
    gap: 25px;
  }

  .overview-rail {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 20px;
    padding-top: 25px;
    border-top: 1px solid var(--line);
  }

  .focus-card {
    grid-row: span 2;
    align-self: stretch;
  }

  .rail-section {
    padding-top: 0;
    margin-top: 0;
    border-top: 0;
  }

  .rail-section--projects {
    display: none;
  }

  .calendar-page {
    grid-template-columns: 1fr;
  }

  .calendar-grid {
    min-height: 210px;
  }

  .notes-grid {
    grid-template-columns: 1fr;
  }

  .bookmark-grid {
    grid-template-columns: 1fr;
  }

  .project-row {
    grid-template-columns: 38px minmax(0, 1fr) 28px;
  }

  .project-row__progress {
    display: none;
  }
}

@media (max-width: 560px) {
  .global-search {
    width: min(100%, 180px);
  }

  .global-search:focus-within {
    width: min(100%, 190px);
  }

  .global-search kbd {
    display: none;
  }

  .toolbar-icon {
    display: none;
  }

  .page-refresh-button,
  .browser-launch-button,
  .search-history-area .toolbar-icon,
  .notification-area .toolbar-icon {
    display: grid;
  }

  .workspace-toolbar {
    gap: 12px;
    padding: 0 13px;
  }

  .page-heading__actions {
    justify-content: flex-start;
  }

  .section-heading {
    align-items: flex-start;
  }

  .section-heading--bordered {
    flex-direction: column;
  }

  .overview-rail {
    display: flex;
    flex-direction: column;
  }

  .focus-card {
    order: 2;
  }

  .rail-section {
    padding-top: 20px;
    margin-top: 0;
    border-top: 1px solid var(--line);
  }

  .week-strip {
    gap: 2px;
  }

  .week-strip button {
    height: 51px;
  }

  .notes-editor__footer > span {
    display: none;
  }

  .notes-editor__footer {
    justify-content: flex-end;
  }

  .calendar-board {
    overflow-x: auto;
  }

  .calendar-board__header,
  .calendar-week-head,
  .calendar-grid {
    min-width: 520px;
  }

  .bookmark-card {
    min-height: 102px;
  }

  .app-toast {
    right: 18px;
    bottom: calc(var(--app-footer-height) + var(--space-2));
    left: 18px;
    justify-content: center;
    transform: none;
  }

  .toast-enter-from,
  .toast-leave-to {
    transform: translateY(6px);
  }
}

.appearance-font-control {
  display: flex;
  width: 100%;
  flex-direction: column;
  gap: var(--space-1);
}

.appearance-font-control :deep(.ui-select) {
  width: 100%;
}

.appearance-font-preview {
  overflow: hidden;
  margin: 0;
  color: var(--text-muted);
  font-size: var(--font-body);
  line-height: var(--line-body);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.settings-navigation {
  display: flex;
  width: 100%;
  min-height: 64px;
  align-items: center;
  gap: var(--space-3);
  padding: var(--space-3) var(--space-4);
  color: var(--text);
  text-align: left;
  background: transparent;
  transition: background var(--duration-fast) var(--ease-apple);
}

.settings-navigation:hover {
  background: var(--hover-bg);
}

.settings-navigation:focus-visible {
  outline: 2px solid var(--system-blue);
  outline-offset: -2px;
}

.settings-navigation__icon {
  display: grid;
  width: 32px;
  height: 32px;
  flex: 0 0 auto;
  color: var(--text-muted);
  background: var(--canvas);
  border-radius: var(--radius-control);
  box-shadow: inset 0 0 0 0.5px var(--separator);
  place-items: center;
}

.settings-navigation__copy {
  display: flex;
  min-width: 0;
  flex: 1;
  flex-direction: column;
}

.settings-navigation__copy strong {
  color: var(--text);
  font-size: var(--font-body);
  font-weight: var(--weight-emphasis);
}

.settings-navigation__copy small {
  margin-top: var(--space-1);
  color: var(--text-subtle);
  font-size: var(--font-caption);
  line-height: var(--line-caption);
}

.settings-navigation__chevron {
  flex: 0 0 auto;
  color: var(--text-subtle);
  transition: transform var(--duration-popover) var(--ease-apple);
}

.settings-navigation__chevron--open {
  transform: rotate(90deg);
}

.style-guide-enter-active,
.style-guide-leave-active {
  transition:
    opacity var(--duration-popover) var(--ease-apple),
    transform var(--duration-popover) var(--ease-apple);
}

.style-guide-enter-from,
.style-guide-leave-to {
  opacity: 0;
  transform: translateY(-4px);
}

.theme-segmented {
  display: grid;
  width: 264px;
  flex: 0 0 264px;
  grid-template-columns: repeat(3, 1fr);
  gap: 2px;
  padding: 3px;
  background: #eaeef2;
  border: 1px solid rgb(31 35 40 / 8%);
  border-radius: 8px;
}

.theme-segmented button {
  height: 28px;
  padding: 0 8px;
  color: #59636e;
  font-size: 11px;
  font-weight: 550;
  background: transparent;
  border-radius: 5px;
}

.theme-segmented button:hover {
  color: #1f2328;
}

.theme-segmented .theme-segmented__option--active {
  color: #1f2328;
  font-weight: 620;
  background: #ffffff;
  box-shadow:
    0 1px 3px rgb(31 35 40 / 12%),
    inset 0 0 0 1px rgb(31 35 40 / 5%);
}

/* Developer light theme */
html[data-theme="light"] {
  .desktop-stage {
    background: var(--canvas);
  }

  .workbench-window {
    border: 0;
    box-shadow: none;
  }

  .workbench-sidebar {
    background: var(--sidebar);
  }

  .page-eyebrow,
  .section-eyebrow,
  .rail-heading p,
  .note-card__type {
    font-family: var(--font-mono);
  }

  .nav-item {
    color: #59636e;
  }

  .nav-item:hover {
    color: #1f2328;
    background: rgb(31 35 40 / 5%);
  }

  .nav-item--active,
  .nav-item--active:hover {
    color: var(--text);
    background: color-mix(in srgb, var(--text) 6%, transparent);
    box-shadow: none;
  }

  .nav-item--active svg {
    color: var(--text);
  }

  .nav-badge {
    color: #59636e;
    background: rgb(31 35 40 / 6%);
  }

  .nav-item--active .nav-badge {
    color: var(--text-muted);
    background: rgb(31 35 40 / 6%);
  }

  .workspace-toolbar {
    background: rgb(255 255 255 / 88%);
  }

  .search-results {
    background: rgb(255 255 255 / 98%);
    border-color: var(--line);
    box-shadow: 0 18px 42px rgb(31 35 40 / 16%);
  }

  .search-results button:hover {
    color: var(--text);
    background: var(--accent-soft);
  }

  .toolbar-icon {
    color: #59636e;
  }

  .toolbar-icon:hover:not(:disabled) {
    color: var(--text);
    background: rgb(31 35 40 / 5%);
  }

  .notification-dot {
    border-color: #ffffff;
  }

  .profile-trigger:hover {
    background: rgb(31 35 40 / 5%);
  }

  .profile-avatar {
    background: #0969da;
  }

  .profile-popover {
    background: rgb(255 255 255 / 98%);
    border-color: var(--line);
    box-shadow: 0 18px 42px rgb(31 35 40 / 16%);
  }

  .profile-popover > button:hover {
    background: rgb(31 35 40 / 5%);
  }

  .page-heading h1,
  .section-heading h2,
  .rail-heading h2,
  .notes-editor h2,
  .calendar-board__header h2,
  .projects-header h2,
  .favorites-heading h2,
  .workbench-window h3 {
    color: var(--text);
  }

  .page-eyebrow {
    color: var(--success);
  }

  .page-heading__copy > p:last-child {
    color: var(--text-muted);
  }

  .ghost-action {
    color: var(--text-muted);
    border-color: var(--line);
  }

  .primary-action {
    color: #ffffff;
    background: var(--accent);
  }

  .primary-action:hover {
    background: var(--accent-strong);
  }

  .day-summary,
  .notes-editor,
  .calendar-board,
  .bookmark-card {
    background: #f6f8fa;
  }

  .summary-metric strong {
    color: var(--text);
    font-family: var(--font-mono);
  }

  .task-progress__copy strong {
    color: var(--accent);
  }

  .task-progress__track span,
  .project-row__progress > div span {
    background: var(--accent);
  }

  .section-link:hover,
  .note-card > button:hover,
  .project-row > button:hover {
    color: var(--accent);
  }

  .task-composer {
    color: var(--text-subtle);
    border-color: var(--line);
  }

  .task-composer:focus-within,
  .note-composer textarea:focus {
    background: #ffffff;
    border-color: var(--accent);
  }

  .task-composer input,
  .note-composer textarea,
  .notes-editor textarea {
    color: var(--text);
  }

  .note-tone--sage,
  .agenda-item__line--green,
  .project-color--green {
    background: var(--success);
  }

  .note-tone--sand,
  .agenda-item__line--amber,
  .project-color--amber {
    background: var(--amber);
  }

  .note-tone--rose,
  .agenda-item__line--coral,
  .project-color--coral {
    background: var(--coral);
  }

  .note-composer textarea {
    color: var(--text);
    background: #f6f8fa;
  }

  .note-composer button,
  .task-composer--roomy button,
  .notes-editor__footer button {
    background: var(--accent);
  }

  .focus-card {
    background:
      linear-gradient(145deg, rgb(88 166 255 / 8%), transparent 58%),
      #0d1117;
    border: 1px solid rgb(31 35 40 / 14%);
  }

  .week-strip .week-day--today {
    background: var(--accent);
  }

  .week-strip .week-day--today:hover {
    background: var(--accent-strong);
  }

  .segmented-control {
    background: #eaeef2;
  }

  .segmented-control button.active {
    color: var(--text);
    background: #ffffff;
  }

  .note-card {
    background: #f6f8fa;
  }

  .note-card:hover {
    background: #ffffff;
    box-shadow: 0 8px 24px rgb(31 35 40 / 8%);
  }

  .calendar-week-head .calendar-day--today strong {
    background: var(--accent);
  }

  .calendar-grid > div.calendar-day--today {
    background: rgb(9 105 218 / 4%);
  }

  .calendar-event--green {
    color: #1a7f37;
    background: #dafbe1;
    border-color: #2da44e;
  }

  .calendar-event--coral {
    color: #cf222e;
    background: #ffebe9;
    border-color: #cf222e;
  }

  .calendar-event--amber {
    color: #9a6700;
    background: #fff8c5;
    border-color: #bf8700;
  }

  .project-row__mark--green {
    color: #1a7f37;
    background: #dafbe1;
  }

  .project-row__mark--coral {
    color: #cf222e;
    background: #ffebe9;
  }

  .project-row__mark--amber {
    color: #9a6700;
    background: #fff8c5;
  }

  .favorites-heading button,
  .calendar-agenda__count {
    background: #eaeef2;
  }

  .bookmark-card__icon {
    color: var(--accent);
    background: var(--accent-soft);
  }

  .setting-status {
    color: #9a6700 !important;
    background: #fff8c5;
  }

  .setting-status--neutral {
    color: var(--text-muted) !important;
    background: #eaeef2;
  }

  .setting-status--success {
    color: var(--success) !important;
    background: color-mix(in srgb, var(--success) 10%, transparent);
  }

  .app-toast {
    color: #ffffff;
    background: rgb(31 35 40 / 94%);
  }

  .sidebar-scrim {
    background: rgb(31 35 40 / 18%);
  }
}

/* IDE-inspired dark theme */
html[data-theme="dark"] {
.desktop-stage {
  background: var(--canvas);
}

.workbench-window {
  color-scheme: dark;
  background: var(--canvas);
  border: 0;
  box-shadow: none;
}

.workbench-sidebar {
  background: rgb(13 17 23 / 92%);
  border-right-color: var(--line);
}

.sidebar-brand__copy span {
  color: #f0f6fc;
}

.sidebar-brand__copy small {
  color: #6e7681;
}

.nav-item {
  color: #8b949e;
}

.nav-item:hover {
  color: #e6edf3;
  background: rgb(240 246 252 / 5%);
}

.nav-item--active,
.nav-item--active:hover {
  color: #e6edf3;
  background: rgb(240 246 252 / 8%);
  box-shadow: none;
}

.nav-item--active svg {
  color: #e6edf3;
}

.nav-badge {
  color: #8b949e;
  background: rgb(240 246 252 / 7%);
}

.nav-item--active .nav-badge {
  color: #b1bac4;
  background: rgb(240 246 252 / 8%);
}

.workspace-main {
  background: var(--canvas-raised);
}

.workspace-toolbar {
  background: rgb(13 17 23 / 86%);
  border-bottom-color: var(--line-soft);
}

.search-results {
  background: rgb(22 27 34 / 98%);
  border-color: var(--line);
  box-shadow: 0 18px 44px rgb(0 0 0 / 46%);
}

.search-results button {
  color: #c9d1d9;
}

.search-results button:hover {
  color: #f0f6fc;
  background: rgb(56 139 253 / 12%);
}

.search-results button small,
.search-empty,
.search-results__status {
  color: #6e7681;
}

.toolbar-icon {
  color: #8b949e;
}

.toolbar-icon:hover:not(:disabled) {
  color: #f0f6fc;
  background: rgb(240 246 252 / 6%);
}

.notification-dot {
  background: var(--coral);
  border-color: #0d1117;
}

.profile-trigger {
  color: #8b949e;
}

.profile-trigger:hover {
  background: rgb(240 246 252 / 5%);
}

.profile-avatar {
  color: #f0f6fc;
  background: #1f6feb;
  box-shadow:
    inset 0 0 0 1px rgb(255 255 255 / 12%),
    0 0 0 2px rgb(31 111 235 / 10%);
}

.profile-popover {
  background: rgb(22 27 34 / 98%);
  border-color: var(--line);
  box-shadow: 0 18px 46px rgb(0 0 0 / 50%);
}

.profile-popover__heading {
  border-bottom-color: var(--line-soft);
}

.profile-popover__heading strong {
  color: #e6edf3;
}

.profile-popover__heading small {
  color: #6e7681;
}

.profile-popover > button {
  color: #8b949e;
}

.profile-popover > button:hover {
  color: #f0f6fc;
  background: rgb(240 246 252 / 6%);
}

.profile-popover > button:last-child {
  color: #ff7b72;
}

.page-eyebrow {
  color: #7ee787;
  font-family: var(--font-mono);
}

.page-heading h1,
.section-heading h2,
.rail-heading h2,
.notes-editor h2,
.calendar-board__header h2,
.projects-header h2,
.favorites-heading h2,
.workbench-window h3 {
  color: #f0f6fc;
}

.page-heading__copy > p:last-child {
  color: #8b949e;
}

.ghost-action {
  color: #8b949e;
  border-color: var(--line);
}

.ghost-action:hover {
  color: #e6edf3;
  background: rgb(240 246 252 / 5%);
}

.primary-action {
  color: #fff;
  background: #1f6feb;
  box-shadow:
    0 1px 2px rgb(0 0 0 / 35%),
    inset 0 1px 0 rgb(255 255 255 / 10%);
}

.primary-action:hover {
  background: #388bfd;
  box-shadow:
    0 4px 16px rgb(31 111 235 / 22%),
    inset 0 1px 0 rgb(255 255 255 / 10%);
}

.day-summary {
  background: #161b22;
  border-color: var(--line-soft);
}

.summary-metric strong {
  color: #f0f6fc;
  font-family: var(--font-mono);
}

.summary-metric span,
.task-progress__copy span {
  color: #6e7681;
}

.task-progress {
  border-left-color: var(--line);
}

.task-progress__copy strong {
  color: #79c0ff;
  font-family: var(--font-mono);
}

.task-progress__track {
  background: rgb(240 246 252 / 8%);
}

.task-progress__track span {
  background: linear-gradient(90deg, #1f6feb, #58a6ff);
}

.section-eyebrow,
.rail-heading p,
.note-card__type {
  color: #6e7681;
  font-family: var(--font-mono);
}

.section-link {
  color: #6e7681;
}

.section-link:hover {
  color: var(--accent);
}

.task-composer {
  color: #6e7681;
  border-color: rgb(240 246 252 / 15%);
}

.task-composer:focus-within {
  background: rgb(13 17 23 / 58%);
  border-color: rgb(88 166 255 / 45%);
}

.task-composer input {
  color: var(--text);
}

.task-composer kbd {
  color: #6e7681;
  font-family: var(--font-mono);
}

.recent-note {
  border-bottom-color: var(--line-soft);
}

.note-tone--sage {
  background: var(--success);
}

.note-tone--sand {
  background: var(--amber);
}

.note-tone--rose {
  background: var(--coral);
}

.recent-note h3 {
  color: #c9d1d9;
}

.recent-note p {
  color: #8b949e;
}

.recent-note time {
  color: #6e7681;
}

.note-composer textarea {
  color: var(--text);
  background: #0d1117;
  border-color: var(--line-soft);
}

.note-composer textarea:focus {
  background: #0d1117;
  border-color: rgb(88 166 255 / 46%);
}

.note-composer button {
  background: #1f6feb;
}

.note-composer button:disabled {
  color: #8b949e;
  background: #21262d;
}

.focus-card {
  background:
    linear-gradient(145deg, rgb(88 166 255 / 8%), transparent 58%),
    #010409;
  border: 1px solid rgb(240 246 252 / 9%);
  box-shadow:
    0 12px 30px rgb(0 0 0 / 32%),
    inset 0 1px 0 rgb(255 255 255 / 5%);
}

.focus-card__header {
  color: #c9d1d9;
}

.focus-card__state {
  color: #7ee787;
}

.focus-card__state span {
  background: var(--success);
}

.focus-dial__inner {
  background: #010409;
}

.focus-dial__inner strong {
  color: #f0f6fc;
}

.focus-dial__inner span {
  color: #6e7681;
}

.focus-controls button {
  color: #c9d1d9;
  background: #21262d;
}

.focus-controls button:hover {
  color: #fff;
  background: #30363d;
}

.focus-controls .focus-controls__primary {
  color: #0d1117;
  background: #e6edf3;
}

.focus-controls .focus-controls__primary:hover {
  color: #010409;
  background: #fff;
}

.focus-card > p {
  color: #6e7681;
}

.rail-section {
  border-top-color: var(--line);
}

.rail-heading > svg,
.rail-icon {
  color: #6e7681;
}

.rail-icon:hover {
  color: #f0f6fc;
  background: rgb(240 246 252 / 6%);
}

.week-strip button {
  color: #6e7681;
}

.week-strip button:hover {
  background: rgb(240 246 252 / 5%);
}

.week-strip strong {
  color: #c9d1d9;
}

.week-strip .week-day--today,
.week-strip .week-day--today:hover {
  background: #1f6feb;
}

.agenda-item time {
  color: #6e7681;
  font-family: var(--font-mono);
}

.agenda-item__line--green {
  background: var(--success);
}

.agenda-item__line--coral {
  background: var(--coral);
}

.agenda-item__line--amber {
  background: var(--amber);
}

.agenda-item p {
  color: #6e7681;
}

.project-color--green {
  background: var(--success);
}

.project-color--coral {
  background: var(--coral);
}

.project-color--amber {
  background: var(--amber);
}

.project-mini-list span:not(.project-color) {
  color: #8b949e;
}

.project-mini-list strong {
  color: #6e7681;
}

.mini-progress {
  background: rgb(240 246 252 / 8%);
}

.mini-progress span {
  background: var(--accent);
}

.segmented-control {
  background: #0d1117;
  border: 1px solid var(--line-soft);
}

.segmented-control button {
  color: #6e7681;
}

.segmented-control button.active {
  color: #f0f6fc;
  background: #21262d;
  box-shadow: 0 1px 2px rgb(0 0 0 / 28%);
}

.task-composer--roomy button,
.notes-editor__footer button {
  background: #1f6feb;
}

.task-composer--roomy button:disabled,
.notes-editor__footer button:disabled {
  color: #6e7681;
  background: #21262d;
}

.empty-state {
  color: #6e7681;
}

.notes-editor {
  background: #161b22;
  border-color: var(--line-soft);
}

.notes-editor__heading {
  color: #6e7681;
}

.notes-editor textarea {
  color: var(--text);
}

.notes-editor__footer {
  border-top-color: var(--line-soft);
}

.notes-editor__footer > span {
  color: #6e7681;
}

.note-card {
  background: #161b22;
  border-color: var(--line-soft);
}

.note-card:hover {
  background: #1c2128;
  border-color: var(--line);
  box-shadow: 0 8px 24px rgb(0 0 0 / 22%);
}

.note-card::after {
  opacity: 0.9;
}

.note-card time {
  color: #6e7681;
}

.note-card p {
  color: #8b949e;
}

.note-card > button {
  color: #6e7681;
}

.note-card > button:hover {
  color: var(--accent);
  background: rgb(56 139 253 / 12%);
}

.calendar-board {
  background: #161b22;
  border-color: var(--line-soft);
}

.calendar-board__header span {
  color: #6e7681;
}

.calendar-event {
  font-size: 11px;
  font-weight: 600;
}

.calendar-week-head > div {
  color: #6e7681;
  border-bottom-color: var(--line-soft);
}

.calendar-week-head strong {
  color: #c9d1d9;
}

.calendar-week-head .calendar-day--today {
  color: #79c0ff;
}

.calendar-week-head .calendar-day--today strong {
  color: #fff;
  background: #1f6feb;
}

.calendar-grid > div {
  border-right-color: var(--line-soft);
}

.calendar-grid > div.calendar-day--today {
  background: rgb(56 139 253 / 6%);
}

.calendar-event--green {
  color: #7ee787;
  background: rgb(63 185 80 / 12%);
  border-color: #3fb950;
}

.calendar-event--coral {
  color: #ff7b72;
  background: rgb(248 81 73 / 12%);
  border-color: #f85149;
}

.calendar-event--amber {
  color: #e3b341;
  background: rgb(210 153 34 / 12%);
  border-color: #d29922;
}

.calendar-agenda__count {
  color: #8b949e;
  background: #21262d;
}

.projects-header > span,
.bookmark-card__category {
  color: #6e7681;
}

.project-row {
  border-bottom-color: var(--line-soft);
}

.project-row__mark--green {
  color: #7ee787;
  background: rgb(63 185 80 / 12%);
}

.project-row__mark--coral {
  color: #ff7b72;
  background: rgb(248 81 73 / 12%);
}

.project-row__mark--amber {
  color: #e3b341;
  background: rgb(210 153 34 / 12%);
}

.project-row__copy p {
  color: #6e7681;
}

.project-row__progress > div {
  background: rgb(240 246 252 / 8%);
}

.project-row__progress > div span {
  background: linear-gradient(90deg, #1f6feb, #58a6ff);
}

.project-row__progress strong,
.project-row > button {
  color: #6e7681;
}

.project-row > button:hover {
  color: var(--accent);
  background: rgb(56 139 253 / 12%);
}

.favorites-heading button {
  color: #c9d1d9;
  background: #21262d;
}

.bookmark-card {
  background: #161b22;
  border-color: var(--line-soft);
}

.bookmark-card:hover {
  background: #1c2128;
  border-color: var(--line);
}

.bookmark-card__icon {
  color: #79c0ff;
  background: rgb(56 139 253 / 12%);
}

.bookmark-card p {
  color: #6e7681;
}

.setting-integration-icon {
  color: var(--asset-tile-icon);
}

.setting-status {
  color: var(--amber) !important;
  background: color-mix(in srgb, var(--system-orange) 14%, transparent);
}

.setting-status--neutral {
  color: var(--text-muted) !important;
  background: var(--hover-bg);
}

.setting-status--success {
  color: var(--system-green) !important;
  background: color-mix(in srgb, var(--system-green) 12%, transparent);
}

.app-toast {
  color: #f0f6fc;
  background: rgb(22 27 34 / 96%);
  border-color: var(--line);
  box-shadow: 0 12px 34px rgb(0 0 0 / 42%);
}

.sidebar-scrim {
  background: rgb(0 0 0 / 35%);
}

.theme-segmented {
  background: #0d1117;
  border-color: rgb(240 246 252 / 8%);
}

.theme-segmented button {
  color: #8b949e;
}

.theme-segmented button:hover {
  color: #e6edf3;
}

.theme-segmented .theme-segmented__option--active {
  color: #f0f6fc;
  background: #21262d;
  box-shadow:
    0 1px 3px rgb(0 0 0 / 30%),
    inset 0 0 0 1px rgb(240 246 252 / 7%);
}
}

.automation-login {
  display: grid;
  min-height: 460px;
  grid-template-columns: minmax(0, 1.65fr) minmax(300px, 0.85fr);
  gap: var(--space-4);
  padding: 0 var(--space-5) var(--space-5);
}

.automation-login__browser {
  display: flex;
  min-width: 0;
  min-height: 0;
  flex-direction: column;
  overflow: hidden;
  background: var(--canvas-raised);
  border: 1px solid var(--line-soft);
  border-radius: var(--radius-control);
}

.automation-login__browser > header {
  display: flex;
  min-height: 44px;
  align-items: center;
  gap: var(--space-2);
  padding: 0 var(--space-3);
  color: var(--icon);
  border-bottom: 1px solid var(--line-soft);
}

.automation-login__browser > header > div {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 1px;
}

.automation-login__browser > header strong,
.automation-login__browser > header span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.automation-login__browser > header strong {
  color: var(--text);
  font-size: var(--font-caption);
}

.automation-login__browser > header span {
  color: var(--text-subtle);
  font-size: var(--font-caption);
}

.automation-login__surface {
  display: grid;
  min-height: 390px;
  flex: 1;
  color: var(--text-muted);
  font-size: var(--font-caption);
  place-content: center;
}

.automation-login__credentials {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: var(--space-3);
}

.automation-login__site {
  display: flex;
  align-items: center;
  gap: var(--space-2);
  padding: var(--space-3);
  color: var(--text-muted);
  background: var(--surface-inset);
  border-radius: var(--radius-control);
}

.automation-login__site > svg {
  flex: 0 0 auto;
  color: var(--accent);
}

.automation-login__site > div {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 2px;
}

.automation-login__site strong,
.automation-login__site span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.automation-login__site strong {
  color: var(--text);
  font-size: var(--font-caption);
}

.automation-login__site span {
  color: var(--text-subtle);
  font-size: var(--font-caption);
}

.automation-login__error {
  margin: 0;
  color: var(--system-red);
  font-size: var(--font-caption);
}

.automation-login__footer {
  display: flex;
  justify-content: flex-end;
  gap: var(--space-2);
}

@media (max-width: 980px) {
  .automation-login {
    grid-template-columns: minmax(0, 1fr);
  }

  .automation-login__surface {
    min-height: 320px;
  }
}

@media (max-width: 760px) {
  .theme-segmented {
    width: 100%;
    flex-basis: auto;
  }

  .appearance-font-control {
    width: 100%;
  }
}
</style>
