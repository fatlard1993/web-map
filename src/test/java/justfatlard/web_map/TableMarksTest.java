package justfatlard.web_map;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import justfatlard.pandorical.api.TileMapMarks;
import justfatlard.pandorical.api.TileMapMarks.Mark;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The table's marks are the page's own, of the one dimension, and hold nothing the page's list does not. */
class TableMarksTest {
	private static final String HERE = "minecraft_overworld";

	private static JsonObject json(String text) {
		return JsonParser.parseString(text.replace('\'', '"')).getAsJsonObject();
	}

	private static List<Mark> read(JsonObject markers, String name) {
		return TileMapMarks.decode(TableMarks.of(markers, HERE).get(name));
	}

	@Test
	void onlyThisDimensionsMarks() {
		JsonObject markers = json("{'homes':[{'dimension':'minecraft_overworld','x':1,'z':2,'name':'Player0'},{'dimension':'minecraft_the_nether','x':3,'z':4,'name':'Player1'}],"
			+ "'signs':[{'dimension':'minecraft_overworld','x':5,'z':6,'y':7,'text':'Mine'}]}");
		assertEquals(List.of("Player0's home"), read(markers, "2_homes").stream().map(Mark::label).toList());
		assertEquals(List.of("Mine"), read(markers, "8_signs").stream().map(Mark::label).toList());
	}

	@Test
	void aPortalEndNotOnThePageIsNotOnTheTable() {
		JsonObject markers = json("{'portals':[{'name':'Long Walk','color':'#ff00ff','bothWays':true,'from':{'elsewhere':true},'to':{'dimension':'minecraft_overworld','x':8,'z':9}}]}");
		List<Mark> portals = read(markers, "6_portals");
		assertEquals(1, portals.size());
		assertEquals(8, portals.getFirst().x());
		assertEquals(0xFFFF00FF, portals.getFirst().color());
	}

	@Test
	void aPageWithNoLayersGivesNoMarks() {
		assertTrue(TableMarks.of(new JsonObject(), HERE).values().stream().allMatch(String::isEmpty));
	}

	@Test
	void theViewerIsLeftToTheirOwnArrow() {
		JsonArray players = JsonParser.parseString("[{'name':'Me','dimension':'minecraft_overworld','x':1,'z':1},{'name':'Player1','dimension':'minecraft_overworld','x':2,'z':3},"
			.replace('\'', '"') + "{\"name\":\"Gone\",\"dimension\":\"minecraft_overworld\",\"x\":4,\"z\":5}]").getAsJsonArray();
		UUID face = UUID.randomUUID();
		assertEquals(List.of(Mark.face(2, 3, face, "Player1")),
			TileMapMarks.decode(TableMarks.players(players, HERE, "Me", name -> name.equals("Gone") ? null : face)));
	}
}
