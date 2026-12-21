package unknownsignal.arg;

/** A plain, unadorned terminal for the ARG rover (no chrome, no branding, no cards). */
public final class ExampleSite {
    private ExampleSite() {}

    public static final String HTML = """
<!doctype html>
<html lang="zh-CN">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>arg terminal</title>
<style>
  html, body { margin: 0; padding: 0; height: 100%; background: #000; color: #ccc; }
  body { font-family: monospace; font-size: 14px; line-height: 1.5; display: flex; flex-direction: column; }
  #out { flex: 1; overflow-y: auto; padding: 8px 10px; white-space: pre-wrap; word-break: break-all; }
  .row { display: flex; align-items: center; padding: 0 10px 10px; }
  .prompt { color: #ccc; margin-right: 6px; -webkit-user-select: none; user-select: none; }
  #in { flex: 1; background: transparent; border: 0; outline: 0; color: #fff;
        font-family: inherit; font-size: inherit; caret-color: #fff; padding: 0; }
  .err { color: #ff6b6b; }
  .dim { color: #6e7681; }
</style>
</head>
<body>
<div id="out"></div>
<div class="row"><span class="prompt">$</span><input id="in" autocomplete="off" autocapitalize="off" spellcheck="false" autofocus></div>
<script>
(function () {
  'use strict';
  var out = document.getElementById('out');
  var input = document.getElementById('in');
  var history = [];
  var histPos = -1;

  // Commands the tab-completer knows (first word + rc verbs).
  var FIRST = ['help', 'msw ', 'rd ', 'rc '];
  var RC = ['forward ', 'back ', 'left ', 'right ', 'stop', 'stc ', 'rtl ',
            'thermal', 'uv', 'normal', 'lens', 'sonar on', 'sonar off',
            'power on', 'power off', 'status'];
  var UR = ['ur:sy', 'ur:ad', 'ur:use'];

  function print(text, cls) {
    var line = document.createElement('div');
    line.textContent = text;
    if (cls) line.className = cls;
    out.appendChild(line);
    out.scrollTop = out.scrollHeight;
  }

  function send() {
    var cmd = input.value;
    print('$ ' + cmd, 'dim');
    if (cmd.trim()) {
      history.push(cmd);
      histPos = history.length;
      fetch('/api/run', {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: 'cmd=' + encodeURIComponent(cmd)
      }).then(function (r) { return r.json(); }).then(function (d) {
        (d.lines || []).forEach(function (l) {
          print(l, l.indexOf('ERR') === 0 || l.indexOf('错误') === 0 ? 'err' : null);
        });
      }).catch(function () {
        print('connection lost', 'err');
      });
    }
    input.value = '';
  }

  function histUp() {
    if (histPos > 0) { histPos--; input.value = history[histPos] || ''; }
  }
  function histDown() {
    if (histPos < history.length - 1) { histPos++; input.value = history[histPos]; }
    else { histPos = history.length; input.value = ''; }
  }

  // Tab completion: complete the first word (msw/rd/rc/help), rc verbs, ur: levels.
  function complete() {
    var v = input.value;
    // rc verb completion
    if (v.lastIndexOf('rc ', 0) === 0) {
      var rest = v.slice(3);
      var hits = RC.filter(function (c) { return c.lastIndexOf(rest, 0) === 0 && rest.length > 0; });
      if (hits.length === 1) input.value = 'rc ' + hits[0];
      else if (hits.length > 1) print(hits.join('  '), 'dim');
      return;
    }
    // ur: level completion after an msw command
    var ur = v.indexOf('ur:');
    if (ur >= 0) {
      var lvl = v.slice(ur + 3);
      var hits2 = UR.filter(function (u) { return u.lastIndexOf('ur:' + lvl, 0) === 0 && lvl.length > 0; });
      if (hits2.length === 1) input.value = v.slice(0, ur) + hits2[0];
      else if (hits2.length > 1) print(hits2.join('  '), 'dim');
      return;
    }
    // first word
    var hits3 = FIRST.filter(function (f) { return f.lastIndexOf(v, 0) === 0 && v.length > 0; });
    if (hits3.length === 1) input.value = hits3[0];
    else if (hits3.length > 1) print(hits3.join('  '), 'dim');
  }

  // Ctrl-combos are physical-keyboard-only conveniences; on virtual keyboards they never fire.
  function handleKey(e) {
    if (e.ctrlKey && (e.key === 'c' || e.key === 'C')) {
      e.preventDefault();
      print('^C', 'dim');
      input.value = '';
      return;
    }
    if (e.ctrlKey && (e.key === 'l' || e.key === 'L')) {
      e.preventDefault();
      while (out.firstChild) out.removeChild(out.firstChild);
      return;
    }
    if (e.ctrlKey && (e.key === 'u' || e.key === 'U')) {
      e.preventDefault();
      input.value = '';
      return;
    }
    if (e.key === 'Enter') { e.preventDefault(); send(); return; }
    if (e.key === 'ArrowUp') { e.preventDefault(); histUp(); return; }
    if (e.key === 'ArrowDown') { e.preventDefault(); histDown(); return; }
    if (e.key === 'Tab') { e.preventDefault(); complete(); return; }
  }

  // Keep the input focused no matter what: clicks, virtual keyboards stealing focus,
  // background focus changes. With a physical keyboard attached the browser still routes
  // character events to the focused element — this just guarantees there IS one.
  function refocus() {
    if (document.activeElement !== input) {
      input.focus({ preventScroll: true });
    }
  }
  document.addEventListener('click', refocus);
  document.addEventListener('touchend', refocus);
  window.addEventListener('focus', refocus);
  // Any key anywhere: if the input lost focus, the keystroke went nowhere — re-take focus.
  document.addEventListener('keydown', function (e) {
    if (document.activeElement === input) { handleKey(e); return; }
    // keypress outside the input: swallow printable keys into the command line
    if (!e.ctrlKey && !e.metaKey && !e.altKey && e.key.length === 1) {
      refocus();
      input.value += e.key;
      e.preventDefault();
      return;
    }
    refocus();
    handleKey(e);
  });

  print('arg-terminal 1.0 — type help', 'dim');
  print('keys: Tab complete · history ↑/↓ · ^C cancel · ^L clear · ^U wipe line', 'dim');
  refocus();
})();
</script>
</body>
</html>
""";
}