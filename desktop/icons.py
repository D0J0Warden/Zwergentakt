"""Wandelt die Symbole aus res/drawable in icons.js um."""
import json, pathlib, re, sys
import xml.etree.ElementTree as X

A = '{http://schemas.android.com/apk/res/android}'
res = pathlib.Path(sys.argv[1])
colors = {}
for f in (res / 'values').glob('*.xml'):
    for c in X.parse(f).getroot().iter('color'):
        colors[c.get('name')] = c.text


def color(v):
    """Android schreibt die Deckkraft vorn: #AARRGGBB."""
    if not v:
        return None, 1
    if v.startswith('@'):
        v = colors[v.split('/')[1]]
    return ('#' + v[-6:], int(v[1:3], 16) / 255) if len(v) == 9 else (v, 1)


def read(f):
    r = X.parse(f).getroot()
    if r.tag != 'vector':
        return None
    g = r.find('group')
    x, y = (-float(g.get(A + 'translateX', 0)), -float(g.get(A + 'translateY', 0))) if g is not None else (0, 0)
    paths = []
    for p in r.iter('path'):
        fill, fa = color(p.get(A + 'fillColor'))
        line, la = color(p.get(A + 'strokeColor'))
        paths.append({'d': p.get(A + 'pathData'), 'f': fill, 's': line, 'w': float(p.get(A + 'strokeWidth', 0)), 'c': p.get(A + 'strokeLineCap', 'butt'),
                      'a': round(fa * la * float(p.get(A + 'fillAlpha', 1)), 3), 'r': p.get(A + 'fillType', 'nonZero').lower()})
    return {'x': x, 'y': y, 'w': float(r.get(A + 'viewportWidth')), 'h': float(r.get(A + 'viewportHeight')), 'paths': paths}


def svg(i, ground=''):
    body = ''.join('<path d="%s" fill="%s" fill-rule="%s"%s%s/>' % (p['d'], p['f'] or 'none', p['r'],
                   ' stroke="%s" stroke-width="%s" stroke-linecap="%s" stroke-linejoin="round"' % (p['s'], p['w'], p['c']) if p['s'] else '',
                   ' opacity="%s"' % p['a'] if p['a'] < 1 else '') for p in i['paths'])
    return '<svg xmlns="http://www.w3.org/2000/svg" viewBox="%g %g %g %g">%s%s</svg>' % (i['x'], i['y'], i['w'], i['h'], ground, body)


icons = {f.stem: i for f in sorted((res / 'drawable').glob('*.xml')) if (i := read(f))}
# Das App-Symbol: Vordergrund auf der Hintergrundfarbe, wie das Handy es zeigt.
fg = icons['ic_launcher_fg']
ground = {'d': 'M0,0H108V108H0z', 'f': colors['icon_bg'], 's': None, 'w': 0, 'c': 'butt', 'a': 1, 'r': 'nonzero'}
icons['ic_launcher'] = {'x': 18, 'y': 18, 'w': 72, 'h': 72, 'paths': [ground] + fg['paths']}
for i in icons.values():
    i['svg'] = svg(i)
out = pathlib.Path(sys.argv[2])
(out / 'icons.js').write_text('var icons = ' + json.dumps(icons, separators=(',', ':')) + ';\n')
(out / 'icon.svg').write_text(icons['ic_launcher']['svg'].replace('<svg ', '<svg width="512" height="512" ', 1))
