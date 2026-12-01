import { useAuth } from '../auth/AuthContext'
import { ChangePasswordForm } from '../components/ChangePasswordForm'

export function AccountPage() {
  const { session } = useAuth()

  return (
    <>
      <h1>Account</h1>
      <div className="card" style={{ maxWidth: 480, marginBottom: '1.5em' }}>
        <p style={{ margin: 0 }}>
          <strong>{session?.admin.displayName}</strong>
          {session?.admin.role === 'SUPER_ADMIN' && <span className="muted"> · Super admin</span>}
          <br />
          <span className="muted">{session?.admin.email}</span>
        </p>
      </div>

      <ChangePasswordForm />
    </>
  )
}
