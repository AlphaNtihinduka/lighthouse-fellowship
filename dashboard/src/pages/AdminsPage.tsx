import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { createAdmin, deleteAdmin, listAdmins, queryKeys, resetAdminPassword } from '../api/endpoints'
import type { AdminUser, TemporaryPassword } from '../api/types'
import { useAuth } from '../auth/AuthContext'

// The super admin adds the people who write sermon notes. Each new admin (or one whose
// password is reset) gets a temporary password, shown here once, which they must
// change at their first sign-in.
export function AdminsPage() {
  const { session } = useAuth()
  const queryClient = useQueryClient()
  const [email, setEmail] = useState('')
  const [displayName, setDisplayName] = useState('')
  const [issued, setIssued] = useState<TemporaryPassword | null>(null)
  const [copied, setCopied] = useState(false)

  const isSuperAdmin = session?.admin.role === 'SUPER_ADMIN'
  const { data, isPending, isError, error } = useQuery({
    queryKey: queryKeys.admins,
    queryFn: listAdmins,
    enabled: isSuperAdmin,
  })

  const showPassword = (result: TemporaryPassword) => {
    setIssued(result)
    setCopied(false)
    queryClient.invalidateQueries({ queryKey: queryKeys.admins })
  }
  const create = useMutation({
    mutationFn: () => createAdmin(email.trim(), displayName.trim()),
    onSuccess: (result) => {
      setEmail('')
      setDisplayName('')
      showPassword(result)
    },
  })
  const reset = useMutation({ mutationFn: resetAdminPassword, onSuccess: showPassword })
  const remove = useMutation({
    mutationFn: deleteAdmin,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: queryKeys.admins }),
  })

  if (!isSuperAdmin) {
    return (
      <>
        <h1>Admins</h1>
        <p className="muted">Only the super admin can manage admins.</p>
      </>
    )
  }

  function handleCreate(event: FormEvent) {
    event.preventDefault()
    if (email.trim() && displayName.trim()) create.mutate()
  }

  function confirmReset(admin: AdminUser) {
    if (window.confirm(`Give ${admin.displayName} a new temporary password? They will be signed out.`)) {
      reset.mutate(admin.id)
    }
  }

  function confirmRemove(admin: AdminUser) {
    if (window.confirm(`Remove ${admin.displayName} (${admin.email})? They can no longer sign in.`)) {
      remove.mutate(admin.id)
    }
  }

  async function copyPassword(password: string) {
    await navigator.clipboard.writeText(password)
    setCopied(true)
  }

  const mutationError = create.error ?? reset.error ?? remove.error

  return (
    <>
      <h1>Admins</h1>
      <p className="muted">
        Admins write and publish sermon notes. Add one here and give them the temporary password; they choose their
        own the first time they sign in.
      </p>

      {issued && (
        <div className="alert alert--warning" role="status">
          <p style={{ margin: 0 }}>
            Temporary password for <strong>{issued.admin.displayName}</strong> ({issued.admin.email}):
          </p>
          <p className="temporary-password">
            <code>{issued.temporaryPassword}</code>{' '}
            <button type="button" className="button button--small" onClick={() => copyPassword(issued.temporaryPassword)}>
              {copied ? 'Copied' : 'Copy'}
            </button>
          </p>
          <p style={{ margin: 0 }}>
            It is shown only now. Send it to them privately, with the dashboard address; they will be asked to change
            it when they sign in.
          </p>
          <button type="button" className="button button--small button--secondary" onClick={() => setIssued(null)}>
            Done
          </button>
        </div>
      )}
      {mutationError && (
        <div className="alert alert--error" role="alert">
          {mutationError.message}
        </div>
      )}

      <form className="card admins__form" onSubmit={handleCreate} noValidate>
        <h2>Add an admin</h2>
        <div className="editor__row">
          <div className="field">
            <label htmlFor="admin-name">Name</label>
            <input id="admin-name" value={displayName} maxLength={120} onChange={(e) => setDisplayName(e.target.value)} />
          </div>
          <div className="field">
            <label htmlFor="admin-email">Email</label>
            <input
              id="admin-email"
              type="email"
              value={email}
              maxLength={254}
              onChange={(e) => setEmail(e.target.value)}
            />
          </div>
        </div>
        <button className="button" type="submit" disabled={create.isPending || !email.trim() || !displayName.trim()}>
          {create.isPending ? 'Adding…' : 'Add admin'}
        </button>
      </form>

      {isPending && <p className="state-message muted">Loading…</p>}
      {isError && (
        <div className="alert alert--error" role="alert">
          {error.message}
        </div>
      )}
      {data && (
        <div className="table-wrap">
          <table className="table">
            <thead>
              <tr>
                <th>Name</th>
                <th>Email</th>
                <th>Status</th>
                <th>
                  <span className="visually-hidden">Actions</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {data.map((admin) => (
                <tr key={admin.id}>
                  <td>{admin.displayName}</td>
                  <td>{admin.email}</td>
                  <td>
                    {admin.role === 'SUPER_ADMIN'
                      ? 'Super admin'
                      : admin.mustChangePassword
                        ? 'Not signed in yet'
                        : 'Active'}
                  </td>
                  <td>
                    {admin.role !== 'SUPER_ADMIN' && (
                      <>
                        <button
                          type="button"
                          className="button button--small button--ghost"
                          aria-label={`Reset password of ${admin.email}`}
                          onClick={() => confirmReset(admin)}
                        >
                          Reset password
                        </button>
                        <button
                          type="button"
                          className="button button--small button--ghost"
                          aria-label={`Remove ${admin.email}`}
                          onClick={() => confirmRemove(admin)}
                        >
                          Remove
                        </button>
                      </>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  )
}
