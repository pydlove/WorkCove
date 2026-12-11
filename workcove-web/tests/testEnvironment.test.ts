import assert from 'node:assert/strict'
import test from 'node:test'

import {
  testEnvironmentValuesFromWebsite,
} from '../src/utils/testEnvironment.ts'

test('maps a saved website to an environment draft', () => {
  assert.deepEqual(
    testEnvironmentValuesFromWebsite({
      name: ' V3.0.2 研发环境 ',
      url: ' https://dev.example.com/login ',
    }),
    {
      name: 'V3.0.2 研发环境',
      url: 'https://dev.example.com/login',
    },
  )
})
