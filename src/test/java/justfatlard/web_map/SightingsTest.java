package justfatlard.web_map;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** A player's place is shown as it was the delay ago, never where they are now. */
class SightingsTest {

	@Test
	void nothingUntilTheDelayHasPassed() {
		Sightings<String> sightings = new Sightings<>();
		assertNull(sightings.see(0, "a", 100), "nothing seen the delay ago yet, so nothing should show");
		assertNull(sightings.see(99, "b", 100), "still nothing is the delay old");
		assertEquals("a", sightings.see(100, "c", 100), "what was seen exactly the delay ago should show");
	}

	@Test
	void theNewestOldEnoughSightingIsShown() {
		Sightings<String> sightings = new Sightings<>();
		sightings.see(0, "a", 100);
		sightings.see(50, "b", 100);
		sightings.see(80, "c", 100);
		assertEquals("b", sightings.see(150, "d", 100), "the newest sighting at least the delay old should show, not an older one");
		assertEquals("c", sightings.see(185, "e", 100), "the shown sighting should move on as time does");
	}

	@Test
	void noDelayShowsWhatIsSeenNow() {
		Sightings<String> sightings = new Sightings<>();
		sightings.see(0, "a", 0);
		assertEquals("b", sightings.see(10, "b", 0), "without a delay the sighting just made should show");
	}

	@Test
	void aLongerDelayAfterAShorterOneShowsNothingNewer() {
		Sightings<String> sightings = new Sightings<>();
		sightings.see(0, "a", 0);
		sightings.see(10, "b", 0);
		assertNull(sightings.see(20, "c", 100), "older sightings let go under a short delay should not come back as a later one under a long delay");
	}
}
