package justfatlard.web_map;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Each player's last three deaths are kept for thirty days, cleaned on the way in, and read back as written. */
class DeathLogTest {
	private static final long NOW = 1_700_000_000_000L;
	private static final String STEVE = UUID.nameUUIDFromBytes("steve".getBytes()).toString();
	private static final String ALEX = UUID.nameUUIDFromBytes("alex".getBytes()).toString();

	@TempDir
	Path folder;

	private static DeathLog.Death death(String player, String name, int x, long time) {
		return new DeathLog.Death(player, name, "minecraft:overworld", x, 64, 0, null, time);
	}

	@Test
	void eachPlayerKeepsOnlyTheirLastFew() {
		DeathLog log = new DeathLog(folder.resolve("deaths.json"));
		log.died(death(ALEX, "Alex", 100, NOW));
		for (int i = 0; i < DeathLog.KEPT_EACH + 2; i++) log.died(death(STEVE, "Steve", i, NOW + i));
		List<DeathLog.Death> all = log.all(NOW + 100);
		assertEquals(List.of(2, 3, 4), all.stream().filter(d -> d.player().equals(STEVE)).map(DeathLog.Death::x).toList(),
			"Steve should keep only his latest deaths, oldest first");
		assertEquals(1, all.stream().filter(d -> d.player().equals(ALEX)).count(), "Steve dying should not push out Alex's death");
	}

	@Test
	void forgottenAfterTheirDays() {
		DeathLog log = new DeathLog(folder.resolve("deaths.json"));
		long days = TimeUnit.DAYS.toMillis(DeathLog.FORGOTTEN_AFTER_DAYS);
		log.died(death(STEVE, "Steve", 1, NOW - days));
		log.died(death(ALEX, "Alex", 2, NOW - days - 1));
		List<DeathLog.Death> all = log.all(NOW);
		assertEquals(1, all.size(), "a death exactly thirty days old should be kept, an older one forgotten");
		assertEquals(STEVE, all.getFirst().player(), "the one kept should be the one just inside its days");
	}

	@Test
	void cleanedOnTheWayIn() {
		DeathLog log = new DeathLog(folder.resolve("deaths.json"));
		log.died(new DeathLog.Death(STEVE, "Steve", "minecraft:the_nether", 0, 0, 0, "x".repeat(500), NOW));
		log.died(new DeathLog.Death(ALEX, "Alex", null, 0, 0, 0, null, NOW));
		List<DeathLog.Death> all = log.all(NOW);
		assertEquals("minecraft_the_nether", all.get(0).dimension(), "the dimension should be stored as its folder name");
		assertEquals(200, all.get(0).message().length(), "a long death message should be cut short");
		assertEquals("", all.get(1).dimension(), "a missing dimension should be stored as empty, not null");
		assertNull(all.get(1).message(), "a missing message should stay missing");
	}

	@Test
	void readBackAsWritten() throws Exception {
		Path file = folder.resolve("sub").resolve("deaths.json");
		DeathLog log = new DeathLog(file);
		log.died(new DeathLog.Death(STEVE, "Steve", "minecraft:overworld", 1, 2, 3, "Steve fell <b>", NOW));
		log.write(log.snapshot());
		assertTrue(Files.readString(file).contains("<b>"), "the file should keep the message as written, not HTML-escaped");
		assertEquals(log.all(NOW), new DeathLog(file).all(NOW), "a log read back should hold the same deaths");
		assertTrue(Files.list(file.getParent()).noneMatch(p -> p.toString().endsWith(".tmp")), "no temporary file should be left behind");
	}

	@Test
	void aBadFileOrBadEntriesAreSkipped() throws Exception {
		Path file = folder.resolve("deaths.json");
		Files.writeString(file, "[{\"player\":\"not-a-uuid\",\"name\":\"X\",\"time\":" + NOW + "},"
			+ "{\"player\":\"" + STEVE + "\",\"time\":" + NOW + "},"
			+ "null,"
			+ "{\"player\":\"" + ALEX + "\",\"name\":\"Alex\",\"dimension\":\"minecraft:overworld\",\"time\":" + NOW + "}]");
		List<DeathLog.Death> all = new DeathLog(file).all(NOW);
		assertEquals(1, all.size(), "an entry with a player that is not a UUID, without a name, or null should be skipped");
		assertEquals("minecraft_overworld", all.getFirst().dimension(), "a dimension read from the file should be cleaned too");

		Files.writeString(file, "{not json");
		assertTrue(new DeathLog(file).all(NOW).isEmpty(), "a file that will not parse should not stop the server; it starts an empty log");
	}

	@Test
	void aFileThatWillNotReadIsNeverWrittenOver() throws Exception {
		Path file = folder.resolve("deaths.json");
		Files.writeString(file, "[{\"player\":");
		DeathLog log = new DeathLog(file);
		assertEquals("[{\"player\":", Files.readString(folder.resolve("deaths.json.bad")), "a file that will not read should be copied aside to .bad");
		log.died(new DeathLog.Death(STEVE, "Steve", "minecraft:overworld", 1, 2, 3, null, NOW));
		log.write(log.snapshot());
		assertEquals("[{\"player\":", Files.readString(file), "a death after a failed read should not write over the history it could not read");
	}

	@Test
	void aDeathWithoutADimensionReadsBackWithout() throws Exception {
		Path file = folder.resolve("deaths.json");
		DeathLog log = new DeathLog(file);
		log.died(new DeathLog.Death(STEVE, "Steve", null, 1, 2, 3, null, NOW));
		log.write(log.snapshot());
		assertEquals("", new DeathLog(file).all(NOW).getFirst().dimension(), "a death stored without a dimension should read back without one, not as \"_\"");
	}
}
