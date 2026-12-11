import {
  postJsonNoContentWithHeaders,
  postJsonWithHeaders,
} from '@/api/http'

export interface WorkFileSearchItem {
  name: string
  path: string
  rootName: string
  relativePath: string
}

export function canSearchWorkFiles() {
  return true
}

export async function searchWorkFiles(
  roots: string[],
  query: string,
): Promise<WorkFileSearchItem[]> {
  const bridge = window.workCoveDesktop
  if (roots.length === 0 || !query.trim()) {
    return []
  }
  if (bridge?.searchWorkFiles) {
    return bridge.searchWorkFiles(roots, query)
  }
  return postJsonWithHeaders<WorkFileSearchItem[]>(
    '/development/work-files/search',
    { roots, query },
    { 'X-WorkCove-Action': 'search-work-files' },
    10_000,
  )
}

export async function openWorkFile(
  targetPath: string,
  roots: string[],
) {
  const bridge = window.workCoveDesktop
  if (bridge?.openWorkFile) {
    return bridge.openWorkFile(targetPath, roots)
  }
  try {
    await postJsonNoContentWithHeaders(
      '/development/work-files/open',
      { path: targetPath, roots },
      { 'X-WorkCove-Action': 'open-work-file' },
      20_000,
    )
    return ''
  } catch (error) {
    return error instanceof Error
      ? error.message
      : '无法使用默认应用打开文件'
  }
}

export async function showWorkFileInFolder(
  targetPath: string,
  roots: string[],
) {
  const bridge = window.workCoveDesktop
  if (!bridge?.showWorkFileInFolder) {
    return '仅桌面客户端支持在文件夹中显示文件'
  }
  try {
    return await bridge.showWorkFileInFolder(targetPath, roots)
  } catch (error) {
    return error instanceof Error
      ? error.message
      : '无法在文件夹中显示文件'
  }
}

export async function copyAbsolutePath(targetPath: string) {
  const bridge = window.workCoveDesktop
  if (bridge?.copyText) {
    try {
      return await bridge.copyText(targetPath)
    } catch (error) {
      return error instanceof Error ? error.message : '复制路径失败'
    }
  }
  try {
    if (navigator.clipboard?.writeText) {
      await navigator.clipboard.writeText(targetPath)
      return ''
    }
    const textarea = document.createElement('textarea')
    textarea.value = targetPath
    textarea.style.position = 'fixed'
    textarea.style.opacity = '0'
    document.body.append(textarea)
    textarea.select()
    const copied = document.execCommand('copy')
    textarea.remove()
    return copied ? '' : '复制路径失败'
  } catch (error) {
    return error instanceof Error ? error.message : '复制路径失败'
  }
}
