package justfatlard.web_map;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A face is the skin's 8x8 face with its hat over it where the hat is solid, written only for names safe as file names. */
class FacesTest {
	private static final int BASE = 0xFF336699, HAT = 0xFFCC2200;

	@TempDir
	Path folder;

	/** A skin whose face is all one colour, with a solid hat on the top row and a faint one on the second. */
	private static byte[] skin(int width, int height, int base) throws Exception {
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) image.setRGB(8 + x, 8 + y, base);
		if (width >= 48) {
			for (int x = 0; x < 8; x++) {
				image.setRGB(40 + x, 8, HAT);
				image.setRGB(40 + x, 9, 0x7F00FF00);
			}
		}
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ImageIO.write(image, "png", out);
		return out.toByteArray();
	}

	@Test
	void theHatCoversTheFaceWhereItIsSolid() throws Exception {
		Faces faces = new Faces(folder);
		assertNotNull(faces.face("Steve_1", skin(64, 64, 0x00336699)), "a whole skin should give a face");
		BufferedImage face = ImageIO.read(folder.resolve("Steve_1.png").toFile());
		assertEquals(8, face.getWidth(), "a face should be 8 pixels across");
		assertEquals(HAT, face.getRGB(3, 0), "a solid hat should cover the face");
		assertEquals(BASE, face.getRGB(3, 1), "a hat less than half solid should let the face show");
		assertEquals(BASE, face.getRGB(3, 7), "the face should be solid even where the skin leaves it see-through");
		assertFalse(Files.exists(folder.resolve("Steve_1.png.tmp")), "no temporary file should be left behind");
	}

	@Test
	void anOldStyleSkinIsEnough() throws Exception {
		assertNotNull(new Faces(folder).face("Alex", skin(64, 32, BASE)), "a 64x32 skin from before the second layer should still give a face");
	}

	@Test
	void noFaceForAnUnsafeNameOrABadSkin() throws Exception {
		Faces faces = new Faces(folder);
		byte[] skin = skin(64, 64, BASE);
		assertNull(faces.face("../evil", skin), "a name that could climb out of the folder should get no face");
		assertNull(faces.face("seventeen_letters", skin), "a name longer than any player's should get no face");
		assertNull(faces.face("", skin), "an empty name should get no face");
		assertNull(faces.face("Steve", null), "no skin should give no face");
		assertNull(faces.face("Steve", new byte[] {1, 2, 3}), "bytes that are not an image should give no face");
		assertNull(faces.face("Steve", skin(32, 32, BASE)), "a skin too small to hold a face should give no face");
		try (var files = Files.list(folder)) {
			assertEquals(0, files.count(), "nothing should be written for a face refused");
		}
	}

	@Test
	void theVersionChangesWithTheSkin() throws Exception {
		Faces faces = new Faces(folder);
		String first = faces.face("Steve", skin(64, 64, BASE));
		assertEquals(first, faces.face("Steve", skin(64, 64, BASE)), "the same skin should give the same version");
		String changed = faces.face("Steve", skin(64, 64, 0xFF00AA00));
		assertNotEquals(first, changed, "a new skin should give a new version, so the page asks for it afresh");
		assertEquals(0xFF00AA00, ImageIO.read(folder.resolve("Steve.png").toFile()).getRGB(3, 7), "a new skin should be drawn over the old face");
	}

	@Test
	void aFaceDeletedWhileRunningIsDrawnAgain() throws Exception {
		Faces faces = new Faces(folder);
		String version = faces.face("Steve", skin(64, 64, BASE));
		Files.delete(folder.resolve("Steve.png"));
		assertEquals(version, faces.face("Steve", skin(64, 64, BASE)), "the same skin should still give the same version");
		assertTrue(Files.exists(folder.resolve("Steve.png")), "a face gone from the served folder should be drawn again, not taken as written");
	}
}
