function normalizeHttpUrl(rawValue) {
  if (typeof rawValue !== 'string' || !rawValue.trim()) {
    throw new Error('网址不能为空')
  }
  let parsed
  try {
    parsed = new URL(rawValue.trim())
  } catch {
    throw new Error('网址格式无效')
  }
  if (parsed.protocol !== 'http:' && parsed.protocol !== 'https:') {
    throw new Error('仅支持 HTTP 或 HTTPS 网址')
  }
  return parsed.toString()
}

function normalizeBrowserStartUrl(rawValue) {
  if (
    typeof rawValue === 'string' &&
    rawValue.trim().toLocaleLowerCase('en-US') === 'about:blank'
  ) {
    return 'about:blank'
  }
  return normalizeHttpUrl(rawValue)
}

function normalizeBrowserFaviconUrl(rawValue) {
  if (typeof rawValue !== 'string' || !rawValue.trim()) return ''
  const value = rawValue.trim()
  if (/^data:image\/[a-z0-9.+-]+[;,]/i.test(value)) return value
  try {
    const parsed = new URL(value)
    return parsed.protocol === 'http:' || parsed.protocol === 'https:'
      ? parsed.toString()
      : ''
  } catch {
    return ''
  }
}

function isSameOriginNavigation(rawUrl, rawOrigin) {
  try {
    return new URL(String(rawUrl)).origin === new URL(String(rawOrigin)).origin
  } catch {
    return false
  }
}

function normalizeBrowserBounds(rawBounds, contentBounds) {
  if (!rawBounds || typeof rawBounds !== 'object') {
    throw new Error('浏览器区域无效')
  }
  const values = [
    rawBounds.x,
    rawBounds.y,
    rawBounds.width,
    rawBounds.height,
  ].map(Number)
  if (values.some((value) => !Number.isFinite(value))) {
    throw new Error('浏览器区域无效')
  }

  const contentWidth = Math.max(0, Number(contentBounds?.width) || 0)
  const contentHeight = Math.max(0, Number(contentBounds?.height) || 0)
  const x = Math.max(0, Math.min(Math.round(values[0]), contentWidth))
  const y = Math.max(0, Math.min(Math.round(values[1]), contentHeight))
  const width = Math.max(
    0,
    Math.min(Math.round(values[2]), contentWidth - x),
  )
  const height = Math.max(
    0,
    Math.min(Math.round(values[3]), contentHeight - y),
  )
  if (width < 1 || height < 1) {
    throw new Error('浏览器区域过小')
  }
  return { x, y, width, height }
}

function nextBrowserTabId(tabIds, closingTabId) {
  const ids = Array.isArray(tabIds)
    ? tabIds.filter((id) => typeof id === 'string' && id)
    : []
  const closingIndex = ids.indexOf(closingTabId)
  if (closingIndex < 0) return ids[0] ?? ''
  return ids[closingIndex + 1] ?? ids[closingIndex - 1] ?? ''
}

function orderedBrowserTabs(tabs) {
  return (Array.isArray(tabs) ? tabs : [])
    .map((tab, index) => ({ tab, index }))
    .sort((left, right) =>
      Number(Boolean(right.tab?.pinned)) -
        Number(Boolean(left.tab?.pinned)) ||
      left.index - right.index)
    .map((item) => item.tab)
}

function browserTabIdsForCloseOthers(tabs, tabId) {
  return orderedBrowserTabs(tabs)
    .filter((tab) =>
      tab?.id &&
      tab.id !== tabId &&
      !tab.pinned)
    .map((tab) => tab.id)
}

function browserTabIdsToRight(tabs, tabId) {
  const ordered = orderedBrowserTabs(tabs)
  const index = ordered.findIndex((tab) => tab?.id === tabId)
  if (index < 0) return []
  return ordered
    .slice(index + 1)
    .filter((tab) => tab?.id && !tab.pinned)
    .map((tab) => tab.id)
}

module.exports = {
  browserTabIdsForCloseOthers,
  browserTabIdsToRight,
  isSameOriginNavigation,
  nextBrowserTabId,
  normalizeBrowserBounds,
  normalizeBrowserFaviconUrl,
  normalizeBrowserStartUrl,
  normalizeHttpUrl,
  orderedBrowserTabs,
}
