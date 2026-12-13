// Service Worker for Offline Gym Support — Network-First Auto-Updating V6.3
const CACHE_NAME = 'suraj-routine-cache-v18';
const ASSETS_TO_CACHE = [
  './',
  './index.html',
  './styles.css',
  './body_paths.js',
  './routineData.js',
  './app.js',
  './manifest.json',
  './timer-chime.wav',
  './countdown-warning.mp3'
];

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME)
      .then((cache) => Promise.all(ASSETS_TO_CACHE.map((url) => cache.add(new Request(url, { cache: 'no-store' })))))
      .then(() => self.skipWaiting())
  );
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys()
      .then((keys) => Promise.all(keys.filter((k) => k !== CACHE_NAME).map((k) => caches.delete(k))))
      .then(() => self.clients.claim())
  );
});

self.addEventListener('fetch', (event) => {
  if (event.request.method !== 'GET') return;
  const url = new URL(event.request.url);
  // Never intercept APK downloads or cross-origin requests (Google Fonts, GitHub API)
  if (url.origin !== self.location.origin || url.pathname.endsWith('.apk')) return;

  // Network-First with cache update & instant offline fallback for gym basements
  event.respondWith((async () => {
    const cache = await caches.open(CACHE_NAME);
    const controller = new AbortController();
    const timeoutId = setTimeout(() => controller.abort(), 3500);
    try {
      const networkResp = await fetch(event.request, {
        cache: 'no-store',
        signal: controller.signal
      });
      clearTimeout(timeoutId);
      if (networkResp && networkResp.status === 200) {
        cache.put(event.request, networkResp.clone()).catch(() => {});
      }
      return networkResp;
    } catch (err) {
      clearTimeout(timeoutId);
      const cached = await cache.match(event.request, { ignoreSearch: true });
      if (cached) return cached;
      if (event.request.mode === 'navigate') {
        const fallbackHtml = await cache.match('./index.html');
        if (fallbackHtml) return fallbackHtml;
      }
      throw err;
    }
  })());
});
