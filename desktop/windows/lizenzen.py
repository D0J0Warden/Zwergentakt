"""Schreibt Lizenzen.txt: alle Rust-Bausteine des Windows-Programms mit ihren Lizenztexten. Aufruf nach cargo fetch."""
import json, pathlib, subprocess
T = 'x86_64-pc-windows-msvc'
tree = subprocess.run(['cargo', 'tree', '--target', T, '-e', 'normal', '--prefix', 'none', '-f', '{p}'], capture_output=True, text=True, check=True).stdout
used = {tuple(l.split()[:2]) for l in tree.splitlines() if l.strip()}
meta = json.loads(subprocess.run(['cargo', 'metadata', '--format-version', '1', '--filter-platform', T], capture_output=True, text=True, check=True).stdout)
out, texts = [], {}
for p in sorted(meta['packages'], key=lambda p: p['name']):
    if p['name'] == 'zwergentakt' or (p['name'], 'v' + p['version']) not in used:
        continue
    out.append(f"{p['name']} {p['version']}: {p['license'] or 'siehe Quelle'}, {p['repository'] or 'https://crates.io/crates/' + p['name']}")
    for f in sorted(pathlib.Path(p['manifest_path']).parent.iterdir()):
        if f.is_file() and f.name.lower().startswith(('license', 'licence', 'copying', 'notice', 'copyright', 'unlicense')):
            texts.setdefault(f.read_text(errors='replace').strip(), []).append(p['name'])
s = 'Bausteine des Windows-Programms\n\nDas Programm selbst steht unter der Zwergentakt-Lizenz. Der unveränderte Quellcode der Bausteine unter MPL-2.0 steht unter den genannten Adressen und auf https://crates.io.\n\n'
s += '\n'.join(out) + '\n'
for t, names in texts.items():
    s += '\n' + '=' * 70 + '\n' + ', '.join(names) + '\n' + '=' * 70 + '\n\n' + t + '\n'
pathlib.Path('Lizenzen.txt').write_text(s)
print(len(out), 'Bausteine')
