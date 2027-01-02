/* Brücke zwischen der App und dem Browser: Speicher, Dateien, Kamera, Mikrofon. */
'use strict';
var host = (function() {
  var kept = new Map(), files = new Map(), handles = new Map(), ready = new Map(), parts = new Map(), notes = new Map();
  var base, next = 1, h = {back: function() {}, limits: function() {}, window: function() {}, microphone: false, words: {}};
  var real = h.real = 'showOpenFilePicker' in window;

  // ---------------------------------------------------------------- Speicher

  function store(name, mode) {
    return base.transaction(name, mode).objectStore(name);
  }

  function all(name) {
    return new Promise(function(done, fail) {
      var m = new Map(), r = store(name, 'readonly').openCursor();
      r.onerror = function() { fail(r.error); };
      r.onsuccess = function() {
        var c = r.result;
        if (!c) return done(m);
        m.set(c.key, c.value);
        c.continue();
      };
    });
  }

  function put(name, key, value) {
    var s = store(name, 'readwrite');
    if (value === null) s.delete(key);
    else s.put(value, key);
    s.transaction.onabort = function() { console.error('Speichern fehlgeschlagen', name, s.transaction.error); h.full && h.full(); };
  }

  h.load = function(path) { var f = files.get(path); return f ? f.data : null; };
  h.save = function(path, data) {
    if (data === null) files.delete(path);
    else files.set(path, {time: Date.now(), data: data});
    if (!path.startsWith('/cache/')) put('files', path, data === null ? null : files.get(path));
  };
  h.paths = function() { return Array.from(files, function(e) { return Math.round(e[1].time) + '\t' + e[0]; }).join('\n'); };
  h.kept = function(name) { return kept.get(name); };
  h.keep = function(name, value) {
    if (value === null) kept.delete(name);
    else kept.set(name, value);
    put('prefs', name, value);
  };

  /** k mal der Punkt (x, y) auf P-256, in Jacobi-Koordinaten nach SEC 1. Rechnet bei jedem Bit dieselben Schritte. */
  h.curve = function(k, x, y) {
    var B = BigInt, P = B('0xffffffff00000001000000000000000000000000ffffffffffffffffffffffff'), two = B(2), three = B(3), four = B(4), eight = B(8), nil = B(0), one = B(1), sum = null;
    function mod(a) { a %= P; return a < nil ? a + P : a; }
    function twice(p) {
      var zz = mod(p[2] * p[2]), yy = mod(p[1] * p[1]), s = mod(four * p[0] * yy), m = mod(three * (p[0] - zz) * (p[0] + zz)), a = mod(m * m - two * s);
      return [a, mod(m * (s - a) - eight * yy * yy), mod(two * p[1] * p[2])];
    }
    function plus(p, q) {
      var zz = mod(p[2] * p[2]), e = mod(q[0] * zz - p[0]), r = mod(mod(q[1] * zz) * p[2] - p[1]), ee = mod(e * e), eee = mod(ee * e), v = mod(p[0] * ee), a = mod(r * r - eee - two * v);
      return [a, mod(r * (v - a) - p[1] * eee), mod(p[2] * e)];
    }
    // Der Kehrwert nach Fermat, a hoch P - 2.
    function inverse(a) {
      for (var r = one, e = P - two; e > nil; e >>= one, a = mod(a * a)) if (e & one) r = mod(r * a);
      return r;
    }
    k = B('0x' + k);
    var q = [B('0x' + x), B('0x' + y), one];
    for (var i = 255; i >= 0; i--) {
      if (sum) sum = twice(sum);
      var more = sum ? plus(sum, q) : q;
      if (k >> B(i) & one) sum = more;
    }
    var z = inverse(sum[2]), zz = mod(z * z);
    return mod(sum[0] * zz).toString(16) + ',' + mod(mod(sum[1] * zz) * z).toString(16);
  };

  /** Texte und Lizenzen der Web-App, vor dem Start geladen: Ein wartender Abruf geht nicht in jedem Browser über worker.js und fehlte sonst ohne Internet. */
  var loaded = new Map();
  function load() {
    return Promise.all((window.assets || []).map(function(n) {
      return fetch('assets/' + n).then(function(r) { return r.ok ? r.arrayBuffer() : null; }).then(function(b) { if (b) loaded.set(n, new Int8Array(b)); }, function() {});
    }));
  }

  h.asset = function(path) {
    var text;
    if (loaded.has(path)) return loaded.get(path);
    if (window.embedded) {
      if (!(path in embedded)) return null;
      text = atob(embedded[path]);
    } else {
      var x = new XMLHttpRequest();
      x.open('GET', 'assets/' + path, false);
      x.overrideMimeType('text/plain; charset=x-user-defined');
      try { x.send(); } catch (e) { return null; }
      if (x.status !== 200 && x.status !== 0) return null;
      text = x.responseText;
    }
    var a = new Int8Array(text.length);
    for (var i = 0; i < a.length; i++) a[i] = text.charCodeAt(i);
    return a;
  };

  // ---------------------------------------------------------------- Dateien des Computers

  function add(kind, name, value) {
    var uri = 'content://' + kind + '/' + Date.now().toString(36) + next++ + '/' + encodeURIComponent(name);
    if (kind === 'kept') {
      handles.set(uri, value);
      put('handles', uri, value);
    } else if (value) handles.set(uri, value);
    return uri;
  }

  async function take(file, handle) {
    var uri = add(handle ? 'kept' : 'pick', file.name, handle);
    ready.set(uri, new Int8Array(await file.arrayBuffer()));
    return uri;
  }

  function input(type, many, camera, done) {
    var i = document.createElement('input');
    i.type = 'file';
    i.multiple = many;
    if (type !== '*/*') i.accept = type;
    if (camera) i.capture = 'environment';
    i.className = 'gone';
    document.body.append(i);
    i.oncancel = function() { i.remove(); done(''); };
    i.onchange = async function() {
      var out = [];
      for (var f of i.files) out.push(await take(f));
      i.remove();
      done(out.join('\n'));
    };
    i.click();
  }

  h.pick = function(type, many, keep, done) {
    if (type === 'camera') return input('image/*', false, true, done);
    if (!keep || !real) return input(type.split(',').some(function(t) { return t === '*/*' || t === 'null'; }) ? '*/*' : type, many, false, done);
    showOpenFilePicker({multiple: many}).then(async function(l) {
      var out = [];
      for (var x of l) out.push(await take(await x.getFile(), x));
      done(out.join('\n'));
    }).catch(function() { done(''); });
  };
  h.create = function(name, type, done) {
    if (!real) return done(add('once', name, {once: name, type: type}));
    showSaveFilePicker({suggestedName: name}).then(function(x) { done(add('kept', x.name, x)); }, function() { done(''); });
  };
  h.folder = function(done) {
    if (!window.showDirectoryPicker) { h.limits(); return done(''); }
    showDirectoryPicker({mode: 'readwrite'}).then(function(x) { done(add('kept', x.name, x)); }, function() { done(''); });
  };
  h.fileName = function(uri) { return decodeURIComponent(uri.split('/').pop()); };
  h.ready = function(uri) { return ready.get(uri) || null; };
  h.fresh = function(uri) { if (handles.has(uri)) ready.delete(uri); };

  async function open(uri, write) {
    var x = handles.get(uri), name;
    if (!x) {
      // Datei in einem gewählten Ordner, siehe child.
      var at = uri.lastIndexOf('/'), dir = handles.get(uri.slice(0, at));
      name = decodeURIComponent(uri.slice(at + 1));
      if (!dir) throw new Error('unbekannt');
      if (await dir.queryPermission({mode: 'readwrite'}) !== 'granted') { ask(); throw new Error('nicht erlaubt'); }
      return dir.getFileHandle(name, {create: write});
    }
    if (x.once) return x;
    if (await x.queryPermission({mode: 'readwrite'}) !== 'granted') { ask(); throw new Error('nicht erlaubt'); }
    return x;
  }

  h.read = async function(uri) {
    ready.delete(uri);
    var x = await open(uri, false);
    return new Int8Array(await (await x.getFile()).arrayBuffer());
  };
  h.write = async function(uri, data) {
    ready.delete(uri);
    var x = await open(uri, true);
    if (x.once) {
      if (x.done) throw new Error('nur einmal');
      x.done = true;
      return h.download(x.once, x.type, data);
    }
    var w = await x.createWritable();
    await w.write(data);
    await w.close();
  };
  h.child = function(dir, name) { return dir + '/' + encodeURIComponent(name); };
  h.erase = function(uri) {
    var at = uri.lastIndexOf('/'), dir = handles.get(uri.slice(0, at));
    if (dir) dir.removeEntry(decodeURIComponent(uri.slice(at + 1))).catch(function() {});
  };
  h.forget = function(uri) { handles.delete(uri); ready.delete(uri); put('handles', uri, null); };

  /* Nach einem Neustart fragt der Browser erst auf einen Tipp hin, ob die App die Datei wieder nutzen darf. */
  var bar;
  function ask() {
    if (bar || !h.words.allow) return;
    bar = document.createElement('div');
    bar.className = 'ask';
    var t = document.createElement('span'), b = document.createElement('button');
    t.textContent = h.words.allow;
    b.textContent = h.words.yes;
    b.onclick = async function() {
      for (var x of handles.values()) if (x.requestPermission && await x.queryPermission({mode: 'readwrite'}) !== 'granted') await x.requestPermission({mode: 'readwrite'}).catch(function() {});
      bar.remove();
      bar = null;
      h.window();
      h.allowed && h.allowed();
    };
    bar.append(t, b);
    document.body.append(bar);
  }

  h.download = function(name, type, data) {
    // Vom iPhone-Startbildschirm aus kann Safari nichts herunterladen, Teilen bietet dort auch „In Dateien sichern“.
    var f = apple && new File([data], name, {type: type});
    if (f && navigator.canShare && navigator.canShare({files: [f]})) return navigator.share({files: [f]}).catch(function() {});
    var a = document.createElement('a');
    a.href = URL.createObjectURL(new Blob([data], {type: type}));
    a.download = name;
    a.click();
    setTimeout(function() { URL.revokeObjectURL(a.href); }, 60000);
  };
  /** Erst laden, dann zeigen: GitHub liefert die Datei nicht als Video aus. */
  h.film = function(url, close, title, failed) {
    var box = document.createElement('dialog'), v = document.createElement('video'), b = document.createElement('button'), t = document.createElement('p'), src = '';
    box.style.cssText = 'padding:12px;border:0;border-radius:20px;background:#0d1833;color:#f0f4ff;text-align:center;max-width:95vw';
    v.style.cssText = 'display:none;max-width:90vw;max-height:78vh;border-radius:12px';
    b.style.cssText = 'display:block;margin:12px auto 0;padding:12px 28px;border:0;border-radius:24px;background:#24345f;color:inherit;font:inherit';
    v.controls = true;
    v.playsInline = true;
    v.setAttribute('aria-label', title);
    t.textContent = title + ' …';
    b.textContent = close;
    b.onclick = function() { box.close(); };
    box.onclose = function() { v.pause(); if (src) URL.revokeObjectURL(src); src = 'x'; box.remove(); };
    box.append(t, v, b);
    document.body.append(box);
    box.showModal();
    // Erst das Video dieser Version, ohne Tag (Testversion) das neueste.
    var urls = url.split(' ');
    fetch(urls[0]).then(function(r) { return r.status === 404 && urls[1] ? fetch(urls[1]) : r; }).then(function(r) { if (!r.ok) throw r.status; return r.arrayBuffer(); }).then(function(d) {
      if (src) return;
      src = URL.createObjectURL(new Blob([d], {type: 'video/mp4'}));
      t.style.display = 'none';
      v.style.display = 'block';
      v.src = src;
      v.play().catch(function() {});
    }).catch(function() { t.textContent = failed; });
  };
  h.append = function(name, part) {
    if (!parts.has(name)) parts.set(name, []);
    parts.get(name).push(new Blob([part]));
  };
  h.finish = function(name, type) {
    if (type) h.download(name, type, new Blob(parts.get(name)));
    parts.delete(name);
  };

  // ---------------------------------------------------------------- Andere Programme

  h.toast = function(text) {
    var e = document.createElement('div');
    e.className = 'toast';
    e.textContent = text;
    document.body.append(e);
    setTimeout(function() { e.remove(); }, 4000);
  };
  h.copy = function(text) { navigator.clipboard.writeText(text).catch(function() {}); };
  h.share = function(title, text) {
    if (navigator.share) navigator.share({title: title || undefined, text: text}).catch(function() {});
    else { h.copy(text); h.toast(h.words.copied); }
  };
  h.shareFile = function(name, type, data) {
    var f = new File([data], name, {type: type});
    if (navigator.canShare && navigator.canShare({files: [f]}) && matchMedia('(pointer: coarse)').matches) navigator.share({files: [f]}).catch(function() {});
    else h.download(name, type, data);
  };
  h.pack = [];
  /** Am Computer gibt es kein gemeinsames Teilen: Text in die Zwischenablage, Bilder als Dateien. */
  h.sharePack = function(title, text) {
    var files = h.pack;
    h.pack = [];
    if (navigator.canShare && navigator.canShare({files: files}) && matchMedia('(pointer: coarse)').matches) return navigator.share({files: files, title: title || undefined, text: text}).catch(function() {});
    files.forEach(function(f) { h.download(f.name, f.type, f); });
    h.copy(text);
    h.toast(h.words.copied);
  };
  h.open = function(url) {
    if (/^https?:/.test(url)) window.open(url, '_blank', 'noopener');
    else location.href = url;
  };
  h.notify = function(title, text, tag, click) {
    if (!window.Notification || Notification.permission !== 'granted') return;
    h.unnotify(tag);
    var n = new Notification(title, {body: text, tag: tag, icon: 'icon.svg'});
    n.onclick = function() { window.focus(); n.close(); click(); };
    notes.set(tag, n);
  };
  h.unnotify = function(tag) { if (notes.has(tag)) notes.get(tag).close(); notes.delete(tag); };
  h.system = function() {
    var u = navigator.userAgent, b = /Edg\//.test(u) ? 'Edge' : /Firefox\//.test(u) ? 'Firefox' : /Chrome\//.test(u) ? 'Chrome' : /Safari\//.test(u) ? 'Safari' : 'Browser';
    return b + (/Windows/.test(u) ? ' Windows' : /Mac OS/.test(u) ? ' Mac' : /Android/.test(u) ? ' Android' : /Linux/.test(u) ? ' Linux' : '');
  };

  // ---------------------------------------------------------------- Kamera, Mikrofon, Texterkennung

  h.camera = function(box, frame) {
    var v = document.createElement('video'), c = document.createElement('canvas'), stopped = false, stream;
    v.className = 'camera';
    v.muted = v.playsInline = true;
    box.append(v);
    (navigator.mediaDevices ? navigator.mediaDevices.getUserMedia({video: {facingMode: 'environment', width: {ideal: 1920}}}) : Promise.reject()).then(function(s) {
      stream = s;
      if (stopped) return s.getTracks().forEach(function(t) { t.stop(); });
      v.srcObject = s;
      v.play();
      (function look() {
        if (stopped) return;
        if (v.videoWidth) {
          c.width = v.videoWidth;
          c.height = v.videoHeight;
          var g = c.getContext('2d', {willReadFrequently: true});
          g.drawImage(v, 0, 0);
          var d = g.getImageData(0, 0, c.width, c.height).data, p = new Int32Array(c.width * c.height);
          for (var i = 0; i < p.length; i++) p[i] = 255 << 24 | d[4 * i] << 16 | d[4 * i + 1] << 8 | d[4 * i + 2];
          frame(p, c.width, c.height);
        }
        setTimeout(look, 250);
      })();
    }, function() { if (!stopped) frame(null, 0, 0); });
    return {stop: function() { stopped = true; if (stream) stream.getTracks().forEach(function(t) { t.stop(); }); }};
  };
  h.askMicrophone = function(done) {
    (navigator.mediaDevices ? navigator.mediaDevices.getUserMedia({audio: true}) : Promise.reject()).then(function(s) {
      s.getTracks().forEach(function(t) { t.stop(); });
      h.microphone = true;
      done(true);
    }, function() { done(false); });
  };
  var Ear = window.SpeechRecognition || window.webkitSpeechRecognition;
  /** In der Windows-App und in Brave gibt es die Schnittstelle zwar, aber keinen Dienst dahinter. */
  h.hears = function() { return !!Ear && !window.__TAURI_INTERNALS__ && !navigator.brave; };
  h.listen = function(lang, heard) {
    var r = new Ear(), out = '', over = false;
    function end(s) { if (!over) { over = true; heard(s); } }
    r.lang = lang;
    r.interimResults = false;
    r.onresult = function(e) { for (var i = e.resultIndex; i < e.results.length; i++) if (e.results[i].isFinal) out += (out ? ' ' : '') + e.results[i][0].transcript.trim(); };
    r.onerror = function(e) { end(e.error === 'no-speech' || e.error === 'aborted' ? '' : null); };
    r.onend = function() { end(out); };
    try { r.start(); } catch (e) { setTimeout(function() { end(null); }); }
    return r;
  };
  /** Schreibt mit, bis stop() kommt. live bekommt immer den ganzen Text, over läuft einmal am Ende. */
  h.scribe = function(lang, live, over) {
    var r, sure = '', open = '', stopped = false, ended = false;
    function end() { if (!ended) { ended = true; over(); } }
    function begin() {
      r = new Ear();
      r.lang = lang;
      r.continuous = r.interimResults = true;
      r.onresult = function(e) {
        open = '';
        for (var i = e.resultIndex; i < e.results.length; i++) {
          var t = e.results[i][0].transcript.trim();
          // Jeder Abschnitt steht in einer eigenen Zeile, was zusammengehört, fügt Say wieder zusammen.
          if (e.results[i].isFinal) sure += (sure ? '\n' : '') + t;
          else open += (open ? ' ' : '') + t;
        }
        live(sure + (sure && open ? '\n' : '') + open);
      };
      r.onerror = function(e) { if (e.error !== 'no-speech') stopped = true; };
      // Nach längerer Stille hört der Browser von selbst auf.
      r.onend = function() { if (stopped) end(); else setTimeout(function() { if (stopped) end(); else begin(); }, 200); };
      try { r.start(); } catch (e) { stopped = true; setTimeout(end); }
    }
    begin();
    return {stop: function() { stopped = true; try { r.stop(); } catch (e) { end(); } setTimeout(end, 4000); }};
  };
  h.record = function(bits) {
    var chunks = [], stream, r, sound, ear, wave, top = 0, timer;
    navigator.mediaDevices.getUserMedia({audio: true}).then(function(s) {
      stream = s;
      if (chunks === null) return s.getTracks().forEach(function(t) { t.stop(); });
      r = new MediaRecorder(s, {audioBitsPerSecond: bits, mimeType: ['audio/webm;codecs=opus', 'audio/mp4'].find(function(t) { return MediaRecorder.isTypeSupported(t); }) || ''});
      r.ondataavailable = async function(e) { var l = chunks; if (l) l.push(new Int8Array(await e.data.arrayBuffer())); };
      r.start(200);
      // Nur die Lautstärke, damit die Aufnahme bei Stille enden kann.
      try {
        sound = new AudioContext();
        ear = sound.createAnalyser();
        ear.fftSize = 2048;
        wave = new Float32Array(2048);
        sound.createMediaStreamSource(s).connect(ear);
        timer = setInterval(listen, 40);
      } catch (e) {}
    }, function() {});
    function listen() {
      ear.getFloatTimeDomainData(wave);
      for (var i = 0; i < wave.length; i++) top = Math.max(top, Math.abs(wave[i]));
    }
    return {peak: function() {
      // Ohne Messung zählt alles als Ton, dann endet nichts von selbst.
      var t = timer && sound.state === 'running' ? Math.min(32767, Math.round(top * 32767)) : 32767;
      top = 0;
      return t;
    }, hold: function(on) {
      if (r && r.state === (on ? 'recording' : 'paused')) r[on ? 'pause' : 'resume']();
      if (stream) stream.getTracks().forEach(function(t) { t.enabled = !on; });
    }, end: function() {
      var l = chunks || [], n = 0, a;
      chunks = null;
      clearInterval(timer);
      if (sound) sound.close();
      sound = timer = null;
      if (r && r.state !== 'inactive') r.stop();
      if (stream) stream.getTracks().forEach(function(t) { t.stop(); });
      l.forEach(function(c) { n += c.length; });
      a = new Int8Array(n);
      n = 0;
      l.forEach(function(c) { a.set(c, n); n += c.length; });
      return a;
    }};
  };

  var reader;
  /** Ein Teil der Texterkennung: aus dem Ordner oder aus der Fassung in einer einzigen Datei. */
  function part(name) {
    if (!window.embedded) return new URL(name, location.href).href;
    return URL.createObjectURL(new Blob([h.asset(name)], {type: 'text/javascript'}));
  }
  async function readerFor() {
    if (!window.Tesseract) await new Promise(function(done, fail) {
      var s = document.createElement('script');
      s.src = part('ocr/tesseract.min.js');
      s.onload = done;
      s.onerror = fail;
      document.head.append(s);
    });
    var worker = part('ocr/worker.min.js'), core = part('ocr/tesseract-core-lstm.wasm.js'), models = new URL('assets/ocr', location.href).href;
    if (window.embedded) {
      // Aus einer Datei geöffnet darf der Worker nichts nachladen. Kern und Sprachmodell stecken deshalb schon in ihm.
      worker = URL.createObjectURL(new Blob([h.asset('ocr/tesseract-core-lstm.wasm.js'), '\n;self.TesseractCore = TesseractCore; var load = fetch, model = "' + embedded['ocr/deu.traineddata'] + '"; fetch = function(u, o) { return String(u).startsWith("model:") ? Promise.resolve(new Response(Uint8Array.from(atob(model), function(c) { return c.charCodeAt(0); }))) : load(u, o); };\n', h.asset('ocr/worker.min.js')], {type: 'text/javascript'}));
      core = 'ocr.js';
      models = 'model:';
    }
    return new Promise(function(done, fail) {
      Tesseract.createWorker('deu', 1, {langPath: models, workerPath: worker, corePath: core, workerBlobURL: false, cacheMethod: 'none', gzip: false, errorHandler: fail}).then(done, fail);
    });
  }
  h.ocr = async function(model, gray, w, hh, mode) {
    if (!reader) reader = readerFor();
    // Nach einem Fehler beginnt der nächste Versuch von vorn.
    reader.catch(function() { reader = null; });
    var t = await reader, c = document.createElement('canvas');
    c.width = w;
    c.height = hh;
    var g = c.getContext('2d'), i = g.createImageData(w, hh);
    for (var k = 0; k < w * hh; k++) { i.data[4 * k] = i.data[4 * k + 1] = i.data[4 * k + 2] = gray[k] & 255; i.data[4 * k + 3] = 255; }
    g.putImageData(i, 0, 0);
    await t.setParameters({tessedit_pageseg_mode: String(mode), thresholding_method: '2'});
    var r = await t.recognize(c, {}, {blocks: true, text: false}), out = [];
    (r.data.blocks || []).forEach(function(b) { b.paragraphs.forEach(function(p) { p.lines.forEach(function(l) { l.words.forEach(function(x, n) {
      out.push([Math.floor(x.confidence), x.bbox.x0, x.bbox.y0, x.bbox.x1, x.bbox.y1, n ? 0 : 1, x.text].join('\t'));
    }); }); }); });
    return new Int8Array(new TextEncoder().encode(out.join('\n') + '\n').buffer);
  };

  // ---------------------------------------------------------------- Start

  function message(de, en) {
    var e = document.getElementById('wait');
    e.textContent = (navigator.language || '').startsWith('de') ? de : en;
  }

  // ---------------------------------------------------------------- Updates

  /* SPEED: Bytes je Millisekunde nach dem Entpacken. Das Laden dauert damit etwa 17 Sekunden und lässt das Internet für alle frei. */
  var SELF = 'update://datei', REPO = 'D0J0Warden/Zwergentakt', LIMIT = 100000000, SPEED = 1000, mine = null;

  /** Siehe Js.updates. */
  h.updates = function() { return window.desktop ? 1 : !window.embedded || h.site ? 0 : !real ? 4 : mine ? 2 : 3; };
  h.self = function() { return decodeURIComponent(location.pathname.split('/').pop()) || 'Zwergentakt.html'; };

  function release() {
    return fetch('https://api.github.com/repos/' + REPO + '/releases/latest', {cache: 'no-store'}).then(function(r) {
      if (!r.ok) throw new Error('Status ' + r.status);
      return r.json();
    });
  }
  /** Eine Version zählt erst, wenn die passende Datei mit Prüfsumme daran hängt. */
  function file(r) {
    var v = r.tag_name.replace(/^v/i, ''), name = window.desktop ? 'Zwergentakt-Windows-' + v + '.msi' : 'Zwergentakt-Browser-' + v + '.html';
    var a = /^\d{1,4}(\.\d{1,4})*$/.test(v) && r.assets.find(function(x) { return x.name === name && /^sha256:[0-9a-f]{64}$/.test(x.digest); });
    return a ? {version: v, tag: r.tag_name, name: name, sum: a.digest.slice(7)} : null;
  }
  h.latest = function(done) {
    // Hängt noch nichts daran, gilt die eigene Version als neueste.
    release().then(function(r) { done(file(r) ? r.tag_name : '0'); }, function() { done(''); });
  };

  /** Downloads von Releases darf eine Seite nicht lesen, dieselbe Datei im Repository schon. */
  async function content(f) {
    var r = await fetch('https://raw.githubusercontent.com/' + REPO + '/' + f.tag + '/release/' + f.name, {cache: 'no-store'});
    if (!r.ok) throw new Error('Status ' + r.status);
    var reader = r.body.getReader(), l = [], n = 0, start = performance.now(), x;
    while (!(x = await reader.read()).done) {
      l.push(x.value);
      n += x.value.length;
      if (n > LIMIT) throw new Error('zu groß');
      var early = n / SPEED - (performance.now() - start);
      if (early > 0) await new Promise(function(go) { setTimeout(go, early); });
    }
    var b = await new Blob(l).arrayBuffer();
    var sum = Array.from(new Uint8Array(await crypto.subtle.digest('SHA-256', b)), function(x) { return x.toString(16).padStart(2, '0'); }).join('');
    if (sum !== f.sum) throw new Error('unvollständig');
    return b;
  }
  /** Wartet, bis alle Einträge wirklich gespeichert sind. */
  function settled() {
    return new Promise(function(done, fail) {
      var t = base.transaction(['prefs', 'files', 'handles'], 'readwrite');
      t.oncomplete = done;
      t.onabort = function() { fail(t.error); };
      t.objectStore('prefs').get('');
    });
  }

  h.update = async function(done) {
    var target = mine;
    try {
      if (!window.desktop && real) {
        // Auswahl und Erlaubnis gibt der Browser nur direkt nach einem Tipp, also vor dem Laden.
        if (!target) target = (await showOpenFilePicker())[0];
        if (target.name !== h.self()) return done('other');
        if (await target.requestPermission({mode: 'readwrite'}) !== 'granted') return done('stopped');
      }
    } catch (e) {
      return done(e.name === 'AbortError' ? 'stopped' : 'failed');
    }
    done('load');
    try {
      var f = file(await release());
      if (!f) throw new Error('fehlt');
      if (window.desktop) return await h.renew(f.version, f.sum, settled);
      var b = await content(f);
      if (!real) {
        h.download(h.self(), 'text/html', b);
        return done('done');
      }
      var w = await target.createWritable();
      await w.write(b);
      await w.close();
      if (!mine) put('handles', SELF, mine = target);
      await settled();
      location.reload();
    } catch (e) {
      console.error('Update', e);
      // Die gemerkte Datei wurde vielleicht verschoben, dann fragt das nächste Mal wieder.
      if (mine && e.name === 'NotFoundError') put('handles', SELF, mine = null);
      done('failed');
    }
  };

  // ---------------------------------------------------------------- Vollbild

  /** Im Windows-Programm ersetzt, siehe windows/windows.js. Das iPhone kennt keinen Vollbildmodus für Seiten. */
  h.wide = {
    tell: function() {},
    can: function() { return !!document.fullscreenEnabled; },
    on: function() { return !!document.fullscreenElement; },
    turn: function() {
      var p = h.wide.on() ? document.exitFullscreen() : document.documentElement.requestFullscreen();
      if (p) p.catch(function() {});
    }
  };
  document.addEventListener('fullscreenchange', function() { h.wide.tell(h.wide.on() ? 1 : 0); });

  // ---------------------------------------------------------------- Web-App

  /** Von einer Webseite geöffnet, nicht als einzelne Datei und nicht im Windows-Programm. */
  h.site = /^https?:$/.test(location.protocol) && 'serviceWorker' in navigator && !window.embedded && !window.desktop;
  var alone = matchMedia('(display-mode: standalone)').matches || navigator.standalone === true;
  var apple = /iPhone|iPad|iPod/.test(navigator.userAgent) || navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1;
  var offer = null;
  addEventListener('beforeinstallprompt', function(e) { e.preventDefault(); offer = e; });
  addEventListener('appinstalled', function() { offer = null; alone = true; });
  /** Siehe HomeForm. */
  h.place = function() { return !h.site || alone ? 0 : apple ? 1 : offer ? 2 : 3; };
  h.apple = apple;
  h.install = function() { if (offer) offer.prompt(); offer = null; };

  /** Eine neue Version lädt im Hintergrund. Sie gilt beim nächsten Öffnen, spätestens wenn jemand nach einer Pause zurückkommt und gerade nichts offen ist. */
  function site() {
    var w = navigator.serviceWorker, old = !!w.controller, fresh = false, left = 0, looked = Date.now(), reg;
    w.register('worker.js').then(function(r) { reg = r; }, function() {});
    w.addEventListener('controllerchange', function() { if (old) fresh = true; old = true; });
    document.addEventListener('visibilitychange', function() {
      var now = Date.now();
      if (document.hidden) { left = now; return; }
      var busy = document.querySelector('.veil') || /^(TEXTAREA|INPUT)$/.test((document.activeElement || {}).tagName) || h.busy && h.busy();
      if (fresh && now - left > 60000 && !busy) return location.reload();
      if (reg && now - looked > 3600000) { looked = now; reg.update().catch(function() {}); }
    });
  }

  /** Eine Vorschau, etwa im Chat oder in der E-Mail, verbietet das Speichern ganz. */
  function denied() {
    message('Das ist nur eine Vorschau, hier kann Zwergentakt nichts speichern. Lade die Datei herunter und öffne sie mit Chrome, Edge oder Firefox.', 'This is only a preview, Zwergentakt cannot save anything here. Download the file and open it with Chrome, Edge or Firefox.');
  }

  async function launch() {
    // Die eigene Datei gehört nicht zu denen, nach denen ask fragt.
    mine = handles.get(SELF) || null;
    handles.delete(SELF);
    // Im Windows-Programm sind es eigene Dateien, siehe windows/windows.js.
    if (window.revive) handles.forEach(function(x, k) { handles.set(k, revive(x)); });
    if (navigator.permissions) await navigator.permissions.query({name: 'microphone'}).then(function(p) { h.microphone = p.state === 'granted'; }, function() {});
    await Promise.all(['body', 'strong', 'head'].map(function(n) { return document.fonts.load('16px nunito-' + n); })).catch(function() {});
    await load();
    document.getElementById('wait').remove();
    start();
  }

  h.begin = function() {
    // Zwei offene Fenster würden sich gegenseitig alte Stände überschreiben.
    var lock = navigator.locks ? new Promise(function(done) {
      navigator.locks.request('zwergentakt', {ifAvailable: true}, function(l) { done(!!l); return l ? new Promise(function() {}) : null; }).catch(function() { done(true); });
    }) : Promise.resolve(true);
    lock.then(function(free) {
      if (!free) return message('Zwergentakt ist schon in einem anderen Fenster offen.', 'Zwergentakt is already open in another window.');
      var r;
      try { r = indexedDB.open('zwergentakt', 1); } catch (e) { return denied(); }
      r.onupgradeneeded = function() { ['prefs', 'files', 'handles'].forEach(function(n) { r.result.createObjectStore(n); }); };
      r.onerror = function() { message('Der Browser erlaubt hier kein Speichern, zum Beispiel im privaten Modus.', 'This browser does not allow saving here, for example in private mode.'); };
      r.onsuccess = async function() {
        base = r.result;
        if (navigator.storage && navigator.storage.persist) navigator.storage.persist();
        kept = await all('prefs');
        files = await all('files');
        handles = await all('handles');
        launch();
      };
    });
    history.pushState(1, '');
    addEventListener('popstate', function() { history.pushState(1, ''); h.back(); });
    addEventListener('keydown', function(e) { if (e.key === 'Escape') { e.preventDefault(); h.back(); } });
    addEventListener('focus', function() { h.window(); });
    addEventListener('blur', function() { h.window(); });
    if (h.site) site();
  };
  if (window.desktop) desktop(h);
  return h;
})();
