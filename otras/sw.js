// Service worker de las direcciones nuevas (web.app): con red, siempre lo último; sin red, la copia.
const CACHE = 'amable-v1';
self.addEventListener('install', () => self.skipWaiting());
self.addEventListener('activate', e => e.waitUntil(self.clients.claim()));
self.addEventListener('fetch', e => {
  const req = e.request;
  if (req.method !== 'GET' || new URL(req.url).origin !== location.origin) return;
  e.respondWith(fetch(req).then(res => { const c = res.clone(); caches.open(CACHE).then(k => k.put(req, c)).catch(() => {}); return res; })
    .catch(() => caches.match(req).then(r => r || caches.match('./'))));
});
