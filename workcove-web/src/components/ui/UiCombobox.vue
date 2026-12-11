<script setup lang="ts">
import { Check, ChevronDown, Globe2 } from '@lucide/vue'
import {
  computed,
  nextTick,
  onBeforeUnmount,
  onMounted,
  ref,
  useId,
  type CSSProperties,
} from 'vue'

interface UiComboboxOption {
  value: string
  label: string
  description?: string
  iconUrls?: string[]
  keywords?: string
}

const props = withDefaults(
  defineProps<{
    id?: string
    options: Array<string | UiComboboxOption>
    placeholder?: string
    ariaLabel?: string
    placement?: 'top' | 'bottom'
    emptyText?: string
    maxlength?: number
  }>(),
  {
    id: undefined,
    placeholder: '',
    ariaLabel: '选择或输入',
    placement: 'bottom',
    emptyText: '可直接输入新内容',
    maxlength: undefined,
  },
)

const model = defineModel<string>({ default: '' })
const root = ref<HTMLElement | null>(null)
const input = ref<HTMLInputElement | null>(null)
const menu = ref<HTMLElement | null>(null)
const open = ref(false)
const filtering = ref(false)
const activeIndex = ref(-1)
const iconIndexes = ref<Record<string, number>>({})
const actualPlacement = ref<'top' | 'bottom'>(props.placement)
const menuStyle = ref<CSSProperties>({})
const listId = useId()

const normalizedOptions = computed(() => {
  const result: UiComboboxOption[] = []
  const seen = new Set<string>()
  for (const rawOption of props.options) {
    const option =
      typeof rawOption === 'string'
        ? { value: rawOption.trim(), label: rawOption.trim() }
        : {
            ...rawOption,
            value: rawOption.value.trim(),
            label: rawOption.label.trim(),
          }
    if (!option.value || !option.label || seen.has(option.value)) continue
    seen.add(option.value)
    result.push(option)
  }
  return result
})

const hasRichOptions = computed(() =>
  normalizedOptions.value.some(
    (option) => option.description || option.iconUrls?.length,
  ),
)

const filteredOptions = computed(() => {
  const query = model.value.trim().toLocaleLowerCase('zh-CN')
  if (!filtering.value || !query) return normalizedOptions.value
  return normalizedOptions.value.filter((option) =>
    [
      option.label,
      option.description,
      option.keywords,
    ]
      .filter(Boolean)
      .join(' ')
      .toLocaleLowerCase('zh-CN')
      .includes(query),
  )
})

const activeOption = computed(
  () => filteredOptions.value[activeIndex.value] ?? null,
)

function optionId(index: number) {
  return `${listId}-option-${index}`
}

function showOptions() {
  filtering.value = false
  open.value = true
  const selectedIndex = filteredOptions.value.findIndex(
    (option) => option.value === model.value.trim(),
  )
  activeIndex.value = selectedIndex >= 0 ? selectedIndex : 0
  void nextTick(updateMenuPosition)
}

function closeOptions() {
  open.value = false
  filtering.value = false
  activeIndex.value = -1
}

function toggleOptions() {
  if (open.value) {
    closeOptions()
    return
  }
  showOptions()
  void nextTick(() => input.value?.focus())
}

function selectOption(option: UiComboboxOption) {
  model.value = option.value
  closeOptions()
}

function optionIcon(option: UiComboboxOption) {
  const index = iconIndexes.value[option.value] ?? 0
  return option.iconUrls?.[index] ?? ''
}

function failOptionIcon(option: UiComboboxOption) {
  iconIndexes.value = {
    ...iconIndexes.value,
    [option.value]: (iconIndexes.value[option.value] ?? 0) + 1,
  }
}

function handleInput(event: Event) {
  model.value = (event.target as HTMLInputElement).value
  filtering.value = true
  open.value = true
  activeIndex.value = filteredOptions.value.length > 0 ? 0 : -1
  void nextTick(updateMenuPosition)
}

function handleFocus() {
  if (!open.value) showOptions()
}

function handleKeydown(event: KeyboardEvent) {
  if (event.key === 'ArrowDown') {
    event.preventDefault()
    if (!open.value) {
      showOptions()
      return
    }
    activeIndex.value =
      filteredOptions.value.length === 0
        ? -1
        : (activeIndex.value + 1) % filteredOptions.value.length
    return
  }

  if (event.key === 'ArrowUp') {
    event.preventDefault()
    if (!open.value) {
      showOptions()
      return
    }
    activeIndex.value =
      filteredOptions.value.length === 0
        ? -1
        : (activeIndex.value - 1 + filteredOptions.value.length) %
          filteredOptions.value.length
    return
  }

  if (event.key === 'Enter' && open.value && activeOption.value) {
    event.preventDefault()
    selectOption(activeOption.value)
    return
  }

  if (event.key === 'Escape' && open.value) {
    event.preventDefault()
    event.stopPropagation()
    closeOptions()
    return
  }

  if (event.key === 'Tab') closeOptions()
}

function handlePointerDown(event: PointerEvent) {
  if (
    open.value &&
    event.target instanceof Node &&
    !root.value?.contains(event.target) &&
    !menu.value?.contains(event.target)
  ) {
    closeOptions()
  }
}

function updateMenuPosition() {
  if (!open.value || !input.value) return
  const rect = input.value.getBoundingClientRect()
  const viewportPadding = 12
  const gap = 4
  const desiredWidth = Math.min(
    Math.max(hasRichOptions.value ? 320 : rect.width, rect.width),
    Math.max(120, window.innerWidth - viewportPadding * 2),
  )
  const left = Math.min(
    Math.max(viewportPadding, rect.left),
    Math.max(
      viewportPadding,
      window.innerWidth - viewportPadding - desiredWidth,
    ),
  )
  const preferredHeight = Math.min(
    hasRichOptions.value ? 320 : 220,
    Math.max(
      48,
      filteredOptions.value.length *
        (hasRichOptions.value ? 54 : 36) +
        8,
    ),
  )
  const spaceBelow =
    window.innerHeight - rect.bottom - gap - viewportPadding
  const spaceAbove = rect.top - gap - viewportPadding
  const placeTop =
    props.placement === 'top' ||
    (spaceBelow < Math.min(140, preferredHeight) &&
      spaceAbove > spaceBelow)
  const height = Math.max(
    48,
    Math.min(preferredHeight, placeTop ? spaceAbove : spaceBelow),
  )
  actualPlacement.value = placeTop ? 'top' : 'bottom'
  menuStyle.value = {
    left: `${left}px`,
    top: placeTop
      ? `${Math.max(viewportPadding, rect.top - gap - height)}px`
      : `${rect.bottom + gap}px`,
    width: `${desiredWidth}px`,
    maxHeight: `${height}px`,
  }
}

onMounted(() => {
  document.addEventListener('pointerdown', handlePointerDown)
  window.addEventListener('resize', updateMenuPosition)
  window.addEventListener('scroll', updateMenuPosition, true)
})

onBeforeUnmount(() => {
  document.removeEventListener('pointerdown', handlePointerDown)
  window.removeEventListener('resize', updateMenuPosition)
  window.removeEventListener('scroll', updateMenuPosition, true)
})
</script>

<template>
  <div
    ref="root"
    class="ui-combobox"
    :class="`ui-combobox--${placement}`"
  >
    <input
      :id="id"
      ref="input"
      class="ui-combobox__input"
      type="text"
      role="combobox"
      :value="model"
      :placeholder="placeholder"
      :maxlength="maxlength"
      :aria-label="ariaLabel"
      :aria-expanded="open"
      :aria-controls="listId"
      :aria-activedescendant="
        open && activeIndex >= 0 ? optionId(activeIndex) : undefined
      "
      aria-autocomplete="list"
      autocomplete="off"
      spellcheck="false"
      @input="handleInput"
      @focus="handleFocus"
      @keydown="handleKeydown"
    />
    <button
      class="ui-combobox__toggle"
      type="button"
      tabindex="-1"
      :aria-label="open ? '收起选项' : '展开选项'"
      @click="toggleOptions"
    >
      <ChevronDown
        :class="{ 'ui-combobox__toggle--open': open }"
        :size="14"
      />
    </button>

    <Teleport to="body">
      <div
        v-if="open"
        :id="listId"
        ref="menu"
        class="ui-combobox__menu"
        :class="[
          `ui-combobox__menu--${actualPlacement}`,
          { 'ui-combobox__menu--rich': hasRichOptions },
        ]"
        :style="menuStyle"
        role="listbox"
      >
      <button
        v-for="(option, index) in filteredOptions"
        :id="optionId(index)"
        :key="option.value"
        class="ui-combobox__option"
        :class="{
          'ui-combobox__option--active': index === activeIndex,
          'ui-combobox__option--rich':
            option.description || option.iconUrls?.length,
        }"
        type="button"
        role="option"
        :aria-selected="model === option.value"
        @mouseenter="activeIndex = index"
        @mousedown.prevent
        @click="selectOption(option)"
      >
        <Check v-if="model === option.value" :size="13" />
        <span v-else class="ui-combobox__option-spacer" />
        <span
          v-if="option.description || option.iconUrls?.length"
          class="ui-combobox__option-body"
        >
          <span class="ui-combobox__option-icon">
            <img
              v-if="optionIcon(option)"
              :src="optionIcon(option)"
              alt=""
              @error="failOptionIcon(option)"
            />
            <Globe2 v-else :size="15" />
          </span>
          <span class="ui-combobox__option-copy">
            <strong>{{ option.label }}</strong>
            <small v-if="option.description">
              {{ option.description }}
            </small>
          </span>
        </span>
        <span v-else>{{ option.label }}</span>
      </button>
        <p v-if="filteredOptions.length === 0" class="ui-combobox__empty">
          {{ emptyText }}
        </p>
      </div>
    </Teleport>
  </div>
</template>

<style scoped>
.ui-combobox {
  position: relative;
  width: 100%;
}

.ui-combobox__input {
  width: 100%;
  height: var(--control-lg);
  padding: 0 34px 0 8px;
  color: var(--text);
  font-size: var(--font-body);
  line-height: 1;
  background: var(--field-bg);
  border: 1px solid var(--field-border);
  border-radius: var(--radius-control);
  box-shadow: inset 0 1px 2px rgb(0 0 0 / 4%);
  transition:
    border-color var(--duration-fast) var(--ease-apple),
    box-shadow var(--duration-fast) var(--ease-apple);
}

.ui-combobox__input:focus {
  border-color: var(--system-blue);
  box-shadow: var(--focus-ring);
}

.ui-combobox__input:focus-visible {
  outline: none;
}

.ui-combobox__toggle {
  position: absolute;
  top: 2px;
  right: 2px;
  display: grid;
  width: 28px;
  height: 24px;
  padding: 0;
  color: var(--text-muted);
  background: transparent;
  border-radius: var(--radius-badge);
  place-items: center;
}

.ui-combobox__toggle:hover {
  color: var(--text);
  background: var(--hover-bg);
}

.ui-combobox__toggle svg {
  transition: transform var(--duration-fast) var(--ease-apple);
}

.ui-combobox__toggle--open {
  transform: rotate(180deg);
}

.ui-combobox__menu {
  position: fixed;
  z-index: var(--z-popover);
  max-height: 320px;
  padding: var(--space-1);
  overflow-y: auto;
  background: var(--dropdown-bg);
  border: 1px solid var(--dropdown-border);
  border-radius: var(--dropdown-radius);
  box-shadow: var(--dropdown-shadow);
  backdrop-filter: blur(24px) saturate(1.35);
  animation: ui-combobox-menu-in var(--duration-popover) var(--ease-apple) both;
}

.ui-combobox__menu--bottom {
  transform-origin: top left;
}

.ui-combobox__menu--top {
  transform-origin: bottom left;
}

.ui-combobox__option {
  display: grid;
  width: 100%;
  min-height: var(--dropdown-item-height);
  grid-template-columns: 14px minmax(0, 1fr);
  align-items: center;
  gap: var(--space-1);
  padding: 0 7px;
  color: var(--text-muted);
  font-size: var(--font-body);
  text-align: left;
  background: transparent;
  border-radius: var(--dropdown-item-radius);
}

.ui-combobox__option--active {
  color: var(--text);
  background: var(--hover-bg);
}

.ui-combobox__option[aria-selected="true"] {
  color: var(--text);
  font-weight: var(--weight-emphasis);
  background: var(--selection-bg);
}

.ui-combobox__option-spacer {
  display: block;
}

.ui-combobox__option--rich {
  min-height: 50px;
  padding-top: 4px;
  padding-bottom: 4px;
}

.ui-combobox__option-body {
  display: flex;
  min-width: 0;
  align-items: center;
  gap: 9px;
}

.ui-combobox__option-icon {
  display: grid;
  width: 26px;
  height: 26px;
  flex: 0 0 auto;
  overflow: hidden;
  color: var(--text-subtle);
  background: var(--surface-inset);
  border: 1px solid var(--line-soft);
  border-radius: 6px;
  place-items: center;
}

.ui-combobox__option-icon img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.ui-combobox__option-copy {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 1px;
}

.ui-combobox__option-copy strong {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.ui-combobox__option-copy strong {
  color: inherit;
  font-size: var(--font-body);
  font-weight: var(--weight-emphasis);
}

.ui-combobox__option-copy small {
  display: -webkit-box;
  overflow: hidden;
  color: var(--text-subtle);
  font-size: var(--font-caption);
  font-weight: var(--weight-regular);
  line-height: 15px;
  overflow-wrap: anywhere;
  white-space: normal;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.ui-combobox__empty {
  padding: 6px 7px;
  margin: 0;
  color: var(--text-subtle);
  font-size: var(--font-caption);
}

@keyframes ui-combobox-menu-in {
  from {
    opacity: 0;
    transform: translateY(-2px) scale(0.98);
  }

  to {
    opacity: 1;
    transform: translateY(0) scale(1);
  }
}
</style>
