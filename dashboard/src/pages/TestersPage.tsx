import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { deleteTester, listTesters, queryKeys, setTesterInvited } from '../api/endpoints'
import type { TesterPlatform, TesterSignup } from '../api/types'

type Filter = 'ALL' | TesterPlatform

const PLATFORM_LABELS: Record<TesterPlatform, string> = { ANDROID: 'Android', IOS: 'iPhone' }
const STORE_NAMES: Record<TesterPlatform, string> = { ANDROID: 'Play Console', IOS: 'TestFlight' }

const formatDate = (iso: string) =>
  new Date(iso).toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' })

// People who signed up on the website's tester form. The admin copies the new emails
// into the store's tester list, marks them invited, and deletes everyone when testing
// ends (privacy policy, "Testers").
export function TestersPage() {
  const queryClient = useQueryClient()
  const [filter, setFilter] = useState<Filter>('ALL')
  const [copied, setCopied] = useState<string | null>(null)

  const { data, isPending, isError, error, refetch } = useQuery({ queryKey: queryKeys.testers, queryFn: listTesters })

  const refresh = () => queryClient.invalidateQueries({ queryKey: queryKeys.testers })
  const invite = useMutation({
    mutationFn: ({ id, invited }: { id: string; invited: boolean }) => setTesterInvited(id, invited),
    onSuccess: refresh,
  })
  const remove = useMutation({ mutationFn: deleteTester, onSuccess: refresh })

  const shown = (data ?? []).filter((tester) => filter === 'ALL' || tester.platform === filter)

  async function copyNewEmails(platform: TesterPlatform) {
    const emails = (data ?? [])
      .filter((tester) => tester.platform === platform && !tester.invitedAt)
      .map((tester) => tester.email)
    await navigator.clipboard.writeText(emails.join(', '))
    setCopied(`${emails.length} ${PLATFORM_LABELS[platform]} ${emails.length === 1 ? 'email' : 'emails'} copied. Paste them into ${STORE_NAMES[platform]}, then tick "Invited".`)
  }

  function confirmDelete(tester: TesterSignup) {
    if (window.confirm(`Delete ${tester.email}? This cannot be undone.`)) remove.mutate(tester.id)
  }

  const count = (platform: TesterPlatform) => (data ?? []).filter((tester) => tester.platform === platform).length
  const pending = (platform: TesterPlatform) =>
    (data ?? []).filter((tester) => tester.platform === platform && !tester.invitedAt).length

  return (
    <>
      <div className="page-header">
        <h1>Testers</h1>
        <div className="month-nav" role="group" aria-label="Device">
          {(['ALL', 'ANDROID', 'IOS'] as Filter[]).map((option) => (
            <button
              key={option}
              type="button"
              className={`button ${filter === option ? '' : 'button--secondary'}`}
              aria-pressed={filter === option}
              onClick={() => setFilter(option)}
            >
              {option === 'ALL' ? 'All' : PLATFORM_LABELS[option]}
            </button>
          ))}
        </div>
      </div>

      <p className="muted">
        People who signed up on the website to test the app. Copy the new emails into the store's tester list, then
        tick <strong>Invited</strong>. Delete everyone when testing ends: the privacy policy promises it.
      </p>

      {isPending && <p className="state-message muted">Loading…</p>}
      {isError && (
        <div className="alert alert--error" role="alert">
          {error.message}{' '}
          <button type="button" className="button button--secondary" onClick={() => refetch()}>
            Retry
          </button>
        </div>
      )}

      {data && (
        <>
          <div className="testers__actions">
            {(['ANDROID', 'IOS'] as TesterPlatform[]).map((platform) => (
              <button
                key={platform}
                type="button"
                className="button button--secondary"
                disabled={pending(platform) === 0}
                onClick={() => copyNewEmails(platform)}
              >
                Copy new {PLATFORM_LABELS[platform]} emails ({pending(platform)})
              </button>
            ))}
            <span className="muted">
              {count('ANDROID')} Android, {count('IOS')} iPhone
            </span>
          </div>
          {copied && (
            <div className="alert alert--success" role="status">
              {copied}
            </div>
          )}
          {(invite.isError || remove.isError) && (
            <div className="alert alert--error" role="alert">
              {(invite.error ?? remove.error)?.message}
            </div>
          )}

          {shown.length === 0 ? (
            <p className="state-message muted">No sign-ups yet.</p>
          ) : (
            <div className="table-wrap">
              <table className="table">
                <thead>
                  <tr>
                    <th>Name</th>
                    <th>Email</th>
                    <th>Device</th>
                    <th>Signed up</th>
                    <th>Invited</th>
                    <th>
                      <span className="visually-hidden">Actions</span>
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {shown.map((tester) => (
                    <tr key={tester.id}>
                      <td>{tester.name ?? <span className="muted">—</span>}</td>
                      <td>{tester.email}</td>
                      <td>{PLATFORM_LABELS[tester.platform]}</td>
                      <td>{formatDate(tester.createdAt)}</td>
                      <td>
                        <input
                          type="checkbox"
                          aria-label={`Invited ${tester.email}`}
                          checked={Boolean(tester.invitedAt)}
                          disabled={invite.isPending}
                          onChange={(event) => invite.mutate({ id: tester.id, invited: event.target.checked })}
                        />
                      </td>
                      <td>
                        <button
                          type="button"
                          className="button button--small button--ghost"
                          aria-label={`Delete ${tester.email}`}
                          onClick={() => confirmDelete(tester)}
                        >
                          Delete
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </>
      )}
    </>
  )
}
