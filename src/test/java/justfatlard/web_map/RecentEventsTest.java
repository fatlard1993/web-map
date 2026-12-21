package justfatlard.web_map;

import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Events close together become one counted mark, show only once the delay has passed, and are forgotten after ten minutes. */
class RecentEventsTest {
	private static final long NOW = 1_000_000_000L;

	@Test
	void theSameKindNearbyJoinsOneMark() {
		RecentEvents events = new RecentEvents();
		events.happened(RecentEvents.EXPLOSION, "TNT", "overworld", 0, 64, 0, NOW);
		events.happened(RecentEvents.EXPLOSION, "TNT", "overworld", RecentEvents.SAME_PLACE, 60, -RecentEvents.SAME_PLACE, NOW + 1);
		List<RecentEvents.Shown> shown = events.shown(NOW + 1, 0);
		assertEquals(1, shown.size(), "two blasts within the same place's reach should be one mark");
		assertEquals(2, shown.getFirst().count(), "the one mark should count both blasts");
		assertEquals(NOW + 1, shown.getFirst().time(), "the mark should say when the latest blast was");
		assertEquals(0, shown.getFirst().x(), "the mark should stay where the first blast was");
	}

	@Test
	void farApartOrOfAnotherKindStaySeparate() {
		RecentEvents events = new RecentEvents();
		events.happened(RecentEvents.EXPLOSION, "TNT", "overworld", 0, 64, 0, NOW);
		events.happened(RecentEvents.EXPLOSION, "TNT", "overworld", RecentEvents.SAME_PLACE + 1, 64, 0, NOW);
		events.happened(RecentEvents.EXPLOSION, "TNT", "overworld", 0, 64, RecentEvents.SAME_PLACE + 1, NOW);
		events.happened(RecentEvents.EXPLOSION, "Creeper", "overworld", 0, 64, 0, NOW);
		events.happened(RecentEvents.RAID, "TNT", "overworld", 0, 64, 0, NOW);
		events.happened(RecentEvents.EXPLOSION, "TNT", "the_nether", 0, 64, 0, NOW);
		assertEquals(6, events.shown(NOW, 0).size(), "blasts too far apart, of another cause, kind or dimension should each be their own mark");
	}

	@Test
	void nothingShowsBeforeItsDelay() {
		RecentEvents events = new RecentEvents();
		events.happened(RecentEvents.BOSS, "Wither", "overworld", 0, 64, 0, NOW);
		assertTrue(events.shown(NOW + 29_999, 30_000).isEmpty(), "a mark should not show before the players' delay has passed");
		assertEquals(1, events.shown(NOW + 30_000, 30_000).size(), "a mark should show once the delay has passed");
	}

	@Test
	void theCountShowsOnlyWhatIsPastTheDelay() {
		RecentEvents events = new RecentEvents();
		events.happened(RecentEvents.EXPLOSION, "TNT", "overworld", 0, 64, 0, NOW);
		events.happened(RecentEvents.EXPLOSION, "TNT", "overworld", 0, 64, 0, NOW + 20_000);
		RecentEvents.Shown shown = events.shown(NOW + 30_000, 30_000).getFirst();
		assertEquals(1, shown.count(), "a blast still inside the delay should not be counted yet");
		assertEquals(NOW, shown.time(), "the time shown should be the latest blast past the delay");
	}

	@Test
	void forgottenAfterTheyLast() {
		RecentEvents events = new RecentEvents();
		events.happened(RecentEvents.EXPLOSION, "TNT", "overworld", 0, 64, 0, NOW);
		assertEquals(1, events.shown(NOW + RecentEvents.LASTS_MILLIS, 0).size(), "a mark should last its full ten minutes");
		assertTrue(events.shown(NOW + RecentEvents.LASTS_MILLIS + 1, 0).isEmpty(), "a mark should be forgotten once its time is up");
	}

	@Test
	void theCountStopsAtItsMost() {
		RecentEvents events = new RecentEvents();
		for (int i = 0; i < RecentEvents.MOST_TIMES + 20; i++) events.happened(RecentEvents.EXPLOSION, "TNT", "overworld", 0, 64, 0, NOW + i);
		RecentEvents.Shown shown = events.shown(NOW + 1000, 0).getFirst();
		assertEquals(RecentEvents.MOST_TIMES, shown.count(), "a mark should count no further than its most");
		assertEquals(NOW + RecentEvents.MOST_TIMES + 19, shown.time(), "a full mark should still move on to the latest blast");
	}

	@Test
	void theOldestMarkGoesWhenThereAreTooMany() {
		RecentEvents events = new RecentEvents();
		for (int i = 0; i <= RecentEvents.MOST; i++) events.happened(RecentEvents.EXPLOSION, "TNT", "overworld", i * 1000, 64, 0, NOW + i);
		List<RecentEvents.Shown> shown = events.shown(NOW + RecentEvents.MOST, 0);
		assertEquals(RecentEvents.MOST, shown.size(), "no more marks than the most should be kept");
		assertEquals(1000, shown.getFirst().x(), "the first mark made should be the one dropped");
	}
}
