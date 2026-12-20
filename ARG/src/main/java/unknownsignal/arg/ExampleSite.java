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
  var out = document.getElementById('out');
  var input = document.getElementById('in');
  var history = [];
  var histPos = -1;

  function print(text, cls) {
    var line = document.createElement('div');
    line.textContent = text;
    if (cls) line.className = cls;
    out.appendChild(line);
    out.scrollTop = out.scrollHeight;
  }
  function prompt() {
    print('$ ' + input.value, 'dim');
  }
  function send() {
    var cmd = input.value;
    prompt();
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
        input.focus();
      }).catch(function () {
        print('connection lost', 'err');
        input.focus();
      });
    }
    input.value = '';
  }
  input.addEventListener('keydown', function (e) {
    if (e.key === 'Enter') { send(); return; }
    if (e.key === 'ArrowUp') {
      e.preventDefault();
      if (histPos > 0) { histPos--; input.value = history[histPos] || ''; }
      return;
    }
    if (e.key === 'ArrowDown') {
      e.preventDefault();
      if (histPos < history.length) { histPos++; input.value = history[histPos] || ''; }
      return;
    }
  });

  print('arg-terminal 1.0 — type help', 'dim');
})();
</script>
</body>
</html>
""";
}