// Service worker for the web version of the app (PWA) at /app/.
//
// * The page itself (index.html) is fetched fresh when online, so a new deploy shows up on
//   the next visit; offline, the last saved copy opens.
// * Script bundles and icons have content hashes in their names, so they are kept once
//   downloaded.
// * Published notes and cover pictures are saved as they are read, so notes opened once
//   still open offline (the app also keeps its own copy, like on a phone).
// * Nothing else is touched: other requests go to the network as usual.
const VERSION = 'lighthouse-app-v2'
const SHELL = ['/app/', '/app/manifest.json']

// Every script, font and image of this build, listed by the build in precache.json (the
// names have content hashes). Saved up front: on the very first visit the browser fetches
// them before this worker is in charge, and screens not opened yet load their own scripts
// later, so without this they would be missing offline.
async function saveAppFiles(cache) {
  const list = await fetch('/app/precache.json', { cache: 'no-cache' })
  if (!list.ok) return
  const files = await list.json()
  const missing = []
  for (const file of files) {
    if (!(await cache.match(file))) missing.push(file)
  }
  await cache.addAll(missing)
}

self.addEventListener('install', (event) => {
  event.waitUntil(
    (async () => {
      const cache = await caches.open(VERSION)
      await cache.addAll(SHELL)
      await saveAppFiles(cache)
      await self.skipWaiting()
    })(),
  )
})

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches
      .keys()
      .then((keys) => Promise.all(keys.filter((key) => key !== VERSION).map((key) => caches.delete(key))))
      .then(() => self.clients.claim()),
  )
})

async function networkFirst(request, fallbackUrl) {
  const cache = await caches.open(VERSION)
  try {
    const response = await fetch(request)
    if (response.ok) {
      cache.put(fallbackUrl ?? request, response.clone())
      // A new deploy brings new script files: save them now, while online.
      if (fallbackUrl) saveAppFiles(cache).catch(() => {})
      return response
    }
    // A deep link such as /app/note/<id> is not a file on the server: open the app shell,
    // which then shows the right screen.
    if (fallbackUrl && response.status === 404) {
      return (await cache.match(fallbackUrl)) ?? response
    }
    return response
  } catch (error) {
    const cached = await cache.match(fallbackUrl ?? request)
    if (cached) return cached
    throw error
  }
}

async function cacheFirst(request) {
  const cache = await caches.open(VERSION)
  const cached = await cache.match(request)
  if (cached) return cached
  const response = await fetch(request)
  if (response.ok) cache.put(request, response.clone())
  return response
}

self.addEventListener('fetch', (event) => {
  const { request } = event
  if (request.method !== 'GET') return
  const url = new URL(request.url)
  if (url.origin !== self.location.origin) return

  if (request.mode === 'navigate' && url.pathname.startsWith('/app')) {
    event.respondWith(networkFirst(request, '/app/'))
  } else if (url.pathname.startsWith('/app/_expo/') || url.pathname.startsWith('/app/assets/') || url.pathname.startsWith('/app/icons/')) {
    event.respondWith(cacheFirst(request))
  } else if (/^\/api\/notes\/[^/]+\/cover$/.test(url.pathname)) {
    event.respondWith(cacheFirst(request))
  } else if (url.pathname.startsWith('/api/notes')) {
    event.respondWith(networkFirst(request))
  }
})
