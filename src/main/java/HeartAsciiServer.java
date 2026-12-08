import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.channels.FileChannel;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Small Java 17+ static web server for the Loveme HTML page and original MP4.
 * Supports byte-range responses so mobile browsers can seek in the video.
 */
public final class HeartAsciiServer {
    private static final Path WEB_ROOT = Path.of("public").toAbsolutePath().normalize();
    private static final Pattern RANGE = Pattern.compile("bytes=(\\d*)-(\\d*)");

    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8080;
        if (!Files.isDirectory(WEB_ROOT)) {
            throw new IllegalStateException("Cannot find public/ folder. Run this class from the project root.");
        }
        HttpServer server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
        server.createContext("/", HeartAsciiServer::serve);
        server.setExecutor(Executors.newFixedThreadPool(Math.max(4, Runtime.getRuntime().availableProcessors())));
        server.start();
        System.out.println("Loveme is running:");
        System.out.println("  Local:   http://localhost:" + port);
        System.out.println("  Network: http://<this-computer-LAN-IP>:" + port);
        System.out.println("Press Ctrl+C to stop.");
    }

    private static void serve(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        if (!method.equals("GET") && !method.equals("HEAD")) {
            exchange.getResponseHeaders().set("Allow", "GET, HEAD");
            sendText(exchange, 405, "Method not allowed");
            return;
        }

        String rawPath = exchange.getRequestURI().getRawPath();
        String decoded = URLDecoder.decode(rawPath, StandardCharsets.UTF_8);
        if (decoded.equals("/")) decoded = "/index.html";
        Path file = WEB_ROOT.resolve(decoded.substring(1)).normalize();
        if (!file.startsWith(WEB_ROOT) || !Files.isRegularFile(file)) {
            sendText(exchange, 404, "Not found");
            return;
        }

        long size = Files.size(file);
        String mime = contentType(file);
        Headers headers = exchange.getResponseHeaders();
        headers.set("Content-Type", mime);
        headers.set("X-Content-Type-Options", "nosniff");
        headers.set("Accept-Ranges", "bytes");
        headers.set("Cache-Control", file.getFileName().toString().endsWith(".mp4")
                ? "public, max-age=3600" : "no-cache");

        long start = 0;
        long end = size - 1;
        int status = 200;
        String rangeHeader = exchange.getRequestHeaders().getFirst("Range");
        if (rangeHeader != null) {
            Matcher matcher = RANGE.matcher(rangeHeader.trim());
            if (!matcher.matches()) {
                headers.set("Content-Range", "bytes */" + size);
                exchange.sendResponseHeaders(416, -1);
                exchange.close();
                return;
            }
            String first = matcher.group(1);
            String last = matcher.group(2);
            if (first.isEmpty()) {
                long suffix = Long.parseLong(last);
                start = Math.max(0, size - suffix);
            } else {
                start = Long.parseLong(first);
                if (!last.isEmpty()) end = Math.min(end, Long.parseLong(last));
            }
            if (start >= size || end < start) {
                headers.set("Content-Range", "bytes */" + size);
                exchange.sendResponseHeaders(416, -1);
                exchange.close();
                return;
            }
            status = 206;
            headers.set("Content-Range", "bytes " + start + "-" + end + "/" + size);
        }

        long length = end - start + 1;
        if (method.equals("HEAD")) {
            headers.set("Content-Length", Long.toString(length));
            exchange.sendResponseHeaders(status, -1);
            exchange.close();
            return;
        }

        exchange.sendResponseHeaders(status, length);
        try (FileChannel channel = FileChannel.open(file, StandardOpenOption.READ);
             OutputStream output = exchange.getResponseBody()) {
            channel.position(start);
            long remaining = length;
            java.nio.ByteBuffer buffer = java.nio.ByteBuffer.allocate(64 * 1024);
            while (remaining > 0) {
                buffer.clear();
                buffer.limit((int) Math.min(buffer.capacity(), remaining));
                int read = channel.read(buffer);
                if (read < 0) break;
                output.write(buffer.array(), 0, read);
                remaining -= read;
            }
        } catch (IOException clientDisconnected) {
            // Browsers commonly close a video range request after buffering enough data.
        } finally {
            exchange.close();
        }
    }

    private static String contentType(Path file) throws IOException {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        if (name.endsWith(".html")) return "text/html; charset=utf-8";
        if (name.endsWith(".css")) return "text/css; charset=utf-8";
        if (name.endsWith(".js")) return "text/javascript; charset=utf-8";
        if (name.endsWith(".mp4")) return "video/mp4";
        if (name.endsWith(".mp3")) return "audio/mpeg";
        if (name.endsWith(".m4a")) return "audio/mp4";
        if (name.endsWith(".ogg")) return "audio/ogg";
        if (name.endsWith(".wav")) return "audio/wav";
        if (name.endsWith(".png")) return "image/png";
        if (name.endsWith(".jpg") || name.endsWith(".jpeg")) return "image/jpeg";
        if (name.endsWith(".svg")) return "image/svg+xml";
        return Files.probeContentType(file) == null ? "application/octet-stream" : Files.probeContentType(file);
    }

    private static void sendText(HttpExchange exchange, int status, String text) throws IOException {
        byte[] body = text.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        exchange.sendResponseHeaders(status, body.length);
        try (OutputStream out = exchange.getResponseBody()) { out.write(body); }
        exchange.close();
    }
}