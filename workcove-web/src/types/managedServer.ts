export type ServerTool = 'TERMIUS' | 'FILEZILLA'

export interface ServerInventory {
  operatingSystem: string
  architecture: string
  cpuModel: string
  cpuCores: number
  memoryBytes: number
  diskBytes: number
  probedAt: string
}

export interface ManagedServer {
  id: number
  workspaceId: string
  name: string
  host: string
  port: number
  username: string
  hostKeyFingerprint: string | null
  inventory: ServerInventory | null
  createdAt: string
  updatedAt: string
}

export interface ManagedServerInput {
  id?: number
  workspaceId?: string
  name: string
  host: string
  port: number
  username: string
  password: string
}

export interface OpenManagedServerResult {
  tool: ServerTool
  passwordCopied: boolean
}
