// Setzt windows.js vor die Brücke der Browser-Fassung.
import fs from 'node:fs';
import path from 'node:path';
const [from, to] = process.argv.slice(2), html = fs.readFileSync(from, 'utf8'), at = html.indexOf('<script>');
if (at < 0) throw new Error('Kein Skript in ' + from);
fs.mkdirSync(path.dirname(to), {recursive: true});
fs.writeFileSync(to, html.slice(0, at) + '<script>' + fs.readFileSync(new URL('./windows.js', import.meta.url), 'utf8') + '</script>\n' + html.slice(at));
