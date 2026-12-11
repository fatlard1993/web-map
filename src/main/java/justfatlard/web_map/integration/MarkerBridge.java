package justfatlard.web_map.integration;

import justfatlard.pandorical.api.MapMarker;
import justfatlard.pandorical.api.PandoricalApi;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * Pandorical's map markers, both ways (15.47.0 and later). What this map shows of its own, homes,
 * villages, signs and beacons, goes out for other maps, the minimap among them; its hidden areas hide
 * every map's markers; and markers other mods publish that this map has no layer of its own for come
 * back in, so a new kind is on the page without this mod knowing it.
 */
public final class MarkerBridge {
	public static final String NAMESPACE = "web-map-justfatlard";

	/** Kinds this map draws in a layer of its own, from the mod itself: not drawn a second time. */
	private static final Set<String> DRAWN_ALREADY = Set.of(
		"tp-me-plz:shared_place", "player-portals-justfatlard:portal", "big-boats-justfatlard:ship", "redstone-photography:photo");

	/** One of this map's markers as it goes out, {@code about} the player it would give away, or null. */
	public record Pin(String layer, String id, ResourceKey<Level> dimension, int x, int z, String label, UUID about) {}

	/** A marker another mod published, with its kind's name and colour. */
	public record Other(String kind, String kindName, ResourceKey<Level> dimension, int x, int z, String label, int color) {}

	public interface Hider {
		boolean hides(ResourceKey<Level> dimension, int x, int z);
	}

	private static boolean registered;

	private MarkerBridge() {}

	/**
	 * Once a JVM: the sources and the hider read whatever map is running through these, so a second
	 * world does not stack a second hider.
	 */
	public static synchronized void register(Function<String, List<Pin>> pins, Hider hider) {
		if (registered) return;
		registered = true;
		publish("home", "Homes", 0xFFFF7A59, "minecraft:red_banner", pins);
		publish("village", "Villages", 0xFF7BD389, "minecraft:plains_village", pins);
		publish("sign", "Map signs", 0xFFD9A85B, "minecraft:orange_banner", pins);
		publish("beacon", "Beacons", 0xFF7FF3FF, null, pins);
		PandoricalApi.maps().hideMarkers(hider::hides);
	}

	private static void publish(String layer, String name, int color, String icon, Function<String, List<Pin>> pins) {
		String kind = NAMESPACE + ":" + layer;
		PandoricalApi.maps().markers(new MapMarker.Kind(kind, name, color, icon), server -> {
			List<MapMarker> out = new ArrayList<>();
			for (Pin pin : pins.apply(layer)) {
				MapMarker marker = MapMarker.at(kind, pin.id(), pin.dimension(), pin.x(), pin.z(), pin.label());
				out.add(pin.about() == null ? marker : marker.about(pin.about()));
			}
			return out;
		});
	}

	/** The markers this map has asked to be told about again: its own, after it has gathered them. */
	public static void changed() {
		for (String layer : List.of("home", "village", "sign", "beacon")) PandoricalApi.maps().markersChanged(NAMESPACE + ":" + layer);
	}

	/** Every marker anyone may see that no layer here draws already: on the server thread. */
	public static List<Other> others(MinecraftServer server) {
		List<Other> out = new ArrayList<>();
		for (MapMarker marker : PandoricalApi.maps().markersForEveryone(server)) {
			if (marker.kind().startsWith(NAMESPACE + ":") || DRAWN_ALREADY.contains(marker.kind())) continue;
			MapMarker.Kind kind = PandoricalApi.maps().markerKind(marker.kind());
			int color = marker.color() != 0 ? marker.color() : kind != null ? kind.color() : 0xFFCCCCCC;
			out.add(new Other(marker.kind(), kind != null ? kind.name() : marker.kind(), marker.dimension(), marker.x(), marker.z(),
				marker.label(), color));
		}
		return out;
	}
}
