package unknownsignal.arg;

/** The rover terminal served at / by the ARG web server. */
public final class ExampleSite {
    private ExampleSite() {}

    public static final String HTML = """
<!doctype html>
<html lang="zh-CN">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
<title>ARG Rover Terminal</title>
<style>
  :root {
    color-scheme: dark;
    --bg: #060a08;
    --panel: #0a130f;
    --line: #1c3a2d;
    --line-strong: #2c5a42;
    --ink: #d2f5e2;
    --ink-dim: #6f9c8a;
    --ink-faint: #45685c;
    --accent: #46f29e;
    --accent-dim: #1f7a52;
    --warn: #ffb347;
    --err: #ff5d5d;
    --rec: #ff4444;
    --radius: 10px;
  }
  * { box-sizing: border-box; }
  html, body { height: 100%; }
  body {
    margin: 0;
    font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
    font-size: 13px;
    background:
      repeating-linear-gradient(0deg, rgba(70,242,158,.022) 0 1px, transparent 1px 3px),
      radial-gradient(1200px 500px at 50% -10%, #0b1c13 0%, var(--bg) 60%);
    color: var(--ink);
    display: flex;
    flex-direction: column;
  }
  header {
    display: flex; align-items: center; gap: 10px;
    padding: 8px 14px;
    border-bottom: 1px solid var(--line);
    background: rgba(10,19,15,.86);
  }
  header .dot { width: 8px; height: 8px; border-radius: 50%; background: var(--rec);
    box-shadow: 0 0 8px var(--rec); animation: blink 1.6s steps(2) infinite; }
  @keyframes blink { 50% { opacity: .35; } }
  header h1 { margin: 0; font-size: 13px; letter-spacing: .12em; color: var(--accent); font-weight: 600; }
  header .sep { color: var(--ink-faint); }
  header .meta { color: var(--ink-dim); font-size: 11px; }
  header .meta b { color: var(--ink); font-weight: 500; }
  header .right { margin-left: auto; }
  .badge { font-size: 10px; padding: 3px 8px; border: 1px solid var(--line-strong);
    border-radius: 999px; color: var(--ink-dim); }
  .badge.on { color: var(--accent); border-color: var(--accent-dim); background: rgba(70,242,158,.08); }
  main { flex: 1; display: flex; flex-direction: column; min-height: 0; padding: 10px 12px; gap: 10px; }

  .toolbar { display: flex; flex-wrap: wrap; gap: 6px; }
  .btn {
    appearance: none; cursor: pointer;
    font: inherit; font-size: 11px; letter-spacing: .04em;
    color: var(--ink-dim);
    background: var(--panel);
    border: 1px solid var(--line);
    border-radius: 6px;
    padding: 6px 10px;
  }
  .btn:hover { color: var(--ink); border-color: var(--line-strong); }
  .btn:active { transform: translateY(1px); }
  .btn.accent { color: var(--accent); border-color: var(--accent-dim); }
  .btn.warn  { color: var(--warn); border-color: #6a4a1c; }

  .term {
    flex: 1; min-height: 0;
    overflow-y: auto; -webkit-overflow-scrolling: touch;
    border: 1px solid var(--line);
    border-radius: var(--radius);
    background:
      linear-gradient(rgba(70,242,158,.03), transparent 30%),
      var(--panel);
    padding: 10px 12px 14px;
    scrollbar-width: thin;
  }
  .line { white-space: pre-wrap; word-break: break-word; line-height: 1.55; }
  .line.sys  { color: var(--ink-dim); }
  .line.ok   { color: var(--accent); }
  .line.err  { color: var(--err); }
  .line.echo { color: var(--ink); }
  .line.echo::before { content: "❯ "; color: var(--accent); }
  .line.dim  { color: var(--ink-faint); }
  .cursor-row { display: flex; align-items: center; gap: 8px; margin-top: 6px; }
  .prompt { color: var(--accent); white-space: nowrap; }
  .prompt .host { color: var(--ink-dim); }
  input#cmd {
    flex: 1; min-width: 0;
    font: inherit; color: var(--ink);
    background: transparent; border: 0; outline: 0;
    caret-color: var(--accent);
  }
  .cursor-row .blink { width: 8px; height: 14px; background: var(--accent); animation: blink 1.2s steps(2) infinite; }

  .cards { display: grid; grid-template-columns: repeat(auto-fit, minmax(150px, 1fr)); gap: 8px; }
  .card {
    border: 1px solid var(--line); border-radius: var(--radius);
    background: var(--panel); padding: 8px 10px;
    display: flex; flex-direction: column; gap: 4px; min-width: 0;
  }
  .card .k { font-size: 10px; letter-spacing: .14em; color: var(--ink-faint); }
  .card .v { font-size: 15px; color: var(--ink); }
  .card .v.ok { color: var(--accent); }
  .card .v.warn { color: var(--warn); }

  .help { font-size: 11px; color: var(--ink-dim); line-height: 1.7; cursor: pointer; }
  .help summary { color: var(--accent); font-size: 11px; letter-spacing: .08em; }
  .help b { color: var(--accent); font-weight: 600; }
  .help .c { color: var(--ink); }
  footer { padding: 6px 14px 10px; color: var(--ink-faint); font-size: 10px;
    border-top: 1px solid var(--line); display: flex; justify-content: space-between; }
  @media (max-width: 520px) {
    header .meta { display: none; }
    .cards { grid-template-columns: repeat(2, 1fr); }
  }
</style>
</head>
<body>
<header>
  <span class="dot"></span>
  <h1>ARG ROVER TERMINAL</h1>
  <span class="sep">/</span>
  <span class="meta">link <b id="host">-</b></span>
  <span class="right">
    <span class="badge" id="linkState">CONNECTING</span>
  </span>
</header>
<main>
  <section class="cards">
    <div class="card"><div class="k">ROVER</div><div class="v" id="stRover">—</div></div>
    <div class="card"><div class="k">POSITION</div><div class="v" id="stPos">—</div></div>
    <div class="card"><div class="k">HEADING</div><div class="v" id="stHead">—</div></div>
    <div class="card"><div class="k">LENS</div><div class="v" id="stLens">—</div></div>
  </section>

  <div class="term" id="term" aria-live="polite">
    <div class="line sys">ARG remote ops · rover link established on LAN</div>
    <div class="line dim">type <b class="c">help</b> for the instruction set · deploy the rover before remote control</div>
    <div class="cursor-row">
      <span class="prompt">arg<span class="host">@rover</span>❯</span>
      <input id="cmd" autocomplete="off" autocapitalize="off" spellcheck="false" enterkeyhint="send">
      <span class="blink"></span>
    </div>
  </div>

  <div class="toolbar">
    <button class="btn" data-cmd="help">HELP</button>
    <button class="btn accent" data-cmd="rd rover">DEPLOY ROVER</button>
    <button class="btn" data-cmd="rc status">STATUS</button>
    <button class="btn" data-cmd="rc power on">POWER ON</button>
    <button class="btn warn" data-cmd="rc power off">POWER OFF</button>
    <button class="btn" data-cmd="rc thermal">THERMAL</button>
    <button class="btn" data-cmd="rc uv">UV</button>
    <button class="btn" data-cmd="rc normal">NORMAL</button>
    <button class="btn" data-cmd="rc sonar on">SONAR</button>
    <button class="btn" data-cmd="rc stop">STOP</button>
    <button class="btn" data-cmd="rc forward">FWD 1</button>
    <button class="btn" data-cmd="rc forward 5">FWD 5</button>
    <button class="btn" data-cmd="rc back">BACK</button>
    <button class="btn" data-cmd="rc left">← 90°</button>
    <button class="btn" data-cmd="rc right">→ 90°</button>
    <button class="btn" data-cmd="rc stc +10">STC +10°</button>
    <button class="btn" data-cmd="rc stc -10">STC −10°</button>
    <button class="btn" data-cmd="rc rtl +90">RTL +90°</button>
    <button class="btn" data-cmd="rc rtl -90">RTL −90°</button>
  </div>

  <details class="card help">
    <summary>指令集</summary>
    <div>
      <b>msw</b> (Minecraft Server Works) <span class="c">{原版指令}</span> <span class="c">ur:</span>
      — ur:sy 系统级 / ur:ad 管理员级 / ur:use 玩家级<br>
      <b>rd</b> (Rover Deployment) <span class="c">{名字}</span> — 部署探测车到世界出生点（首行输出“错误:无法从系统记录中恢复上次的位置,已重置”）<br>
      <b>rc</b> (Rover remote Control) <span class="c">{指令}</span> —
      forward/back [n] 按方块格走；left/right [n°] 默认 90°；
      <span class="c">stc ±n°</span> 镜头俯仰（+上 −下）；<span class="c">rtl ±n°</span> 镜头左右（+左 −右）；
      thermal / uv / normal / lens 模式；sonar on/off；power on/off；stop；status<br>
      执行成功输出 <span class="c">[INTO]RC:The instruction ran successfully</span>
    </div>
  </details>
</main>
<footer>
  <span>ARG · Unknown Signal</span>
  <span id="clock">--:--:--</span>
</footer>
<script>
(function () {
  'use strict';
  var term = document.getElementById('term');
  var input = document.getElementById('cmd');
  var clock = document.getElementById('clock');
  var linkState = document.getElementById('linkState');

  function scrollEnd() { term.scrollTop = term.scrollHeight; }
  function add(cls, text) {
    var div = document.createElement('div');
    div.className = 'line ' + cls;
    div.textContent = text;
    term.insertBefore(div, document.querySelector('.cursor-row'));
    scrollEnd();
  }
  var busy = false;
  function send(text) {
    text = (text || '').trim();
    if (!text || busy) return;
    busy = true;
    add('echo', text);
    fetch('/api/run', {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body: 'cmd=' + encodeURIComponent(text)
    }).then(function (r) { return r.json(); }).then(function (data) {
      (data.lines || []).forEach(function (l) {
        var cls = l.indexOf('ERR') === 0 || l.indexOf('错误') === 0 ? 'err'
                : l.indexOf('[INTO]') === 0 ? 'ok' : 'sys';
        add(cls, l);
      });
      if (data.status) paintStatus(data.status);
    }).catch(function () {
      add('err', 'ERR: link lost — is the game still running?');
      linkState.textContent = 'LINK LOST';
      linkState.classList.remove('on');
    }).finally(function () {
      busy = false;
      scrollEnd();
      input.focus();
    });
  }

  function paintStatus(s) {
    var rover = document.getElementById('stRover');
    var pos = document.getElementById('stPos');
    var head = document.getElementById('stHead');
    var lens = document.getElementById('stLens');
    if (!s.rover) {
      rover.textContent = 'NOT DEPLOYED';
      rover.className = 'v warn';
      pos.textContent = '—'; head.textContent = '—'; lens.textContent = '—';
      return;
    }
    rover.textContent = s.rover + (s.powered ? ' · ONLINE' : ' · OFFLINE');
    rover.className = 'v' + (s.powered ? ' ok' : ' warn');
    pos.textContent = s.x + ', ' + s.y + ', ' + s.z;
    head.textContent = s.heading + '°';
    lens.textContent = s.lens + ' · ' + s.lensPitch + '°';
  }

  input.addEventListener('keydown', function (e) {
    if (e.key === 'Enter') { send(input.value); input.value = ''; }
  });
  document.querySelectorAll('[data-cmd]').forEach(function (b) {
    b.addEventListener('click', function () { send(b.getAttribute('data-cmd')); });
  });

  function tick() { clock.textContent = new Date().toTimeString().slice(0, 8); }
  tick(); setInterval(tick, 1000);
  document.getElementById('host').textContent = location.host;
  linkState.textContent = 'LINK OK'; linkState.classList.add('on');
  add('sys', 'ready.');
  input.focus();
})();
</script>
</body>
</html>
""";
}