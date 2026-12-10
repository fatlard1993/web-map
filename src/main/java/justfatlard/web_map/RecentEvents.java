package justfatlard.web_map;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * What just happened worth a look: an explosion, a raid's first horn, a boss arriving or falling.
 * Each is kept {@link #LASTS_MILLIS}, and one of the same kind close to another still remembered joins
 * it, so a run of TNT is one mark with a count rather than a trail of them. Never saved: a restart
 * forgets them, as it would ten minutes later anyway. Server thread only.
 */
final class RecentEvents {
	static final long LASTS_MILLIS = TimeUnit.MINUTES.toMillis(10);
	/** Two of a kind within this many blocks of each other, across, are one mark. */
	static final int SAME_PLACE = 48;
	/** The most marks kept at once, the oldest dropped first, so a griefer's TNT field cannot grow the list without end. */
	static final int MOST = 64;
	/** The most times one mark counts; past it the count stops, which is plenty to say "a lot". */
	static final int MOST_TIMES = 99;

	static final String EXPLOSION = "explosion", RAID = "raid", BOSS = "boss";

	/** A mark: what and where, and when each of the times it happened was, oldest first. */
	static final class Event {
		final String kind, text, dimension;
		final int x, y, z;
		final List<Long> times = new ArrayList<>();

		Event(String kind, String text, String dimension, int x, int y, int z) {
			this.kind = kind;
			this.text = text;
			this.dimension = dimension;
			this.x = x;
			this.y = y;
			this.z = z;
		}
	}

	/** One mark as the page sees it: how many times it is known to have happened, and the latest. */
	record Shown(String kind, String text, String dimension, int x, int y, int z, int count, long time) {}

	private final List<Event> events = new ArrayList<>();

	void happened(String kind, String text, String dimension, int x, int y, int z, long now) {
		forget(now);
		for (Event event : events) {
			if (!event.kind.equals(kind) || !event.text.equals(text) || !event.dimension.equals(dimension)) continue;
			if (Math.abs(event.x - x) > SAME_PLACE || Math.abs(event.z - z) > SAME_PLACE) continue;
			if (event.times.size() < MOST_TIMES) event.times.add(now);
			else {
				event.times.removeFirst();
				event.times.add(now);
			}
			return;
		}
		Event event = new Event(kind, text, dimension, x, y, z);
		event.times.add(now);
		events.add(event);
		if (events.size() > MOST) events.removeFirst();
	}

	/**
	 * What may be shown now: only what happened at least {@code delayMillis} ago, as players are shown,
	 * so a mark cannot say where someone is this moment, and nothing older than {@link #LASTS_MILLIS}.
	 */
	List<Shown> shown(long now, long delayMillis) {
		forget(now);
		long shownUpTo = now - Math.max(0, delayMillis);
		List<Shown> shown = new ArrayList<>();
		for (Event event : events) {
			int count = 0;
			long latest = 0;
			for (long time : event.times) {
				if (time > shownUpTo) continue;
				count++;
				latest = Math.max(latest, time);
			}
			if (count > 0) shown.add(new Shown(event.kind, event.text, event.dimension, event.x, event.y, event.z, count, latest));
		}
		return shown;
	}

	private void forget(long now) {
		long cutoff = now - LASTS_MILLIS;
		for (Iterator<Event> it = events.iterator(); it.hasNext(); ) {
			Event event = it.next();
			event.times.removeIf(time -> time < cutoff);
			if (event.times.isEmpty()) it.remove();
		}
	}
}
