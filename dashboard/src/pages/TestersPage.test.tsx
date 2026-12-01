import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import type { TesterSignup } from '../api/types'
import { mockApi, renderApp, signedIn } from '../test/renderApp'

const testers: TesterSignup[] = [
  {
    id: 't1',
    name: 'Maria',
    email: 'maria@gmail.com',
    platform: 'ANDROID',
    consentAt: '2026-12-01T10:00:00Z',
    invitedAt: null,
    createdAt: '2026-12-01T10:00:00Z',
  },
  {
    id: 't2',
    name: null,
    email: 'joe@icloud.com',
    platform: 'IOS',
    consentAt: '2026-12-01T11:00:00Z',
    invitedAt: null,
    createdAt: '2026-12-01T11:00:00Z',
  },
  {
    id: 't3',
    name: 'Luca',
    email: 'luca@gmail.com',
    platform: 'ANDROID',
    consentAt: '2026-11-30T10:00:00Z',
    invitedAt: '2026-11-30T12:00:00Z',
    createdAt: '2026-11-30T10:00:00Z',
  },
]

describe('TestersPage', () => {
  it('lists sign-ups, filters by device and copies the emails not yet invited', async () => {
    signedIn()
    mockApi(() => ({ status: 200, body: testers }))
    const writeText = vi.fn(async () => {})
    Object.defineProperty(navigator, 'clipboard', { value: { writeText }, configurable: true })
    renderApp('/testers')

    expect(await screen.findByText('maria@gmail.com')).toBeInTheDocument()
    expect(screen.getByText('joe@icloud.com')).toBeInTheDocument()

    await userEvent.click(screen.getByRole('button', { name: 'Copy new Android emails (1)' }))
    expect(writeText).toHaveBeenCalledWith('maria@gmail.com')
    expect(screen.getByRole('status')).toHaveTextContent('1 Android email copied')

    await userEvent.click(screen.getByRole('button', { name: 'iPhone' }))
    expect(screen.queryByText('maria@gmail.com')).toBeNull()
    expect(screen.getByText('joe@icloud.com')).toBeInTheDocument()
  })

  it('marks a tester invited and deletes one after confirming', async () => {
    signedIn()
    const calls = mockApi((_url, init) => {
      if (init.method === 'PATCH') return { status: 200, body: { ...testers[0], invitedAt: '2026-12-01T12:00:00Z' } }
      if (init.method === 'DELETE') return { status: 204 }
      return { status: 200, body: testers }
    })
    vi.spyOn(window, 'confirm').mockReturnValue(true)
    renderApp('/testers')

    await userEvent.click(await screen.findByLabelText('Invited maria@gmail.com'))
    const patch = calls.find((call) => call.init.method === 'PATCH')
    expect(patch?.url.pathname).toBe('/api/admin/testers/t1/invited')
    expect(JSON.parse(String(patch?.init.body))).toEqual({ invited: true })

    const row = screen.getByText('joe@icloud.com').closest('tr')
    expect(row).not.toBeNull()
    await userEvent.click(within(row!).getByRole('button', { name: 'Delete joe@icloud.com' }))
    expect(calls.some((call) => call.init.method === 'DELETE' && call.url.pathname === '/api/admin/testers/t2')).toBe(true)
  })
})
