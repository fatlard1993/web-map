package justfatlard.web_map;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.ParseContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.permissions.PermissionSet;

import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * In a world of one's own: the page is written into that world's folder and served on this machine
 * while the world is open, nothing beside it can be asked for, and it stops with the world.
 */
public final class SingleplayerMap implements FabricClientGameTest {
	private final HttpClient http = HttpClient.newHttpClient();

	@Override
	public void runTest(ClientGameTestContext context) {
		String address;
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			address = world.getServer().computeOnServer(server -> Main.pageAddress());
			if (address == null) throw new AssertionError("no page is served while a world of one's own is open");
			if (!address.startsWith("http://127.0.0.1:")) throw new AssertionError("the page is served at " + address + ", not on this machine only");
			Path page = world.getWorldSave().getSaveDirectory().resolve("web-map-page");
			if (!Files.isRegularFile(page.resolve("index.html"))) throw new AssertionError("the page was not written into the world's folder, at " + page);

			HttpResponse<String> index = get(address + "index.html");
			if (index.statusCode() != 200 || !index.body().contains("map.js")) throw new AssertionError("index.html answered " + index.statusCode());
			HttpResponse<String> root = get(address);
			if (root.statusCode() != 200 || !root.body().equals(index.body())) throw new AssertionError("the bare address answered " + root.statusCode() + ", not the page");
			boolean[] use = world.getServer().computeOnServer(server -> {
				ParseContext everyone = ParseContext.of(server.createCommandSourceStack().withPermission(PermissionSet.NO_PERMISSIONS));
				return new boolean[] {runs(server, everyone, "webmap"), runs(server, everyone, "webmap hidden"), runs(server, everyone, "webmap unhide x")};
			});
			if (!use[0]) throw new AssertionError("a player without cheats can't ask /webmap for the link");
			if (use[1] || use[2]) throw new AssertionError("a player without cheats can list or unhide hidden areas");
			for (String outside : new String[] {"%2e%2e/level.dat", "..%2flevel.dat", "%2e%2e%2f%2e%2e%2fusercache.json"}) {
				int status = get(address + outside).statusCode();
				if (status != 404) throw new AssertionError(outside + " answered " + status + ": something beside the page can be read");
			}
		}
		try {
			get(address + "index.html");
			throw new AssertionError("the page is still served after the world closed");
		} catch (RuntimeException e) {
			if (!(e.getCause() instanceof ConnectException)) throw e;
		}
		System.out.println("[web-map test] PASSED SingleplayerMap");
	}

	/** Whether a command parses whole for someone: a branch they may not use doesn't. */
	private static boolean runs(MinecraftServer server, ParseContext who, String command) {
		try {
			server.getCommands().parseBox().parse(command, who).unpack();
			return true;
		} catch (CommandSyntaxException refused) {
			return false;
		}
	}

	private HttpResponse<String> get(String address) {
		try {
			return http.send(HttpRequest.newBuilder(URI.create(address)).build(), HttpResponse.BodyHandlers.ofString());
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
	}
}
