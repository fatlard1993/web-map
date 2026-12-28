package justfatlard.web_map;

import com.mojang.blaze3d.platform.InputConstants;
import justfatlard.pandorical.api.PandoricalApi;
import justfatlard.pandorical.client.component.TileMapComponent;
import justfatlard.pandorical.client.screen.PandoricalScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CartographyTableScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;

/**
 * The map from a cartography table, as a player reaches it: use the table, press the button, and the
 * page's own tiles are on screen. An area hidden while it is open goes from it without being asked,
 * and with the table gone the map closes.
 */
public final class TableMapOpens implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false)
				.adjustSettings(creation -> {
					creation.setSeed("20261218");
					creation.setAllowCommands(true);
				}).create()) {
			TestServerConnection connection = world.getConnection();
			connection.waitForChunksRender();
			world.getServer().waitFor(server -> PandoricalApi.isContentReady(connection.getServerPlayer()));
			BlockPos table = world.getServer().computeOnServer(server -> {
				var player = connection.getServerPlayer();
				BlockPos at = player.blockPosition().relative(player.getDirection(), 2);
				for (BlockPos clear : BlockPos.betweenClosed(player.blockPosition().offset(-2, 0, -2), at.offset(2, 2, 2))) player.level().setBlockAndUpdate(clear, Blocks.AIR.defaultBlockState());
				player.level().setBlockAndUpdate(at.below(), Blocks.STONE.defaultBlockState());
				player.level().setBlockAndUpdate(at, Blocks.CARTOGRAPHY_TABLE.defaultBlockState());
				return at;
			});
			// Drawn and written out before it is looked at
			context.waitTicks(220);
			world.getServer().computeOnServer(server -> Main.drawing().flushNow()).join();
			context.getInput().lookAt(table);
			context.waitTicks(3);
			context.getInput().pressKey(options -> options.keyUse);
			context.waitForScreen(CartographyTableScreen.class);
			context.waitTicks(5);
			context.takeScreenshot("table-button");
			context.runOnClient(client -> client.gui.screen().children().stream()
				.filter(justfatlard.pandorical.client.inventory.ClientMenuButtons.MenuButtonWidget.class::isInstance)
				.map(justfatlard.pandorical.client.inventory.ClientMenuButtons.MenuButtonWidget.class::cast).findFirst()
				.orElseThrow(() -> new AssertionError("the cartography table has no World map button")).onPress(null));
			context.waitForScreen(PandoricalScreen.class);
			context.waitFor(client -> map(client).picturesHeld() > 0);
			context.waitTicks(20);
			context.takeScreenshot("table-map");
			for (int i = 0; i < 2; i++) context.getInput().pressKey(InputConstants.KEY_MINUS);
			context.waitTicks(20);
			if (blankBesidePlayer(context.takeScreenshot("table-map-further"))) throw new AssertionError("the land beside the player is blank before it is hidden");

			int watched = world.getServer().computeOnServer(server -> TableMap.watched(connection.getServerPlayer()));
			if (watched == 0) throw new AssertionError("no tile sent is kept an eye on");
			int resent = TableMap.resent();
			world.getServer().runCommand("execute as @p at @p run webmap hide secret 32");
			world.getServer().computeOnServer(server -> Main.drawing().flushNow()).join();
			context.waitTicks(620);
			if (TableMap.resent() <= resent) throw new AssertionError("an area hidden while the map was open was never sent again");
			if (!blankBesidePlayer(context.takeScreenshot("table-map-hidden"))) throw new AssertionError("an area hidden while the map was open is still on it");

			world.getServer().runOnServer(server -> connection.getServerPlayer().level().setBlockAndUpdate(table, Blocks.AIR.defaultBlockState()));
			context.waitFor(client -> client.gui.screen() == null);
			if (world.getServer().computeOnServer(server -> TableMap.watched(connection.getServerPlayer())) != 0) throw new AssertionError("a closed map is still kept");
			world.getServer().runCommand("webmap unhide secret");
		}
		System.out.println("[web-map test] PASSED TableMapOpens");
	}

	/** Whether the map shows bare paper just left of its middle, where the player stands. The corner of the window is paper, with no land drawn that far out. */
	private static boolean blankBesidePlayer(java.nio.file.Path picture) {
		try {
			var image = javax.imageio.ImageIO.read(picture.toFile());
			int paper = image.getRGB(3, image.getHeight() / 2);
			return image.getRGB(image.getWidth() / 2 - 16, image.getHeight() / 2 - 6) == paper;
		} catch (java.io.IOException e) {
			throw new AssertionError(e);
		}
	}

	private static TileMapComponent map(Minecraft client) {
		return (TileMapComponent) ((PandoricalScreen) client.gui.screen()).component(TableMap.MAP);
	}
}
