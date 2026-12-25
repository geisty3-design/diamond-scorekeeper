const CACHE_NAME = 'diamond-scorekeeper-v16-1';
const API_CACHE_NAME = 'diamond-scorekeeper-api-v1';

const ASSETS = [
  './',
  './index.html',
  './manifest.webmanifest',
  './icons/icon.svg',
  './css/styles.css',
  './css/print.css',
  './js/app.js',
  './js/icons.js',
  './js/constants.js',
  './js/proDirectory.js',
  './js/db.js',
  './js/engine.js',
  './js/stats.js',
  './js/ui/home.js',
  './js/ui/teams.js',
  './js/ui/newGame.js',
  './js/ui/liveGame.js',
  './js/ui/scorebook.js'
];

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME).then((cache) => cache.addAll(ASSETS)).then(() => self.skipWaiting())
  );
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys().then((keys) =>
      Promise.all(
        keys
          .filter((k) => k !== CACHE_NAME && k !== API_CACHE_NAME)
          .map((k) => caches.delete(k))
      )
    ).then(() => self.clients.claim())
  );
});

self.addEventListener('fetch', (event) => {
  if (event.request.method !== 'GET') return;

  const reqUrl = new URL(event.request.url);

  // External MLB Stats API calls: Network-First with Offline Cache fallback
  if (reqUrl.origin !== self.location.origin) {
    event.respondWith(
      fetch(event.request)
        .then((res) => {
          if (res && res.status === 200) {
            const clone = res.clone();
            caches.open(API_CACHE_NAME).then((cache) => cache.put(event.request, clone));
          }
          return res;
        })
        .catch(() => caches.match(event.request))
    );
    return;
  }

  // Same-origin PWA assets: Network-First with Offline Cache fallback (always fresh online, 100% available offline)
  event.respondWith(
    fetch(event.request)
      .then((res) => {
        if (res && res.status === 200) {
          const clone = res.clone();
          caches.open(CACHE_NAME).then((cache) => cache.put(event.request, clone));
        }
        return res;
      })
      .catch(() => caches.match(event.request))
  );
});
