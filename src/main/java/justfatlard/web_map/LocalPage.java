package justfatlard.web_map;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.BindException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Serves the page in a world of one's own, where no web server stands in front of it: a browser
 * won't let a page opened from disk read its own files. Only this machine can reach it, and only
 * the page's folder can be asked for.
 */
final class LocalPage {
	/** Tried first, so a link kept from an earlier visit still opens; any free port if it is taken. */
	private static final int PORT = 8100;
	private static final Map<String, String> TYPES = Map.of(
		"html", "text/html; charset=utf-8", "js", "text/javascript; charset=utf-8", "css", "text/css; charset=utf-8",
		"json", "application/json", "png", "image/png", "webp", "image/webp", "svg", "image/svg+xml");

	private final Path root;
	private final HttpServer server;
	private final ExecutorService threads;

	LocalPage(Path root) throws IOException {
		this.root = root.toAbsolutePath().normalize();
		this.server = bind();
		this.threads = Executors.newFixedThreadPool(2, runnable -> {
			Thread thread = new Thread(runnable, "web-map page");
			thread.setDaemon(true);
			return thread;
		});
		server.createContext("/", this::answer);
		server.setExecutor(threads);
		server.start();
	}

	private static HttpServer bind() throws IOException {
		InetAddress loopback = InetAddress.getLoopbackAddress();
		try {
			return HttpServer.create(new InetSocketAddress(loopback, PORT), 0);
		} catch (BindException taken) {
			return HttpServer.create(new InetSocketAddress(loopback, 0), 0);
		}
	}

	String address() {
		return "http://127.0.0.1:" + server.getAddress().getPort() + "/";
	}

	void stop() {
		server.stop(0);
		threads.shutdownNow();
	}

	private void answer(HttpExchange exchange) throws IOException {
		try (exchange) {
			String method = exchange.getRequestMethod();
			if (!method.equals("GET") && !method.equals("HEAD")) {
				exchange.sendResponseHeaders(405, -1);
				return;
			}
			Path file = find(exchange.getRequestURI().getPath());
			if (file == null) {
				exchange.sendResponseHeaders(404, -1);
				return;
			}
			String name = file.getFileName().toString();
			String extension = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
			exchange.getResponseHeaders().set("Content-Type", TYPES.getOrDefault(extension, "application/octet-stream"));
			exchange.getResponseHeaders().set("Cache-Control", "no-cache");
			byte[] body = Files.readAllBytes(file);
			if (method.equals("HEAD")) {
				exchange.sendResponseHeaders(200, -1);
				return;
			}
			exchange.sendResponseHeaders(200, body.length);
			try (OutputStream out = exchange.getResponseBody()) {
				out.write(body);
			}
		}
	}

	/** The file a decoded request path names inside the page's folder, or null. */
	private Path find(String path) {
		if (path == null || path.indexOf('\0') >= 0) return null;
		String name = path.startsWith("/") ? path.substring(1) : path;
		if (name.isEmpty()) name = "index.html";
		Path file;
		try {
			file = root.resolve(name).normalize();
		} catch (RuntimeException invalid) {
			return null;
		}
		if (!file.startsWith(root) || !Files.isRegularFile(file)) return null;
		return file;
	}
}
