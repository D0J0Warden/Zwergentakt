/* Hält die App für unterwegs ohne Internet bereit. Zuerst immer das Netz, damit neue Versionen sofort da sind. */
addEventListener('install', function() { skipWaiting(); });
addEventListener('activate', function(e) { e.waitUntil(clients.claim()); });
addEventListener('fetch', function(e) {
  if (e.request.method !== 'GET' || !e.request.url.startsWith(registration.scope)) return;
  e.respondWith(fetch(e.request).then(function(r) {
    if (!r.ok) return r;
    var copy = r.clone();
    e.waitUntil(caches.open('app').then(function(c) { return c.put(e.request, copy); }));
    return r;
  }, function() { return caches.match(e.request).then(function(r) { return r || Response.error(); }); }));
});
