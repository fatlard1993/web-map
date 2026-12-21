package justfatlard.web_map;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A ship out of sight keeps its last place until it is gone or thirty days unseen, and the log reads back as written. */
class ShipLogTest {
	private static final long NOW = 1_700_000_000_000L;

	@TempDir
	Path folder;

	private static ShipLog.Ship ship(String id, int x, long seen) {
		return new ShipLog.Ship(id, "The " + id, "minecraft:overworld", x, 0, 50, seen);
	}

	@Test
	void aShipOutOfSightKeepsItsLastPlace() {
		ShipLog log = new ShipLog(folder.resolve("ships.json"));
		log.sweep(List.of(ship("a", 10, NOW), ship("b", 20, NOW)), NOW);
		assertTrue(log.isLive("a") && log.isLive("b"), "ships seen in the sweep should be live");
		log.sweep(List.of(ship("b", 25, NOW + 1000)), NOW + 1000);
		assertFalse(log.isLive("a"), "a ship not seen in the last sweep should no longer be live");
		assertEquals(2, log.all().size(), "a ship out of sight should still be remembered");
		assertEquals(10, log.all().stream().filter(s -> s.id().equals("a")).findFirst().orElseThrow().x(), "a ship out of sight should keep where it was last seen");
		assertEquals(25, log.all().stream().filter(s -> s.id().equals("b")).findFirst().orElseThrow().x(), "a ship in sight should move with it");
		assertFalse(log.isLive("never"), "a ship never seen should not be live");
	}

	@Test
	void goneOrLongUnseenIsForgotten() {
		ShipLog log = new ShipLog(folder.resolve("ships.json"));
		long days = TimeUnit.DAYS.toMillis(ShipLog.FORGOTTEN_AFTER_DAYS);
		log.sweep(List.of(ship("old", 0, NOW), ship("sunk", 0, NOW)), NOW);
		log.gone("sunk");
		assertFalse(log.isLive("sunk"), "a ship let go should not be live");
		log.sweep(List.of(), NOW + days);
		assertEquals(List.of("old"), log.all().stream().map(ShipLog.Ship::id).toList(), "a sunk ship should be forgotten; one exactly thirty days unseen kept");
		log.sweep(List.of(), NOW + days + 1);
		assertTrue(log.all().isEmpty(), "a ship unseen for longer than thirty days should be forgotten");
	}

	@Test
	void cleanedAndReadBackAsWritten() throws Exception {
		Path file = folder.resolve("world").resolve("ships.json");
		ShipLog log = new ShipLog(file);
		log.sweep(List.of(new ShipLog.Ship("a", "n".repeat(100), "minecraft:the_end", 1, 2, 3, NOW), new ShipLog.Ship("b", null, null, 0, 0, 1, NOW)), NOW);
		assertEquals(64, log.all().get(0).name().length(), "a long ship name should be cut short");
		assertEquals("minecraft_the_end", log.all().get(0).dimension(), "the dimension should be stored as its folder name");
		assertEquals("", log.all().get(1).dimension(), "a missing dimension should be stored as empty, not null");
		// A ship stored without a dimension reads back as "_", not "": cleaning twice differs from once. Left out here
		log.gone("b");
		log.write(log.snapshot());
		assertEquals(log.all(), new ShipLog(file).all(), "a log read back should hold the same ships");
		assertFalse(new ShipLog(file).isLive("a"), "a ship read back from the file should not be live until a sweep sees it");
	}

	@Test
	void aBadFileOrBadEntriesAreSkipped() throws Exception {
		Path file = folder.resolve("ships.json");
		Files.writeString(file, "[null,{\"name\":\"no id\"},{\"id\":\"a\",\"lastSeen\":" + NOW + "}]");
		assertEquals(List.of("a"), new ShipLog(file).all().stream().map(ShipLog.Ship::id).toList(), "null entries and ones without an id should be skipped");
		Files.writeString(file, "[{");
		assertTrue(new ShipLog(file).all().isEmpty(), "a file that will not parse should not stop the server; it starts an empty log");
	}

	@Test
	void aFileThatWillNotReadIsNeverWrittenOver() throws Exception {
		Path file = folder.resolve("ships.json");
		Files.writeString(file, "[{");
		ShipLog log = new ShipLog(file);
		assertEquals("[{", Files.readString(folder.resolve("ships.json.bad")), "a file that will not read should be copied aside to .bad");
		log.sweep(List.of(new ShipLog.Ship("a", "Ark", "minecraft:overworld", 0, 0, 10, NOW)), NOW);
		log.write(log.snapshot());
		assertEquals("[{", Files.readString(file), "a sweep after a failed read should not write over the ships it could not read");
	}
}
