import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import type { AdminUser } from '../api/types'
import { mockApi, renderApp, signedIn } from '../test/renderApp'

const superAdmin: AdminUser = {
  id: 'admin-1',
  email: 'admin@example.com',
  displayName: 'Pastor Joe',
  role: 'SUPER_ADMIN',
  mustChangePassword: false,
  createdAt: '2026-10-25T10:00:00Z',
}
const maria: AdminUser = {
  id: 'admin-2',
  email: 'maria@example.com',
  displayName: 'Maria',
  role: 'ADMIN',
  mustChangePassword: true,
  createdAt: '2026-12-01T10:00:00Z',
}

describe('AdminsPage', () => {
  it('lets the super admin add an admin and shows the temporary password once', async () => {
    signedIn({ role: 'SUPER_ADMIN' })
    const calls = mockApi((url, init) => {
      if (url.pathname === '/api/admin/admins' && init.method === 'POST') {
        return { status: 201, body: { admin: maria, temporaryPassword: 'Tmp7pass9word2xy' } }
      }
      return { status: 200, body: [superAdmin] }
    })
    renderApp('/admins')

    expect(await screen.findByText('Super admin')).toBeInTheDocument()
    await userEvent.type(screen.getByLabelText('Name'), 'Maria')
    await userEvent.type(screen.getByLabelText('Email'), 'maria@example.com')
    await userEvent.click(screen.getByRole('button', { name: 'Add admin' }))

    expect(await screen.findByText('Tmp7pass9word2xy')).toBeInTheDocument()
    const create = calls.find((call) => call.init.method === 'POST')
    expect(JSON.parse(String(create?.init.body))).toEqual({ email: 'maria@example.com', displayName: 'Maria' })
    // The super admin's own row has no reset or remove buttons.
    expect(screen.queryByRole('button', { name: 'Remove admin@example.com' })).toBeNull()
  })

  it('resets an admin password after confirming', async () => {
    signedIn({ role: 'SUPER_ADMIN' })
    const calls = mockApi((url) =>
      url.pathname.endsWith('/reset-password')
        ? { status: 200, body: { admin: maria, temporaryPassword: 'NewTmp4pass8word' } }
        : { status: 200, body: [superAdmin, maria] },
    )
    vi.spyOn(window, 'confirm').mockReturnValue(true)
    renderApp('/admins')

    await userEvent.click(await screen.findByRole('button', { name: 'Reset password of maria@example.com' }))

    expect(await screen.findByText('NewTmp4pass8word')).toBeInTheDocument()
    expect(calls.some((call) => call.url.pathname === '/api/admin/admins/admin-2/reset-password')).toBe(true)
  })

  it('is hidden from admins who are not the super admin', async () => {
    signedIn()
    mockApi(() => ({ status: 200, body: [] }))
    renderApp('/admins')

    expect(await screen.findByText('Only the super admin can manage admins.')).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Admins' })).toBeNull()
  })
})

describe('first sign-in with a temporary password', () => {
  it('asks for a new password before showing the dashboard', async () => {
    signedIn({ mustChangePassword: true, displayName: 'Maria' })
    mockApi((url) =>
      url.pathname === '/api/admin/account/password'
        ? {
            status: 200,
            body: {
              token: 'new-token',
              tokenType: 'Bearer',
              expiresAt: '2099-01-01T00:00:00Z',
              admin: { id: 'admin-2', email: 'maria@example.com', displayName: 'Maria', role: 'ADMIN', mustChangePassword: false },
            },
          }
        : { status: 200, body: [] },
    )
    renderApp('/notes')

    expect(await screen.findByRole('heading', { name: 'Welcome, Maria' })).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Sermon notes' })).toBeNull()

    await userEvent.type(screen.getByLabelText('Temporary password'), 'Tmp7pass9word2xy')
    await userEvent.type(screen.getByLabelText('New password'), 'marias-own-password')
    await userEvent.type(screen.getByLabelText('Repeat new password'), 'marias-own-password')
    await userEvent.click(screen.getByRole('button', { name: 'Change password' }))

    expect(await screen.findByRole('link', { name: 'Sermon notes' })).toBeInTheDocument()
  })
})
