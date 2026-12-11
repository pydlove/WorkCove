function autofillError(message, statusCode = 409) {
  const error = new Error(message)
  error.statusCode = statusCode
  return error
}

function credentialPageRequiresUserAction({
  url,
  title,
  passwordFieldVisible,
}) {
  if (passwordFieldVisible) return true
  const copy = `${String(url || '')} ${String(title || '')}`
  return /(?:^|[/#?&=._-])(?:login|log-in|signin|sign-in|sso|auth)(?:[/#?&=._-]|$)|登录|登陆|登入|认证/i.test(
    copy,
  )
}

function encodedText(value) {
  return Buffer.from(value, 'utf8').toString('base64')
}

function buildCredentialFillScript(username, password, options = {}) {
  return `(() => {
    const decode = (value) => {
      const binary = atob(value)
      const bytes = Uint8Array.from(binary, (character) =>
        character.charCodeAt(0)
      )
      return new TextDecoder().decode(bytes)
    }
    const username = decode(${JSON.stringify(encodedText(username))})
    const password = decode(${JSON.stringify(encodedText(password))})
    const shouldSubmit = ${options.submit === true}
    const isVisible = (element) => {
      if (!element || element.disabled || element.readOnly) return false
      const style = window.getComputedStyle(element)
      const rect = element.getBoundingClientRect()
      return (
        style.display !== 'none' &&
        style.visibility !== 'hidden' &&
        Number(style.opacity || 1) > 0 &&
        rect.width > 0 &&
        rect.height > 0
      )
    }
    const setValue = (element, value) => {
      element.focus()
      const setter = Object.getOwnPropertyDescriptor(
        HTMLInputElement.prototype,
        'value'
      )?.set
      if (setter) setter.call(element, value)
      else element.value = value
      element.dispatchEvent(
        new InputEvent('input', {
          bubbles: true,
          inputType: 'insertText',
          data: value,
        })
      )
      element.dispatchEvent(new Event('change', { bubbles: true }))
    }
    const documents = [document]
    for (const frame of Array.from(document.querySelectorAll('iframe'))) {
      try {
        if (frame.contentDocument) documents.push(frame.contentDocument)
      } catch {
        // Cross-origin frames cannot be inspected.
      }
    }
    const passwordFields = documents
      .flatMap((root) =>
        Array.from(root.querySelectorAll('input[type="password"]'))
      )
      .filter(isVisible)
    const passwordField = passwordFields[0]
    if (!passwordField) {
      return {
        filledUsername: false,
        filledPassword: false,
        passwordFieldCount: 0,
      }
    }
    const fieldRoot =
      passwordField.form || passwordField.ownerDocument || document
    const usernameCandidates = Array.from(
      fieldRoot.querySelectorAll(
        'input:not([type]), input[type="text"], input[type="email"], input[type="tel"]'
      )
    ).filter(isVisible)
    const score = (element) => {
      const type = String(element.type || '').toLowerCase()
      const labels = Array.from(element.labels || [])
        .map((label) => label.innerText || label.textContent || '')
        .join(' ')
      const copy = [
        element.name,
        element.id,
        element.placeholder,
        element.getAttribute('aria-label'),
        element.autocomplete,
        labels,
      ]
        .filter(Boolean)
        .join(' ')
      let value = 0
      if (/username|user-name/i.test(element.autocomplete || '')) value += 80
      if (/user|account|login|email|phone|mobile|name|账号|用户|邮箱|手机|登录/i.test(copy)) {
        value += 40
      }
      if (type === 'email') value += 20
      if (type === 'tel') value += 10
      return value
    }
    const usernameField = usernameCandidates.sort(
      (left, right) => score(right) - score(left)
    )[0]
    if (usernameField) setValue(usernameField, username)
    setValue(passwordField, password)
    let submitted = false
    if (shouldSubmit) {
      const submitCandidates = Array.from(
        fieldRoot.querySelectorAll(
          'button, input[type="submit"], [role="button"]'
        )
      ).filter(isVisible)
      const submitScore = (element) => {
        const copy = [
          element.innerText,
          element.value,
          element.getAttribute('aria-label'),
          element.getAttribute('title'),
        ]
          .filter(Boolean)
          .join(' ')
        let value = 0
        if (String(element.type || '').toLowerCase() === 'submit') value += 80
        if (/log\\s*in|sign\\s*in|登录|登陆|登入/i.test(copy)) value += 60
        if (element.tagName === 'BUTTON') value += 20
        return value
      }
      const submitButton = submitCandidates
        .filter((element) => !element.disabled)
        .sort((left, right) => submitScore(right) - submitScore(left))
        .find((element) => submitScore(element) > 0)
      if (submitButton) {
        submitButton.click()
        submitted = true
      } else if (passwordField.form?.requestSubmit) {
        passwordField.form.requestSubmit()
        submitted = true
      } else {
        passwordField.dispatchEvent(
          new KeyboardEvent('keydown', {
            key: 'Enter',
            code: 'Enter',
            bubbles: true,
          })
        )
        submitted = true
      }
    }
    return {
      filledUsername: Boolean(usernameField),
      filledPassword: true,
      passwordFieldCount: passwordFields.length,
      submitted,
    }
  })()`
}

function buildLoginStateScript() {
  return `(() => {
    const isVisible = (element) => {
      if (!element) return false
      const style = window.getComputedStyle(element)
      const rect = element.getBoundingClientRect()
      return (
        style.display !== 'none' &&
        style.visibility !== 'hidden' &&
        Number(style.opacity || 1) > 0 &&
        rect.width > 0 &&
        rect.height > 0
      )
    }
    const documents = [document]
    for (const frame of Array.from(document.querySelectorAll('iframe'))) {
      try {
        if (frame.contentDocument) documents.push(frame.contentDocument)
      } catch {
        // Cross-origin frames cannot be inspected.
      }
    }
    const passwordFieldVisible = documents.some((root) =>
      Array.from(root.querySelectorAll('input[type="password"]'))
        .some(isVisible)
    )
    const errorSelectors = [
      '[role="alert"]',
      '.el-message--error',
      '.el-form-item__error',
      '.ant-message-error',
      '.ant-form-item-explain-error',
      '.alert-danger',
      '.login-error',
      '.error-message',
      '.invalid-feedback',
    ].join(',')
    const loginError = documents
      .flatMap((root) =>
        Array.from(root.querySelectorAll(errorSelectors))
      )
      .filter(isVisible)
      .map((element) =>
        String(element.innerText || element.textContent || '').trim()
      )
      .find((text) => text && text.length <= 500) || ''
    return {
      url: location.href,
      passwordFieldVisible,
      loginError,
    }
  })()`
}

async function readCredentialPageState(contents) {
  return contents.executeJavaScript(buildLoginStateScript(), true)
}

async function waitForCredentialLogin(
  contents,
  previousUrl,
  timeoutMs = 10_000,
) {
  const startedAt = Date.now()
  let state = {
    url: previousUrl,
    passwordFieldVisible: true,
    loginError: '',
  }
  while (Date.now() - startedAt < timeoutMs) {
    try {
      state = await readCredentialPageState(contents)
    } catch {
      return {
        loginAdvanced: false,
        loginError: '无法读取登录后的页面状态',
        url: previousUrl,
      }
    }
    if (state.loginError) {
      return {
        loginAdvanced: false,
        loginError: state.loginError,
        url: state.url,
      }
    }
    if (
      state.url !== previousUrl
      || state.passwordFieldVisible === false
    ) {
      return {
        loginAdvanced: true,
        loginError: '',
        url: state.url,
      }
    }
    await new Promise((resolve) => setTimeout(resolve, 220))
  }
  return {
    loginAdvanced: false,
    loginError: '',
    url: state.url || previousUrl,
  }
}

async function fillCredentialsIntoContents(contents, payload) {
  if (!contents || typeof contents.executeJavaScript !== 'function') {
    throw autofillError('内置浏览器尚未打开', 409)
  }
  const username =
    typeof payload?.username === 'string' ? payload.username.trim() : ''
  const password =
    typeof payload?.password === 'string' ? payload.password : ''
  if (!username) throw autofillError('密码库用户名不能为空', 400)
  if (!password) throw autofillError('密码库密码不能为空', 400)
  if (username.length > 256 || password.length > 1024) {
    throw autofillError('密码库登录信息长度无效', 400)
  }

  let current
  try {
    current = new URL(contents.getURL())
  } catch {
    throw autofillError('当前页面地址无效，无法填充登录信息')
  }
  if (current.protocol !== 'http:' && current.protocol !== 'https:') {
    throw autofillError('当前页面不是可填充的网页')
  }
  const expectedOrigin =
    typeof payload?.origin === 'string' ? payload.origin.trim() : ''
  if (expectedOrigin && current.origin !== expectedOrigin) {
    throw autofillError(
      '页面已跳转到其他网站，请重新选择密码库条目',
      409,
    )
  }

  const result = await contents.executeJavaScript(
    buildCredentialFillScript(username, password, {
      submit: payload?.submit === true,
    }),
    true,
  )
  if (!result?.filledPassword) {
    throw autofillError('当前页面没有检测到可填写的登录密码框')
  }
  return {
    filledUsername: Boolean(result.filledUsername),
    filledPassword: true,
    submitted: Boolean(result.submitted),
    url: current.toString(),
  }
}

module.exports = {
  buildLoginStateScript,
  buildCredentialFillScript,
  credentialPageRequiresUserAction,
  fillCredentialsIntoContents,
  readCredentialPageState,
  waitForCredentialLogin,
}
