import { useAuth } from '../auth/AuthContext'
import { ChangePasswordForm } from '../components/ChangePasswordForm'

// Shown instead of the dashboard while the admin still has the temporary password the
// super admin gave them. The server refuses everything else until it is changed.
export function ChoosePasswordPage() {
  const { session, signOut } = useAuth()

  return (
    <main className="main choose-password">
      <h1>Welcome, {session?.admin.displayName}</h1>
      <p className="muted" style={{ maxWidth: 480 }}>
        You signed in with a temporary password. Choose your own password to continue. Only you will know it.
      </p>
      <ChangePasswordForm currentLabel="Temporary password" />
      <p>
        <button type="button" className="button button--ghost" onClick={signOut}>
          Sign out
        </button>
      </p>
    </main>
  )
}
