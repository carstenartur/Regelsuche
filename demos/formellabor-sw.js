'use strict';
// The worker is registered only for the public single-page document. Even a
// controlled tab may request unrelated resources, so match complete URLs.
const page = 'Regelsuche-Formellabor.html';
const resolve = file => new URL(file, self.location.href).href;
const shell = new Map([
  [resolve(page), 'text/html'],
  [resolve('formellabor-app.webmanifest'), 'application/manifest+json'],
  [resolve('formellabor-icon.svg'), 'image/svg+xml'],
  ...[180,192,512].map(size => [resolve('formellabor-icon-'+size+'.png'), 'image/png'])
]);
const cacheName = 'regelsuche-formellabor-v1-' + resolve(page);

async function fresh(url) {
  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), 5000);
  try {
    const response = await fetch(url, {
      mode:'same-origin', credentials:'omit', referrerPolicy:'no-referrer',
      cache:'no-cache', redirect:'error', signal:controller.signal
    });
    const mime = (response.headers.get('content-type') || '').split(';')[0].trim();
    const manifest = shell.get(url) === 'application/manifest+json';
    if (response.status !== 200 || response.url !== url ||
        (mime !== shell.get(url) && !(manifest && mime === 'application/json')) ||
        /no-store|private/i.test(response.headers.get('cache-control') || '')) {
      throw new Error('Not a public Formellabor asset');
    }
    if (url === resolve(page)) {
      const html = await response.clone().text();
      if (!html.includes('data-engine="offline"') || !html.includes("connect-src 'none'") ||
          !html.includes('formellabor-sw.js')) throw new Error('Not the offline document');
    }
    return response;
  } finally {
    clearTimeout(timeout);
  }
}

// All app code is inline in one atomic HTML response. Keep the existing worker
// until open tabs close, without reloading a tab that may contain unsaved work.
self.addEventListener('install', event => {
  event.waitUntil((async () => {
    if (self.registration.scope !== resolve(page)) throw new Error('Unexpected scope');
    const assets = await Promise.all([...shell.keys()].map(async url => [url,await fresh(url)]));
    const cache = await caches.open(cacheName);
    await Promise.all(assets.map(([url,response]) => cache.put(url,response)));
  })());
});

// Revalidate on navigation even when the worker bytes haven't changed.
// Quota errors must not block a working online document.
async function load(url) {
  let response;
  try {
    response = await fresh(url);
  } catch (error) {
    const cached = await (await caches.open(cacheName)).match(url);
    if (cached) return cached;
    throw error;
  }
  try {
    await (await caches.open(cacheName)).put(url,response.clone());
  } catch {
    // The old offline copy may still be available.
  }
  return response;
}

self.addEventListener('fetch', event => {
  const req = event.request;
  if (req.method === 'GET' && shell.has(req.url) && !req.headers.has('range')) {
    event.respondWith(load(req.url));
  }
});
