import assert from 'node:assert/strict'
import { spawn } from 'node:child_process'
import http from 'node:http'
import path from 'node:path'
import test from 'node:test'
import { fileURLToPath } from 'node:url'

const desktopDirectory = path.resolve(
  path.dirname(fileURLToPath(import.meta.url)),
  '..',
)

test('exposes the WorkCove browser tools over MCP stdio', async () => {
  const child = spawn(
    process.execPath,
    [path.join(desktopDirectory, 'browser-mcp.js')],
    {
      stdio: ['pipe', 'pipe', 'pipe'],
      env: {
        ...process.env,
        WORKCOVE_BROWSER_CONTROL_URL: 'http://127.0.0.1:1',
        WORKCOVE_BROWSER_CONTROL_TOKEN: 'test-token',
      },
    },
  )
  let output = ''
  const messages = []
  child.stdout.setEncoding('utf8')
  child.stdout.on('data', (chunk) => {
    output += chunk
    let newline = output.indexOf('\n')
    while (newline >= 0) {
      const line = output.slice(0, newline).trim()
      output = output.slice(newline + 1)
      newline = output.indexOf('\n')
      if (line) messages.push(JSON.parse(line))
    }
  })

  const waitForMessage = async (id) => {
    const startedAt = Date.now()
    while (Date.now() - startedAt < 5000) {
      const message = messages.find((item) => item.id === id)
      if (message) return message
      await new Promise((resolve) => setTimeout(resolve, 20))
    }
    throw new Error(`Timed out waiting for MCP response ${id}`)
  }

  try {
    child.stdin.write(
      `${JSON.stringify({
        jsonrpc: '2.0',
        id: 1,
        method: 'initialize',
        params: {
          protocolVersion: '2025-06-18',
          capabilities: {},
          clientInfo: { name: 'test', version: '1.0.0' },
        },
      })}\n`,
    )
    const initialized = await waitForMessage(1)
    assert.equal(initialized.result.serverInfo.name, 'workcove-browser')
    assert.match(initialized.result.instructions, /logged-in web session/)
    assert.match(
      initialized.result.instructions,
      /isolated background browser/,
    )

    child.stdin.write(
      `${JSON.stringify({
        jsonrpc: '2.0',
        id: 2,
        method: 'tools/list',
        params: {},
      })}\n`,
    )
    const tools = await waitForMessage(2)
    const names = tools.result.tools.map((tool) => tool.name)
    assert.deepEqual(names, [
      'browser_open',
      'browser_status',
      'browser_snapshot',
      'browser_click',
      'browser_type',
      'browser_press',
      'browser_fill_credentials',
      'browser_wait',
      'browser_evaluate',
      'browser_screenshot',
      'browser_downloads',
      'capability_set_update',
    ])
  } finally {
    child.kill()
  }
})

test('calls GET browser control endpoints without a request body', async () => {
  const requests = []
  const server = http.createServer((request, response) => {
    let body = ''
    request.setEncoding('utf8')
    request.on('data', (chunk) => {
      body += chunk
    })
    request.on('end', () => {
      requests.push({ method: request.method, body })
      response.writeHead(200, {
        'Content-Type': 'application/json',
      })
      response.end(
        JSON.stringify({
          url: 'https://example.test',
          title: 'Snapshot',
          elements: [],
        }),
      )
    })
  })
  await new Promise((resolve) => {
    server.listen(0, '127.0.0.1', resolve)
  })
  const address = server.address()
  assert.ok(address && typeof address !== 'string')

  const child = spawn(
    process.execPath,
    [path.join(desktopDirectory, 'browser-mcp.js')],
    {
      stdio: ['pipe', 'pipe', 'pipe'],
      env: {
        ...process.env,
        WORKCOVE_BROWSER_CONTROL_URL: `http://127.0.0.1:${address.port}`,
        WORKCOVE_BROWSER_CONTROL_TOKEN: 'test-token',
      },
    },
  )
  let output = ''
  const messages = []
  child.stdout.setEncoding('utf8')
  child.stdout.on('data', (chunk) => {
    output += chunk
    let newline = output.indexOf('\n')
    while (newline >= 0) {
      const line = output.slice(0, newline).trim()
      output = output.slice(newline + 1)
      newline = output.indexOf('\n')
      if (line) messages.push(JSON.parse(line))
    }
  })

  try {
    child.stdin.write(
      `${JSON.stringify({
        jsonrpc: '2.0',
        id: 1,
        method: 'tools/call',
        params: {
          name: 'browser_snapshot',
          arguments: {},
        },
      })}\n`,
    )
    const startedAt = Date.now()
    while (Date.now() - startedAt < 5000 && messages.length === 0) {
      await new Promise((resolve) => setTimeout(resolve, 20))
    }
    assert.equal(messages.length, 1)
    assert.equal(messages[0].result.isError, undefined)
    assert.equal(requests.length, 1)
    assert.equal(requests[0].method, 'GET')
    assert.equal(requests[0].body, '')
  } finally {
    child.kill()
    await new Promise((resolve) => server.close(resolve))
  }
})
