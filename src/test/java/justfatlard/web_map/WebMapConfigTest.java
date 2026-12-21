package justfatlard.web_map;

import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Caves are drawn only for dimensions that are drawn, in the order the dimensions are listed. */
class WebMapConfigTest {

	@Test
	void cavesOnlyWhereTheDimensionIsDrawn() {
		WebMapConfig config = new WebMapConfig();
		config.dimensions = List.of("minecraft:the_end", "minecraft:overworld");
		config.caves = List.of("minecraft:the_nether", "minecraft:overworld", "minecraft:the_end");
		assertEquals(List.of("minecraft:overworld", "minecraft:the_end"), List.copyOf(config.caveDimensions()),
			"caves of a dimension not drawn should be left out, the rest kept in the caves list's order");
		assertEquals(List.of("minecraft:the_end", "minecraft:overworld"), List.copyOf(config.drawnDimensions()),
			"the drawn dimensions should keep the order they are listed in");
	}
}
