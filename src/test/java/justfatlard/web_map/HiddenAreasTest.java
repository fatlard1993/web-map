package justfatlard.web_map;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A hidden area always covers its radius, only in its own dimension, the same way every time, and its shortcuts agree with chunk-by-chunk checks. */
class HiddenAreasTest {
	private static final String OVERWORLD = "minecraft:overworld", FOLDER = "minecraft_overworld";

	private static HiddenAreas.Area area(String name, int x, int z, int radius) {
		return new HiddenAreas.Area(name, OVERWORLD, x, z, radius);
	}

	@Test
	void everyBlockWithinTheRadiusIsHidden() {
		for (long seed = 0; seed < 20; seed++) {
			for (HiddenAreas.Area area : List.of(area("base", 0, 0, 40), area("vault", -1234, 5678, 7), area("x", 100, -100, 1))) {
				HiddenAreas areas = new HiddenAreas(List.of(area), seed);
				for (int dx = -area.radius; dx <= area.radius; dx++) {
					for (int dz = -area.radius; dz <= area.radius; dz++) {
						if (Math.hypot(dx, dz) > area.radius) continue;
						assertTrue(areas.coversBlock(FOLDER, area.x + dx, area.z + dz),
							area.name + " with seed " + seed + " left a block " + dx + "," + dz + " from its spot on show");
					}
				}
			}
		}
	}

	@Test
	void onlyInItsOwnDimension() {
		HiddenAreas areas = new HiddenAreas(List.of(area("base", 0, 0, 40)), 1);
		assertTrue(areas.coversBlock(FOLDER, 0, 0), "the spot itself should be hidden");
		assertFalse(areas.coversBlock("minecraft_the_nether", 0, 0), "the same spot in another dimension should be on show");
		assertFalse(areas.coversBlock(FOLDER, 5000, 5000), "a spot far away should be on show");
	}

	@Test
	void incompleteAreasHideNothing() {
		List<HiddenAreas.Area> broken = new ArrayList<>();
		broken.add(null);
		broken.add(new HiddenAreas.Area(null, OVERWORLD, 0, 0, 40));
		broken.add(new HiddenAreas.Area("x", null, 0, 0, 40));
		broken.add(area("zero", 0, 0, 0));
		broken.add(area("negative", 0, 0, -5));
		assertTrue(new HiddenAreas(broken, 1).isEmpty(), "an area missing its name, dimension or a radius should hide nothing");
		assertTrue(HiddenAreas.NONE.isEmpty(), "NONE should hide nothing");
	}

	@Test
	void theSameShapeEveryTimeButNotForEveryWorld() {
		HiddenAreas.Area base = area("base", 300, -200, 60);
		Set<Long> first = covered(new HiddenAreas(List.of(base), 99)), again = covered(new HiddenAreas(List.of(base), 99));
		assertEquals(first, again, "the same area in the same world should hide the same chunks every time");
		assertNotEquals(first, covered(new HiddenAreas(List.of(base), 100)), "another world's seed should give another shape");
		assertNotEquals(first, covered(new HiddenAreas(List.of(area("other", 300, -200, 60)), 99)), "another name should give another shape");
	}

	@Test
	void overlapsAgreesWithCheckingEveryChunk() {
		for (long seed = 0; seed < 10; seed++) {
			HiddenAreas areas = new HiddenAreas(List.of(area("base", 0, 0, 80)), seed);
			// A thin strip of chunks marching outward: overlaps should find exactly what covers finds
			for (int chunk = -40; chunk <= 40; chunk++) {
				boolean any = false;
				for (int z = -2; z <= 2; z++) any |= areas.covers(FOLDER, chunk, z);
				assertEquals(any, areas.overlaps(FOLDER, chunk * 16, -32, chunk * 16 + 15, 47),
					"with seed " + seed + ", overlaps disagreed with the chunks themselves at chunk " + chunk);
			}
			assertFalse(areas.overlaps("minecraft_the_nether", -1000, -1000, 1000, 1000), "overlaps should only look in the area's own dimension");
		}
	}

	@Test
	void forEachChunkVisitsEveryCoveredChunkOnce() throws Exception {
		for (long seed = 0; seed < 10; seed++) {
			HiddenAreas areas = new HiddenAreas(List.of(area("base", 500, 500, 100)), seed);
			Set<Long> visited = new HashSet<>();
			areas.forEachChunk((folder, rx, rz) -> true, (folder, x, z) -> {
				assertEquals(FOLDER, folder, "a chunk should be visited in its area's dimension");
				assertTrue(visited.add(key(x, z)), "chunk " + x + "," + z + " was visited twice");
			}, () -> {});
			assertEquals(covered(areas), visited, "with seed " + seed + ", the chunks visited should be exactly those covered");
		}
	}

	@Test
	void forEachChunkSkipsRegionsTheFilterRefuses() throws Exception {
		HiddenAreas areas = new HiddenAreas(List.of(area("base", 0, 0, 100)), 3);
		int[] regions = {0};
		areas.forEachChunk((folder, rx, rz) -> rx == 0 && rz == 0, (folder, x, z) ->
			assertTrue(x >= 0 && x < 32 && z >= 0 && z < 32, "chunk " + x + "," + z + " is outside the only region let through"), () -> regions[0]++);
		assertEquals(1, regions[0], "after-region should run once for the one region visited");
	}

	/** Every covered chunk in a window wide enough for any area these tests make. */
	private static Set<Long> covered(HiddenAreas areas) {
		Set<Long> covered = new HashSet<>();
		for (int x = -100; x <= 100; x++) for (int z = -100; z <= 100; z++) if (areas.covers(FOLDER, x, z)) covered.add(key(x, z));
		return covered;
	}

	private static long key(int x, int z) {
		return (long) x << 32 | z & 0xFFFFFFFFL;
	}
}
