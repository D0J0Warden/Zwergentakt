/* Hält die Web-App ohne Internet bereit. Jede Version liegt vollständig in einem eigenen Speicher, damit nie alte und neue Teile zusammenkommen. */
var V = 'VERSION', FILES = ['FILES'];
addEventListener('install', function(e) {
  e.waitUntil(caches.open(V).then(function(c) {
    return c.addAll(FILES.map(function(f) { return new Request(f, {cache: 'no-cache'}); }));
  }).then(function() { return skipWaiting(); }));
});
addEventListener('activate', function(e) {
  e.waitUntil(caches.keys().then(function(l) {
    return Promise.all(l.map(function(n) { return n === V ? null : caches.delete(n); }));
  }).then(function() { return clients.claim(); }));
});
addEventListener('fetch', function(e) {
  var r = e.request;
  if (r.method !== 'GET' || !r.url.startsWith(registration.scope)) return;
  e.respondWith(caches.open(V).then(function(c) {
    return c.match(r.mode === 'navigate' ? './' : r, {ignoreSearch: true}).then(function(hit) {
      return hit || fetch(r).then(function(x) {
        if (x.status === 200) e.waitUntil(c.put(r, x.clone()));
        return x;
      });
    });
  }));
});
