export type WorkNoteFilter =
  | 'active'
  | 'important'
  | 'resolved'
  | 'archived'

export interface WorkNoteImage {
  id: string
  name: string
  dataUrl: string
  width: number
  height: number
  size: number
}

export interface WorkNote {
  id: string
  workspaceId: string
  title: string
  titleAuto: boolean
  content: string
  important: boolean
  resolved: boolean
  pinned: boolean
  archived: boolean
  tags: string[]
  images: WorkNoteImage[]
  createdAt: string
  updatedAt: string
}

export interface WorkNoteInput {
  id?: string
  workspaceId: string
  title: string
  content: string
  important: boolean
  resolved: boolean
  pinned: boolean
  archived: boolean
  tags: string[]
  images?: WorkNoteImage[]
}
