import { apiRequest } from './client'
import type {
  AdminAccount,
  AdminNote,
  AdminNoteSummary,
  AdminUser,
  AuthResponse,
  NoteImport,
  NoteInput,
  TemporaryPassword,
  TesterSignup,
} from './types'

export const queryKeys = {
  account: ['admin-account'] as const,
  notes: (year: number, month: number) => ['admin-notes', year, month] as const,
  allNotes: ['admin-notes'] as const,
  note: (id: string) => ['admin-note', id] as const,
  testers: ['admin-testers'] as const,
  admins: ['admin-admins'] as const,
}

export function login(email: string, password: string) {
  return apiRequest<AuthResponse>('/api/auth/login', {
    method: 'POST',
    body: { email, password },
    authenticated: false,
  })
}

export function getAccount() {
  return apiRequest<AdminAccount>('/api/admin/account')
}

export function changePassword(currentPassword: string, newPassword: string) {
  return apiRequest<AuthResponse>('/api/admin/account/password', {
    method: 'PATCH',
    body: { currentPassword, newPassword },
  })
}

export function listNotes(year: number, month: number) {
  return apiRequest<AdminNoteSummary[]>(`/api/admin/notes?year=${year}&month=${month}`)
}

export function getNote(id: string) {
  return apiRequest<AdminNote>(`/api/admin/notes/${encodeURIComponent(id)}`)
}

export function createNote(input: NoteInput) {
  return apiRequest<AdminNote>('/api/admin/notes', { method: 'POST', body: input })
}

export function updateNote(id: string, input: NoteInput) {
  return apiRequest<AdminNote>(`/api/admin/notes/${encodeURIComponent(id)}`, { method: 'PUT', body: input })
}

export function deleteNote(id: string) {
  return apiRequest<void>(`/api/admin/notes/${encodeURIComponent(id)}`, { method: 'DELETE' })
}

// publishAt omitted = publish now.
export function publishNote(id: string, publishAt?: string) {
  return apiRequest<AdminNote>(`/api/admin/notes/${encodeURIComponent(id)}/publish`, {
    method: 'PATCH',
    body: publishAt ? { publishAt } : {},
  })
}

export function unpublishNote(id: string) {
  return apiRequest<AdminNote>(`/api/admin/notes/${encodeURIComponent(id)}/unpublish`, { method: 'PATCH' })
}

// The cover of any note, drafts included (the public URL only serves published notes).
export function getCoverImage(id: string) {
  return apiRequest<Blob>(`/api/admin/notes/${encodeURIComponent(id)}/cover`, { blob: true })
}

export function uploadCoverImage(id: string, file: File) {
  const form = new FormData()
  form.append('file', file)
  return apiRequest<AdminNote>(`/api/admin/notes/${encodeURIComponent(id)}/cover-image`, {
    method: 'POST',
    body: form,
  })
}

// Photos or a PDF of a filled-in sheet → a draft (nothing is saved). Claude reads it on
// the server, which can take a minute or two.
export function importFromPaper(files: { blob: Blob; name: string }[]) {
  const form = new FormData()
  for (const file of files) form.append('files', file.blob, file.name)
  return apiRequest<NoteImport>('/api/admin/notes/import', { method: 'POST', body: form })
}

export function listTesters() {
  return apiRequest<TesterSignup[]>('/api/admin/testers')
}

export function setTesterInvited(id: string, invited: boolean) {
  return apiRequest<TesterSignup>(`/api/admin/testers/${encodeURIComponent(id)}/invited`, {
    method: 'PATCH',
    body: { invited },
  })
}

export function deleteTester(id: string) {
  return apiRequest<void>(`/api/admin/testers/${encodeURIComponent(id)}`, { method: 'DELETE' })
}

// ---- Admin accounts (super admin only) ----

export function listAdmins() {
  return apiRequest<AdminUser[]>('/api/admin/admins')
}

export function createAdmin(email: string, displayName: string) {
  return apiRequest<TemporaryPassword>('/api/admin/admins', { method: 'POST', body: { email, displayName } })
}

export function resetAdminPassword(id: string) {
  return apiRequest<TemporaryPassword>(`/api/admin/admins/${encodeURIComponent(id)}/reset-password`, {
    method: 'POST',
  })
}

export function deleteAdmin(id: string) {
  return apiRequest<void>(`/api/admin/admins/${encodeURIComponent(id)}`, { method: 'DELETE' })
}
