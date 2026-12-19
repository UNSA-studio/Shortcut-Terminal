package unknownsignal.arg;

/** The built-in demo page served at / by the ARG web server. */
public final class ExampleSite {
    private ExampleSite() {}

    public static final String HTML = """
<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>ARG — you are connected</title>
<style>
  :root { color-scheme: dark; }
  * { box-sizing: border-box; }
  body { margin: 0; min-height: 100vh; display: grid; place-items: center;
         font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
         background: radial-gradient(circle at 50% 0%, #14323a 0%, #08110f 60%, #050807 100%);
         color: #cfe9d8; }
  main { width: min(680px, 92vw); padding: 32px; border: 1px solid #2c5a52;
         border-radius: 10px; background: rgba(6, 20, 18, .82);
         box-shadow: 0 0 0 1px rgba(0,0,0,.4), 0 18px 50px rgba(0,0,0,.5); }
  h1 { margin: 0 0 6px; font-size: 22px; letter-spacing: .04em; color: #7fffd4; }
  p.lead { margin: 0 0 22px; color: #8fb3a8; font-size: 13px; }
  dl { display: grid; grid-template-columns: 140px 1fr; gap: 8px 14px; margin: 0 0 24px; font-size: 13px; }
  dt { color: #6e9a8d; }
  dd { margin: 0; color: #e6fff5; word-break: break-all; }
  .banner { padding: 10px 12px; border-left: 3px solid #7fffd4; background: rgba(127,255,212,.08);
            font-size: 12px; color: #a8d8c8; margin-bottom: 22px; }
  footer { margin-top: 20px; font-size: 11px; color: #4f7a6e; }
  a { color: #7fffd4; }
</style>
</head>
<body>
<main>
  <h1>ARG</h1>
  <p class="lead">Local network HTTP server — demo page</p>
  <div class="banner">You reached this page from <span id="origin">another device</span> on the same LAN.</div>
  <dl>
    <dt>Server</dt><dd id="srv">ARG/1.0 (Minecraft)</dd>
    <dt>Your address</dt><dd id="addr">-</dd>
    <dt>Request path</dt><dd id="path">-</dd>
    <dt>Time</dt><dd id="time">-</dd>
  </dl>
  <p>Nothing here is a real website service. This page exists to prove the server is reachable.</p>
  <footer>ARG · Unknown Signal</footer>
</main>
<script>
  document.getElementById('path').textContent = location.pathname;
  document.getElementById('addr').textContent = location.host;
  document.getElementById('time').textContent = new Date().toISOString();
  document.getElementById('origin').textContent = location.host;
</script>
</body>
</html>
""";
}
