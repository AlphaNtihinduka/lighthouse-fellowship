// Builds the web version of the app (PWA) into dist/, for https://lighthousenapolifellowship.com/app/.
// Same on Windows and Linux (CI): sets the variables, then runs `expo export`.
import { spawnSync } from 'node:child_process'
import { readdirSync, statSync, writeFileSync } from 'node:fs'
import path from 'node:path'

// One command string (fixed, no user input): Windows needs a shell to find npx.
const result = spawnSync('npx expo export --platform web --clear', {
  stdio: 'inherit',
  shell: true,
  env: {
    ...process.env,
    WEB_BASE_URL: '/app',
    // Empty: the PWA calls the API on its own address (/api/…), so it works on any host
    // that serves both, with no cross-origin (CORS) setup.
    EXPO_PUBLIC_API_URL: '',
  },
})
if (result.status !== 0) process.exit(result.status ?? 1)

// Every script, font and image of the app, for the service worker to save on install, so
// screens never opened online (a note, the archive) still open offline (public/sw.js).
function listFiles(dir) {
  return readdirSync(dir).flatMap((name) => {
    const full = path.join(dir, name)
    return statSync(full).isDirectory() ? listFiles(full) : [full]
  })
}
const files = ['_expo', 'assets', 'icons']
  .flatMap((folder) => listFiles(path.join('dist', folder)))
  .map((file) => '/app/' + path.relative('dist', file).split(path.sep).join('/'))
writeFileSync(path.join('dist', 'precache.json'), JSON.stringify(files, null, 2))
console.log(`precache.json: ${files.length} files`)
