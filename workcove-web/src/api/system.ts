import {
  get,
  postJson,
  postJsonWithHeaders,
} from '@/api/http'

export interface SystemHealth {
  status: 'UP' | 'DOWN'
  database: 'UP' | 'DOWN'
  checkedAt: string
  version: string
  releaseCode: string
  startedAt: string | null
  databaseVersion: string
  databaseStartedAt: string | null
}

export interface SystemServiceStatus {
  id: string
  name: string
  kind: 'backend' | 'frontend' | 'database'
  endpoint: string
  status: 'UP' | 'DOWN'
  version: string
  releaseCode: string
  startedAt: string | null
}

export interface SystemServices {
  checkedAt: string
  services: SystemServiceStatus[]
}

export interface StorageOverview {
  totalBytes: number
  usedBytes: number
  availableBytes: number
}

export interface StorageItem {
  id: string
  name: string
  path: string
  kind: 'file' | 'directory'
  category: string
  risk: 'safe' | 'regenerable' | 'caution'
  bytes: number
  itemCount: number
  selectedByDefault: boolean
}

export interface StorageScanView {
  scanId: string
  status: 'QUEUED' | 'SCANNING' | 'COMPLETED' | 'FAILED'
  phase: string
  filesScanned: number
  thresholdBytes: number
  overview: StorageOverview
  items: StorageItem[]
  warnings: string[]
  error: string
  startedAt: string
  completedAt: string | null
}

export interface StorageScanStart {
  scanId: string
}

export interface StorageCleanupResult {
  requestedBytes: number
  freedBytes: number
  deletedCount: number
  failedCount: number
  failures: Array<{
    name: string
    reason: string
  }>
  overview: StorageOverview
}

export function getSystemHealth() {
  return get<SystemHealth>('/system/health')
}

export function getSystemServices() {
  return get<SystemServices>('/system/services')
}

export function getStorageOverview() {
  return get<StorageOverview>('/system/storage/overview')
}

export function startStorageScan(largeFileThresholdBytes: number) {
  return postJson<StorageScanStart>('/system/storage/scans', {
    largeFileThresholdBytes,
  })
}

export function getStorageScan(scanId: string) {
  return get<StorageScanView>(
    `/system/storage/scans/${encodeURIComponent(scanId)}`,
  )
}

export function deleteStorageItems(
  scanId: string,
  itemIds: string[],
) {
  return postJsonWithHeaders<StorageCleanupResult>(
    `/system/storage/scans/${encodeURIComponent(scanId)}/delete`,
    { itemIds },
    {},
    300_000,
  )
}
