// Replaces navigator.requestMIDIAccess with a bridge to Android's native USB MIDI host (android.media.midi).
(function () {
  if (!window.AndroidMidi) return;
  var outs = new Map(), ins = new Map();
  var acc = { outputs: outs, inputs: ins, sysexEnabled: false, onstatechange: null };
  function sync() {
    var list = JSON.parse(AndroidMidi.list());
    outs.clear(); ins.clear();
    list.forEach(function (d) {
      if (d.out) outs.set(d.id, { id: d.id, name: d.name, type: "output", state: "connected",
        send: function (b, ts) { var m = Array.prototype.join.call(b, ","), w = ts ? ts - performance.now() : 0;
          if (w > 1) setTimeout(function () { AndroidMidi.send(d.id, m); }, w); else AndroidMidi.send(d.id, m); } });
      if (d.inp) ins.set(d.id, { id: d.id, name: d.name, type: "input", state: "connected", onmidimessage: null });
    });
  }
  window.__midiIn = function (id, arr) {
    var p = ins.get(id);
    if (p && p.onmidimessage) p.onmidimessage({ data: Uint8Array.from(arr) });
  };
  window.__midiChanged = function () {
    sync();
    if (acc.onstatechange) acc.onstatechange({ port: { name: "USB MIDI device", state: "changed" } });
  };
  navigator.requestMIDIAccess = function () { sync(); return Promise.resolve(acc); };
})();
