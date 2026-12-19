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
            // Drain the remaining request headers so the client sees a clean response.
            String header;
            while ((header = in.readLine()) != null && !header.isEmpty()) {
                // ignore
            }
            String path = "/";
            String[] parts = requestLine.split(" ");
            if (parts.length >= 2) {
                path = parts[1];
                int q = path.indexOf('?');
                if (q >= 0) path = path.substring(0, q);
            }
            boolean isPage = "/".equals(path) || "/index.html".equals(path);
            byte[] body = (isPage ? ExampleSite.HTML : "404 Not Found").getBytes(StandardCharsets.UTF_8);
            String type = isPage ? "text/html; charset=utf-8" : "text/plain; charset=utf-8";
            String response = "HTTP/1.1 " + (isPage ? "200 OK" : "404 Not Found") + "\r\n"
                    + "Content-Type: " + type + "\r\n"
                    + "Content-Length: " + body.length + "\r\n"
                    + "Cache-Control: no-store\r\n"
                    + "Connection: close\r\n"
                    + "\r\n";
            OutputStream out = c.getOutputStream();
            out.write(response.getBytes(StandardCharsets.US_ASCII));
            out.write(body);
            out.flush();
        } catch (IOException ignored) {
        }
    }
}