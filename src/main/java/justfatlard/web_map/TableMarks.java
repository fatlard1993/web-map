package justfatlard.web_map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import justfatlard.pandorical.api.TileMapMarks;
import justfatlard.pandorical.api.TileMapMarks.Mark;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/**
 * The marks on the map at a cartography table, made from the very lists the page is given, so the table
 * can never show what the page leaves off. Photos, deaths, events and areas stay on the page alone.
 */
final class TableMarks {
	private TableMarks() {}

	private static final int WHITE = 0xFFFFFFFF;

	/** By prop, in the order they are drawn and keep their names. */
	static Map<String, String> of(JsonObject markers, String folder) {
		Map<String, String> out = new LinkedHashMap<>();
		List<Mark> spawn = new ArrayList<>();
		if (markers.get("spawn") instanceof JsonObject at && here(at, folder)) spawn.add(mark(at, "target_point", WHITE, "Spawn"));
		put(out, "1_spawn", spawn);
		put(out, "2_homes", list(markers, "homes", folder, e -> mark(e, "red_banner", 0xFFFF7A59, text(e, "name", "Someone") + "'s home")));
		put(out, "3_villages", list(markers, "villages", folder, e -> mark(e, "plains_village", 0xFF7BD389, text(e, "name", "Village"))));
		put(out, "4_places", list(markers, "places", folder, e -> mark(e, "pink_banner", 0xFFFF9DE2, text(e, "name", "Shared place"))));
		put(out, "5_ships", list(markers, "ships", folder, e -> mark(e, "blue_banner", 0xFF6FC3FF, text(e, "name", "Ship"))));
		put(out, "6_portals", portals(markers, folder));
		put(out, "7_beacons", list(markers, "beacons", folder, e -> mark(e, "light_blue_banner", 0xFF7FF3FF, text(e, "name", "Beacon"))));
		put(out, "8_signs", list(markers, "signs", folder, e -> mark(e, "orange_banner", 0xFFD9A85B, text(e, "text", ""))));
		put(out, "9_others", list(markers, "others", folder, e -> mark(e, null, color(e), text(e, "name", text(e, "kind", "")))));
		return out;
	}

	/** @param faces the player by this name whose face to draw, or null for somebody no longer here */
	static String players(JsonArray players, String folder, String viewer, Function<String, UUID> faces) {
		List<Mark> out = new ArrayList<>();
		for (JsonElement element : players) {
			JsonObject player = element.getAsJsonObject();
			String name = player.get("name").getAsString();
			UUID face = faces.apply(name);
			// The viewer has an arrow of their own, where they are now
			if (!here(player, folder) || name.equals(viewer) || face == null) continue;
			out.add(Mark.face(player.get("x").getAsInt(), player.get("z").getAsInt(), face, name));
		}
		return TileMapMarks.encode(out);
	}

	/** Each end that is in this dimension; a mark says where a far end is only when it is somewhere else. */
	private static List<Mark> portals(JsonObject markers, String folder) {
		List<Mark> out = new ArrayList<>();
		if (!(markers.get("portals") instanceof JsonArray links)) return out;
		for (JsonElement element : links) {
			JsonObject link = element.getAsJsonObject();
			for (String end : List.of("from", "to")) {
				JsonObject at = link.getAsJsonObject(end);
				if (at.has("dimension") && here(at, folder)) out.add(mark(at, "purple_banner", color(link), text(link, "name", "Portal")));
			}
		}
		return out;
	}

	private static void put(Map<String, String> out, String name, List<Mark> marks) {
		out.put(name, TileMapMarks.encode(marks));
	}

	private static List<Mark> list(JsonObject markers, String layer, String folder, Function<JsonObject, Mark> make) {
		List<Mark> out = new ArrayList<>();
		if (!(markers.get(layer) instanceof JsonArray list)) return out;
		for (JsonElement element : list) if (here(element.getAsJsonObject(), folder)) out.add(make.apply(element.getAsJsonObject()));
		return out;
	}

	private static boolean here(JsonObject at, String folder) {
		return folder.equals(at.get("dimension").getAsString());
	}

	private static Mark mark(JsonObject at, String icon, int color, String label) {
		return Mark.icon(at.get("x").getAsInt(), at.get("z").getAsInt(), icon == null ? null : "minecraft:" + icon, color, label);
	}

	private static String text(JsonObject from, String key, String otherwise) {
		return from.has(key) && !from.get(key).isJsonNull() ? from.get(key).getAsString() : otherwise;
	}

	private static int color(JsonObject from) {
		try {
			return 0xFF000000 | Integer.parseInt(text(from, "color", "#cccccc").substring(1), 16);
		} catch (RuntimeException unreadable) {
			return 0xFFCCCCCC;
		}
	}
}
