const CACHE = 'meteoalert-app-v26';
const SHELL = ['./', 'index.html', 'style.css', 'app.js', 'rules.js', 'feeds.js', 'glyphs.js', 'forecast.js', 'budget.js', 'local.js', 'zones.json', 'manifest.webmanifest', 'ccaa.geojson', 'icon-192.png', 'icon-512.png', '../assets/jost.ttf',
  'https://cdnjs.cloudflare.com/ajax/libs/leaflet/1.9.4/leaflet.min.js', 'https://cdnjs.cloudflare.com/ajax/libs/leaflet/1.9.4/leaflet.min.css'];

self.addEventListener('install', (e) => {
  e.waitUntil(caches.open(CACHE).then((c) => Promise.all(SHELL.map((u) => c.add(u).catch(() => {})))).then(() => self.skipWaiting()));
});
self.addEventListener('activate', (e) => {
  e.waitUntil(caches.keys().then((ks) => Promise.all(ks.filter((k) => k !== CACHE).map((k) => caches.delete(k)))).then(() => self.clients.claim()));
});
self.addEventListener('fetch', (e) => {
  const req = e.request;
  if (req.method !== 'GET') return;
  const url = new URL(req.url);
  const shell = url.origin === location.origin || url.hostname === 'cdnjs.cloudflare.com';
  if (!shell || url.pathname.endsWith('/official.json')) return; // APIs y teselas: red directa (la app guarda las últimas alertas en localStorage)
  // Archivos propios: red primero (con revalidación, para no mezclar versiones tras una actualización) y caché si no hay conexión.
  if (url.origin === location.origin) {
    e.respondWith(caches.open(CACHE).then(async (c) => {
      try { const r = await fetch(req, { cache: 'no-cache' }); if (r.ok) c.put(req, r.clone()); return r; }
      catch { return (await c.match(req, { ignoreSearch: true })) || Response.error(); }
    }));
    return;
  }
  // Stale-while-revalidate
  e.respondWith(caches.open(CACHE).then(async (c) => {
    const hit = await c.match(req, { ignoreSearch: true });
    const net = fetch(req).then((r) => { if (r.ok) c.put(req, r.clone()); return r; }).catch(() => hit);
    return hit || net;
  }));
});
