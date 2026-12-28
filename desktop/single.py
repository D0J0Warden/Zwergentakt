"""Packt die ganze Browser-App in eine einzige HTML-Datei, die ein Doppelklick öffnet."""
import base64, json, pathlib, re, sys
W = pathlib.Path(sys.argv[1])
b64 = lambda p: base64.b64encode(p.read_bytes()).decode()
files = {str(p.relative_to(W / 'assets')): b64(p) for p in sorted((W / 'assets').rglob('*')) if p.is_file() and p.suffix != '.ttf'}
files.update({'ocr/' + p.name: b64(p) for p in (W / 'ocr').glob('*.js')})
css = re.sub(r'url\((assets/fonts/[^)]+)\)', lambda m: 'url(data:font/ttf;base64,' + b64(W / m[1]) + ')', (W / 'app.css').read_text())
script = lambda t: '<script>' + t.replace('</script', '<\\/script').replace('<!--', '<\\!--') + '</script>'
h = (W / 'index.html').read_text()
h = h.replace('href="icon.svg"', 'href="data:image/svg+xml;base64,' + b64(W / 'icon.svg') + '"').replace('<link rel="manifest" href="manifest.json">\n', '')
h = h.replace('<link rel="stylesheet" href="app.css">', '<style>' + css + '</style>')
h = h.replace('<script src="icons.js"></script>', script('window.embedded = ' + json.dumps(files) + ';') + '\n<script src="icons.js"></script>')
for n in ('icons', 'host', 'app'):
    h = h.replace(f'<script src="{n}.js"></script>', script((W / (n + '.js')).read_text()))
pathlib.Path(sys.argv[2]).write_text(h)
