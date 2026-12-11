<script setup lang="ts">
import {
  CircleAlert,
  CloudUpload,
  FileCode2,
  Server,
  Trash2,
} from '@lucide/vue'
import { computed, reactive, ref, watch } from 'vue'

import UiButton from '@/components/ui/UiButton.vue'
import UiConfirmDialog from '@/components/ui/UiConfirmDialog.vue'
import UiDialog from '@/components/ui/UiDialog.vue'
import UiFormField from '@/components/ui/UiFormField.vue'
import UiInput from '@/components/ui/UiInput.vue'
import UiSelect from '@/components/ui/UiSelect.vue'
import UiTextarea from '@/components/ui/UiTextarea.vue'
import type {
  DeploymentConfig,
  DeploymentInput,
} from '@/types/deployment'
import type { ManagedServer } from '@/types/managedServer'
import { inferDeploymentProjectPaths } from '@/utils/deploymentScope'

const MAX_SCRIPT_BYTES = 512 * 1024

const props = defineProps<{
  deployment?: DeploymentConfig | null
  servers: ManagedServer[]
}>()

const emit = defineEmits<{
  close: []
  save: [input: DeploymentInput]
  remove: [id: string]
}>()

const fileInput = ref<HTMLInputElement | null>(null)
const errorMessage = ref('')
const confirmingRemove = ref(false)
const form = reactive({
  name: '',
  serverId: '',
  scriptFilename: '',
  scriptContent: '',
  projectPaths: '',
})

const selectedServer = computed(
  () =>
    props.servers.find(
      (server) => String(server.id) === form.serverId,
    ) ?? null,
)
const serverOptions = computed(() =>
  props.servers.map((server) => ({
    value: String(server.id),
    label: server.name,
    description: `${server.username}@${server.host}:${server.port}`,
  })),
)

const scriptSize = computed(
  () => new Blob([form.scriptContent]).size,
)
const localBuildDeploy = computed(() =>
  form.scriptContent.includes('# WORKCOVE_LOCAL_DEPLOY=1'),
)

const scriptSizeLabel = computed(() => {
  if (scriptSize.value < 1024) return `${scriptSize.value} B`
  return `${(scriptSize.value / 1024).toFixed(1)} KB`
})

watch(
  () => props.deployment,
  (deployment) => {
    form.name = deployment?.name ?? ''
    form.serverId =
      deployment?.serverId === null ||
      deployment?.serverId === undefined
        ? ''
        : String(deployment.serverId)
    form.scriptFilename = deployment?.scriptFilename ?? ''
    form.scriptContent = deployment?.scriptContent ?? ''
    form.projectPaths = (
      deployment?.projectPaths?.length
        ? deployment.projectPaths
        : deployment
          ? inferDeploymentProjectPaths(deployment)
          : []
    ).join('\n')
    errorMessage.value = ''
  },
  { immediate: true },
)

function validate() {
  const name = form.name.trim()
  const filename = form.scriptFilename.trim()
  const bytes = new Blob([form.scriptContent]).size

  if (!name) return '请输入部署名称'
  if ([...name].length > 80) return '部署名称不能超过 80 个字符'
  if (!selectedServer.value) return '请选择部署服务器'
  if (!filename) return '请上传或填写脚本文件名'
  if ([...filename].length > 255) return '脚本文件名过长'
  if (filename.includes('/') || filename.includes('\\')) {
    return '脚本文件名不能包含路径'
  }
  if (!form.scriptContent.trim()) return '请上传或填写部署脚本'
  if (!localBuildDeploy.value) {
    return [
      '当前脚本缺少固定标记 # WORKCOVE_LOCAL_DEPLOY=1，',
      '平台不会把它作为本地发布脚本执行。',
      '请在脚本前部添加该标记，并确保脚本使用绝对项目目录和发布目录。',
    ].join('')
  }
  if (bytes > MAX_SCRIPT_BYTES) return '部署脚本不能超过 512 KB'
  if (form.scriptContent.includes('\0')) {
    return '部署脚本包含无效字符'
  }
  const projectPaths = form.projectPaths
    .split(/[\n,;]+/)
    .map((projectPath) => projectPath.trim())
    .filter(Boolean)
  if (projectPaths.length > 20) {
    return '代码触发路径不能超过 20 个'
  }
  if (projectPaths.some((projectPath) => projectPath.length > 1000)) {
    return '单个代码触发路径不能超过 1000 个字符'
  }
  return ''
}

function submit() {
  errorMessage.value = validate()
  if (errorMessage.value || !selectedServer.value) return

  emit('save', {
    id: props.deployment?.id,
    name: form.name.trim(),
    serverId: selectedServer.value.id,
    serverName: selectedServer.value.name,
    remoteDirectory: '',
    scriptFilename: form.scriptFilename.trim(),
    scriptContent: form.scriptContent,
    projectPaths: form.projectPaths
      .split(/[\n,;]+/)
      .map((projectPath) => projectPath.trim())
      .filter(Boolean),
  })
}

async function handleScriptFile(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return

  errorMessage.value = ''
  if (file.size > MAX_SCRIPT_BYTES) {
    errorMessage.value = '部署脚本不能超过 512 KB'
    input.value = ''
    return
  }

  try {
    const content = await file.text()
    if (content.includes('\0')) {
      errorMessage.value = '该文件不是可用的文本脚本'
      return
    }
    form.scriptFilename = file.name
    form.scriptContent = content
    if (!form.projectPaths.trim()) {
      form.projectPaths = inferDeploymentProjectPaths({
        name: form.name,
        scriptFilename: file.name,
        scriptContent: content,
        projectPaths: [],
      }).join('\n')
    }
    if (!form.name.trim()) {
      form.name = file.name.replace(/\.[^.]+$/, '') || '新建部署'
    }
  } catch {
    errorMessage.value = '无法读取脚本文件'
  } finally {
    input.value = ''
  }
}

function removeDeployment() {
  if (props.deployment) confirmingRemove.value = true
}

function confirmRemoveDeployment() {
  if (!props.deployment) return
  confirmingRemove.value = false
  emit('remove', props.deployment.id)
}
</script>

<template>
  <UiDialog
    :title="deployment ? '编辑部署' : '新建部署'"
    description="选择服务器并上传部署脚本，目标目录由脚本内部固定。"
    size="wide"
    initial-focus="#deployment-name"
    :suspended="confirmingRemove"
    @close="emit('close')"
  >
    <form
      id="deployment-form"
      class="deployment-form"
      @submit.prevent="submit"
    >
      <div class="deployment-form__body">
        <div v-if="servers.length === 0" class="deployment-form__notice">
          <Server :size="16" />
          <span>
            当前工作空间还没有服务器，请先在“服务器管理”中添加。
          </span>
        </div>

        <UiFormField
          label="名称"
          control-id="deployment-name"
          layout="dialog"
          required
        >
          <UiInput
            id="deployment-name"
            v-model="form.name"
            size="lg"
            maxlength="80"
            placeholder="例如：生产环境发布"
          />
        </UiFormField>

        <UiFormField
          label="服务器"
          control-id="deployment-server"
          layout="dialog"
          required
        >
          <UiSelect
            id="deployment-server"
            v-model="form.serverId"
            :options="serverOptions"
            size="lg"
            placeholder="请选择服务器"
            aria-label="部署服务器"
            :disabled="servers.length === 0"
          />
        </UiFormField>

        <UiFormField
          label="代码触发路径"
          layout="dialog"
          hint="计划模式只在匹配路径有代码改动时执行；每行一个，支持 * 通配符。留空时自动从脚本识别。"
        >
          <UiTextarea
            v-model="form.projectPaths"
            :rows="3"
            placeholder="例如：server/apps/aisg 或 /Users/me/project"
            aria-label="部署代码触发路径"
          />
        </UiFormField>

        <UiFormField
          label="部署脚本"
          layout="dialog"
          hint="脚本必须包含 # WORKCOVE_LOCAL_DEPLOY=1，并使用绝对项目和发布目录；最大 512 KB"
          required
        >
          <div class="deployment-script">
            <div class="deployment-script__toolbar">
              <span class="deployment-script__file">
                <FileCode2 :size="15" />
                <strong>
                  {{ form.scriptFilename || '尚未选择脚本' }}
                </strong>
                <small v-if="form.scriptContent">
                  {{ scriptSizeLabel }}
                </small>
              </span>
              <UiButton
                size="sm"
                :disabled="servers.length === 0"
                @click="fileInput?.click()"
              >
                <CloudUpload :size="14" />
                上传脚本
              </UiButton>
              <input
                ref="fileInput"
                class="deployment-script__input"
                type="file"
                @change="handleScriptFile"
              />
            </div>
            <textarea
              v-model="form.scriptContent"
              class="deployment-script__editor"
              aria-label="部署脚本内容"
              rows="14"
              spellcheck="false"
              placeholder="上传脚本，或在这里直接粘贴 Bash 脚本"
            />
          </div>
        </UiFormField>
      </div>
    </form>

    <p
      v-if="errorMessage"
      class="deployment-form__error deployment-form__error--visible"
      role="alert"
      aria-live="assertive"
    >
      <CircleAlert :size="14" aria-hidden="true" />
      <span>{{ errorMessage }}</span>
    </p>

    <template #footer>
      <div class="deployment-form__actions">
        <UiButton
          v-if="deployment"
          variant="danger-ghost"
          size="lg"
          @click="removeDeployment"
        >
          <Trash2 :size="14" />
          删除部署
        </UiButton>
        <span v-else />
        <div>
          <UiButton size="lg" @click="emit('close')">取消</UiButton>
          <UiButton
            variant="primary"
            size="lg"
            type="submit"
            form="deployment-form"
          >
            保存部署
          </UiButton>
        </div>
      </div>
    </template>
  </UiDialog>

  <UiConfirmDialog
    v-if="confirmingRemove && deployment"
    title="删除部署配置？"
    description="部署配置和执行记录会从当前工作空间删除，不会删除服务器上的文件。"
    confirm-label="删除部署"
    @close="confirmingRemove = false"
    @confirm="confirmRemoveDeployment"
  >
    <strong>{{ deployment.name }}</strong>
    <p>{{ deployment.scriptFilename }}</p>
  </UiConfirmDialog>
</template>

<style scoped>
.deployment-form {
  display: flex;
  min-height: 0;
  flex: 1;
  flex-direction: column;
  padding: 0 var(--space-5);
}

.deployment-form__body {
  display: flex;
  min-height: 0;
  flex: 1;
  flex-direction: column;
  gap: var(--space-3);
  padding: 2px 0 var(--space-4);
  overflow-y: auto;
  overscroll-behavior: contain;
}

.deployment-form__notice {
  display: flex;
  align-items: flex-start;
  gap: var(--space-2);
  padding: var(--space-3);
  color: var(--text-muted);
  font-size: var(--font-caption);
  background: var(--surface-inset);
  border-radius: var(--radius-control);
}

.deployment-form__notice svg {
  flex: 0 0 auto;
  color: var(--text-subtle);
}

.deployment-script {
  overflow: hidden;
  background: var(--canvas);
  border: 1px solid var(--line-soft);
  border-radius: var(--radius-panel);
}

.deployment-script__toolbar {
  display: flex;
  min-height: 44px;
  align-items: center;
  gap: var(--space-2);
  padding: var(--space-2);
  border-bottom: 1px solid var(--line-soft);
}

.deployment-script__file {
  display: flex;
  min-width: 0;
  flex: 1;
  align-items: center;
  gap: var(--space-2);
  color: var(--text-muted);
}

.deployment-script__file strong {
  overflow: hidden;
  color: var(--text);
  font-size: var(--font-caption);
  font-weight: var(--weight-emphasis);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.deployment-script__file small {
  flex: 0 0 auto;
  color: var(--text-subtle);
  font-family: var(--font-mono);
  font-size: var(--font-caption);
}

.deployment-script__input {
  display: none;
}

.deployment-script__editor {
  display: block;
  width: 100%;
  min-height: 220px;
  padding: var(--space-3);
  resize: vertical;
  color: var(--text);
  font-family: var(--font-mono);
  font-size: 12px;
  line-height: 1.6;
  background: var(--surface-inset);
  border: 0;
}

.deployment-script__editor:focus {
  outline: 2px solid var(--system-blue);
  outline-offset: -2px;
}

.deployment-form__error {
  display: flex;
  align-items: flex-start;
  gap: var(--space-2);
  margin: 0;
  color: var(--system-red);
  font-size: var(--font-caption);
  line-height: var(--line-caption);
}

.deployment-form__error > svg {
  flex: 0 0 auto;
  margin-top: 1px;
}

.deployment-form__error--visible {
  padding: var(--space-2) var(--space-5);
  background: color-mix(
    in srgb,
    var(--system-red) 7%,
    transparent
  );
  border-top: 1px solid color-mix(
    in srgb,
    var(--system-red) 16%,
    transparent
  );
}

.deployment-form__actions {
  display: flex;
  width: 100%;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
}

.deployment-form__actions > div {
  display: flex;
  gap: var(--space-2);
}

@media (max-width: 520px) {
  .deployment-form {
    padding: 0 var(--space-4) var(--space-4);
  }

  .deployment-form__actions {
    align-items: stretch;
    flex-direction: column;
  }

  .deployment-form__actions > div {
    justify-content: flex-end;
  }
}
</style>
