# ARG

A tiny Minecraft (NeoForge 1.21.1) mod that opens a **local LAN HTTP server** on the player's
own machine. When another device on the same network visits the server, it is shown the built-in
example page.

| | |
|---|---|
| Mod ID | `arg` |
| Author | Unknown Signal |
| Loader | NeoForge 21.1.x / Minecraft 1.21.1 |
| Build | `./gradlew :ARG:build` (also built automatically by the root project's `build`) |

## Commands (client-side)

| Command | Description |
|---|---|
| `/arg start` | Start the server on the default port (25566) |
| `/arg start <port>` | Start the server on a custom port (1-65535) |
| `/arg stop` | Stop the server |
| `/arg status` | Show the running state and the reachable LAN URLs |

The server stops automatically when you leave the world.

## How it works

- `ArgServer` binds a plain `ServerSocket` on `0.0.0.0:<port>` (no `com.sun.net.httpserver`
  dependency, so it also works in the Android Java runtime used by FCL).
- `GET /` or `GET /index.html` returns the built-in example page (`ExampleSite.HTML`).
- Any other path returns `404 Not Found`.
- After starting, the command reply lists the LAN addresses you can open from another device
  (for example `http://192.168.1.20:25566/`).

## Build output

```
ARG/build/libs/arg-1.0.0.jar
```

The root project's CI publishes this jar as the `ARG-Mod` artifact and copies it into `dist/`
alongside the main mod jar.
