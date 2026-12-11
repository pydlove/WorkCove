<script setup lang="ts">
import {
  Coffee,
  DoorOpen,
  Droplets,
  Footprints,
  HeartPulse,
  History,
  Settings2,
  X,
} from '@lucide/vue'
import {
  computed,
  nextTick,
  onBeforeUnmount,
  onMounted,
  ref,
  watch,
} from 'vue'

import WellnessHistoryDialog from '@/components/business/workbench/WellnessHistoryDialog.vue'
import WellnessReminderSettingsDialog from '@/components/business/workbench/WellnessReminderSettingsDialog.vue'
import { useAuthStore } from '@/stores/useAuthStore'
import { useWellnessStore } from '@/stores/useWellnessStore'
import type { WellnessActionType } from '@/types/wellness'
import {
  localDateKey,
  wellnessDaySummary,
} from '@/utils/wellness'

const emit = defineEmits<{
  notify: [message: string]
}>()

const WATER_GOAL = 8
const MOVEMENT_GOAL = 6

const auth = useAuthStore()
const wellness = useWellnessStore()
const root = ref<HTMLElement | null>(null)
const triggerButton = ref<HTMLButtonElement | null>(null)
const panel = ref<HTMLElement | null>(null)
const open = ref(false)
const now = ref(new Date())
const historyOpen = ref(false)
const reminderSettingsOpen = ref(false)
let dayRefreshTimer: number | null = null

const today = computed(() => localDateKey(now.value))
const summary = computed(() =>
  wellnessDaySummary(wellness.data, today.value, now.value),
)
const workStatusLabel = computed(() =>
  summary.value.activeWorkStartedAt
    ? '工作中，可随时快捷记录'
    : summary.value.clockInAt
      ? '今天的工作已结束'
      : '今天还未完成上班打卡',
)

watch(
  () => auth.email,
  (email) => wellness.load(email),
  { immediate: true },
)

function refreshDay() {
  now.value = new Date()
  if (!wellness.ownerEmail) return
  wellness.ensureDay(now.value)
  wellness.closeStaleSessions(now.value)
}

function togglePanel() {
  if (open.value) {
    closePanel()
    return
  }
  refreshDay()
  open.value = true
  void nextTick(() => {
    panel.value
      ?.querySelector<HTMLButtonElement>('.wellness-quick-actions__action')
      ?.focus()
  })
}

function closePanel(restoreFocus = false) {
  open.value = false
  if (restoreFocus) {
    void nextTick(() => triggerButton.value?.focus())
  }
}

function recordAction(type: WellnessActionType) {
  refreshDay()
  wellness.recordAction(type, now.value)
  emit(
    'notify',
    type === 'water'
      ? '已记录一杯水'
      : type === 'restroom'
        ? '已记录一次洗手间'
        : '已记录一次工位活动',
  )
}

function startRest() {
  refreshDay()
  if (!wellness.startRest(now.value)) return
  closePanel()
  emit('notify', '休息计时开始，先离开屏幕一会儿')
}

function openHistory() {
  closePanel()
  historyOpen.value = true
}

function openReminderSettings() {
  closePanel()
  reminderSettingsOpen.value = true
}

function handlePointerDown(event: PointerEvent) {
  if (!open.value) return
  const target = event.target
  if (target instanceof Node && !root.value?.contains(target)) {
    closePanel()
  }
}

function handleKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape' && open.value) {
    closePanel(true)
  }
}

function handleVisibilityChange() {
  if (document.visibilityState === 'visible') refreshDay()
}

onMounted(() => {
  refreshDay()
  dayRefreshTimer = window.setInterval(refreshDay, 30_000)
  document.addEventListener('pointerdown', handlePointerDown)
  document.addEventListener(
    'visibilitychange',
    handleVisibilityChange,
  )
  window.addEventListener('keydown', handleKeydown)
})

onBeforeUnmount(() => {
  if (dayRefreshTimer !== null) window.clearInterval(dayRefreshTimer)
  document.removeEventListener('pointerdown', handlePointerDown)
  document.removeEventListener(
    'visibilitychange',
    handleVisibilityChange,
  )
  window.removeEventListener('keydown', handleKeydown)
})
</script>

<template>
  <div ref="root" class="wellness-quick-actions">
    <div
      class="wellness-quick-actions__direct"
      role="group"
      aria-label="健康快捷记录"
    >
      <button
        class="wellness-quick-actions__action is-water"
        type="button"
        aria-label="记录喝了一杯水"
        :title="`记录喝水 · 今日 ${summary.water} / ${WATER_GOAL}，点击 +1`"
        @click="recordAction('water')"
      >
        <Droplets :size="14" />
        <small
          class="wellness-quick-actions__count"
          aria-hidden="true"
        >
          {{ summary.water }}
        </small>
      </button>

      <button
        class="wellness-quick-actions__action is-movement"
        type="button"
        aria-label="记录一次工位活动"
        :title="`记录活动 · 今日 ${summary.movements} / ${MOVEMENT_GOAL}，点击 +1`"
        @click="recordAction('stand')"
      >
        <Footprints :size="14" />
        <small
          class="wellness-quick-actions__count"
          aria-hidden="true"
        >
          {{ summary.movements }}
        </small>
      </button>

      <button
        class="wellness-quick-actions__action is-restroom"
        type="button"
        aria-label="记录去洗手间"
        :title="`记录洗手间 · 今日 ${summary.restroom} 次，点击 +1`"
        @click="recordAction('restroom')"
      >
        <DoorOpen :size="14" />
        <small
          class="wellness-quick-actions__count"
          aria-hidden="true"
        >
          {{ summary.restroom }}
        </small>
      </button>
    </div>

    <button
      ref="triggerButton"
      class="wellness-quick-actions__trigger"
      type="button"
      aria-label="打开休息、记录与提醒设置"
      aria-controls="wellness-quick-actions-panel"
      :aria-expanded="open"
      title="休息、记录与提醒设置"
      @click="togglePanel"
    >
      <Coffee :size="15" />
      <span
        v-if="wellness.data.activeRest"
        class="wellness-quick-actions__status"
        aria-hidden="true"
      />
    </button>

    <Transition name="wellness-quick-actions">
      <section
        v-if="open"
        id="wellness-quick-actions-panel"
        ref="panel"
        class="wellness-quick-actions__panel"
        role="region"
        aria-label="今日关怀快捷操作"
      >
        <header class="wellness-quick-actions__header">
          <span class="wellness-quick-actions__heading">
            <span class="wellness-quick-actions__heading-icon">
              <HeartPulse :size="16" />
            </span>
            <span>
              <strong>今日关怀</strong>
              <small>{{ workStatusLabel }}</small>
            </span>
          </span>
          <button
            class="wellness-quick-actions__close"
            type="button"
            aria-label="关闭健康快捷操作"
            @click="closePanel(true)"
          >
            <X :size="14" />
          </button>
        </header>

        <footer class="wellness-quick-actions__footer">
          <button
            type="button"
            :disabled="Boolean(wellness.data.activeRest)"
            @click="startRest"
          >
            <Coffee :size="14" />
            <span>
              {{ wellness.data.activeRest ? '休息中' : '休息一下' }}
            </span>
          </button>
          <button type="button" @click="openHistory">
            <History :size="14" />
            <span>记录</span>
          </button>
          <button type="button" @click="openReminderSettings">
            <Settings2 :size="14" />
            <span>提醒设置</span>
          </button>
        </footer>
      </section>
    </Transition>

    <WellnessHistoryDialog
      v-if="historyOpen"
      @close="historyOpen = false"
    />

    <WellnessReminderSettingsDialog
      v-if="reminderSettingsOpen"
      @close="reminderSettingsOpen = false"
      @saved="emit('notify', '健康提醒间隔已保存')"
    />
  </div>
</template>

<style scoped>
.wellness-quick-actions {
  position: relative;
  display: flex;
  align-items: center;
  gap: 8px;
}

.wellness-quick-actions__direct {
  display: flex;
  min-width: 0;
  align-items: center;
  gap: 5px;
  padding: 0;
  overflow: visible;
  background: transparent;
  border: 0;
  box-shadow: none;
}

.wellness-quick-actions__trigger {
  position: relative;
  display: grid;
  width: 28px;
  height: 28px;
  padding: 0;
  color: var(--accent);
  background: color-mix(
    in srgb,
    var(--accent) 13%,
    transparent
  );
  border-radius: var(--radius-control);
  box-shadow: inset 0 0 0 0.5px
    color-mix(in srgb, var(--accent) 30%, transparent);
  place-items: center;
}

.wellness-quick-actions__trigger:hover,
.wellness-quick-actions__trigger[aria-expanded="true"] {
  color: var(--accent-strong);
  background: color-mix(
    in srgb,
    var(--accent) 20%,
    transparent
  );
}

.wellness-quick-actions__status {
  position: absolute;
  top: 3px;
  right: 3px;
  width: 6px;
  height: 6px;
  background: var(--system-green);
  border: 1.5px solid var(--material);
  border-radius: var(--radius-round);
}

.wellness-quick-actions__panel {
  position: absolute;
  z-index: 80;
  right: 0;
  bottom: calc(100% + 10px);
  width: min(340px, calc(100vw - 24px));
  padding: var(--space-3);
  color: var(--text);
  background: var(--dropdown-bg);
  border: 1px solid var(--dropdown-border);
  border-radius: var(--dropdown-radius);
  box-shadow: var(--dropdown-shadow);
}

.wellness-quick-actions__header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--space-3);
  padding: 2px 2px var(--space-2);
}

.wellness-quick-actions__heading {
  display: flex;
  min-width: 0;
  align-items: center;
  gap: var(--space-2);
}

.wellness-quick-actions__heading-icon {
  display: grid;
  width: 30px;
  height: 30px;
  flex: 0 0 auto;
  color: var(--accent);
  background: var(--accent-soft);
  border-radius: var(--radius-control);
  place-items: center;
}

.wellness-quick-actions__heading > span:last-child {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 2px;
}

.wellness-quick-actions__heading strong {
  font-size: var(--font-body);
  font-weight: var(--weight-emphasis);
}

.wellness-quick-actions__heading small {
  overflow: hidden;
  color: var(--text-subtle);
  font-size: var(--font-caption);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.wellness-quick-actions__close {
  display: grid;
  width: 24px;
  height: 24px;
  flex: 0 0 auto;
  padding: 0;
  color: var(--text-subtle);
  background: transparent;
  border-radius: var(--radius-control);
  place-items: center;
}

.wellness-quick-actions__close:hover {
  color: var(--text);
  background: var(--hover-bg);
}

.wellness-quick-actions__action {
  --wellness-quick-tone: var(--accent);

  position: relative;
  display: grid;
  width: 30px;
  height: 28px;
  padding: 0;
  color: var(--wellness-quick-tone);
  background: color-mix(
    in srgb,
    var(--wellness-quick-tone) 11%,
    transparent
  );
  border-radius: var(--radius-control);
  box-shadow: inset 0 0 0 0.5px
    color-mix(
      in srgb,
      var(--wellness-quick-tone) 28%,
      transparent
    );
  place-items: center;
}

.wellness-quick-actions__action > svg {
  transform: translate(-1px, 2px);
}

.wellness-quick-actions__action:hover {
  background: color-mix(
    in srgb,
    var(--wellness-quick-tone) 18%,
    transparent
  );
}

.wellness-quick-actions__action.is-movement {
  --wellness-quick-tone: var(--system-green);
}

.wellness-quick-actions__action.is-restroom {
  --wellness-quick-tone: var(--system-orange);
}

.wellness-quick-actions__count {
  position: absolute;
  top: -4px;
  right: -3px;
  min-width: 16px;
  height: 15px;
  padding: 0 3px;
  color: var(--wellness-quick-tone);
  font-family: var(--font-mono);
  font-size: 11px;
  font-weight: var(--weight-emphasis);
  line-height: 13px;
  font-variant-numeric: tabular-nums;
  text-align: center;
  background: var(--canvas-raised);
  border: 1px solid color-mix(
    in srgb,
    var(--wellness-quick-tone) 32%,
    var(--line-soft)
  );
  border-radius: var(--radius-panel);
  box-shadow: 0 0 0 1px var(--control-bg);
  white-space: nowrap;
}

.wellness-quick-actions__footer {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: var(--space-1);
  padding-top: var(--space-2);
}

.wellness-quick-actions__footer button {
  display: flex;
  min-width: 0;
  height: 30px;
  align-items: center;
  justify-content: center;
  gap: 5px;
  padding: 0 6px;
  color: var(--text-muted);
  font-size: var(--font-caption);
  background: transparent;
  border-radius: var(--radius-control);
}

.wellness-quick-actions__footer button:hover:not(:disabled) {
  color: var(--accent);
  background: var(--accent-soft);
}

.wellness-quick-actions__footer button:disabled {
  opacity: 0.5;
}

.wellness-quick-actions__footer span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.wellness-quick-actions-enter-active,
.wellness-quick-actions-leave-active {
  transition:
    opacity var(--duration-popover) var(--ease-apple),
    transform var(--duration-popover) var(--ease-apple);
  transform-origin: bottom right;
}

.wellness-quick-actions-enter-from,
.wellness-quick-actions-leave-to {
  opacity: 0;
  transform: translateY(6px) scale(0.98);
}

@media (max-width: 520px) {
  .wellness-quick-actions__panel {
    width: min(340px, calc(100vw - 20px));
  }
}

@media (prefers-reduced-motion: reduce) {
  .wellness-quick-actions-enter-active,
  .wellness-quick-actions-leave-active {
    transition: none;
  }
}
</style>
