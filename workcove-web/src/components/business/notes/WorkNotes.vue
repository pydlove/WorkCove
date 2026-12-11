<script setup lang="ts">
import {
  Archive,
  ArchiveRestore,
  Bot,
  Check,
  Clock3,
  ImagePlus,
  Maximize2,
  NotebookPen,
  Pin,
  Plus,
  Star,
  Tag,
  Trash2,
  X,
} from '@lucide/vue'
import {
  computed,
  nextTick,
  onBeforeUnmount,
  onMounted,
  reactive,
  ref,
  watch,
} from 'vue'

import UiButton from '@/components/ui/UiButton.vue'
import UiConfirmDialog from '@/components/ui/UiConfirmDialog.vue'
import UiDialog from '@/components/ui/UiDialog.vue'
import UiFidgetSpinner from '@/components/ui/UiFidgetSpinner.vue'
import UiInput from '@/components/ui/UiInput.vue'
import UiPagination from '@/components/ui/UiPagination.vue'
import UiSearchInput from '@/components/ui/UiSearchInput.vue'
import UiSegmentedControl from '@/components/ui/UiSegmentedControl.vue'
import { usePagination } from '@/composables/usePagination'
import { useAuthStore } from '@/stores/useAuthStore'
import { useWorkNoteStore } from '@/stores/useWorkNoteStore'
import { useWorkspaceStore } from '@/stores/useWorkspaceStore'
import type { PageSearchRequest } from '@/types/pageSearch'
import type {
  WorkNote,
  WorkNoteFilter,
  WorkNoteImage,
} from '@/types/workNote'
import {
  MAX_WORK_NOTE_IMAGES,
  MAX_WORK_NOTE_IMAGE_DATA_URL_LENGTH,
} from '@/utils/workNoteImages'

type SaveState = 'idle' | 'saving' | 'saved'
type NoteToggleField =
  | 'pinned'
  | 'important'
  | 'resolved'
  | 'archived'

interface TimelineGroup {
  key: string
  label: string
  notes: WorkNote[]
}

const emit = defineEmits<{
  notify: [message: string]
  sendToCodex: [note: WorkNote]
  searchRequestHandled: [nonce: number]
}>()

const props = defineProps<{
  searchRequest?: PageSearchRequest | null
}>()

const auth = useAuthStore()
const noteStore = useWorkNoteStore()
const workspaces = useWorkspaceStore()

const filter = ref<WorkNoteFilter>('active')
const searchQuery = ref('')
const selectedTag = ref('')
const activeNoteId = ref('')
const creating = ref(false)
const saveState = ref<SaveState>('idle')
const tagDraft = ref('')
const tagError = ref('')
const deleteTarget = ref<WorkNote | null>(null)
const noteContextMenuOpen = ref(false)
const noteContextMenu = ref<HTMLElement | null>(null)
const contextMenuNote = ref<WorkNote | null>(null)
const noteContextMenuX = ref(0)
const noteContextMenuY = ref(0)
const contentInput = ref<HTMLTextAreaElement | null>(null)
const imageInput = ref<HTMLInputElement | null>(null)
const tagInput = ref<InstanceType<typeof UiInput> | null>(null)
const imageImporting = ref(false)
const imagePreview = ref<WorkNoteImage | null>(null)
let saveTimer: number | null = null
let draftDirty = false
const MAX_SOURCE_IMAGE_BYTES = 25 * 1024 * 1024

const draft = reactive({
  title: '',
  titleAuto: false,
  content: '',
  important: false,
  resolved: false,
  pinned: false,
  archived: false,
  tags: [] as string[],
  images: [] as WorkNoteImage[],
  createdAt: '',
  updatedAt: '',
})

const filterOptions = [
  { value: 'active', label: '全部' },
  { value: 'important', label: '重要' },
  { value: 'resolved', label: '已解决' },
  { value: 'archived', label: '归档' },
]

const workspaceNotes = computed(() =>
  noteStore.notes.filter(
    (note) => note.workspaceId === workspaces.activeWorkspaceId,
  ),
)

const availableTags = computed(() => {
  const counts = new Map<string, number>()
  workspaceNotes.value
    .filter((note) => !note.archived)
    .forEach((note) => {
      note.tags.forEach((tag) => {
        counts.set(tag, (counts.get(tag) ?? 0) + 1)
      })
    })
  return [...counts]
    .sort(
      ([leftTag, leftCount], [rightTag, rightCount]) =>
        rightCount - leftCount ||
        leftTag.localeCompare(rightTag, 'zh-CN'),
    )
    .slice(0, 12)
    .map(([tag]) => tag)
})

const filteredNotes = computed(() => {
  const keyword = searchQuery.value.trim().toLocaleLowerCase('zh-CN')
  return workspaceNotes.value
    .filter((note) => {
      if (filter.value === 'archived') return note.archived
      if (note.archived) return false
      if (filter.value === 'resolved') return note.resolved
      if (filter.value === 'important') return note.important
      return true
    })
    .filter(
      (note) => !selectedTag.value || note.tags.includes(selectedTag.value),
    )
    .filter(
      (note) =>
        !keyword ||
        note.title.toLocaleLowerCase('zh-CN').includes(keyword) ||
        note.content.toLocaleLowerCase('zh-CN').includes(keyword) ||
        note.tags.some((tag) =>
          tag.toLocaleLowerCase('zh-CN').includes(keyword),
        ),
    )
    .sort(
      (left, right) =>
        Number(right.pinned) - Number(left.pinned) ||
        right.updatedAt.localeCompare(left.updatedAt),
    )
})

const {
  currentPage,
  pageItems: pagedNotes,
  setPage,
} = usePagination(
  filteredNotes,
  () => `${filter.value}\n${searchQuery.value}\n${selectedTag.value}`,
)

const timelineGroups = computed<TimelineGroup[]>(() => {
  const groups = new Map<string, TimelineGroup>()
  pagedNotes.value.forEach((note) => {
    const key = note.pinned
      ? 'pinned'
      : noteDateKey(note.updatedAt)
    if (!groups.has(key)) {
      groups.set(key, {
        key,
        label: note.pinned ? '置顶' : noteDateLabel(note.updatedAt),
        notes: [],
      })
    }
    groups.get(key)?.notes.push(note)
  })
  return [...groups.values()]
})

const activeNote = computed(() =>
  workspaceNotes.value.find((note) => note.id === activeNoteId.value),
)
const hasEditor = computed(() => creating.value || Boolean(activeNote.value))
const canPersist = computed(
  () => Boolean(draft.content.trim()) || draft.images.length > 0,
)
const canSendToCodex = computed(() => Boolean(draft.content.trim()))
const saveStatusText = computed(() => {
  if (!hasEditor.value) return ''
  if (saveState.value === 'saving') return '保存中…'
  if (saveState.value === 'saved') return '已自动保存'
  return '输入内容后自动保存'
})

watch(
  () => auth.email,
  (email) => {
    noteStore.load(email)
    activeNoteId.value = ''
    creating.value = false
    resetDraft()
    void nextTick(ensureSelection)
  },
  { immediate: true },
)

watch(
  () => workspaces.activeWorkspaceId,
  (_, previous) => {
    if (previous) flushDraft()
    selectedTag.value = ''
    activeNoteId.value = ''
    creating.value = false
    resetDraft()
    void nextTick(ensureSelection)
  },
)

watch([filter, searchQuery, selectedTag], () => {
  void nextTick(ensureSelection)
})

watch(
  () => noteStore.requestedNoteId,
  (noteId) => {
    if (!noteId) return
    const note = workspaceNotes.value.find(
      (item) => item.id === noteId,
    )
    if (!note) {
      noteStore.clearOpenRequest()
      return
    }

    filter.value = note.archived ? 'archived' : 'active'
    searchQuery.value = ''
    selectedTag.value = ''
    creating.value = false
    activeNoteId.value = note.id
    loadDraft(note)
    noteStore.clearOpenRequest()
    void nextTick(() => contentInput.value?.focus())
  },
  { immediate: true },
)

watch(
  () => props.searchRequest?.nonce,
  () => {
    const request = props.searchRequest
    if (!request) return
    selectedTag.value = ''
    searchQuery.value = request.text
    emit('searchRequestHandled', request.nonce)
  },
  { immediate: true },
)

function resetDraft() {
  if (saveTimer !== null) {
    window.clearTimeout(saveTimer)
    saveTimer = null
  }
  draftDirty = false
  Object.assign(draft, {
    title: '',
    titleAuto: false,
    content: '',
    important: false,
    resolved: false,
    pinned: false,
    archived: false,
    tags: [],
    images: [],
    createdAt: '',
    updatedAt: '',
  })
  tagDraft.value = ''
  tagError.value = ''
  saveState.value = 'idle'
}

function loadDraft(note: WorkNote) {
  if (saveTimer !== null) {
    window.clearTimeout(saveTimer)
    saveTimer = null
  }
  draftDirty = false
  activeNoteId.value = note.id
  creating.value = false
  Object.assign(draft, {
    title: note.titleAuto ? '' : note.title,
    titleAuto: note.titleAuto,
    content: note.content,
    important: note.important,
    resolved: note.resolved,
    pinned: note.pinned,
    archived: note.archived,
    tags: [...note.tags],
    images: [...note.images],
    createdAt: note.createdAt,
    updatedAt: note.updatedAt,
  })
  tagDraft.value = ''
  tagError.value = ''
  saveState.value = 'saved'
}

function selectNote(note: WorkNote) {
  if (!creating.value && activeNoteId.value === note.id) return
  flushDraft()
  loadDraft(note)
}

function ensureSelection() {
  if (creating.value) return
  const notes = filteredNotes.value
  if (notes.length === 0) {
    const saved = flushDraft()
    activeNoteId.value = ''
    resetDraft()
    const latest = filteredNotes.value
    if (saved && latest.length) loadDraft(latest[0])
    return
  }
  if (!notes.some((note) => note.id === activeNoteId.value)) {
    flushDraft()
    const latest = filteredNotes.value
    if (latest.length) loadDraft(latest[0])
  }
}

function scheduleAutoSave() {
  draftDirty = true
  saveState.value = 'saving'
  if (saveTimer !== null) window.clearTimeout(saveTimer)
  saveTimer = window.setTimeout(() => {
    saveTimer = null
    commitDraft()
  }, 450)
}

function commitDraft() {
  if (!draftDirty) return activeNote.value ?? null
  if (!canPersist.value) {
    saveState.value = 'idle'
    return null
  }
  draftDirty = false
  try {
    const note = noteStore.save({
      id: activeNoteId.value || undefined,
      workspaceId: workspaces.activeWorkspaceId,
      title: draft.title,
      content: draft.content,
      important: draft.important,
      resolved: draft.resolved,
      pinned: draft.pinned,
      archived: draft.archived,
      tags: draft.tags,
      images: draft.images,
    })
    if (!note) return null
    activeNoteId.value = note.id
    creating.value = false
    draft.title = note.titleAuto ? '' : note.title
    draft.titleAuto = note.titleAuto
    draft.tags = [...note.tags]
    draft.images = [...note.images]
    draft.createdAt = note.createdAt
    draft.updatedAt = note.updatedAt
    saveState.value = 'saved'
    return note
  } catch (error) {
    draftDirty = true
    saveState.value = 'idle'
    emit(
      'notify',
      error instanceof Error ? error.message : '保存随笔失败',
    )
    return null
  }
}

function flushDraft() {
  if (saveTimer !== null) {
    window.clearTimeout(saveTimer)
    saveTimer = null
  }
  return commitDraft()
}

function sendCurrentNoteToCodex() {
  const note = flushDraft() ?? activeNote.value
  if (!note?.content.trim()) {
    emit('notify', '图片速记需要至少一段文字才能交给 Codex')
    return
  }
  emit('sendToCodex', note)
}

function startComposer() {
  flushDraft()
  creating.value = true
  activeNoteId.value = ''
  filter.value = 'active'
  searchQuery.value = ''
  selectedTag.value = ''
  resetDraft()
  saveState.value = 'idle'
  void nextTick(() => contentInput.value?.focus())
}

function cancelComposer() {
  if (saveTimer !== null) {
    window.clearTimeout(saveTimer)
    saveTimer = null
  }
  draftDirty = false
  creating.value = false
  resetDraft()
  ensureSelection()
}

function togglePinned() {
  if (!canPersist.value) return
  draft.pinned = !draft.pinned
  draftDirty = true
  commitDraft()
  void nextTick(ensureSelection)
}

function toggleImportant() {
  if (!canPersist.value) return
  draft.important = !draft.important
  draftDirty = true
  commitDraft()
  if (filter.value === 'important') void nextTick(ensureSelection)
}

function toggleResolved() {
  if (!canPersist.value) return
  draft.resolved = !draft.resolved
  draftDirty = true
  commitDraft()
  emit('notify', draft.resolved ? '已标记为已解决' : '已恢复为未解决')
  if (filter.value === 'resolved' && !draft.resolved) {
    void nextTick(ensureSelection)
  }
}

function toggleArchived() {
  if (!canPersist.value) return
  const archiving = !draft.archived
  draft.archived = archiving
  draftDirty = true
  commitDraft()
  filter.value = archiving ? 'archived' : 'active'
  emit('notify', archiving ? '随笔已归档' : '随笔已恢复')
}

function addTag() {
  const tag = tagDraft.value.trim().replace(/^#/, '')
  tagError.value = ''
  if (!tag) return
  if ([...tag].length > 24) {
    tagError.value = '标签不能超过 24 个字符'
    return
  }
  if (draft.tags.includes(tag)) {
    tagDraft.value = ''
    return
  }
  if (draft.tags.length >= 8) {
    tagError.value = '每条随笔最多添加 8 个标签'
    return
  }
  draft.tags = [...draft.tags, tag]
  tagDraft.value = ''
  draftDirty = true
  commitDraft()
  void nextTick(() => tagInput.value?.focus())
}

function handleTagKeydown(event: KeyboardEvent) {
  if (event.key !== 'Enter' && event.key !== ',') return
  event.preventDefault()
  addTag()
}

function removeTag(tag: string) {
  draft.tags = draft.tags.filter((item) => item !== tag)
  if (selectedTag.value === tag && draft.tags.length === 0) {
    selectedTag.value = ''
  }
  draftDirty = true
  commitDraft()
  void nextTick(ensureSelection)
}

function chooseNoteImages() {
  if (draft.images.length >= MAX_WORK_NOTE_IMAGES) {
    emit('notify', `每条速记最多添加 ${MAX_WORK_NOTE_IMAGES} 张图片`)
    return
  }
  imageInput.value?.click()
}

function handleImageInput(event: Event) {
  const input = event.target as HTMLInputElement
  const files = [...(input.files ?? [])]
  input.value = ''
  void addNoteImages(files)
}

function handleContentPaste(event: ClipboardEvent) {
  const files = [...(event.clipboardData?.items ?? [])]
    .filter((item) => item.kind === 'file' && item.type.startsWith('image/'))
    .map((item) => item.getAsFile())
    .filter((file): file is File => Boolean(file))
  if (files.length === 0) return
  event.preventDefault()
  void addNoteImages(files)
}

function handleContentDrop(event: DragEvent) {
  const files = [...(event.dataTransfer?.files ?? [])].filter((file) =>
    file.type.startsWith('image/'),
  )
  if (files.length === 0) return
  event.preventDefault()
  void addNoteImages(files)
}

async function addNoteImages(files: File[]) {
  if (imageImporting.value || files.length === 0) return
  const remaining = MAX_WORK_NOTE_IMAGES - draft.images.length
  if (remaining <= 0) {
    emit('notify', `每条速记最多添加 ${MAX_WORK_NOTE_IMAGES} 张图片`)
    return
  }
  imageImporting.value = true
  const added: WorkNoteImage[] = []
  let failed = 0
  try {
    for (const file of files.slice(0, remaining)) {
      try {
        added.push(await prepareNoteImage(file))
      } catch {
        failed += 1
      }
    }
    if (added.length > 0) {
      draft.images = [...draft.images, ...added]
      draftDirty = true
      commitDraft()
      emit('notify', `已添加 ${added.length} 张图片`)
    }
    if (files.length > remaining) {
      emit('notify', `超出数量限制，仅添加前 ${remaining} 张图片`)
    }
    if (failed > 0) {
      emit('notify', `${failed} 张图片无法读取或压缩后仍过大`)
    }
  } finally {
    imageImporting.value = false
  }
}

async function prepareNoteImage(file: File): Promise<WorkNoteImage> {
  if (
    !/^image\/(?:png|jpeg|webp|gif|bmp)$/i.test(file.type) ||
    file.size <= 0
  ) {
    throw new Error('不支持的图片格式')
  }
  if (file.size > MAX_SOURCE_IMAGE_BYTES) {
    throw new Error('图片原文件过大')
  }

  const objectUrl = URL.createObjectURL(file)
  try {
    const image = await loadImageElement(objectUrl)
    const attempts = [
      { maxDimension: 1800, quality: 0.9 },
      { maxDimension: 1400, quality: 0.84 },
      { maxDimension: 1100, quality: 0.78 },
      { maxDimension: 900, quality: 0.72 },
    ]
    for (const attempt of attempts) {
      const rendered = renderImageDataUrl(
        image,
        attempt.maxDimension,
        attempt.quality,
      )
      if (
        rendered.dataUrl.length <=
        MAX_WORK_NOTE_IMAGE_DATA_URL_LENGTH
      ) {
        return {
          id: window.crypto.randomUUID(),
          name:
            file.name.trim() ||
            `粘贴图片-${new Date()
              .toISOString()
              .replace(/[:.]/g, '-')}.webp`,
          dataUrl: rendered.dataUrl,
          width: rendered.width,
          height: rendered.height,
          size: dataUrlByteLength(rendered.dataUrl),
        }
      }
    }
    throw new Error('图片压缩后仍然过大')
  } finally {
    URL.revokeObjectURL(objectUrl)
  }
}

function loadImageElement(src: string) {
  return new Promise<HTMLImageElement>((resolve, reject) => {
    const image = new Image()
    image.decoding = 'async'
    image.onload = () => resolve(image)
    image.onerror = () => reject(new Error('无法读取图片'))
    image.src = src
  })
}

function renderImageDataUrl(
  image: HTMLImageElement,
  maxDimension: number,
  quality: number,
) {
  const scale = Math.min(
    1,
    maxDimension / Math.max(image.naturalWidth, image.naturalHeight),
  )
  const width = Math.max(1, Math.round(image.naturalWidth * scale))
  const height = Math.max(1, Math.round(image.naturalHeight * scale))
  const canvas = document.createElement('canvas')
  canvas.width = width
  canvas.height = height
  const context = canvas.getContext('2d')
  if (!context) throw new Error('无法处理图片')
  context.drawImage(image, 0, 0, width, height)
  return {
    dataUrl: canvas.toDataURL('image/webp', quality),
    width,
    height,
  }
}

function dataUrlByteLength(value: string) {
  const payload = value.slice(value.indexOf(',') + 1)
  const padding = payload.endsWith('==')
    ? 2
    : payload.endsWith('=')
      ? 1
      : 0
  return Math.max(0, Math.floor((payload.length * 3) / 4) - padding)
}

function removeDraftImage(imageId: string) {
  if (
    draft.images.length === 1 &&
    !draft.content.trim()
  ) {
    emit('notify', '速记至少需要保留一段文字或一张图片')
    return
  }
  draft.images = draft.images.filter((image) => image.id !== imageId)
  draftDirty = true
  commitDraft()
}

function closeNoteContextMenu() {
  noteContextMenuOpen.value = false
  noteContextMenu.value = null
  contextMenuNote.value = null
}

function showNoteContextMenu(
  note: WorkNote,
  clientX: number,
  clientY: number,
) {
  contextMenuNote.value = note
  noteContextMenuX.value = Math.max(8, clientX)
  noteContextMenuY.value = Math.max(8, clientY)
  noteContextMenuOpen.value = true
  void nextTick(() => {
    const rect = noteContextMenu.value?.getBoundingClientRect()
    const width = rect?.width ?? 208
    const height = rect?.height ?? 300
    noteContextMenuX.value = Math.max(
      8,
      Math.min(clientX, window.innerWidth - width - 8),
    )
    noteContextMenuY.value = Math.max(
      8,
      Math.min(clientY, window.innerHeight - height - 8),
    )
    noteContextMenu.value
      ?.querySelector<HTMLButtonElement>('[role="menuitem"]')
      ?.focus()
  })
}

function openNoteContextMenu(event: MouseEvent, note: WorkNote) {
  event.preventDefault()
  event.stopPropagation()
  showNoteContextMenu(note, event.clientX, event.clientY)
}

function handleNoteItemKeydown(event: KeyboardEvent, note: WorkNote) {
  if (
    event.key !== 'ContextMenu' &&
    !(event.shiftKey && event.key === 'F10')
  ) {
    return
  }
  event.preventDefault()
  const rect = (event.currentTarget as HTMLElement).getBoundingClientRect()
  showNoteContextMenu(note, rect.left + 24, rect.top + 36)
}

function handleNoteContextPointerDown(event: PointerEvent) {
  if (
    !noteContextMenuOpen.value ||
    !(event.target instanceof Node) ||
    noteContextMenu.value?.contains(event.target)
  ) {
    return
  }
  closeNoteContextMenu()
}

function toggleContextNoteFlag(field: NoteToggleField) {
  const target = contextMenuNote.value
  if (!target) return
  flushDraft()
  const note = noteStore.notes.find((item) => item.id === target.id)
  if (!note) {
    closeNoteContextMenu()
    emit('notify', '速记不存在或已被删除')
    return
  }

  const updated = noteStore.save({
    id: note.id,
    workspaceId: note.workspaceId,
    title: note.titleAuto ? '' : note.title,
    content: note.content,
    important: field === 'important' ? !note.important : note.important,
    resolved: field === 'resolved' ? !note.resolved : note.resolved,
    pinned: field === 'pinned' ? !note.pinned : note.pinned,
    archived: field === 'archived' ? !note.archived : note.archived,
    tags: [...note.tags],
  })
  closeNoteContextMenu()
  if (!updated) return

  if (activeNoteId.value === updated.id) {
    draft.important = updated.important
    draft.resolved = updated.resolved
    draft.pinned = updated.pinned
    draft.archived = updated.archived
    draft.updatedAt = updated.updatedAt
    saveState.value = 'saved'
  }

  if (field === 'archived') {
    filter.value = updated.archived ? 'archived' : 'active'
  } else {
    void nextTick(ensureSelection)
  }

  const messages: Record<NoteToggleField, [string, string]> = {
    pinned: ['已置顶速记', '已取消置顶'],
    important: ['已标记为重要', '已取消重要标记'],
    resolved: ['已标记为已解决', '已恢复为未解决'],
    archived: ['速记已归档', '速记已恢复'],
  }
  emit(
    'notify',
    updated[field]
      ? messages[field][0]
      : messages[field][1],
  )
}

function sendContextNoteToCodex() {
  const target = contextMenuNote.value
  if (!target) return
  flushDraft()
  const note = noteStore.notes.find((item) => item.id === target.id)
  closeNoteContextMenu()
  if (note?.content.trim()) emit('sendToCodex', note)
}

function requestContextDelete() {
  const target = contextMenuNote.value
  if (!target) return
  closeNoteContextMenu()
  deleteTarget.value = noteStore.notes.find(
    (note) => note.id === target.id,
  ) ?? target
}

function requestDelete() {
  if (activeNote.value) deleteTarget.value = activeNote.value
}

function confirmDelete() {
  const target = deleteTarget.value
  if (!target) return
  const deletingActiveNote = activeNoteId.value === target.id
  if (deletingActiveNote) {
    if (saveTimer !== null) {
      window.clearTimeout(saveTimer)
      saveTimer = null
    }
    draftDirty = false
  } else {
    flushDraft()
  }
  noteStore.remove(target.id)
  deleteTarget.value = null
  if (deletingActiveNote) {
    activeNoteId.value = ''
    creating.value = false
    resetDraft()
    void nextTick(ensureSelection)
  }
  emit('notify', `随笔「${target.title}」已删除`)
}

function tagClick(tag: string) {
  flushDraft()
  selectedTag.value = selectedTag.value === tag ? '' : tag
}

function noteDateKey(value: string) {
  return new Date(value).toDateString()
}

function noteDateLabel(value: string) {
  const date = new Date(value)
  const today = new Date()
  const yesterday = new Date()
  yesterday.setDate(today.getDate() - 1)
  if (date.toDateString() === today.toDateString()) return '今天'
  if (date.toDateString() === yesterday.toDateString()) return '昨天'
  return new Intl.DateTimeFormat('zh-CN', {
    month: 'long',
    day: 'numeric',
  }).format(date)
}

function noteTime(value: string) {
  return new Intl.DateTimeFormat('zh-CN', {
    hour: '2-digit',
    minute: '2-digit',
    hour12: false,
  }).format(new Date(value))
}

function noteExcerpt(note: WorkNote) {
  const lines = note.content.split('\n')
  const firstContentIndex = lines.findIndex((line) => line.trim())
  const firstLine =
    firstContentIndex >= 0
      ? lines[firstContentIndex]
          .trim()
          .replace(/^#+\s*/, '')
          .slice(0, 64)
      : ''
  const showsTitleInBody =
    firstContentIndex >= 0 &&
    (note.titleAuto || firstLine === note.title)
  const body =
    showsTitleInBody
      ? lines.slice(firstContentIndex + 1).join('\n')
      : note.content
  const excerpt = body
    .replace(/^#+\s*/gm, '')
    .replace(/\s+/g, ' ')
    .trim()
    .slice(0, 180)
  if (excerpt) return excerpt
  return note.images.length > 0
    ? `包含 ${note.images.length} 张图片`
    : ''
}

function noteMeta(value: string) {
  return new Intl.DateTimeFormat('zh-CN', {
    year: 'numeric',
    month: 'long',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
    hour12: false,
  }).format(new Date(value))
}

function formatImageSize(size: number) {
  if (size < 1024) return `${size} B`
  if (size < 1024 * 1024) {
    return `${(size / 1024).toFixed(0)} KB`
  }
  return `${(size / (1024 * 1024)).toFixed(1)} MB`
}

onMounted(() => {
  document.addEventListener(
    'pointerdown',
    handleNoteContextPointerDown,
    true,
  )
  document.addEventListener('scroll', closeNoteContextMenu, true)
  window.addEventListener('resize', closeNoteContextMenu)
  window.addEventListener('blur', closeNoteContextMenu)
})

onBeforeUnmount(() => {
  flushDraft()
  document.removeEventListener(
    'pointerdown',
    handleNoteContextPointerDown,
    true,
  )
  document.removeEventListener('scroll', closeNoteContextMenu, true)
  window.removeEventListener('resize', closeNoteContextMenu)
  window.removeEventListener('blur', closeNoteContextMenu)
})

defineExpose({ startComposer })
</script>

<template>
  <section class="work-notes">
    <aside class="notes-timeline" aria-label="随笔记录流">
      <header class="notes-timeline__header">
        <div>
          <small>个人工作记录</small>
          <h2>记录流</h2>
        </div>
        <button
          class="notes-new-button"
          type="button"
          aria-label="新建随笔"
          title="新建随笔"
          @click="startComposer"
        >
          <Plus :size="16" />
        </button>
      </header>

      <UiSearchInput
        v-model="searchQuery"
        class="notes-search"
        label="搜索随笔"
        placeholder="搜索内容、标题或标签"
      />

      <UiSegmentedControl
        v-model="filter"
        class="notes-filter"
        size="sm"
        :items="filterOptions"
        aria-label="筛选随笔"
      />

      <div v-if="availableTags.length" class="notes-tag-filter">
        <button
          type="button"
          :class="{ 'notes-tag-filter__active': !selectedTag }"
          @click="selectedTag = ''"
        >
          全部标签
        </button>
        <button
          v-for="tag in availableTags"
          :key="tag"
          type="button"
          :class="{ 'notes-tag-filter__active': selectedTag === tag }"
          @click="tagClick(tag)"
        >
          {{ tag }}
        </button>
      </div>

      <div class="notes-timeline__body">
        <div v-if="timelineGroups.length" class="notes-groups">
          <section
            v-for="group in timelineGroups"
            :key="group.key"
            class="notes-group"
          >
            <header>
              <span>{{ group.label }}</span>
              <small>{{ group.notes.length }}</small>
            </header>
            <div class="notes-group__list">
              <button
                v-for="note in group.notes"
                :key="note.id"
                class="note-list-item"
                :class="{
                  'note-list-item--active':
                    activeNoteId === note.id && !creating,
                  'note-list-item--resolved': note.resolved,
                }"
                type="button"
                aria-haspopup="menu"
                @click="selectNote(note)"
                @contextmenu="openNoteContextMenu($event, note)"
                @keydown="handleNoteItemKeydown($event, note)"
              >
                <span class="note-list-item__top">
                  <strong>{{ note.title }}</strong>
                  <Pin
                    v-if="note.pinned"
                    class="note-list-item__pin"
                    :size="12"
                    aria-label="已置顶"
                  />
                </span>
                <span
                  v-if="noteExcerpt(note)"
                  class="note-list-item__excerpt"
                >
                  {{ noteExcerpt(note) }}
                </span>
                <span
                  v-if="note.images.length > 0"
                  class="note-list-item__image"
                >
                  <img
                    :src="note.images[0].dataUrl"
                    alt=""
                    loading="lazy"
                  />
                  <span v-if="note.images.length > 1">
                    +{{ note.images.length - 1 }}
                  </span>
                </span>
                <span class="note-list-item__meta">
                  <time :datetime="note.updatedAt">
                    {{ noteTime(note.updatedAt) }}
                  </time>
                  <span
                    v-for="tag in note.tags.slice(0, 2)"
                    :key="tag"
                    class="note-list-item__tag"
                  >
                    {{ tag }}
                  </span>
                  <span class="note-list-item__state">
                    <Check
                      v-if="note.resolved"
                      class="note-list-item__resolved"
                      :size="12"
                      aria-label="已解决"
                    />
                    <Star
                      v-if="note.important"
                      class="note-list-item__important"
                      :size="11"
                      fill="currentColor"
                      aria-label="重要"
                    />
                  </span>
                </span>
              </button>
            </div>
          </section>
        </div>

        <div v-else class="notes-empty-list">
          <span><NotebookPen :size="22" /></span>
          <strong>
            {{ workspaceNotes.length ? '没有符合条件的记录' : '还没有随笔' }}
          </strong>
          <p>
            {{
              workspaceNotes.length
                ? '试试切换筛选条件或搜索词。'
                : '记录一个决定、一次故障或值得记住的工作细节。'
            }}
          </p>
          <UiButton
            v-if="!workspaceNotes.length"
            size="sm"
            @click="startComposer"
          >
            <Plus :size="14" />
            记录第一条
          </UiButton>
        </div>
      </div>

      <UiPagination
        :page="currentPage"
        :total="filteredNotes.length"
        label="随笔分页"
        compact
        @update:page="setPage"
      />
    </aside>

    <section class="notes-detail" aria-label="随笔编辑区">
      <template v-if="hasEditor">
        <header class="notes-detail__toolbar">
          <div class="notes-save-state">
            <UiFidgetSpinner v-if="saveState === 'saving'" :size="12" />
            <Check v-else-if="saveState === 'saved'" :size="13" />
            <Clock3 v-else :size="13" />
            {{ saveStatusText }}
          </div>
          <div class="notes-detail__actions">
            <button
              type="button"
              :disabled="
                imageImporting ||
                draft.images.length >= MAX_WORK_NOTE_IMAGES
              "
              aria-label="添加图片"
              title="添加图片，也可以直接粘贴或拖入截图"
              @click="chooseNoteImages"
            >
              <UiFidgetSpinner v-if="imageImporting" :size="14" />
              <ImagePlus v-else :size="15" />
            </button>
            <button
              class="notes-action--codex"
              type="button"
              :disabled="!canSendToCodex"
              aria-label="交给 Codex 分析解决"
              :title="
                canSendToCodex
                  ? '交给 Codex 分析解决'
                  : '图片速记需要至少一段文字才能交给 Codex'
              "
              @click="sendCurrentNoteToCodex"
            >
              <Bot :size="14" />
              <span>交给 Codex</span>
            </button>
            <button
              type="button"
              :class="{ 'notes-action--active': draft.pinned }"
              :disabled="!canPersist"
              :aria-label="draft.pinned ? '取消置顶' : '置顶随笔'"
              :title="draft.pinned ? '取消置顶' : '置顶'"
              @click="togglePinned"
            >
              <Pin :size="15" />
            </button>
            <button
              type="button"
              :class="{ 'notes-action--important': draft.important }"
              :disabled="!canPersist"
              :aria-label="draft.important ? '取消重要标记' : '标记为重要'"
              :title="draft.important ? '取消重要标记' : '标记重要'"
              @click="toggleImportant"
            >
              <Star
                :size="15"
                :fill="draft.important ? 'currentColor' : 'none'"
              />
            </button>
            <button
              type="button"
              :class="{ 'notes-action--resolved': draft.resolved }"
              :disabled="!canPersist"
              :aria-label="draft.resolved ? '标记为未解决' : '标记为已解决'"
              :title="draft.resolved ? '恢复为未解决' : '标记为已解决'"
              @click="toggleResolved"
            >
              <Check :size="15" />
            </button>
            <button
              type="button"
              :class="{ 'notes-action--active': draft.archived }"
              :disabled="!canPersist"
              :aria-label="draft.archived ? '恢复随笔' : '归档随笔'"
              :title="draft.archived ? '恢复' : '归档'"
              @click="toggleArchived"
            >
              <ArchiveRestore v-if="draft.archived" :size="15" />
              <Archive v-else :size="15" />
            </button>
            <button
              v-if="creating"
              type="button"
              aria-label="取消新建"
              title="取消"
              @click="cancelComposer"
            >
              <X :size="15" />
            </button>
            <button
              v-else
              class="notes-action--danger"
              type="button"
              aria-label="删除随笔"
              title="删除"
              @click="requestDelete"
            >
              <Trash2 :size="15" />
            </button>
          </div>
        </header>

        <div
          class="notes-detail__scroll"
          @paste="handleContentPaste"
          @dragover.prevent
          @drop="handleContentDrop"
        >
          <input
            v-model="draft.title"
            class="notes-title-input"
            type="text"
            maxlength="80"
            aria-label="随笔标题"
            placeholder="标题（可选）"
            @input="scheduleAutoSave"
            @blur="flushDraft"
          />

          <div class="notes-detail__meta">
            <span v-if="draft.updatedAt">
              更新于 {{ noteMeta(draft.updatedAt) }}
            </span>
            <span v-else>新记录</span>
            <span v-if="draft.resolved" class="notes-resolved-badge">
              <Check :size="11" />
              已解决
            </span>
            <span>
              {{ draft.content.length }} 字符
              <template v-if="draft.images.length">
                · {{ draft.images.length }} 张图片
              </template>
            </span>
          </div>

          <div class="notes-editor-tags">
            <span class="notes-editor-tags__label">
              <Tag :size="13" />
              标签
            </span>
            <button
              v-for="tag in draft.tags"
              :key="tag"
              class="notes-editor-tag"
              type="button"
              :aria-label="`移除标签 ${tag}`"
              @click="removeTag(tag)"
            >
              {{ tag }}
              <X :size="11" />
            </button>
            <UiInput
              ref="tagInput"
              v-model="tagDraft"
              class="notes-editor-tags__input"
              size="sm"
              maxlength="24"
              aria-label="添加标签"
              placeholder="+ 添加标签"
              @keydown="handleTagKeydown"
              @blur="addTag"
            />
          </div>
          <p v-if="tagError" class="notes-tag-error" role="alert">
            {{ tagError }}
          </p>

          <textarea
            ref="contentInput"
            v-model="draft.content"
            class="notes-content-input"
            maxlength="20000"
            aria-label="随笔内容"
            placeholder="写下今天值得记住的事情、决定或结论…"
            @input="scheduleAutoSave"
            @blur="flushDraft"
          />
          <input
            ref="imageInput"
            class="notes-image-input"
            type="file"
            accept="image/png,image/jpeg,image/webp,image/gif,image/bmp"
            multiple
            @change="handleImageInput"
          />

          <div
            v-if="draft.images.length > 0 || imageImporting"
            class="notes-image-list"
          >
            <figure
              v-for="image in draft.images"
              :key="image.id"
              class="notes-image-card"
            >
              <button
                class="notes-image-card__preview"
                type="button"
                :aria-label="`查看图片 ${image.name}`"
                @click="imagePreview = image"
              >
                <img
                  :src="image.dataUrl"
                  :alt="image.name"
                  loading="lazy"
                />
                <Maximize2 :size="14" />
              </button>
              <button
                class="notes-image-card__remove"
                type="button"
                :aria-label="`移除图片 ${image.name}`"
                title="移除图片"
                @click="removeDraftImage(image.id)"
              >
                <X :size="12" />
              </button>
              <figcaption>{{ image.name }}</figcaption>
            </figure>
            <div
              v-if="imageImporting"
              class="notes-image-loading"
              aria-live="polite"
            >
              <UiFidgetSpinner :size="16" />
              正在处理图片…
            </div>
          </div>
          <p
            v-else-if="draft.content"
            class="notes-image-hint"
          >
            可直接粘贴或拖入截图
          </p>
        </div>
      </template>

      <div v-else class="notes-detail-empty">
        <span><NotebookPen :size="30" /></span>
        <h2>把重要的事，留在这里</h2>
        <p>随手记录工作中的决定、故障、结论和待跟进事项。</p>
        <UiButton variant="primary" size="lg" @click="startComposer">
          <Plus :size="15" />
          新建随笔
        </UiButton>
        <small>快捷键 Command + Shift + N</small>
      </div>
    </section>

    <Teleport to="body">
      <Transition name="notes-context-menu">
        <div
          v-if="noteContextMenuOpen && contextMenuNote"
          ref="noteContextMenu"
          class="notes-context-menu"
          role="menu"
          aria-label="速记操作"
          :style="{
            left: `${noteContextMenuX}px`,
            top: `${noteContextMenuY}px`,
          }"
          @contextmenu.prevent
          @keydown.esc.prevent.stop="closeNoteContextMenu"
        >
          <button
            type="button"
            role="menuitem"
            @click="sendContextNoteToCodex"
          >
            <Bot :size="15" />
            <span>交给 Codex</span>
          </button>
          <div class="notes-context-menu__separator" role="separator" />
          <button
            type="button"
            role="menuitem"
            @click="toggleContextNoteFlag('pinned')"
          >
            <Pin
              :size="15"
              :fill="contextMenuNote.pinned ? 'currentColor' : 'none'"
            />
            <span>
              {{ contextMenuNote.pinned ? '取消置顶' : '置顶' }}
            </span>
          </button>
          <button
            type="button"
            role="menuitem"
            @click="toggleContextNoteFlag('important')"
          >
            <Star
              :size="15"
              :fill="contextMenuNote.important ? 'currentColor' : 'none'"
            />
            <span>
              {{
                contextMenuNote.important
                  ? '取消重要标记'
                  : '标记为重要'
              }}
            </span>
          </button>
          <button
            type="button"
            role="menuitem"
            @click="toggleContextNoteFlag('resolved')"
          >
            <Check :size="15" />
            <span>
              {{
                contextMenuNote.resolved
                  ? '恢复为未解决'
                  : '标记为已解决'
              }}
            </span>
          </button>
          <button
            type="button"
            role="menuitem"
            @click="toggleContextNoteFlag('archived')"
          >
            <ArchiveRestore
              v-if="contextMenuNote.archived"
              :size="15"
            />
            <Archive v-else :size="15" />
            <span>
              {{ contextMenuNote.archived ? '恢复速记' : '归档' }}
            </span>
          </button>
          <div class="notes-context-menu__separator" role="separator" />
          <button
            class="notes-context-menu__danger"
            type="button"
            role="menuitem"
            @click="requestContextDelete"
          >
            <Trash2 :size="15" />
            <span>删除</span>
          </button>
        </div>
      </Transition>
    </Teleport>

    <UiConfirmDialog
      v-if="deleteTarget"
      title="删除随笔？"
      :description="`「${deleteTarget.title}」将从当前工作空间中移除。`"
      warning="删除后无法恢复，请确认这条记录不再需要。"
      confirm-label="删除随笔"
      @close="deleteTarget = null"
      @confirm="confirmDelete"
    />

    <UiDialog
      v-if="imagePreview"
      :title="imagePreview.name"
      :description="`${imagePreview.width} × ${imagePreview.height} · ${formatImageSize(imagePreview.size)}`"
      size="wide"
      height="tall"
      scroll-mode="contained"
      @close="imagePreview = null"
    >
      <div class="notes-image-preview">
        <img :src="imagePreview.dataUrl" :alt="imagePreview.name" />
      </div>
      <template #footer>
        <UiButton size="lg" @click="imagePreview = null">
          关闭
        </UiButton>
      </template>
    </UiDialog>
  </section>
</template>

<style scoped>
.work-notes {
  display: grid;
  min-height: 620px;
  overflow: hidden;
  grid-template-columns: 292px minmax(0, 1fr);
  background: var(--canvas-raised);
  border: 1px solid var(--line);
  border-radius: var(--radius-panel);
  box-shadow: var(--shadow-panel);
  animation: notes-enter var(--duration-window) var(--ease-apple) both;
}

.notes-timeline {
  display: flex;
  min-width: 0;
  min-height: 0;
  flex-direction: column;
  background: var(--surface-secondary);
  border-right: 1px solid var(--line-soft);
}

.notes-timeline__header {
  display: flex;
  min-height: 76px;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  padding: var(--space-4) var(--space-4) var(--space-3);
}

.notes-timeline__header > div {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 2px;
}

.notes-timeline__header small {
  color: var(--text-subtle);
  font-family: var(--font-mono);
  font-size: var(--font-caption);
}

.notes-timeline__header h2 {
  margin: 0;
  color: var(--text);
  font-size: var(--font-title);
  font-weight: var(--weight-emphasis);
}

.notes-new-button {
  display: grid;
  width: 30px;
  height: 30px;
  padding: 0;
  color: var(--icon);
  background: var(--control-bg);
  border-radius: var(--radius-control);
  box-shadow: var(--control-shadow);
  place-items: center;
}

.notes-new-button:hover {
  color: var(--icon-hover);
  background: var(--hover-bg);
}

.notes-search {
  width: calc(100% - var(--space-6));
  margin: 0 var(--space-3) var(--space-3);
}

.notes-filter {
  width: calc(100% - var(--space-6));
  margin: 0 var(--space-3) var(--space-3);
}

.notes-tag-filter {
  display: flex;
  gap: var(--space-1);
  padding: 0 var(--space-3) var(--space-3);
  overflow-x: auto;
  scrollbar-width: none;
}

.notes-tag-filter::-webkit-scrollbar {
  display: none;
}

.notes-tag-filter button {
  height: 22px;
  flex: 0 0 auto;
  padding: 0 var(--space-2);
  color: var(--text-muted);
  font-size: var(--font-caption);
  background: transparent;
  border-radius: var(--radius-badge);
}

.notes-tag-filter button:hover {
  color: var(--text);
  background: var(--hover-bg);
}

.notes-tag-filter .notes-tag-filter__active {
  color: var(--category-chip-color);
  background: var(--category-chip-bg);
  box-shadow: inset 0 0 0 0.5px var(--category-chip-border);
}

.notes-timeline__body {
  min-height: 0;
  flex: 1;
  overflow-y: auto;
  border-top: 1px solid var(--line-soft);
}

.notes-groups {
  display: flex;
  flex-direction: column;
}

.notes-group > header {
  display: flex;
  height: 30px;
  align-items: center;
  justify-content: space-between;
  padding: 0 var(--space-4);
  color: var(--text-subtle);
  font-size: var(--font-caption);
  font-weight: var(--weight-emphasis);
}

.notes-group > header small {
  font-family: var(--font-mono);
  font-size: var(--font-caption);
}

.notes-group__list {
  display: flex;
  flex-direction: column;
}

.note-list-item {
  display: flex;
  width: 100%;
  min-height: 82px;
  padding: var(--space-2) var(--space-4) var(--space-3);
  text-align: left;
  background: transparent;
  border-bottom: 1px solid var(--line-soft);
  flex-direction: column;
  transition: background var(--duration-fast) var(--ease-apple);
}

.note-list-item:hover {
  background: var(--hover-bg);
}

.note-list-item--active {
  background: var(--canvas-raised);
  box-shadow: inset 2px 0 0 var(--system-blue);
}

.note-list-item--active:hover {
  background: var(--canvas-raised);
}

.note-list-item--resolved .note-list-item__top strong,
.note-list-item--resolved .note-list-item__excerpt {
  color: var(--text-muted);
  text-decoration: line-through;
  text-decoration-color: var(--text-subtle);
  text-decoration-thickness: 1px;
}

.note-list-item__top {
  display: flex;
  min-width: 0;
  align-items: center;
  gap: var(--space-2);
}

.note-list-item__top strong {
  min-width: 0;
  flex: 1;
  overflow: hidden;
  color: var(--text);
  font-size: var(--font-body);
  font-weight: var(--weight-emphasis);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.note-list-item__pin {
  flex: 0 0 auto;
  color: var(--system-blue);
}

.note-list-item__excerpt {
  display: -webkit-box;
  overflow: hidden;
  margin-top: var(--space-1);
  color: var(--text-muted);
  font-size: var(--font-caption);
  line-height: var(--line-caption);
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.note-list-item__image {
  position: relative;
  display: block;
  width: 72px;
  height: 42px;
  overflow: hidden;
  margin-top: var(--space-2);
  background: var(--surface-inset);
  border: 1px solid var(--line-soft);
  border-radius: var(--radius-control);
}

.note-list-item__image img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.note-list-item__image > span {
  position: absolute;
  right: 3px;
  bottom: 3px;
  padding: 0 4px;
  color: #fff;
  font-size: var(--font-caption);
  line-height: 16px;
  background: rgb(0 0 0 / 58%);
  border-radius: var(--radius-badge);
}

.note-list-item__meta {
  display: flex;
  min-width: 0;
  align-items: center;
  gap: var(--space-1);
  margin-top: var(--space-2);
  color: var(--text-subtle);
  font-size: var(--font-caption);
}

.note-list-item__meta time {
  flex: 0 0 auto;
  font-family: var(--font-mono);
}

.note-list-item__tag {
  overflow: hidden;
  max-width: 76px;
  padding: 1px var(--space-1);
  color: var(--text-muted);
  background: var(--category-chip-bg);
  border-radius: var(--radius-badge);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.note-list-item__state {
  display: inline-flex;
  margin-left: auto;
  align-items: center;
  gap: var(--space-1);
  flex: 0 0 auto;
}

.note-list-item__resolved {
  color: var(--system-green);
}

.note-list-item__important {
  flex: 0 0 auto;
  color: var(--system-orange);
}

.notes-empty-list {
  display: flex;
  min-height: 350px;
  align-items: center;
  justify-content: center;
  padding: var(--space-5);
  text-align: center;
  flex-direction: column;
}

.notes-empty-list > span {
  display: grid;
  width: 43px;
  height: 43px;
  color: var(--icon);
  background: var(--surface-inset);
  border-radius: var(--radius-panel);
  place-items: center;
}

.notes-empty-list strong {
  margin-top: var(--space-3);
  color: var(--text);
  font-size: var(--font-body);
  font-weight: var(--weight-emphasis);
}

.notes-empty-list p {
  max-width: 220px;
  margin: var(--space-1) 0 var(--space-4);
  color: var(--text-muted);
  font-size: var(--font-caption);
  line-height: var(--line-caption);
}

.notes-detail {
  display: flex;
  min-width: 0;
  min-height: 0;
  flex-direction: column;
  background: var(--canvas-raised);
}

.notes-detail__toolbar {
  display: flex;
  min-height: 52px;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  padding: var(--space-2) var(--space-5);
  border-bottom: 1px solid var(--line-soft);
}

.notes-save-state {
  display: inline-flex;
  align-items: center;
  gap: var(--space-1);
  color: var(--text-subtle);
  font-size: var(--font-caption);
}

.notes-detail__actions {
  display: flex;
  align-items: center;
  gap: var(--space-1);
}

.notes-detail__actions button {
  display: grid;
  width: 28px;
  height: 28px;
  padding: 0;
  color: var(--icon);
  background: transparent;
  border-radius: var(--radius-control);
  place-items: center;
}

.notes-detail__actions button:hover:not(:disabled) {
  color: var(--icon-hover);
  background: var(--hover-bg);
}

.notes-detail__actions button.notes-action--codex {
  display: inline-flex;
  width: auto;
  min-width: 0;
  gap: 5px;
  padding: 0 9px;
  color: var(--accent);
  font-size: var(--font-caption);
  font-weight: var(--weight-emphasis);
  background: var(--accent-soft);
}

.notes-detail__actions button.notes-action--codex:hover:not(:disabled) {
  color: var(--accent-strong);
  background: color-mix(
    in srgb,
    var(--accent) 14%,
    var(--canvas-raised)
  );
}

.notes-detail__actions button:disabled {
  opacity: 0.35;
}

.notes-detail__actions .notes-action--active {
  color: var(--system-blue);
  background: var(--accent-soft);
}

.notes-detail__actions .notes-action--important {
  color: var(--system-orange);
  background: color-mix(in srgb, var(--system-orange) 10%, transparent);
}

.notes-detail__actions .notes-action--resolved {
  color: var(--system-green);
  background: color-mix(in srgb, var(--system-green) 10%, transparent);
}

.notes-detail__actions .notes-action--danger:hover {
  color: var(--system-red);
  background: color-mix(in srgb, var(--system-red) 8%, transparent);
}

.notes-detail__scroll {
  display: flex;
  min-height: 0;
  flex: 1;
  padding: var(--space-5) var(--space-8) var(--space-6);
  overflow-y: auto;
  flex-direction: column;
}

.notes-title-input {
  width: 100%;
  padding: 0;
  color: var(--text);
  font-family: var(--font-sans);
  font-size: var(--font-metric);
  font-weight: var(--weight-strong);
  line-height: 1.35;
  background: transparent;
  border: 0;
}

.notes-title-input::placeholder {
  color: var(--placeholder);
}

.notes-title-input:focus-visible,
.notes-content-input:focus-visible {
  outline: none;
}

.notes-detail__meta {
  display: flex;
  align-items: center;
  gap: var(--space-3);
  margin-top: var(--space-2);
  color: var(--text-subtle);
  font-size: var(--font-caption);
}

.notes-resolved-badge {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  padding: 1px var(--space-1);
  color: var(--system-green);
  background: color-mix(in srgb, var(--system-green) 10%, transparent);
  border-radius: var(--radius-badge);
}

.notes-editor-tags {
  display: flex;
  min-height: 32px;
  align-items: center;
  gap: var(--space-1);
  padding: var(--space-3) 0;
  margin-top: var(--space-3);
  border-top: 1px solid var(--line-soft);
  border-bottom: 1px solid var(--line-soft);
  flex-wrap: wrap;
}

.notes-editor-tags__label {
  display: inline-flex;
  align-items: center;
  gap: var(--space-1);
  margin-right: var(--space-1);
  color: var(--text-muted);
  font-size: var(--font-caption);
}

.notes-editor-tag {
  display: inline-flex;
  height: 22px;
  align-items: center;
  gap: 3px;
  padding: 0 var(--space-2);
  color: var(--category-chip-color);
  font-size: var(--font-caption);
  background: var(--category-chip-bg);
  border-radius: var(--radius-badge);
  box-shadow: inset 0 0 0 0.5px var(--category-chip-border);
}

.notes-editor-tags__input {
  width: 92px;
  border: 0;
  box-shadow: none;
}

.notes-editor-tags__input:focus {
  box-shadow: none;
}

.notes-tag-error {
  margin: var(--space-1) 0 0;
  color: var(--system-red);
  font-size: var(--font-caption);
}

.notes-content-input {
  width: 100%;
  min-height: 360px;
  flex: 1;
  padding: var(--space-5) 0 0;
  color: var(--text);
  font-family: var(--font-sans);
  font-size: var(--font-body);
  line-height: 1.75;
  resize: vertical;
  background: transparent;
  border: 0;
}

.notes-content-input::placeholder {
  color: var(--placeholder);
}

.notes-image-input {
  display: none;
}

.notes-image-list {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(148px, 1fr));
  gap: var(--space-3);
  padding-top: var(--space-4);
}

.notes-image-card {
  position: relative;
  min-width: 0;
  margin: 0;
}

.notes-image-card__preview {
  position: relative;
  display: block;
  width: 100%;
  overflow: hidden;
  aspect-ratio: 16 / 10;
  background: var(--surface-inset);
  border: 1px solid var(--line-soft);
  border-radius: var(--radius-control);
}

.notes-image-card__preview img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform var(--duration-fast) var(--ease-apple);
}

.notes-image-card__preview:hover img {
  transform: scale(1.02);
}

.notes-image-card__preview svg {
  position: absolute;
  right: 6px;
  bottom: 6px;
  padding: 3px;
  box-sizing: content-box;
  color: #fff;
  background: rgb(0 0 0 / 52%);
  border-radius: var(--radius-badge);
}

.notes-image-card__remove {
  position: absolute;
  top: 5px;
  right: 5px;
  display: grid;
  width: 24px;
  height: 24px;
  color: #fff;
  background: rgb(0 0 0 / 58%);
  border-radius: 50%;
  place-items: center;
}

.notes-image-card__remove:hover {
  background: var(--system-red);
}

.notes-image-card figcaption {
  overflow: hidden;
  margin-top: 4px;
  color: var(--text-subtle);
  font-size: var(--font-caption);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.notes-image-loading {
  display: flex;
  min-height: 92px;
  align-items: center;
  justify-content: center;
  gap: var(--space-2);
  color: var(--text-subtle);
  font-size: var(--font-caption);
  background: var(--surface-inset);
  border-radius: var(--radius-control);
}

.notes-image-hint {
  margin: var(--space-3) 0 0;
  color: var(--text-subtle);
  font-size: var(--font-caption);
}

.notes-image-preview {
  display: flex;
  min-height: 100%;
  align-items: center;
  justify-content: center;
  padding: var(--space-4);
  background: var(--surface-inset);
}

.notes-image-preview img {
  display: block;
  max-width: 100%;
  max-height: calc(100dvh - 220px);
  object-fit: contain;
  border-radius: var(--radius-control);
}

.notes-detail-empty {
  display: flex;
  min-height: 100%;
  align-items: center;
  justify-content: center;
  padding: var(--space-8);
  text-align: center;
  flex-direction: column;
}

.notes-detail-empty > span {
  display: grid;
  width: 58px;
  height: 58px;
  color: var(--system-blue);
  background: var(--accent-soft);
  border-radius: var(--radius-panel);
  place-items: center;
}

.notes-detail-empty h2 {
  margin: var(--space-4) 0 0;
  color: var(--text);
  font-size: var(--font-title);
  font-weight: var(--weight-emphasis);
}

.notes-detail-empty p {
  max-width: 360px;
  margin: var(--space-2) 0 var(--space-5);
  color: var(--text-muted);
  font-size: var(--font-caption);
  line-height: var(--line-caption);
}

.notes-detail-empty small {
  margin-top: var(--space-4);
  color: var(--text-subtle);
  font-family: var(--font-mono);
  font-size: var(--font-caption);
}

.notes-context-menu {
  position: fixed;
  z-index: var(--z-popover);
  width: 208px;
  padding: 4px;
  background: var(--dropdown-bg);
  border: 1px solid var(--dropdown-border);
  border-radius: 10px;
  box-shadow: var(--dropdown-shadow);
  backdrop-filter: blur(24px) saturate(1.35);
}

.notes-context-menu > button {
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

.notes-context-menu > button:hover,
.notes-context-menu > button:focus-visible {
  background: var(--hover-bg);
  outline: none;
}

.notes-context-menu > button > svg {
  flex: 0 0 auto;
  color: var(--text-muted);
}

.notes-context-menu > button > span {
  min-width: 0;
  flex: 1;
}

.notes-context-menu > .notes-context-menu__danger,
.notes-context-menu > .notes-context-menu__danger > svg {
  color: var(--system-red);
}

.notes-context-menu__separator {
  height: 1px;
  margin: 4px 6px;
  background: var(--line-soft);
}

.notes-context-menu-enter-active,
.notes-context-menu-leave-active {
  transition:
    opacity var(--duration-fast) var(--ease-apple),
    transform var(--duration-fast) var(--ease-apple);
  transform-origin: top left;
}

.notes-context-menu-enter-from,
.notes-context-menu-leave-to {
  opacity: 0;
  transform: translateY(-3px) scale(0.98);
}

@media (max-width: 900px) {
  .work-notes {
    grid-template-columns: 1fr;
  }

  .notes-timeline {
    max-height: 430px;
    border-right: 0;
    border-bottom: 1px solid var(--line-soft);
  }

  .notes-detail {
    min-height: 520px;
  }
}

@media (max-width: 560px) {
  .work-notes {
    min-height: 0;
    border-radius: var(--radius-panel);
  }

  .notes-timeline {
    max-height: 390px;
  }

  .notes-detail__toolbar {
    padding: var(--space-2) var(--space-3);
  }

  .notes-detail__actions button.notes-action--codex {
    width: 28px;
    padding: 0;
  }

  .notes-detail__actions .notes-action--codex span {
    display: none;
  }

  .notes-save-state {
    overflow: hidden;
    max-width: 122px;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .notes-detail__scroll {
    padding: var(--space-4) var(--space-4) var(--space-5);
  }

  .notes-content-input {
    min-height: 300px;
  }
}

@keyframes notes-enter {
  from {
    opacity: 0;
    transform: translateY(4px);
  }

  to {
    opacity: 1;
    transform: translateY(0);
  }
}
</style>
