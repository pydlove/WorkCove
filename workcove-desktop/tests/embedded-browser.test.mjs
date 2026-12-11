import assert from 'node:assert/strict'
import test from 'node:test'

import {
  browserTabIdsForCloseOthers,
  browserTabIdsToRight,
  isSameOriginNavigation,
  nextBrowserTabId,
  normalizeBrowserBounds,
  normalizeBrowserFaviconUrl,
  normalizeBrowserStartUrl,
  normalizeHttpUrl,
  orderedBrowserTabs,
} from '../embedded-browser.js'
import {
  buildLoginStateScript,
  buildCredentialFillScript,
  credentialPageRequiresUserAction,
  fillCredentialsIntoContents,
  waitForCredentialLogin,
} from '../credential-autofill.js'

test('accepts only safe browser favicon URLs', () => {
  assert.equal(
    normalizeBrowserFaviconUrl('https://example.com/favicon.ico'),
    'https://example.com/favicon.ico',
  )
  assert.equal(
    normalizeBrowserFaviconUrl(
      'data:image/png;base64,iVBORw0KGgo=',
    ),
    'data:image/png;base64,iVBORw0KGgo=',
  )
  assert.equal(
    normalizeBrowserFaviconUrl('javascript:alert(1)'),
    '',
  )
  assert.equal(normalizeBrowserFaviconUrl(''), '')
})

test('accepts only absolute http and https browser URLs', () => {
  assert.equal(
    normalizeHttpUrl('http://172.16.66.95/path'),
    'http://172.16.66.95/path',
  )
  assert.equal(
    normalizeHttpUrl(' https://example.com '),
    'https://example.com/',
  )
  assert.throws(() => normalizeHttpUrl('file:///etc/passwd'))
  assert.throws(() => normalizeHttpUrl('javascript:alert(1)'))
  assert.throws(() => normalizeHttpUrl('172.16.66.95'))
  assert.equal(normalizeBrowserStartUrl(' about:blank '), 'about:blank')
  assert.equal(
    normalizeBrowserStartUrl('https://example.com'),
    'https://example.com/',
  )
  assert.throws(() => normalizeBrowserStartUrl('file:///etc/passwd'))
})

test('only allows top-level navigation to remain on the app origin', () => {
  assert.equal(
    isSameOriginNavigation(
      'http://127.0.0.1:32581/codex',
      'http://127.0.0.1:32581',
    ),
    true,
  )
  assert.equal(
    isSameOriginNavigation(
      'http://127.0.0.1:12581/error',
      'http://127.0.0.1:32581',
    ),
    false,
  )
  assert.equal(
    isSameOriginNavigation(
      'not-a-url',
      'http://127.0.0.1:32581',
    ),
    false,
  )
})

test('clamps browser view bounds to the window content area', () => {
  assert.deepEqual(
    normalizeBrowserBounds(
      { x: 40, y: 60, width: 900, height: 600 },
      { width: 800, height: 500 },
    ),
    { x: 40, y: 60, width: 760, height: 440 },
  )
  assert.throws(() =>
    normalizeBrowserBounds(
      { x: 0, y: 0, width: 0, height: 20 },
      { width: 800, height: 500 },
    ),
  )
})

test('selects the nearest remaining browser tab after closing', () => {
  assert.equal(nextBrowserTabId(['a', 'b', 'c'], 'b'), 'c')
  assert.equal(nextBrowserTabId(['a', 'b', 'c'], 'c'), 'b')
  assert.equal(nextBrowserTabId(['a'], 'a'), '')
  assert.equal(nextBrowserTabId([], 'missing'), '')
})

test('orders pinned tabs first without changing their relative order', () => {
  const tabs = [
    { id: 'a', pinned: false },
    { id: 'b', pinned: true },
    { id: 'c', pinned: false },
    { id: 'd', pinned: true },
  ]

  assert.deepEqual(
    orderedBrowserTabs(tabs).map((tab) => tab.id),
    ['b', 'd', 'a', 'c'],
  )
})

test('keeps pinned tabs when closing other or right-side tabs', () => {
  const tabs = [
    { id: 'pinned-a', pinned: true },
    { id: 'current', pinned: false },
    { id: 'pinned-b', pinned: true },
    { id: 'right-a', pinned: false },
    { id: 'right-b', pinned: false },
  ]

  assert.deepEqual(
    browserTabIdsForCloseOthers(tabs, 'current'),
    ['right-a', 'right-b'],
  )
  assert.deepEqual(
    browserTabIdsToRight(tabs, 'current'),
    ['right-a', 'right-b'],
  )
  assert.deepEqual(browserTabIdsForCloseOthers(tabs, 'missing'), [
    'current',
    'right-a',
    'right-b',
  ])
})

test('builds credential scripts without plaintext secrets', () => {
  const script = buildCredentialFillScript(
    '测试账号',
    'S3cret-密码',
    { submit: true },
  )
  assert.equal(script.includes('测试账号'), false)
  assert.equal(script.includes('S3cret-密码'), false)
  assert.match(script, /input\[type="password"\]/)
  assert.match(script, /const shouldSubmit = true/)
  assert.match(script, /登录\|登陆\|登入/)
})

test('builds a login-state probe without returning form values', () => {
  const script = buildLoginStateScript()

  assert.match(script, /passwordFieldVisible/)
  assert.match(script, /loginError/)
  assert.doesNotMatch(script, /\.value/)
})

test('waits until the login form is replaced after submission', async () => {
  let reads = 0
  const result = await waitForCredentialLogin(
    {
      executeJavaScript: async () => {
        reads += 1
        return reads === 1
          ? {
              url: 'http://example.test/login',
              passwordFieldVisible: true,
              loginError: '',
            }
          : {
              url: 'http://example.test/dashboard',
              passwordFieldVisible: false,
              loginError: '',
            }
      },
    },
    'http://example.test/login',
    2_000,
  )

  assert.equal(result.loginAdvanced, true)
  assert.equal(result.url, 'http://example.test/dashboard')
  assert.equal(reads, 2)
})

test('returns the visible login error instead of claiming success', async () => {
  const result = await waitForCredentialLogin(
    {
      executeJavaScript: async () => ({
        url: 'http://example.test/login',
        passwordFieldVisible: true,
        loginError: '用户名或密码错误',
      }),
    },
    'http://example.test/login',
    1_000,
  )

  assert.equal(result.loginAdvanced, false)
  assert.equal(result.loginError, '用户名或密码错误')
})

test('validates the page origin before filling credentials', async () => {
  const filled = await fillCredentialsIntoContents(
    {
      getURL: () => 'http://172.16.32.34:8087/index.html',
      executeJavaScript: async () => ({
        filledUsername: true,
        filledPassword: true,
        submitted: true,
      }),
    },
    {
      origin: 'http://172.16.32.34:8087',
      username: 'admin',
      password: 'secret',
      submit: true,
    },
  )
  assert.equal(filled.filledUsername, true)
  assert.equal(filled.filledPassword, true)
  assert.equal(filled.submitted, true)

  await assert.rejects(
    fillCredentialsIntoContents(
      {
        getURL: () => 'http://other.example/index.html',
        executeJavaScript: async () => ({
          filledUsername: true,
          filledPassword: true,
        }),
      },
      {
        origin: 'http://172.16.32.34:8087',
        username: 'admin',
        password: 'secret',
      },
    ),
    /页面已跳转到其他网站/,
  )
})

test('skips credential prompts when a non-login page already has a session', () => {
  assert.equal(
    credentialPageRequiresUserAction({
      url: 'https://172.16.66.95:8441/apiAudit/index.html#/systemManage/platformSettings',
      title: 'AI安全网关',
      passwordFieldVisible: false,
    }),
    false,
  )
  assert.equal(
    credentialPageRequiresUserAction({
      url: 'https://example.test/sso/login',
      title: '统一认证',
      passwordFieldVisible: false,
    }),
    true,
  )
  assert.equal(
    credentialPageRequiresUserAction({
      url: 'https://example.test/login',
      title: '登录',
      passwordFieldVisible: false,
    }),
    true,
  )
  assert.equal(
    credentialPageRequiresUserAction({
      url: 'https://example.test/system',
      title: '系统管理',
      passwordFieldVisible: true,
    }),
    true,
  )
})
