package justfatlard.web_map;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * The map's picture is of a web page, which a game test cannot take itself: this draws a stretch
 * of a generated world, with a few map signs on it, copies the page it wrote to
 * {@code build/web-map-showcase/}, and has a headless Chromium picture it into
 * {@code screenshots/web-map.png}, as Pandorical's pictures land, for mc-shots. The picture is a
 * 1150 by 860 window on the middle of the drawn square at zoom 5, two pixels a block, which the
 * square just fills wherever the world's spawn lands, with the first visit's hint about blank areas
 * dismissed. Then {@link OtherMods} stages a ship, a pair of linked portals, a marked area and a
 * glued one in the same square, and the page is pictured again as {@code screenshots/web-map-layers.png}.
 * The browser is
 * {@code WEB_MAP_BROWSER} when set, else the first Chromium on the path or in Playwright's cache.
 *
 * <p>Only when asked, with {@code WEB_MAP_SHOWCASE=1} in the environment: the client tests here are
 * Fabric's own, not the suite's, so {@code -Ppictures} does not reach them, and drawing five hundred
 * blocks square is several minutes no ordinary run should spend.
 */
public final class Showcase implements FabricClientGameTest {
	private static final long SEED = 20261218L;
	/** Chunks either side of spawn kept loaded, so they are drawn: 36 across, 576 blocks, 1152 pixels at zoom 5. */
	private static final int REACH = 18;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getenv("WEB_MAP_SHOWCASE") == null) return;
		try (TestSingleplayerContext world = context.worldBuilder()
				.setUseConsistentSettings(false)
				.adjustSettings(creation -> {
					creation.setSeed(Long.toString(SEED));
					creation.setAllowCommands(true);
					creation.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
				})
				.create()) {
			TestServerContext server = world.getServer();
			world.getConnection().waitForChunksRender();
			BlockPos spawn = server.computeOnServer(s -> world.getConnection().getServerPlayer().blockPosition());
			int x = spawn.getX(), z = spawn.getZ(), r = REACH * 16;
			// Forceload takes at most 256 chunks a time: pieces of at most sixteen by sixteen, on chunk
			// lines, since one off them spans a chunk more and is refused into chat.
			int cx = (x >> 4) * 16, cz = (z >> 4) * 16;
			for (int fromX = cx - r; fromX < cx + r; fromX += 256) {
				for (int fromZ = cz - r; fromZ < cz + r; fromZ += 256) {
					server.runCommand("forceload add %d %d %d %d".formatted(fromX, fromZ,
						Math.min(fromX + 256, cx + r) - 1, Math.min(fromZ + 256, cz + r) - 1));
				}
			}
			sign(server, x + 40, z - 60, "Old Mill");
			sign(server, x - 90, z + 30, "Lookout");
			sign(server, x + 10, z + 110, "Sheep Farm");

			Path page = world.getWorldSave().getSaveDirectory().resolve("web-map-page");
			waitForQuiet(context, page.resolve("tiles"));
			Path out = Path.of("").toAbsolutePath().getParent().getParent().resolve("web-map-showcase");
			copy(page, out);
			System.out.println("[web-map test] the page is in " + out + ", the drawn square centred on " + cx + " " + cz);
			Path picture = out.getParent().getParent().resolve("screenshots/web-map.png");
			shoot(out, picture, "minecraft_overworld/%d/%d/5".formatted(cx, cz));
			System.out.println("[web-map test] the picture is " + picture);

			// The second picture: the same square with other mods' layers on it, a ship on the
			// water, a pair of linked portals, a marked area and a glued one.
			if (OtherMods.stage(context, world, cx, cz)) {
				waitForQuiet(context, page.resolve("tiles"));
				copy(page, out);
				Path layers = out.getParent().getParent().resolve("screenshots/web-map-layers.png");
				shoot(out, layers, "minecraft_overworld/%d/%d/5".formatted(cx, cz));
				System.out.println("[web-map test] the layers picture is " + layers);
			}
		}
	}

	/** A [map] sign standing on the ground at a column: a marker on the page, named by its second line. */
	private static void sign(TestServerContext server, int x, int z, String name) {
		server.runCommand(("execute positioned %d 0 %d positioned over motion_blocking_no_leaves run "
			+ "setblock ~ ~ ~ minecraft:oak_sign{front_text:{messages:[\"[map]\",\"%s\",\"\",\"\"]}}").formatted(x, z, name));
	}

	/**
	 * Until no tile has been added under {@code tiles} for half a minute, and their sizes together
	 * have moved by less than {@link #JITTER} bytes in it: everything loaded is drawn. Not by their
	 * times, nor by sizes standing exactly still: water and leaves keep redrawing a loaded tile, which
	 * keeps its time fresh and moves its size by a few bytes each time, while a chunk newly drawn into
	 * a tile adds hundreds. Measured from the start of the still stretch, so a slow creep cannot add
	 * up unseen.
	 */
	private static void waitForQuiet(ClientGameTestContext context, Path tiles) {
		long[] since = {-1, -1};
		int still = 0;
		for (int waited = 0; still < 30 * 20; waited += 20) {
			if (waited > 20 * 60 * 15) throw new AssertionError("the map was still being drawn after fifteen minutes");
			context.waitTicks(20);
			long[] now = drawn(tiles);
			if (now[0] > 0 && now[0] == since[0] && Math.abs(now[1] - since[1]) < JITTER) {
				still += 20;
			} else {
				since = now;
				still = 0;
			}
		}
	}

	/** More than a redraw moves a tile's size, less than a chunk drawn for the first time adds. */
	private static final long JITTER = 256;

	/**
	 * How many tiles, and their sizes together. Only the finished pictures: a tile is written beside
	 * itself as a .tmp first, which comes and goes with every redraw.
	 */
	private static long[] drawn(Path folder) {
		if (!Files.isDirectory(folder)) return new long[] {0, 0};
		try (Stream<Path> files = Files.walk(folder)) {
			long[] count = {0, 0};
			files.filter(p -> p.getFileName().toString().endsWith(".png")).forEach(p -> {
				count[0]++;
				count[1] += p.toFile().length();
			});
			return count;
		} catch (IOException | java.io.UncheckedIOException e) {
			// A .tmp moved away under the walk: this look counts as a change, and the next one is whole.
			return new long[] {-1, -1};
		}
	}

	private static void copy(Path from, Path to) {
		try {
			if (Files.exists(to)) {
				try (Stream<Path> old = Files.walk(to)) {
					old.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
				}
			}
			try (Stream<Path> files = Files.walk(from)) {
				for (Path file : (Iterable<Path>) files::iterator) {
					Path target = to.resolve(from.relativize(file).toString());
					if (Files.isDirectory(file)) Files.createDirectories(target);
					else Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
				}
			}
		} catch (IOException e) {
			throw new AssertionError("could not copy the page to " + to, e);
		}
	}

	/** A same-origin page that dismisses the first visit's hint, as a returning visitor has, then opens the view. */
	private static String shootPage(String view) {
		return "<!doctype html><script>localStorage.setItem('web-map hint dismissed', 'true');"
			+ " location.replace('index.html#" + view + "');</script>";
	}

	private static final Map<String, String> TYPES = Map.of("html", "text/html", "js", "text/javascript",
		"css", "text/css", "json", "application/json", "png", "image/png", "svg", "image/svg+xml");

	/** Serves the copied page on loopback, as the mod serves it, and has the browser picture it. */
	private static void shoot(Path page, Path picture, String view) {
		Path browser = browser();
		Path profile = null;
		HttpServer http = null;
		try {
			http = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
			http.createContext("/", exchange -> {
				try (exchange) {
					String path = exchange.getRequestURI().getPath().substring(1);
					byte[] body;
					String name = path.isEmpty() ? "index.html" : path;
					if (name.equals("shoot.html")) {
						body = shootPage(view).getBytes(StandardCharsets.UTF_8);
					} else {
						Path file = page.resolve(name).normalize();
						if (!file.startsWith(page) || !Files.isRegularFile(file)) {
							exchange.sendResponseHeaders(404, -1);
							return;
						}
						body = Files.readAllBytes(file);
					}
					String type = TYPES.getOrDefault(name.substring(name.lastIndexOf('.') + 1), "application/octet-stream");
					exchange.getResponseHeaders().set("Content-Type", type);
					exchange.sendResponseHeaders(200, body.length);
					try (OutputStream response = exchange.getResponseBody()) {
						response.write(body);
					}
				}
			});
			http.start();
			profile = Files.createTempDirectory("web-map-showcase-browser");
			Files.createDirectories(picture.getParent());
			Files.deleteIfExists(picture);
			// No sandbox: Ubuntu's AppArmor refuses Chromium's, and the only page it opens is this one, on loopback.
			List<String> command = new ArrayList<>(List.of(browser.toString(), "--headless", "--no-sandbox", "--hide-scrollbars",
				"--window-size=1150,860", "--virtual-time-budget=15000", "--user-data-dir=" + profile,
				"--screenshot=" + picture, "http://127.0.0.1:" + http.getAddress().getPort() + "/shoot.html"));
			Path log = profile.resolve("browser.log");
			Process process = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(log.toFile()).start();
			if (!process.waitFor(2, TimeUnit.MINUTES)) {
				process.destroyForcibly();
				throw new AssertionError(browser + " did not picture the page in two minutes");
			}
			if (process.exitValue() != 0 || !Files.isRegularFile(picture)) {
				throw new AssertionError(browser + " did not picture the page (exit " + process.exitValue() + "):\n"
					+ Files.readString(log).strip());
			}
		} catch (IOException e) {
			throw new AssertionError("could not picture the page in " + page, e);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new AssertionError("interrupted picturing the page", e);
		} finally {
			if (http != null) http.stop(0);
			if (profile != null) delete(profile);
		}
	}

	private static final List<String> BROWSERS = List.of("chromium", "chromium-browser", "google-chrome", "google-chrome-stable", "headless_shell");

	private static Path browser() {
		String asked = System.getenv("WEB_MAP_BROWSER");
		if (asked != null && !asked.isBlank()) {
			Path path = Path.of(asked);
			if (!Files.isExecutable(path)) throw new AssertionError("WEB_MAP_BROWSER is " + asked + ", which is not a program");
			return path;
		}
		for (String dir : System.getenv().getOrDefault("PATH", "").split(java.io.File.pathSeparator)) {
			if (dir.isEmpty()) continue;
			for (String name : BROWSERS) {
				Path path = Path.of(dir, name);
				if (Files.isExecutable(path)) return path;
			}
		}
		Path playwright = Path.of(System.getProperty("user.home"), ".cache/ms-playwright");
		if (Files.isDirectory(playwright)) {
			try (Stream<Path> found = Files.list(playwright)) {
				// The headless shell first: the full Chromium wants desktop libraries a server may lack.
				for (Path dir : found.sorted(Comparator.comparing((Path p) -> !p.getFileName().toString().startsWith("chromium_headless_shell"))
						.thenComparing(Comparator.reverseOrder())).toList()) {
					for (Path path : List.of(dir.resolve("chrome-linux/headless_shell"), dir.resolve("chrome-linux/chrome"))) {
						if (Files.isExecutable(path)) return path;
					}
				}
			} catch (IOException ignored) {
				// Not found there, then; said below.
			}
		}
		throw new AssertionError("the page is copied, but there is no browser to picture it: set WEB_MAP_BROWSER to a Chromium,"
			+ " or put one of " + String.join(", ", BROWSERS) + " on the path, or install Playwright's in " + playwright);
	}

	private static void delete(Path folder) {
		try (Stream<Path> old = Files.walk(folder)) {
			old.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
		} catch (IOException ignored) {
			// A temporary folder left behind is the system's to clear.
		}
	}
}
