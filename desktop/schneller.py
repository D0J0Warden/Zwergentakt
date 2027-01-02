"""Ersetzt in app.js, wie TeaVM Texte zusammensetzt: Das braucht im Browser sonst ein Mehrfaches der Zeit."""
import pathlib, sys
f = pathlib.Path(sys.argv[1]); s = f.read_text()
i = s.index('$rt_charArrayToString = (array, offset, count) => {'); j = s.index('$rt_fullArrayToString', i)
new = """$rt_decoder = new TextDecoder('utf-16le', {ignoreBOM: true}),
    $rt_charArrayToString = (a, i, count) => {
        let e = i + count, r = "";
        if (count >= 40) {
            r = $rt_decoder.decode(a.subarray(i, e));
            // Ein halbes Zeichenpaar ersetzt der Browser, dann doch Stück für Stück.
            if (r.indexOf("\\uFFFD") < 0) return r;
            r = "";
        }
        for (; i + 8 <= e; i += 8) r += String.fromCharCode(a[i], a[i + 1], a[i + 2], a[i + 3], a[i + 4], a[i + 5], a[i + 6], a[i + 7]);
        for (; i < e; i++) r += String.fromCharCode(a[i]);
        return r;
    },
    """
assert 'subarray' in s[i:j] and j - i < 600
s = s[:i] + new + s[j:]
# Wartet ein Thread, hält TeaVM ihn noch für den laufenden. Ein Tipp in dieser Zeit würde dann auch warten wollen und bräche ab, deshalb Stage.inside.
k = '$rt_requireNativeThread = () => {'
assert s.count(k) == 1
f.write_text(s.replace(k, '$rt_zwInside = globalThis.zwInside = () => $rt_nativeThread() !== null,\n    ' + k))
