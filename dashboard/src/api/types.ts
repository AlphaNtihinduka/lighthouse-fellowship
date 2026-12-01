// Mirrors the backend DTOs documented in docs/API.md. Keep the two in sync.

export type BlockType = 'HEADING' | 'SCRIPTURE' | 'PARAGRAPH' | 'LIST' | 'REFLECTION'
export type TextAlign = 'LEFT' | 'CENTER'
export type NoteStatus = 'DRAFT' | 'SCHEDULED' | 'PUBLISHED'

// A segment is either plain text or a blank (PLAN §4).
export type TextSegment = { text: string }
export type BlankSegment = { blankId: string; answer: string }
export type Segment = TextSegment | BlankSegment

export type HeadingBlock = { id: string; type: 'HEADING'; segments: Segment[]; numbered: boolean }
export type ScriptureBlock = { id: string; type: 'SCRIPTURE'; text: string; reference: string }
export type ParagraphBlock = { id: string; type: 'PARAGRAPH'; segments: Segment[]; align: TextAlign }
export type ListBlock = { id: string; type: 'LIST'; items: Segment[][] }
export type ReflectionBlock = { id: string; type: 'REFLECTION'; prompt: string }

export type NoteBlock = HeadingBlock | ScriptureBlock | ParagraphBlock | ListBlock | ReflectionBlock

export type AdminRole = 'ADMIN' | 'SUPER_ADMIN'

export type AdminAccount = {
  id: string
  email: string
  displayName: string
  role: AdminRole
  // A temporary password from the super admin: the dashboard asks for a new one first.
  mustChangePassword: boolean
}

// An admin account in the super admin's Admins list.
export type AdminUser = {
  id: string
  email: string
  displayName: string
  role: AdminRole
  mustChangePassword: boolean
  createdAt: string
}

// Shown once, when an admin is created or their password is reset.
export type TemporaryPassword = {
  admin: AdminUser
  temporaryPassword: string
}

export type AuthResponse = {
  token: string
  tokenType: 'Bearer'
  expiresAt: string
  admin: AdminAccount
}

export type AdminNoteSummary = {
  id: string
  title: string
  preacherName: string
  sermonDate: string
  coverImageUrl: string | null
  contentVersion: number
  publishAt: string | null
  status: NoteStatus
}

export type AdminNote = AdminNoteSummary & {
  blocks: NoteBlock[]
  createdAt: string
  updatedAt: string
}

// Body of POST and PUT /api/admin/notes. The backend rejects any other field.
export type NoteInput = {
  title: string
  sermonDate: string
  preacherName: string
  blocks: NoteBlock[]
}

// Answer of POST /api/admin/notes/import: a draft read from a paper sheet, not saved.
// sermonDate and preacherName are null when the sheet had none (or not a Sunday).
export type NoteImport = {
  title: string
  sermonDate: string | null
  preacherName: string | null
  blocks: NoteBlock[]
  warnings: string[]
}

export type TesterPlatform = 'ANDROID' | 'IOS'

// A sign-up from the public tester form (GET /api/admin/testers).
export type TesterSignup = {
  id: string
  name: string | null
  email: string
  platform: TesterPlatform
  consentAt: string
  // When an admin added the email to the store's tester list; null = not yet.
  invitedAt: string | null
  createdAt: string
}

export type ApiErrorBody = {
  timestamp: string
  status: number
  error: string
  message: string
  path: string
}
