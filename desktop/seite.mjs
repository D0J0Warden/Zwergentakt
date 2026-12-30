// Zerlegt die fertige Browser-Datei wieder in einzelne Dateien und macht daraus die Web-App für GitHub Pages.
// So steht dort genau dieselbe Fassung wie im Release. Aufruf: node seite.mjs Zwergentakt-Browser-<Version>.html ziel
import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
const [from, to] = process.argv.slice(2), here = import.meta.dirname, html = fs.readFileSync(from, 'utf8');
const files = new Map(), need = (x, what) => { if (!x) throw new Error('Fehlt in der Browser-Datei: ' + what); return x; };

const scripts = [...html.matchAll(/<script>([\s\S]*?)<\/script>/g)].map(m => m[1]);
const embedded = JSON.parse(need(scripts[0]?.match(/^window\.embedded = ([\s\S]*);$/), 'embedded')[1].replaceAll('<\\/script', '</script').replaceAll('<\\!--', '<!--'));
need(scripts.length === 5 && scripts[4].includes('host.begin()'), 'die fünf Skripte');
for (const [name, data] of Object.entries(embedded)) files.set((/^ocr\/.*\.js$/.test(name) ? '' : 'assets/') + name, Buffer.from(data, 'base64'));
['icons', 'host', 'app'].forEach((n, i) => files.set(n + '.js', scripts[i + 1]));
files.set('app.css', need(html.match(/<style>([\s\S]*?)<\/style>/), 'app.css')[1]);
files.set('icon.svg', Buffer.from(need(html.match(/href="data:image\/svg\+xml;base64,([^"]+)"/), 'icon.svg')[1], 'base64'));
for (const f of ['manifest.json', 'symbol-180.png', 'symbol-192.png', 'symbol-512.png', 'symbol-rand-512.png']) files.set(f, fs.readFileSync(path.join(here, 'seite', f)));
files.set('index.html', `<!doctype html>
<html lang="de">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
<meta name="theme-color" content="#0D1932">
<meta name="description" content="Zwergentakt - die Familienapp. Die App von Klein bis Groß: Schlaf, Alltag und Familie im Blick. Kostenlos und ohne Konto.">
<meta name="apple-mobile-web-app-capable" content="yes">
<meta name="apple-mobile-web-app-title" content="Zwergentakt">
<meta name="apple-mobile-web-app-status-bar-style" content="black-translucent">
<meta name="referrer" content="no-referrer">
<title>Zwergentakt</title>
<link rel="icon" href="icon.svg">
<link rel="apple-touch-icon" href="symbol-180.png">
<link rel="manifest" href="manifest.json">
<link rel="stylesheet" href="app.css">
</head>
<body>
<div id="wait">Zwergentakt</div>
<script>window.assets = ${JSON.stringify(Object.keys(embedded).filter(n => !n.startsWith('ocr/')))};</script>
<script src="icons.js"></script>
<script src="host.js"></script>
<script src="app.js"></script>
<script>host.begin();</script>
</body>
</html>
`);

// Der Helfer hält immer eine vollständige Version bereit. Die Texterkennung für Fotos ist groß und kommt erst dazu, wenn sie jemand braucht.
const sum = crypto.createHash('sha256');
for (const [n, d] of [...files].sort((a, b) => a[0] < b[0] ? -1 : 1)) sum.update(n + '\0').update(d);
const list = [...files.keys()].filter(n => !n.includes('ocr/') && n !== 'index.html').concat('./');
files.set('worker.js', fs.readFileSync(path.join(here, 'web/worker.js'), 'utf8').replace("'VERSION'", JSON.stringify('app-' + sum.digest('hex').slice(0, 16))).replace("['FILES']", JSON.stringify(list)));
files.set('.nojekyll', '');
for (const [n, d] of files) {
  fs.mkdirSync(path.dirname(path.join(to, n)), {recursive: true});
  fs.writeFileSync(path.join(to, n), d);
}
console.log(files.size + ' Dateien');
