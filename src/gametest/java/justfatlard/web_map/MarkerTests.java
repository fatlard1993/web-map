package justfatlard.web_map;

import justfatlard.pandorical.api.MapMarker;
import justfatlard.pandorical.api.PandoricalApi;
import justfatlard.web_map.integration.MarkerBridge;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Pandorical's map markers, both ways: what this map shows goes out as kinds of its own, and what other
 * mods publish comes back for the "Marked by other mods" layer, only what everyone may see and nothing
 * this map already draws in a layer of its own.
 */
public class MarkerTests {
	private static final String CAMP = "web-map-gametest:camp";

	@GameTest
	public void marksGoOutAndComeBack(GameTestHelper helper) {
		var server = helper.getLevel().getServer();
		helper.assertTrue(PandoricalApi.maps().markerKind(MarkerBridge.NAMESPACE + ":home") != null,
			Component.literal("the map's homes are not published as a kind of marker"));

		PandoricalApi.maps().markers(new MapMarker.Kind(CAMP, "Camps", 0xFF123456, null), s -> List.of(
			MapMarker.at(CAMP, "open", Level.OVERWORLD, 5, 6, "Open camp"),
			MapMarker.at(CAMP, "kept", Level.OVERWORLD, 7, 8, "Kept camp").onlyFor(Set.of(UUID.randomUUID()))));
		// As Player Portals would publish: drawn already by the portals layer, so not again
		PandoricalApi.maps().markers(new MapMarker.Kind("player-portals-justfatlard:portal", "Portals", 0, null), s -> List.of(
			MapMarker.at("player-portals-justfatlard:portal", "p", Level.OVERWORLD, 1, 1, "A portal")));

		List<MarkerBridge.Other> others = MarkerBridge.others(server);
		helper.assertTrue(others.stream().anyMatch(o -> "Open camp".equals(o.label()) && "Camps".equals(o.kindName()) && o.color() == 0xFF123456),
			Component.literal("another mod's public marker does not come back for the page: " + others));
		helper.assertTrue(others.stream().noneMatch(o -> "Kept camp".equals(o.label())),
			Component.literal("a marker kept for one player reached the public page: " + others));
		helper.assertTrue(others.stream().noneMatch(o -> "A portal".equals(o.label())),
			Component.literal("a portal came back though the portals layer draws it: " + others));
		helper.succeed();
	}
}
