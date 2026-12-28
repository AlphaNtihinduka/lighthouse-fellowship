// Builds the web version of the app (PWA) into dist/, for https://lighthousenapolifellowship.com/app/.
// Same on Windows and Linux (CI): sets the variables, then runs `expo export`.
import { spawnSync } from 'node:child_process'

const result = spawnSync('npx', ['expo', 'export', '--platform', 'web', '--clear'], {
  stdio: 'inherit',
  shell: process.platform === 'win32',
  env: {
    ...process.env,
    WEB_BASE_URL: '/app',
    // Empty: the PWA calls the API on its own address (/api/…), so it works on any host
    // that serves both, with no cross-origin (CORS) setup.
    EXPO_PUBLIC_API_URL: '',
  },
})
process.exit(result.status ?? 1)
