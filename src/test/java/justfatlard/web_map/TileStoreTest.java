package justfatlard.web_map;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Chunks land in the right pixels of the right tile, blanking only writes what was drawn, and the floor zoom fits everything drawn. */
class TileStoreTest {
	private static final String DIM = "minecraft_overworld";
	private static final int RED = 0xFFFF0000;

	@TempDir
	Path root;

	private static int[] solid(int color) {
		int[] pixels = new int[256];
		Arrays.fill(pixels, color);
		return pixels;
	}

	private Path tile(int zoom, int x, int y) {
		return root.resolve(DIM).resolve(Integer.toString(zoom)).resolve(x + "_" + y + ".png");
	}

	@Test
	void aChunkIsPaintedIntoItsRegionsTile() throws Exception {
		TileStore store = new TileStore(root);
		// Chunk -1,33 is region -1,1, at the last column and the second row of chunks in it
		store.paint(DIM, -1, 33, solid(RED));
		assertTrue(store.hasRegion(DIM, -1, 1), "a region painted but not yet flushed should count as drawn");
		assertTrue(store.flush(), "a flush after painting should say it wrote something");
		BufferedImage image = ImageIO.read(tile(TileStore.NATIVE_ZOOM, -1, 1).toFile());
		assertEquals(RED, image.getRGB(31 * 16, 16), "the chunk's first pixel should be at its place in the tile");
		assertEquals(RED, image.getRGB(31 * 16 + 15, 31), "the chunk's last pixel should be at its place in the tile");
		assertEquals(0, image.getRGB(30 * 16 + 15, 16) >>> 24, "the chunk beside it should be left blank");
		for (int zoom = TileStore.NATIVE_ZOOM - 1; zoom >= 0; zoom--) {
			int x = Math.floorDiv(-1, 1 << (TileStore.NATIVE_ZOOM - zoom)), y = Math.floorDiv(1, 1 << (TileStore.NATIVE_ZOOM - zoom));
			assertTrue(Files.exists(tile(zoom, x, y)), "the zoomed-out tile at zoom " + zoom + " should be drawn");
		}
		assertFalse(store.flush(), "a second flush with nothing painted should write nothing");
	}

	@Test
	void anotherPaintKeepsWhatTheTileAlreadyHad() throws Exception {
		TileStore first = new TileStore(root);
		first.paint(DIM, 0, 0, solid(RED));
		first.flush();
		TileStore later = new TileStore(root);
		later.paint(DIM, 1, 0, solid(0xFF00FF00));
		later.flush();
		BufferedImage image = ImageIO.read(tile(TileStore.NATIVE_ZOOM, 0, 0).toFile());
		assertEquals(RED, image.getRGB(0, 0), "a chunk painted before should survive another chunk being painted into the same tile");
		assertEquals(0xFF00FF00, image.getRGB(16, 0), "the new chunk should be painted too");
	}

	@Test
	void blankingWritesOnlyWhereSomethingWasDrawn() throws Exception {
		TileStore store = new TileStore(root);
		store.erase(DIM, 0, 0);
		assertFalse(store.flush(), "blanking a chunk never drawn should write nothing");
		assertFalse(Files.exists(tile(TileStore.NATIVE_ZOOM, 0, 0)), "blanking a chunk never drawn should make no tile");

		store.paint(DIM, 0, 0, solid(RED));
		store.flush();
		store.erase(DIM, 1, 0);
		assertFalse(store.flush(), "blanking a chunk already blank should write nothing");

		store.erase(DIM, 0, 0);
		assertTrue(store.flush(), "blanking a drawn chunk should write its tile");
		assertEquals(0, ImageIO.read(tile(TileStore.NATIVE_ZOOM, 0, 0).toFile()).getRGB(5, 5) >>> 24, "the drawn chunk should now be blank");
	}

	@Test
	void theFloorFitsEverythingDrawnAroundTheOrigin() throws Exception {
		TileStore store = new TileStore(root);
		assertEquals(0, store.floor(DIM), "a dimension with nothing drawn should have floor 0");
		store.paint(DIM, 0, 0, solid(RED));
		store.paint(DIM, -16 * 32, -16 * 32, solid(RED));
		store.paint(DIM, 16 * 32 - 1, 16 * 32 - 1, solid(RED));
		assertEquals(0, store.floor(DIM), "regions -16 to 15 fit the four tiles around the origin at zoom 0");
		store.paint(DIM, 16 * 32, 0, solid(RED));
		assertEquals(-1, store.floor(DIM), "region 16 is outside zoom 0's four tiles, so the floor should go one deeper");
		store.paint(DIM, -17 * 32, 0, solid(RED));
		assertEquals(-1, store.floor(DIM), "region -17 still fits at zoom -1");
		store.paint(DIM, 0, 32 * 32, solid(RED));
		assertEquals(-2, store.floor(DIM), "region 32 needs zoom -2");
		store.paint(DIM, Integer.MAX_VALUE, 0, solid(RED));
		// The farthest chunk an int can name is in region 2^26 - 1, which first fits two to the 26th times zoomed out
		assertEquals(TileStore.NATIVE_ZOOM - 26, store.floor(DIM), "the farthest chunk there can be should still get a floor that fits it");
	}

	@Test
	void aDeeperFloorIsDrawnWhole() throws Exception {
		TileStore store = new TileStore(root);
		store.paint(DIM, -32, 0, solid(RED));
		store.flush();
		assertFalse(Files.exists(tile(-1, -1, 0)), "nothing should be drawn below the floor of 0");
		store.paint(DIM, 16 * 32, 0, solid(RED));
		store.flush();
		assertTrue(Files.exists(tile(-1, 0, 0)), "the new floor's tile above the painted chunk should be drawn");
		assertTrue(Files.exists(tile(-1, -1, 0)), "the new floor's tile above earlier work, off the painted line, should be drawn too");
	}

	@Test
	void settleReadsWhatIsOnDiskAndIgnoresStrangeFolders() throws Exception {
		TileStore before = new TileStore(root);
		before.paint(DIM, 16 * 32, 0, solid(RED));
		before.flush();
		Files.createDirectories(root.resolve("Not\"Ours").resolve(Integer.toString(TileStore.NATIVE_ZOOM)));
		Files.writeString(root.resolve("Not\"Ours").resolve(Integer.toString(TileStore.NATIVE_ZOOM)).resolve("0_0.png"), "x");
		Files.writeString(root.resolve(DIM).resolve(Integer.toString(TileStore.NATIVE_ZOOM)).resolve("99999999999_0.png"), "x");

		TileStore after = new TileStore(root);
		after.settle();
		assertEquals("{\"" + DIM + "\":{\"x0\":8192,\"z0\":0,\"x1\":8704,\"z1\":512,\"floor\":-1}}", after.extentsJson(),
			"a fresh store should read back the drawn extent, skip a folder it could not have named and a tile name too big to be its own");
	}
}
