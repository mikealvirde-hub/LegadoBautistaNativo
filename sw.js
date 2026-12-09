const CACHE_NAME = 'legado-bautista-v5';
const IMG_CACHE = 'legado-bautista-img-v1';
const ASSETS = [
  './', './index.html', './manifest.json',
  './devocionales.js', './articulos.js', './datos_offline.js', './articulos_original.json',
  './biblia_rvr1960.json', './himnos.json',
  './historia.json', './principios.json', './unfbmm_seed.json', './unfbmm_logo.png',
  './00_Himnario_Bautista.pdf', './Historia_Bautistas_en_Mexico.pdf',
  './icon.svg', './icon-192.png', './icon-512.png'
];

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME).then((cache) => cache.addAll(ASSETS)).then(() => self.skipWaiting())
  );
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys().then((keys) =>
      Promise.all(keys
        .filter((k) => k.startsWith('legado-bautista-v') && k !== CACHE_NAME)
        .map((k) => caches.delete(k)))
    ).then(() => self.clients.claim())
  );
});

self.addEventListener('fetch', (event) => {
  const req = event.request;
  if (req.method !== 'GET') return;
  const url = new URL(req.url);
  // Sincronización con unfbmm.org: siempre a la red (sin caché)
  if (url.hostname === 'unfbmm.org' && url.pathname.startsWith('/wp-json')) return;
  event.respondWith(
    caches.match(req, { ignoreSearch: true }).then((cached) => {
      if (cached) return cached;
      return fetch(req).then((resp) => {
        if (resp && resp.status === 200 && resp.type === 'basic') {
          const clone = resp.clone();
          caches.open(CACHE_NAME).then((cache) => cache.put(req, clone));
        }
        return resp;
      }).catch(() => (req.mode === 'navigate' ? caches.match('./index.html') : Response.error()));
    })
  );
});
