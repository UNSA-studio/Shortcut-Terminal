package unknownsignal.arg;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;

/**
 * A tiny LAN HTTP server built on a plain {@link ServerSocket}.
 *
 * <p>Deliberately avoids {@code com.sun.net.httpserver} (an optional JDK module that is not
 * guaranteed to exist in every runtime a mod may load into). It serves exactly one page — the
 * example site — on {@code /} and {@code /index.html}; everything else is 404.</p>
 */
public final class ArgServer {
    /** Default listening port. */
    public static final int DEFAULT_PORT = 25566;

    private static ServerSocket socket;
    private static Thread acceptThread;
    private static int boundPort = -1;

    private ArgServer() {}

    public static synchronized String start(int port) {
        if (socket != null) {
            return "ARG server is already running on port " + boundPort
                    + " — visit http://" + firstLanAddress() + ":" + boundPort + "/";
        }
        if (port < 1 || port > 65535) {
            return "ARG: invalid port " + port + " (must be 1-65535)";
        }
        try {
            ServerSocket candidate = new ServerSocket();
            candidate.setReuseAddress(true);
            candidate.bind(new InetSocketAddress("0.0.0.0", port), 16);
            socket = candidate;
            boundPort = port;
            acceptThread = new Thread(() -> acceptLoop(candidate), "ARG-HTTP-Accept");
            acceptThread.setDaemon(true);
            acceptThread.start();
            return "ARG server listening on 0.0.0.0:" + port
                    + " — open http://" + firstLanAddress() + ":" + port + "/ from another device";
        } catch (IOException e) {
            return "ARG: failed to bind port " + port + " (" + e.getMessage() + ")";
        }
    }

    public static synchronized String stop() {
        if (socket == null) return "ARG server is not running";
        int p = boundPort;
        try {
            socket.close();
        } catch (IOException ignored) {
        }
        socket = null;
        acceptThread = null;
        boundPort = -1;
        return "ARG server stopped (was port " + p + ")";
    }

    public static synchronized boolean isRunning() {
        return socket != null;
    }

    public static synchronized int port() {
        return boundPort;
    }

    public static String status() {
        if (socket == null) return "ARG server: stopped";
        StringBuilder sb = new StringBuilder();
        sb.append("ARG server: running on 0.0.0.0:").append(boundPort).append('\n');
        sb.append("Local access: http://127.0.0.1:").append(boundPort).append("/\n");
        for (String address : lanAddresses()) {
            sb.append("LAN access:   http://").append(address).append(':').append(boundPort).append('/').append('\n');
        }
        return sb.toString().trim();
    }

    /** All non-loopback IPv4 addresses of this machine, for printing reachable URLs. */
    public static List<String> lanAddresses() {
        List<String> result = new ArrayList<>();
        try {
            Enumeration<NetworkInterface> nics = NetworkInterface.getNetworkInterfaces();
            while (nics != null && nics.hasMoreElements()) {
                NetworkInterface nic = nics.nextElement();
                if (!nic.isUp() || nic.isLoopback()) continue;
                Enumeration<InetAddress> addresses = nic.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    InetAddress addr = addresses.nextElement();
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress()) {
                        result.add(addr.getHostAddress());
                    }
                }
            }
        } catch (Exception ignored) {
        }
        if (result.isEmpty()) result.add("127.0.0.1");
        return result;
    }

    private static String firstLanAddress() {
        return lanAddresses().get(0);
    }

    private static void acceptLoop(ServerSocket server) {
        while (!server.isClosed()) {
            try {
                Socket client = server.accept();
                Thread handler = new Thread(() -> handle(client), "ARG-HTTP-Conn");
                handler.setDaemon(true);
                handler.start();
            } catch (IOException e) {
                if (server.isClosed()) return;
            }
        }
    }

    private static void handle(Socket client) {
        try (Socket c = client) {
            c.setSoTimeout(5000);
            BufferedReader in = new BufferedReader(
                    new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8));
            String requestLine = in.readLine();
            if (requestLine == null || requestLine.isEmpty()) return;
            // Read the remaining headers; remember Content-Length for POST bodies.
            String header;
            int contentLength = 0;
            while ((header = in.readLine()) != null && !header.isEmpty()) {
                String lower = header.toLowerCase();
                if (lower.startsWith("content-length:")) {
                    try { contentLength = Integer.parseInt(header.substring(15).trim()); }
                    catch (NumberFormatException ignored) { }
                }
            }
            String path = "/";
            String[] parts = requestLine.split(" ");
            String method = parts.length >= 1 ? parts[0] : "GET";
            if (parts.length >= 2) {
                path = parts[1];
                int q = path.indexOf('?');
                if (q >= 0) path = path.substring(0, q);
            }

            // ---- POST /api/run: terminal instruction from the web page -------------
            if ("POST".equals(method) && "/api/run".equals(path)) {
                char[] buf = new char[Math.max(0, contentLength)];
                int read = 0;
                while (read < buf.length) {
                    int n = in.read(buf, read, buf.length - read);
                    if (n < 0) break;
                    read += n;
                }
                String form = new String(buf, 0, read).intern();
                form = form; // chars are already UTF-8 decoded by the InputStreamReader
                String cmd = formParam(form, "cmd");
                String json = dispatchCommand(cmd);
                respond(c, 200, "application/json; charset=utf-8", json.getBytes(StandardCharsets.UTF_8));
                return;
            }

            boolean isPage = "/".equals(path) || "/index.html".equals(path);
            byte[] body = (isPage ? ExampleSite.HTML : "404 Not Found").getBytes(StandardCharsets.UTF_8);
            respond(c, isPage ? 200 : 404,
                    isPage ? "text/html; charset=utf-8" : "text/plain; charset=utf-8",
                    body);
        } catch (IOException ignored) {
        }
    }

    /** Executes one terminal instruction and returns the JSON payload for the page. */
    private static String dispatchCommand(String raw) {
        String cmd = raw == null ? "" : raw.trim();
        StringBuilder json = new StringBuilder("{\"ok\":");
        if (cmd.isEmpty()) {
            json.append("false,\"lines\":[\"ERR: empty instruction\"],\"status\":null}");
            return json.toString();
        }
        ArgBridge.Result result;
        if (cmd.equals("help")) {
            result = new ArgBridge.Result(true, List.of(
                    "msw {vanilla command} ur:sy|ad|use — run a server command",
                    "rd {name} — deploy a rover at world spawn",
                    "rc forward|back [blocks] | left|right [deg]",
                    "rc stc ±deg (lens pitch) | rtl ±deg (lens yaw)",
                    "rc thermal|uv|normal|lens | sonar on|off | power on|off | stop | status",
                    "fp nm:<name> ey:NO|YES [elt:<n>s|m] — fake player (list entry / materialized)",
                    "rec on|off|status — toggle the screen recorder (codec in config)",
                    "radio — broadcast a numbers-station burst",
                    "decode <shift> <text> | decode br <text> — Caesar cipher decoder"));
        } else if (cmd.startsWith("fp")) {
            String rest = cmd.length() > 2 ? cmd.substring(2).trim() : "";
            result = FakePlayers.parse(rest);
        } else if (cmd.startsWith("rec")) {
            String rest = cmd.length() > 3 ? cmd.substring(3).trim() : "";
            result = unknownsignal.arg.client.RecModeTerminal.parse(rest);
        } else if (cmd.startsWith("radio")) {
            result = unknownsignal.arg.item.NumbersRadioTerminal.broadcast();
        } else if (cmd.startsWith("decode")) {
            String rest = cmd.length() > 6 ? cmd.substring(6).trim() : "";
            result = unknownsignal.arg.item.CipherTerminal.parse(rest);
        } else if (cmd.startsWith("msw")) {
            String rest = cmd.length() > 3 ? cmd.substring(3).trim() : "";
            int perm = 0; // system level by default
            String command = rest;
            int ur = rest.indexOf("ur:");
            if (ur >= 0) {
                String level = rest.substring(ur + 3).trim().toLowerCase();
                perm = level.startsWith("sy") ? 0 : level.startsWith("ad") ? 1 : 2;
                command = rest.substring(0, ur).trim();
            }
            if (command.isEmpty()) {
                result = new ArgBridge.Result(false, List.of("ERR: msw needs a command — msw {command} ur:sy|ad|use"));
            } else {
                result = ArgBridge.runVanillaCommand(command, perm);
            }
        } else if (cmd.startsWith("rd")) {
            result = ArgBridge.deployRover();
        } else if (cmd.startsWith("rc")) {
            String instruction = cmd.length() > 2 ? cmd.substring(2).trim() : "";
            result = ArgBridge.remoteControl(instruction);
        } else {
            result = new ArgBridge.Result(false, List.of(
                    "ERR: unknown instruction — start with msw / rd / rc (type help)"));
        }
        json.append(result.ok()).append(",\"lines\":[");
        for (int i = 0; i < result.lines().size(); i++) {
            if (i > 0) json.append(',');
            json.append('"').append(result.lines().get(i)
                    .replace("\\", "\\\\").replace("\"", "\\\"")).append('"');
        }
        json.append("],\"status\":").append(ArgBridge.roverStatusJson()).append('}');
        return json.toString();
    }

    /** Minimal x-www-form-urlencoded value extractor (only needs to handle the cmd field). */
    private static String formParam(String form, String name) {
        for (String pair : form.split("&")) {
            int eq = pair.indexOf('=');
            if (eq < 0) continue;
            if (!name.equals(pair.substring(0, eq))) continue;
            String v = pair.substring(eq + 1);
            // decode %xx and '+'
            StringBuilder sb = new StringBuilder(v.length());
            for (int i = 0; i < v.length(); i++) {
                char ch = v.charAt(i);
                if (ch == '+') sb.append(' ');
                else if (ch == '%' && i + 2 < v.length()) {
                    try {
                        sb.append((char) Integer.parseInt(v.substring(i + 1, i + 3), 16));
                        i += 2;
                    } catch (NumberFormatException ignored) { sb.append(ch); }
                } else sb.append(ch);
            }
            return sb.toString();
        }
        return "";
    }

    private static void respond(Socket c, int code, String type, byte[] body) throws IOException {
        String reason = code == 200 ? "OK" : code == 404 ? "Not Found" : "Error";
        String response = "HTTP/1.1 " + code + " " + reason + "\r\n"
                + "Content-Type: " + type + "\r\n"
                + "Content-Length: " + body.length + "\r\n"
                + "Cache-Control: no-store\r\n"
                + "Connection: close\r\n"
                + "\r\n";
        OutputStream out = c.getOutputStream();
        out.write(response.getBytes(StandardCharsets.US_ASCII));
        out.write(body);
        out.flush();
    }
}