package justfatlard.web_map.integration;

import justfatlard.kragle.api.KragleApi;
import net.minecraft.server.MinecraftServer;

import java.util.List;

/** The areas glued whole with Kragle's /kragle, and who they belong to. */
public final class GlueLayer {
	private GlueLayer() {}

	/** An area in blocks, edges included, seen from above. */
	public record Area(String dimension, int minX, int minZ, int maxX, int maxZ, int minY, int maxY, List<String> owners) {}

	public static List<Area> areas(MinecraftServer server) {
		return KragleApi.areas(server).stream().map(area -> new Area(area.dimension(), area.minX(), area.minZ(),
			area.maxX(), area.maxZ(), area.minY(), area.maxY(), area.owners())).toList();
	}
}
