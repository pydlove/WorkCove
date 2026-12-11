import type {
  WorkTask,
  WorkTaskAttachment,
  WorkTaskExecutionUpdate,
} from '@/types/workbench'

export type WorkTaskFilter =
  | 'all'
  | 'todo'
  | 'running'
  | 'completed'

export function workTaskExecutionStatus(task: WorkTask) {
  return task.executionStatus ?? (task.done ? 'completed' : 'todo')
}

export function workTaskDisplayText(task: WorkTask) {
  return task.description?.trim() || task.title.trim()
}

export function workTaskListSummary(
  task: WorkTask,
  maxLength = 20,
) {
  const text = workTaskDisplayText(task).replace(/\s+/g, ' ')
  const characters = Array.from(text)
  return characters.length > maxLength
    ? `${characters.slice(0, maxLength).join('')}...`
    : text
}

export function workTaskTitleFromDescription(description: string) {
  return Array.from(
    description.trim().replace(/\s+/g, ' '),
  )
    .slice(0, 200)
    .join('')
}

export function workTaskMatchesFilter(
  task: WorkTask,
  filter: WorkTaskFilter,
) {
  if (filter === 'all') return true
  if (task.done) return filter === 'completed'
  const status = workTaskExecutionStatus(task)
  if (filter === 'todo') {
    return (
      status === 'todo' ||
      status === 'failed' ||
      status === 'interrupted'
    )
  }
  return status === filter
}

export function normalizeWorkTask(
  task: WorkTask,
  workspaceId: string,
): WorkTask {
  const executionStatus = workTaskExecutionStatus(task)
  const done =
    typeof task.done === 'boolean'
      ? task.done
      : executionStatus === 'completed'
  return {
    ...task,
    workspaceId: task.workspaceId ?? workspaceId,
    description:
      typeof task.description === 'string' ? task.description : '',
    executionStatus,
    executionResult:
      typeof task.executionResult === 'string'
        ? task.executionResult
        : '',
    executionError:
      typeof task.executionError === 'string'
        ? task.executionError
        : '',
    attachments: Array.isArray(task.attachments)
      ? task.attachments
          .filter(isWorkTaskAttachment)
          .slice(0, 8)
      : [],
    done,
  }
}

function isWorkTaskAttachment(
  value: unknown,
): value is WorkTaskAttachment {
  if (!value || typeof value !== 'object') return false
  const attachment = value as Partial<WorkTaskAttachment>
  return (
    typeof attachment.id === 'string' &&
    typeof attachment.name === 'string' &&
    typeof attachment.contentType === 'string' &&
    typeof attachment.size === 'number' &&
    Number.isFinite(attachment.size) &&
    attachment.size >= 0 &&
    (attachment.kind === 'image' || attachment.kind === 'file')
  )
}

export function applyWorkTaskExecutionUpdate(
  tasks: WorkTask[],
  update: WorkTaskExecutionUpdate,
  now = new Date().toISOString(),
) {
  let changed = false
  const next = tasks.map((task) => {
    if (task.id !== update.taskId) return task
    changed = true
    const running = update.status === 'running'
    return {
      ...task,
      executionStatus: update.status,
      codexSessionId: update.codexSessionId,
      codexTaskId: update.codexTaskId,
      executionResult: running
        ? task.executionResult ?? ''
        : update.result?.trim() ?? '',
      executionError: running
        ? ''
        : update.error?.trim() ?? '',
      done: task.done,
      lastExecutedAt: now,
      updatedAt: now,
    } satisfies WorkTask
  })
  return changed ? next : tasks
}
