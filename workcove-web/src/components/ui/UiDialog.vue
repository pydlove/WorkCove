<script setup lang="ts">
import {
  Maximize2,
  Minimize2,
  Minus,
  PanelTopOpen,
  X,
} from '@lucide/vue'
import {
  computed,
  nextTick,
  onBeforeUnmount,
  onMounted,
  ref,
  useId,
  type CSSProperties,
} from 'vue'

import type { UiDialogStacking } from '@/types/ui'
import {
  minimizedDialogBottom,
  registerMinimizedDialog,
  unregisterMinimizedDialog,
} from '@/utils/uiDialogDock'

const props = withDefaults(
  defineProps<{
    title: string
    description?: string
    initialFocus?: string
    suspended?: boolean
    size?: 'default' | 'wide' | 'extra-wide'
    variant?: 'window' | 'screensaver' | 'browser'
    height?: 'auto' | 'compact' | 'standard' | 'tall'
    scrollMode?: 'contained' | 'body'
    maxHeight?: string
    titleEmphasis?: 'default' | 'prominent'
    surfaceStyle?: CSSProperties
    stacking?: UiDialogStacking
  }>(),
  {
    description: '',
    initialFocus: '',
    suspended: false,
    size: 'default',
    variant: 'window',
    height: 'standard',
    scrollMode: 'contained',
    maxHeight: '',
    titleEmphasis: 'default',
    stacking: 'default',
  },
)

const emit = defineEmits<{
  close: []
}>()

const titleId = useId()
const descriptionId = useId()
const instanceId = useId()
const dialog = ref<HTMLElement | null>(null)
const restoreButton = ref<HTMLElement | null>(null)
const previousFocus = ref<HTMLElement | null>(null)
const minimized = ref(false)
const maximized = ref(false)
const restoreStyle = computed<CSSProperties>(() => ({
  bottom: `${minimizedDialogBottom(instanceId)}px`,
}))
const dialogStyle = computed<CSSProperties | undefined>(() =>
  props.maxHeight || props.surfaceStyle
    ? ({
        ...props.surfaceStyle,
        ...(props.maxHeight
          ? { '--dialog-max-height': props.maxHeight }
          : {}),
      } as CSSProperties)
    : undefined,
)

function focusableElements() {
  if (!dialog.value) return []
  return Array.from(
    dialog.value.querySelectorAll<HTMLElement>(
      'button:not([disabled]), input:not([disabled]), textarea:not([disabled]), [href], [tabindex]:not([tabindex="-1"])',
    ),
  ).filter((element) => element.offsetParent !== null)
}

function handleKeydown(event: KeyboardEvent) {
  if (minimized.value) return
  const dialogs = Array.from(
    document.querySelectorAll<HTMLElement>('[data-ui-dialog]'),
  ).filter((element) => element.offsetParent !== null)
  if (dialogs.at(-1) !== dialog.value) return

  if (event.key === 'Escape') {
    emit('close')
    return
  }
  if (event.key !== 'Tab') return

  const focusable = focusableElements()
  if (focusable.length === 0) {
    event.preventDefault()
    return
  }

  const first = focusable[0]
  const last = focusable[focusable.length - 1]
  const active = document.activeElement
  if (
    event.shiftKey &&
    (active === first || !dialog.value?.contains(active))
  ) {
    event.preventDefault()
    last.focus()
  } else if (
    !event.shiftKey &&
    (active === last || !dialog.value?.contains(active))
  ) {
    event.preventDefault()
    first.focus()
  }
}

function minimizeDialog() {
  if (minimized.value) return
  minimized.value = true
  registerMinimizedDialog(instanceId)
  void nextTick(() => restoreButton.value?.focus())
}

function restoreDialog() {
  if (!minimized.value) return
  minimized.value = false
  unregisterMinimizedDialog(instanceId)
  void nextTick(() => dialog.value?.focus())
}

function toggleMaximize() {
  maximized.value = !maximized.value
}

onMounted(() => {
  previousFocus.value =
    document.activeElement instanceof HTMLElement
      ? document.activeElement
      : null
  window.addEventListener('keydown', handleKeydown)
  void nextTick(() => {
    const initial = props.initialFocus
      ? dialog.value?.querySelector<HTMLElement>(props.initialFocus)
      : null
    const target = initial ?? focusableElements()[0] ?? dialog.value
    target?.focus()
  })
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', handleKeydown)
  unregisterMinimizedDialog(instanceId)
  previousFocus.value?.focus()
})
</script>

<template>
  <Teleport to="body">
    <div
      v-show="!suspended"
      class="ui-dialog-layer"
      :class="{
        'ui-dialog-layer--screensaver': variant === 'screensaver',
        'ui-dialog-layer--browser': variant === 'browser',
        'ui-dialog-layer--stack-browser':
          stacking === 'browser' || variant === 'browser',
        'ui-dialog-layer--stack-browser-dialog':
          stacking === 'browser-dialog',
        'ui-dialog-layer--minimized': minimized,
      }"
    >
      <div
        v-if="!minimized"
        class="ui-dialog-backdrop"
        aria-hidden="true"
      />
      <section
        v-show="!minimized"
        ref="dialog"
        class="ui-dialog"
        :class="{
          'ui-dialog--wide': size === 'wide',
          'ui-dialog--extra-wide': size === 'extra-wide',
          'ui-dialog--screensaver': variant === 'screensaver',
          'ui-dialog--browser': variant === 'browser',
          'ui-dialog--title-prominent':
            titleEmphasis === 'prominent',
          [`ui-dialog--height-${height}`]: true,
          'ui-dialog--body-scroll': scrollMode === 'body',
          'ui-dialog--maximized': maximized,
        }"
        data-ui-dialog
        :style="dialogStyle"
        role="dialog"
        aria-modal="true"
        :aria-labelledby="titleId"
        :aria-describedby="description ? descriptionId : undefined"
        tabindex="-1"
      >
        <header class="ui-dialog__header">
          <div class="ui-dialog__traffic">
            <button
              class="ui-dialog__traffic-close"
              type="button"
              aria-label="关闭弹框"
              title="关闭"
              @click="emit('close')"
            >
              <X :size="8" :stroke-width="1.6" />
            </button>
            <button
              class="ui-dialog__traffic-minimize"
              type="button"
              aria-label="最小化弹框"
              title="最小化"
              @click="minimizeDialog"
            >
              <Minus :size="7" :stroke-width="2.8" />
            </button>
            <button
              class="ui-dialog__traffic-zoom"
              type="button"
              :aria-label="maximized ? '还原弹框' : '最大化弹框'"
              :title="maximized ? '还原' : '最大化'"
              @click="toggleMaximize"
            >
              <Minimize2
                v-if="maximized"
                :size="7"
                :stroke-width="2.5"
              />
              <Maximize2
                v-else
                :size="6"
                :stroke-width="2.5"
              />
            </button>
          </div>
          <div class="ui-dialog__heading">
            <h2 :id="titleId">{{ title }}</h2>
            <p v-if="description" :id="descriptionId">{{ description }}</p>
          </div>
        </header>
        <div class="ui-dialog__content">
          <slot />
        </div>
        <footer v-if="$slots.footer" class="ui-dialog__footer">
          <slot name="footer" />
        </footer>
      </section>
      <button
        v-if="minimized"
        ref="restoreButton"
        class="ui-dialog__restore"
        type="button"
        :style="restoreStyle"
        :aria-label="`恢复弹框：${title}`"
        title="恢复弹框"
        @click="restoreDialog"
      >
        <span class="ui-dialog__restore-dot" aria-hidden="true" />
        <span class="ui-dialog__restore-title">{{ title }}</span>
        <PanelTopOpen :size="14" aria-hidden="true" />
      </button>
    </div>
  </Teleport>
</template>

<style scoped>
.ui-dialog-layer {
  position: fixed;
  z-index: var(--z-overlay);
  inset: 0;
  display: grid;
  padding: var(--space-6);
  place-items: center;
}

.ui-dialog-backdrop {
  position: absolute;
  inset: 0;
  background: rgb(0 0 0 / 24%);
}

.ui-dialog {
  --dialog-height: var(--dialog-height-standard);
  --dialog-max-height: 100dvh;
  --dialog-safe-inset: 96px;

  position: relative;
  display: flex;
  width: min(100%, 440px);
  height: min(
    var(--dialog-height),
    calc(100dvh - var(--dialog-safe-inset))
  );
  max-height: min(
    var(--dialog-max-height),
    calc(100dvh - var(--dialog-safe-inset))
  );
  flex-direction: column;
  overflow: hidden;
  color: var(--text);
  background: var(--window-material);
  border-radius: var(--radius-window);
  box-shadow: var(--window-shadow);
  backdrop-filter: blur(30px) saturate(1.45);
  outline: none;
  animation: dialog-enter var(--duration-window) var(--ease-apple) both;
}

.ui-dialog--wide {
  width: min(100%, 720px);
}

.ui-dialog--extra-wide {
  width: min(100%, 1040px);
}

.ui-dialog--height-auto {
  height: auto;
}

.ui-dialog--height-compact {
  --dialog-height: var(--dialog-height-compact);
}

.ui-dialog--height-standard {
  --dialog-height: var(--dialog-height-standard);
}

.ui-dialog--height-tall {
  --dialog-height: var(--dialog-height-tall);
}

.ui-dialog--maximized {
  width: 100%;
  height: 100%;
  max-height: none;
}

.ui-dialog-layer--screensaver {
  padding: 0;
}

.ui-dialog-layer--browser {
  padding: 0;
}

.ui-dialog-layer--stack-browser {
  z-index: var(--z-browser);
}

.ui-dialog-layer--stack-browser-dialog {
  z-index: var(--z-browser-dialog);
}

.ui-dialog-layer--minimized {
  pointer-events: none;
}

.ui-dialog--browser {
  width: 100%;
  height: 100dvh;
  max-height: none;
  background: var(--window-material);
  border-radius: 0;
  box-shadow: none;
  backdrop-filter: none;
  animation: none;
}

.ui-dialog--browser .ui-dialog__header {
  display: none;
}

.ui-dialog--browser .ui-dialog__content {
  overflow: hidden;
}

.ui-dialog--screensaver {
  width: 100%;
  height: 100dvh;
  max-height: none;
  color: var(--rest-screen-text);
  background: var(--rest-screen-bg);
  border-radius: 0;
  box-shadow: none;
  backdrop-filter: none;
}

.ui-dialog--screensaver .ui-dialog__header {
  position: absolute;
  width: 1px;
  height: 1px;
  padding: 0;
  overflow: hidden;
  clip-path: inset(50%);
  white-space: nowrap;
}

.ui-dialog--screensaver .ui-dialog__traffic {
  display: none;
}

.ui-dialog--screensaver .ui-dialog__content {
  overflow: hidden;
}

.ui-dialog--screensaver .ui-dialog__footer {
  justify-content: center;
  color: var(--rest-screen-muted);
  background: transparent;
  border-top-color: var(--rest-screen-line);
}

.ui-dialog--body-scroll .ui-dialog__content {
  overflow-x: hidden;
  overflow-y: auto;
  overscroll-behavior: contain;
}

.ui-dialog__header {
  position: relative;
  z-index: 1;
  flex: 0 0 auto;
  padding: 17px var(--space-5) 14px;
  background: var(--window-material);
}

.ui-dialog__traffic {
  display: flex;
  height: 12px;
  align-items: center;
  gap: var(--space-2);
}

.ui-dialog__traffic-close,
.ui-dialog__traffic-minimize,
.ui-dialog__traffic-zoom {
  display: grid;
  width: 12px;
  height: 12px;
  padding: 0;
  border: 0;
  border-radius: 50%;
  box-shadow: inset 0 0 0 0.5px rgb(0 0 0 / 16%);
  cursor: pointer;
  place-items: center;
}

.ui-dialog__traffic-close {
  color: rgb(91 0 0 / 58%);
  background: var(--traffic-close);
}

.ui-dialog__traffic-minimize {
  color: rgb(94 63 0 / 68%);
  background: var(--traffic-minimize);
}

.ui-dialog__traffic-zoom {
  color: rgb(0 82 28 / 68%);
  background: var(--traffic-zoom);
}

.ui-dialog__traffic svg {
  opacity: 0;
  transition: opacity 100ms ease;
}

.ui-dialog__traffic:hover svg {
  opacity: 1;
}

.ui-dialog__traffic-close:focus-visible,
.ui-dialog__traffic-minimize:focus-visible,
.ui-dialog__traffic-zoom:focus-visible {
  outline: 2px solid var(--system-blue);
  outline-offset: 2px;
}

.ui-dialog__heading {
  margin-top: var(--space-3);
}

.ui-dialog__heading h2 {
  margin: 0;
  color: var(--text);
  font-size: var(--font-title);
  font-weight: var(--weight-strong);
  line-height: var(--line-title);
  overflow-wrap: anywhere;
}

.ui-dialog--title-prominent .ui-dialog__heading h2 {
  font-size: var(--font-dialog-title-prominent);
  line-height: var(--line-dialog-title-prominent);
  font-weight: var(--weight-strong);
}

.ui-dialog__heading p {
  margin: var(--space-1) 0 0;
  color: var(--text-muted);
  font-size: var(--font-caption);
  line-height: var(--line-caption);
}

.ui-dialog__content {
  display: flex;
  min-height: 0;
  flex: 1;
  flex-direction: column;
  overflow: hidden;
}

.ui-dialog__restore {
  position: fixed;
  right: var(--space-6);
  display: flex;
  width: min(280px, calc(100vw - var(--space-6) - var(--space-6)));
  height: 42px;
  align-items: center;
  gap: var(--space-2);
  padding: 0 var(--space-3);
  overflow: hidden;
  color: var(--text);
  text-align: left;
  pointer-events: auto;
  background: var(--window-material);
  border: 1px solid var(--line-soft);
  border-radius: var(--radius-control);
  box-shadow: var(--window-shadow);
  backdrop-filter: blur(24px) saturate(1.35);
}

.ui-dialog__restore:hover {
  background: var(--canvas-raised);
}

.ui-dialog__restore:focus-visible {
  outline: 2px solid var(--system-blue);
  outline-offset: 2px;
}

.ui-dialog__restore-dot {
  width: 9px;
  height: 9px;
  flex: 0 0 auto;
  background: var(--system-green);
  border-radius: 50%;
}

.ui-dialog__restore-title {
  min-width: 0;
  flex: 1;
  overflow: hidden;
  font-size: var(--font-caption);
  font-weight: var(--weight-emphasis);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.ui-dialog__restore > svg {
  flex: 0 0 auto;
  color: var(--text-muted);
}

.ui-dialog__footer {
  position: relative;
  z-index: 1;
  display: flex;
  flex: 0 0 auto;
  align-items: center;
  justify-content: flex-end;
  gap: var(--space-2);
  margin-top: auto;
  padding: var(--space-3) var(--space-5) var(--space-4);
  background: var(--canvas-raised);
  border-top: 1px solid var(--line-soft);
}

@media (max-width: 520px) {
  .ui-dialog-layer {
    padding: var(--space-4);
  }

  .ui-dialog-layer--browser {
    padding: 0;
  }

  .ui-dialog-layer--screensaver {
    padding: 0;
  }

  .ui-dialog {
    --dialog-safe-inset: 64px;

    height: min(
      var(--dialog-height),
      calc(100dvh - var(--dialog-safe-inset))
    );
  }

  .ui-dialog--height-auto {
    height: auto;
  }

  .ui-dialog--maximized {
    width: 100%;
    height: 100%;
    max-height: none;
  }

  .ui-dialog--browser {
    height: 100dvh;
    max-height: none;
  }

  .ui-dialog--screensaver {
    width: 100%;
    height: 100dvh;
    max-height: none;
  }

  .ui-dialog__header {
    padding: var(--space-4) var(--space-4) var(--space-3);
  }

  .ui-dialog__footer {
    padding: var(--space-3) var(--space-4);
  }

  .ui-dialog__restore {
    right: var(--space-4);
    width: min(
      280px,
      calc(100vw - var(--space-4) - var(--space-4))
    );
  }

  .ui-dialog__close {
    top: 13px;
    left: var(--space-4);
  }
}

@keyframes dialog-enter {
  from {
    opacity: 0;
    transform: scale(0.96);
  }

  to {
    opacity: 1;
    transform: scale(1);
  }
}
</style>
