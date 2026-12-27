package justfatlard.web_map;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.CleanupMode;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Drawing an area on the page, in a real Chromium given real mouse and touch input. Skipped where
 * there is no browser: WEB_MAP_BROWSER, one on the path, or Playwright's headless shell.
 */
class DrawingTest {
	private static final Path PAGE = Path.of(System.getProperty("web-map.page"));
	private static final String META = """
		{"spawn":{"dimension":"minecraft_overworld","x":0,"z":0},"layers":["signs","areas","glued"],
		"dimensions":["minecraft_overworld","minecraft_the_nether"],
		"ids":{"minecraft_overworld":"minecraft:overworld","minecraft_the_nether":"minecraft:the_nether"}}""";
	/** Two signs close enough to share a stack, whose lines zoom in when clicked. */
	private static final String MARKERS = """
		{"signs":[{"dimension":"minecraft_overworld","x":-200,"z":-100,"text":"First sign"},
		{"dimension":"minecraft_overworld","x":-198,"z":-98,"text":"Second sign"}]}""";
	private static final Map<String, String> TYPES = Map.of("html", "text/html", "js", "text/javascript", "css", "text/css",
		"json", "application/json", "png", "image/png");

	@TempDir(cleanup = CleanupMode.NEVER)
	Path profile;
	private HttpServer http;
	private Process process;
	private WebSocket socket;
	private int sent;
	private final Map<Integer, CompletableFuture<JsonObject>> answers = new ConcurrentHashMap<>();

	@BeforeEach
	void open() throws Exception {
		Path browser = browser();
		Assumptions.assumeTrue(browser != null, "no Chromium to open the page in");
		http = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		http.createContext("/", exchange -> {
			try (exchange) {
				String name = exchange.getRequestURI().getPath().substring(1);
				byte[] body = switch (name) {
					case "meta.json" -> META.getBytes(StandardCharsets.UTF_8);
					case "markers.json" -> MARKERS.getBytes(StandardCharsets.UTF_8);
					default -> Files.isRegularFile(PAGE.resolve(name)) ? Files.readAllBytes(PAGE.resolve(name)) : null;
				};
				if (body == null) {
					exchange.sendResponseHeaders(404, -1);
					return;
				}
				exchange.getResponseHeaders().set("Content-Type",
					TYPES.getOrDefault(name.substring(name.lastIndexOf('.') + 1), "application/octet-stream"));
				exchange.sendResponseHeaders(200, body.length);
				exchange.getResponseBody().write(body);
			}
		});
		http.start();
		process = new ProcessBuilder(browser.toString(), "--headless", "--no-sandbox", "--remote-debugging-port=0",
			"--window-size=1000,800", "--user-data-dir=" + profile, "about:blank")
			.redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
		Path opened = profile.resolve("DevToolsActivePort");
		until("the browser to start", () -> Files.exists(opened) && Files.readAllLines(opened).size() >= 2);
		HttpClient client = HttpClient.newHttpClient();
		String targets = client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + Files.readAllLines(opened).getFirst()
			+ "/json/list")).build(), HttpResponse.BodyHandlers.ofString()).body();
		String address = null;
		for (var target : JsonParser.parseString(targets).getAsJsonArray()) {
			if (target.getAsJsonObject().get("type").getAsString().equals("page")) {
				address = target.getAsJsonObject().get("webSocketDebuggerUrl").getAsString();
			}
		}
		socket = client.newWebSocketBuilder().buildAsync(URI.create(address), new Answers()).get(10, TimeUnit.SECONDS);
		send("Emulation.setDeviceMetricsOverride", "{'width':1000,'height':800,'deviceScaleFactor':1,'mobile':false}");
		send("Emulation.setTouchEmulationEnabled", "{'enabled':true,'maxTouchPoints':2}");
		send("Page.navigate", "{'url':'http://127.0.0.1:" + http.getAddress().getPort() + "/index.html#minecraft_overworld/0/0/4'}");
		until("the page to show the signs", () -> evaluate("document.querySelectorAll('.stack .line').length").equals("2"));
	}

	@AfterEach
	void close() throws Exception {
		if (socket != null) socket.abort();
		if (process != null) process.destroyForcibly().waitFor(10, TimeUnit.SECONDS);
		if (http != null) http.stop(0);
	}

	@Test
	void draggingTheMouseDrawsTheBoxAndHandsOverItsCommand() throws Exception {
		evaluate("navigator.clipboard.writeText = async text => { window.copied = text; }");
		press(".select-glue");
		String view = view();
		mouse("mousePressed", 300, 500);
		for (int i = 1; i <= 10; i++) mouse("mouseMoved", 300 + 20 * i, 500 + 10 * i);
		assertEquals("201 by 101 blocks", evaluate("document.getElementById('drawing')?.textContent"), "the size should be told while dragging");
		mouse("mouseReleased", 500, 600);
		assertBox("201 by 101 blocks, x -199 to 1, z 101 to 201");
		assertEquals(view, view(), "the map should stay put while drawing on it");
		assertEquals("", evaluate("getSelection()"), "a drag should not select the page's text");
		evaluate("[...document.querySelectorAll('.spot button')].find(b => b.textContent === 'Copy /kragle').click()");
		assertEquals("/execute in minecraft:overworld run kragle columns -199 101 1 201", evaluate("window.copied"));
	}

	@Test
	void draggingAFingerDrawsTheBox() throws Exception {
		press(".select-glue");
		String view = view();
		touch("touchStart", 300, 500);
		for (int i = 1; i <= 10; i++) touch("touchMove", 300 + 20 * i, 500 + 10 * i);
		touch("touchEnd");
		assertBox("201 by 101 blocks, x -199 to 1, z 101 to 201");
		assertEquals(view, view(), "the map should stay put while drawing on it");
	}

	@Test
	void draggingWithTheAreaToolSnapsToChunks() throws Exception {
		press(".select-area");
		mouse("mousePressed", 300, 500);
		mouse("mouseMoved", 400, 550);
		mouse("mouseReleased", 500, 600);
		assertBox("14 by 7 chunks, x -208 to 15, z 96 to 207");
	}

	@Test
	void twoFingersZoomTheMapAndDrawNothing() throws Exception {
		press(".select-glue");
		String view = view();
		touch("touchStart", 480, 400);
		touch("touchMove", 470, 400);
		touch("touchStart", 470, 400, 530, 400);
		for (int i = 1; i <= 10; i++) {
			touch("touchMove", 470 - 20 * i, 400, 530 + 20 * i, 400);
			Thread.sleep(20);
		}
		touch("touchEnd");
		until("the pinch to zoom", () -> !view().equals(view));
		assertEquals("0", evaluate("document.querySelectorAll('.leaflet-overlay-pane path').length"), "a pinch should leave no box");
		assertEquals("", popup());
	}

	@Test
	void twoTapsAreTwoCornersAndNeverAZoom() throws Exception {
		press(".select-glue");
		String view = view();
		tap(300, 500);
		tap(500, 600);
		assertBox("201 by 101 blocks, x -199 to 1, z 101 to 201");
		Thread.sleep(500);
		assertEquals(view, view(), "the second tap should not zoom the map");
	}

	@Test
	void aNameOnTheMapDoesNotCatchTheClick() throws Exception {
		press(".select-glue");
		String view = view();
		// On the first sign's name, thirty blocks right of its dot
		click(330, 300);
		click(500, 600);
		assertBox("171 by 301 blocks, x -169 to 1, z -99 to 201");
		assertEquals(view, view(), "a click on a name should not move the map while drawing");
	}

	@Test
	void aNameOnTheMapDoesNotCatchTheRuler() throws Exception {
		press(".measure");
		String view = view();
		click(330, 300);
		Thread.sleep(500);
		assertEquals(view, view(), "a click on a name should not move the map while measuring");
		assertEquals("1", evaluate("document.querySelectorAll('.leaflet-overlay-pane path[stroke=\"#ffd23f\"][fill=\"#ffd23f\"]').length"));
	}

	@Test
	void switchingDimensionLetsGoOfTheBox() throws Exception {
		press(".select-glue");
		click(300, 500);
		click(500, 600);
		assertBox("201 by 101 blocks, x -199 to 1, z 101 to 201");
		evaluate("document.querySelectorAll('.leaflet-control-layers-base input')[1].click()");
		until("the Nether", () -> view().contains("nether"));
		Thread.sleep(500);
		assertEquals("", popup(), "a box drawn in the overworld should not offer a command for the Nether");
	}

	@Test
	void whenTheToolIsOffDraggingMovesTheMapAgain() throws Exception {
		press(".select-glue");
		press(".select-glue");
		String view = view();
		mouse("mousePressed", 300, 500);
		for (int i = 1; i <= 10; i++) mouse("mouseMoved", 300 + 20 * i, 500);
		mouse("mouseReleased", 500, 500);
		until("the map to move", () -> !view().equals(view));
		assertNotEquals(view, view());
	}

	/** The view opens with block 1, 1 at its middle, 500 across and 400 down, a pixel to a block. */
	private void assertBox(String heading) throws Exception {
		until("the box's popup", () -> !popup().isEmpty());
		assertTrue(popup().startsWith(heading), "expected " + heading + ", got " + popup());
	}

	private String popup() throws Exception {
		return evaluate("[...document.querySelectorAll('.leaflet-popup:not([style*=\"opacity: 0\"]) .leaflet-popup-content')].map(p => p.innerText).join()");
	}

	private String view() throws Exception {
		return evaluate("location.hash + ' ' + map.getCenter() + ' ' + map.getZoom() + ' ' + dimension");
	}

	private void press(String selector) throws Exception {
		evaluate("document.querySelector('" + selector + "').click()");
	}

	private void click(int x, int y) throws Exception {
		mouse("mouseMoved", x, y);
		mouse("mousePressed", x, y);
		mouse("mouseReleased", x, y);
	}

	private void tap(int x, int y) throws Exception {
		touch("touchStart", x, y);
		touch("touchEnd");
	}

	private void mouse(String type, int x, int y) throws Exception {
		send("Input.dispatchMouseEvent", "{'type':'" + type + "','x':" + x + ",'y':" + y + ",'button':'left','clickCount':1,'buttons':"
			+ (type.equals("mouseReleased") ? 0 : 1) + "}");
	}

	private void touch(String type, int... spots) throws Exception {
		StringBuilder points = new StringBuilder();
		for (int i = 0; i < spots.length; i += 2) {
			points.append(i > 0 ? "," : "").append("{'x':" + spots[i] + ",'y':" + spots[i + 1] + ",'id':" + i / 2 + "}");
		}
		send("Input.dispatchTouchEvent", "{'type':'" + type + "','touchPoints':[" + points + "]}");
	}

	private String evaluate(String script) throws Exception {
		JsonObject params = new JsonObject();
		params.addProperty("expression", "String(" + script + ")");
		JsonObject answer = send("Runtime.evaluate", params);
		if (answer.has("exceptionDetails")) throw new AssertionError(script + ": " + answer.get("exceptionDetails"));
		return answer.getAsJsonObject("result").get("value").getAsString();
	}

	private JsonObject send(String method, String params) throws Exception {
		return send(method, JsonParser.parseString(params.replace('\'', '"')).getAsJsonObject());
	}

	private JsonObject send(String method, JsonObject params) throws Exception {
		JsonObject message = new JsonObject();
		message.addProperty("id", ++sent);
		message.addProperty("method", method);
		message.add("params", params);
		CompletableFuture<JsonObject> answer = new CompletableFuture<>();
		answers.put(sent, answer);
		socket.sendText(message.toString(), true);
		JsonObject got = answer.get(20, TimeUnit.SECONDS);
		if (got.has("error")) throw new AssertionError(method + ": " + got.get("error"));
		return got.getAsJsonObject("result");
	}

	private final class Answers implements WebSocket.Listener {
		private final StringBuilder text = new StringBuilder();

		@Override
		public CompletionStage<?> onText(WebSocket from, CharSequence data, boolean last) {
			text.append(data);
			if (last) {
				JsonObject message = JsonParser.parseString(text.toString()).getAsJsonObject();
				text.setLength(0);
				if (message.has("id")) answers.remove(message.get("id").getAsInt()).complete(message);
			}
			from.request(1);
			return null;
		}
	}

	private interface Check {
		boolean holds() throws Exception;
	}

	private static void until(String what, Check check) throws Exception {
		long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
		while (!check.holds()) {
			if (System.nanoTime() > end) throw new AssertionError("waited 20 seconds for " + what);
			Thread.sleep(50);
		}
	}

	private static Path browser() throws IOException {
		String asked = System.getenv("WEB_MAP_BROWSER");
		if (asked != null && !asked.isBlank()) return Path.of(asked);
		for (String dir : System.getenv().getOrDefault("PATH", "").split(java.io.File.pathSeparator)) {
			for (String name : List.of("chromium", "chromium-browser", "google-chrome", "google-chrome-stable", "headless_shell")) {
				Path path = Path.of(dir.isEmpty() ? "." : dir, name);
				if (Files.isExecutable(path)) return path;
			}
		}
		Path playwright = Path.of(System.getProperty("user.home"), ".cache/ms-playwright");
		if (!Files.isDirectory(playwright)) return null;
		try (Stream<Path> found = Files.list(playwright)) {
			return found.map(dir -> dir.resolve("chrome-linux/headless_shell")).filter(Files::isExecutable).findFirst().orElse(null);
		}
	}
}
