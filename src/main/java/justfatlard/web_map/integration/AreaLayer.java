package justfatlard.web_map.integration;

import justfatlard.area_rewind.api.AreaRewindApi;

import java.util.ArrayList;
import java.util.List;

/** The areas marked with Area Rewind, and which of them have a reset or restore waiting for a restart. */
public final class AreaLayer {
	private AreaLayer() {}

	/** An area in blocks, edges included: {@code queued} is "reset" or "restore", or null. */
	public record Area(String name, String dimension, int minX, int minZ, int maxX, int maxZ, String queued) {}

	public static List<Area> areas() {
		List<AreaRewindApi.QueuedJob> queued = AreaRewindApi.queued();
		List<Area> out = new ArrayList<>();
		for (AreaRewindApi.MarkedArea area : AreaRewindApi.areas()) {
			String waiting = queued.stream().filter(job -> job.area().name().equalsIgnoreCase(area.name())).map(AreaRewindApi.QueuedJob::kind).reduce((first, last) -> last).orElse(null);
			out.add(new Area(area.name(), area.dimension(), area.minChunkX() * 16, area.minChunkZ() * 16,
				area.maxChunkX() * 16 + 15, area.maxChunkZ() * 16 + 15, waiting));
		}
		return out;
	}
}
