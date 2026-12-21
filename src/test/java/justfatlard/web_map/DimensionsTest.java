package justfatlard.web_map;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A dimension's id becomes a folder name that cannot climb out of the tiles folder or be empty. */
class DimensionsTest {

	@Test
	void anIdBecomesAFolderName() {
		assertEquals("minecraft_the_nether", Dimensions.folder("minecraft:the_nether"), "the colon should become an underscore");
		assertEquals("pack_worlds_deep.down", Dimensions.folder("pack:worlds/deep.down"), "a datapack dimension's slash should become an underscore");
		assertEquals("_ixed", Dimensions.folder("Mixed"), "an upper-case letter is not a namespace's, so it should become an underscore");
	}

	@Test
	void neverAFolderThatClimbsOrVanishes() {
		assertEquals("_", Dimensions.folder(""), "an empty id should still name a folder");
		assertEquals("_..", Dimensions.folder(".."), "two dots would climb out of the tiles folder");
		assertEquals("_.", Dimensions.folder("."), "one dot would be the tiles folder itself");
		assertEquals("__", Dimensions.folder("//"), "slashes alone should not name the root");
	}
}
