// Prüft das installierte Programm auf dem Windows-Rechner von GitHub: startet es, trägt Beispieldaten ein, speichert und liest eine Datei.
import {chromium} from 'playwright-core';
import {spawn, execFileSync} from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';

const exe = process.argv[2], out = process.argv[3];
fs.mkdirSync(out, {recursive: true});
const wait = ms => new Promise(r => setTimeout(r, ms));
const check = (ok, what) => { console.log(ok ? 'ok  ' : 'FEHLER', what); if (!ok) process.exitCode = 1; };
let app;

async function start() {
  app = spawn(exe);
  app.on('exit', code => console.log('Programm beendet, Code', code));
  for (let i = 0; i < 60; i++) {
    await wait(1000);
    try {
      const b = await chromium.connectOverCDP('http://127.0.0.1:9222'), p = b.contexts()[0]?.pages()[0];
      if (!p) continue;
      p.on('pageerror', e => check(false, 'Seite meldet: ' + e.message));
      await p.locator('.tap').first().waitFor({timeout: 30000});
      return p;
    } catch (e) {
      if (i < 59) continue;
      screen('0-fehler.png');
      throw e;
    }
  }
}
async function stop() {
  app.removeAllListeners('exit');
  app.kill();
  await wait(4000);
}
function screen(name) {
  execFileSync('powershell', ['-NoProfile', '-Command', `Add-Type -AssemblyName System.Windows.Forms,System.Drawing; $b=[System.Windows.Forms.Screen]::PrimaryScreen.Bounds; $i=New-Object System.Drawing.Bitmap $b.Width,$b.Height; $g=[System.Drawing.Graphics]::FromImage($i); $g.CopyFromScreen(0,0,0,0,$i.Size); $i.Save('${path.join(out, name)}')`]);
}
function keys(k) {
  execFileSync('powershell', ['-NoProfile', '-Command', `Add-Type -AssemblyName System.Windows.Forms; [System.Windows.Forms.SendKeys]::SendWait('${k}')`]);
}

let p = await start();
check((await p.locator('body').innerText()).length > 50, 'Startseite erscheint');
screen('1-start.png');
const seed = JSON.parse(fs.readFileSync(new URL('./pruefung-daten.json', import.meta.url)));
await p.evaluate(s => new Promise(done => {
  const r = indexedDB.open('zwergentakt', 1);
  r.onsuccess = () => {
    const t = r.result.transaction('prefs', 'readwrite');
    for (const k in s) t.objectStore('prefs').put(s[k], k);
    t.oncomplete = () => { r.result.close(); done(); };
  };
}), seed);
await stop();

p = await start();
check(/Mia/.test(await p.locator('body').innerText()), 'Einträge sind nach einem Neustart da');
await wait(1500);
screen('2-heute.png');

// Nach dem Start liegt „Neu in Zwergentakt“ davor.
for (let i = 0; i < 5 && await p.locator('.veil').count(); i++) {
  await p.keyboard.press('Escape');
  await wait(600);
}
const size = () => p.evaluate(() => [innerWidth, innerHeight, screen.width, screen.height]);
const small = await size();
await p.locator('.wide:visible').click();
await wait(2500);
const big = await size();
screen('2-vollbild.png');
check(big[0] === big[2] && big[1] === big[3] && big[1] > small[1], 'Vollbild füllt den Bildschirm: ' + small + ' wird ' + big);
check(/beenden/.test(await p.locator('.wide').getAttribute('aria-label')), 'Knopf heißt jetzt „Vollbild beenden“');
await p.keyboard.press('Escape');
await wait(2500);
check((await size())[1] === small[1], 'Escape beendet das Vollbild');

const file = path.join(process.env.USERPROFILE, 'Documents', 'zwergentakt-probe.json');
fs.rmSync(file, {force: true});
await p.evaluate(() => { window.probe = new Promise(done => host.create('zwergentakt-probe.json', 'application/json', done)); });
await wait(4000);
screen('3-dialog.png');
keys(file.replace(/[+^%~(){}[\]]/g, '{$&}') + '{ENTER}');
const uri = await Promise.race([p.evaluate(() => window.probe), wait(20000).then(() => null)]);
check(!!uri, 'Speicherdialog liefert eine Datei');
if (uri) {
  await p.evaluate(u => host.write(u, new Int8Array([72, 97, 108, 108, 111])), uri);
  check(fs.readFileSync(file, 'utf8') === 'Hallo', 'Datei ist geschrieben');
  const other = await p.evaluate(() => window.__TAURI__.core.invoke('read', {path: 'C:\\Windows\\win.ini'}).then(() => 'gelesen', e => String(e)));
  check(other === 'nicht gewählt', 'fremde Dateien bleiben gesperrt');
  await stop();
  p = await start();
  const back = await p.evaluate(async u => new TextDecoder().decode(new Uint8Array(await host.read(u))), uri);
  check(back === 'Hallo', 'Datei ist nach einem Neustart ohne Nachfrage lesbar');
}
// Updates: lädt das MSI des neuesten Releases wirklich, nimmt aber keine falsche Prüfsumme und nichts Älteres an.
const update = await p.evaluate(async () => {
  const r = await (await fetch('https://api.github.com/repos/D0J0Warden/Zwergentakt/releases/latest')).json(), msi = r.assets?.find(x => x.name.endsWith('.msi'));
  if (!msi) return null;
  const call = (name, version, sum) => window.__TAURI__.core.invoke(name, {version, sum}).then(() => 'ok', e => String(e));
  const version = r.tag_name.slice(1), sum = msi.digest.slice(7);
  return [await call('load_update', version, '0'.repeat(64)), await call('load_update', version, sum), await call('install_update', '1.0', sum), await call('load_update', '../5', sum)];
});
if (!update) console.log('GitHub antwortet nicht, Updates nicht geprüft');
else check(update.join('|') === 'Prüfsumme stimmt nicht|ok|nicht neuer|unbekannte Version', 'Updates laden und prüfen: ' + update.join('|'));
const read = await p.evaluate(async () => (await host.ocr(null, new Int8Array(200 * 60).fill(-1), 200, 60, 11)).length);
check(read >= 0, 'Texterkennung startet');
await stop();
