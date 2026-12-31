/* Unter Windows ersetzt das Programm, was der Browser nicht oder nur mit Nachfragen kann: Dateien, Links, Mitteilungen. */
'use strict';
(function() {
  var invoke = window.__TAURI__.core.invoke;

  /** Verhält sich wie die Dateien und Ordner des Browsers, bleibt aber nach einem Neustart ohne Nachfrage erlaubt. */
  function Handle(path, name) {
    this.path = path;
    this.name = name;
  }
  Handle.prototype = {
    queryPermission: async function() { return 'granted'; },
    requestPermission: async function() { return 'granted'; },
    getFile: async function() { return new File([await invoke('read', {path: this.path})], this.name); },
    createWritable: async function() {
      var path = this.path, parts = [];
      return {
        write: async function(data) { parts.push(data); },
        close: async function() {
          await invoke('write', new Uint8Array(await new Blob(parts).arrayBuffer()), {headers: {path: encodeURIComponent(path)}});
        }
      };
    },
    getFileHandle: async function(name) { return new Handle(this.path.replace(/[\\/]$/, '') + '\\' + name, name); },
    removeEntry: function(name) { return invoke('erase', {path: this.path.replace(/[\\/]$/, '') + '\\' + name}); }
  };
  function handle(p) {
    if (!p) throw new DOMException('Abgebrochen', 'AbortError');
    return new Handle(p.path, p.name);
  }
  window.revive = function(x) { return x && x.path && !x.getFile ? new Handle(x.path, x.name) : x; };
  window.showOpenFilePicker = async function(o) {
    var l = await invoke('pick', {many: !!(o && o.multiple)});
    if (!l.length) handle(null);
    return l.map(handle);
  };
  window.showSaveFilePicker = async function(o) { return handle(await invoke('pick_new', {name: o && o.suggestedName || 'Zwergentakt'})); };
  window.showDirectoryPicker = async function() { return handle(await invoke('pick_folder')); };

  window.Notification = function(title, o) { invoke('notify', {title: title, body: o && o.body || ''}).catch(function() {}); };
  window.Notification.permission = 'granted';
  window.Notification.requestPermission = async function() { return 'granted'; };
  window.Notification.prototype.close = function() {};

  window.desktop = function(h) {
    h.open = function(url) { invoke('open', {url: url}).catch(function(e) { console.error(e); }); };
    h.download = async function(name, type, data) {
      try {
        var w = await (await window.showSaveFilePicker({suggestedName: name})).createWritable();
        await w.write(data);
        await w.close();
      } catch (e) {
        if (e.name !== 'AbortError') console.error(e);
      }
    };
    h.shareFile = h.download;
    h.renew = async function(version, sum, settled) {
      await invoke('load_update', {version: version, sum: sum});
      await settled();
      await invoke('install_update', {version: version, sum: sum});
    };
    // WebView2 füllt mit dem Vollbild des Browsers nur das Fenster, deshalb schaltet das Programm um.
    var full = false;
    h.wide.can = function() { return true; };
    h.wide.on = function() { return full; };
    h.wide.turn = async function() {
      full = await invoke('full', {on: !full});
      h.wide.tell(full ? 1 : 0);
    };
    addEventListener('keydown', function(e) {
      if (e.key === 'F11' && !e.repeat || e.key === 'Escape' && full && !document.querySelector('.veil')) {
        e.preventDefault();
        e.stopImmediatePropagation();
        h.wide.turn();
      }
    }, true);
    h.system = function() { return 'Windows-Programm'; };
  };
})();
