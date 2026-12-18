package justfatlard.web_map;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.stream.Stream;

/**
 * The map's picture is of a web page, which a game test cannot take: this draws a stretch of a
 * generated world, with a few map signs on it, and leaves the page it wrote in
 * {@code build/web-map-showcase/} to be opened in a browser and pictured there. The readme's is a
 * 1150 by 860 window on {@code index.html#minecraft_overworld/0/0/5}, two pixels a block, which the
 * drawn square just fills, with the first visit's hint about blank areas dismissed.
 *
 * <p>Only when asked, with {@code WEB_MAP_SHOWCASE=1} in the environment: the client tests here are
 * Fabric's own, not the suite's, so {@code -Ppictures} does not reach them, and drawing five hundred
 * blocks square is several minutes no ordinary run should spend.
 */
public final class Showcase implements FabricClientGameTest {
	private static final long SEED = 20261218L;
	/** Chunks either side of spawn kept loaded, so they are drawn: 32 across, 512 blocks. */
	private static final int REACH = 16;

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
			// Forceload takes at most 256 chunks a time: four quarters of sixteen by sixteen, on chunk
			// lines, since a quarter off them spans seventeen and is refused into chat.
			int cx = (x >> 4) * 16, cz = (z >> 4) * 16;
			server.runCommand("forceload add %d %d %d %d".formatted(cx - r, cz - r, cx - 1, cz - 1));
			server.runCommand("forceload add %d %d %d %d".formatted(cx, cz - r, cx + r - 1, cz - 1));
			server.runCommand("forceload add %d %d %d %d".formatted(cx - r, cz, cx - 1, cz + r - 1));
			server.runCommand("forceload add %d %d %d %d".formatted(cx, cz, cx + r - 1, cz + r - 1));
			sign(server, x + 40, z - 60, "Old Mill");
			sign(server, x - 90, z + 30, "Lookout");
			sign(server, x + 10, z + 110, "Sheep Farm");

			Path page = world.getWorldSave().getSaveDirectory().resolve("web-map-page");
			waitForQuiet(context, page.resolve("tiles"));
			Path out = Path.of("").toAbsolutePath().getParent().getParent().resolve("web-map-showcase");
			copy(page, out);
			System.out.println("[web-map test] the page is in " + out + ", centred on " + x + " " + z);
		}
	}

	/** A [map] sign standing on the ground at a column: a marker on the page, named by its second line. */
	private static void sign(TestServerContext server, int x, int z, String name) {
		server.runCommand(("execute positioned %d 0 %d positioned over motion_blocking_no_leaves run "
			+ "setblock ~ ~ ~ minecraft:oak_sign{front_text:{messages:[\"[map]\",\"%s\",\"\",\"\"]}}").formatted(x, z, name));
	}

	/**
	 * Until the tiles under {@code tiles} have stopped growing for half a minute: everything loaded is
	 * drawn. By their size, not their times: water and leaves keep redrawing a loaded tile, so its
	 * time never stands still, while what it shows has stopped changing.
	 */
	private static void waitForQuiet(ClientGameTestContext context, Path tiles) {
		long last = -1;
		int still = 0;
		for (int waited = 0; still < 30 * 20; waited += 20) {
			if (waited > 20 * 60 * 15) throw new AssertionError("the map was still being drawn after fifteen minutes");
			context.waitTicks(20);
			long now = drawn(tiles);
			still = now == last && now > 0 ? still + 20 : 0;
			last = now;
		}
	}

	private static long drawn(Path folder) {
		if (!Files.isDirectory(folder)) return 0;
		try (Stream<Path> files = Files.walk(folder)) {
			return files.mapToLong(p -> p.toFile().length()).sum();
		} catch (IOException e) {
			return 0;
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
}
