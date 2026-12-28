package justfatlard.web_map;

import justfatlard.pandorical.api.Capabilities;
import justfatlard.pandorical.api.ComponentBuilder;
import justfatlard.pandorical.api.ComponentType;
import justfatlard.pandorical.api.MenuButtonApi;
import justfatlard.pandorical.api.PandoricalApi;
import justfatlard.pandorical.api.ScreenBuilder;
import justfatlard.pandorical.api.Viewport;
import justfatlard.pandorical.protocol.ComponentUpdate;
import justfatlard.web_map.mixin.CartographyTableAccess;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * The map on a screen of its own, opened from a button on the cartography table, for players whose
 * client has a Pandorical that can draw it. It shows the page's own tiles, read off disk as the
 * web server reads them, and the page's own lists of marks, so nothing reaches it the page would hide.
 *
 * <p>Names Pandorical's types, so it is reached only behind {@code Main}'s check that it is installed.
 * Server thread, but for reading the tiles.
 */
final class TableMap {
	private TableMap() {}

	static final String SCREEN = "web-map-justfatlard:table";
	static final String MAP = "map";
	static final Identifier BUTTON = Identifier.fromNamespaceAndPath(Main.MOD_ID, "world_map");

	/** Tiles read and sent to each viewer a tick, so opening the map never sends all of it at once. */
	private static final int SENT_PER_TICK = 2;
	private static final int MOST_WAITING = 96;
	/** Tiles kept an eye on for each viewer: more than a client holds. */
	private static final int MOST_WATCHED = 160;
	private static final int MARKS_TICKS = 20;
	/** How often a tile drawn again since is sent again. Somebody building changes one every few seconds. */
	private static final int CHANGED_TICKS = 600;
	/** The furthest out, however far the world reaches: 256 blocks a pixel. */
	private static final int MOST_LEVELS = 8;
	private static final double REACH = 8;

	private record Tile(int level, int x, int y) {}

	/** A tile as it is on disk: when it was written, 0 for one never drawn. */
	private record Read(long written, byte[] png) {}

	private static final class Viewer {
		final String screenId;
		final String folder;
		final ResourceKey<Level> dimension;
		final BlockPos table;
		final int levels;
		final LinkedHashSet<Tile> waiting = new LinkedHashSet<>();
		final Map<Tile, Long> sent = new LinkedHashMap<>(64, 0.75F, true) {
			@Override
			protected boolean removeEldestEntry(Map.Entry<Tile, Long> eldest) {
				return size() > MOST_WATCHED;
			}
		};
		final Map<String, String> marks = new HashMap<>();

		Viewer(String screenId, String folder, ResourceKey<Level> dimension, BlockPos table, int levels) {
			this.screenId = screenId;
			this.folder = folder;
			this.dimension = dimension;
			this.table = table;
			this.levels = levels;
		}
	}

	private static final Map<UUID, Viewer> VIEWERS = new HashMap<>();
	private static volatile int resent;

	/** @throws LinkageError from a Pandorical older than 15.63, with nothing registered */
	static void register() {
		PandoricalApi.menuButtons().add(MenuType.CARTOGRAPHY_TABLE, new MenuButtonApi.MenuButton(BUTTON,
			"minecraft:filled_map", "World map", 149, 14, (player, menu) -> offered(player), TableMap::open));
		PandoricalApi.screens().onAction(SCREEN, MAP, TableMap::asked);
		PandoricalApi.screens().onClose(SCREEN, player -> VIEWERS.remove(player.getUUID()));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> VIEWERS.remove(handler.player.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> VIEWERS.clear());
		ServerTickEvents.END_SERVER_TICK.register(TableMap::tick);
	}

	private static boolean offered(ServerPlayer player) {
		return Main.drawing() != null && Main.drawing().draws(player.level())
			&& PandoricalApi.hasCapability(player, Capabilities.SCREENS) && PandoricalApi.screens().takesTiles(player);
	}

	private static void open(ServerPlayer player, AbstractContainerMenu menu) {
		BlockPos table = ((CartographyTableAccess) menu).webMap$access().evaluate((level, pos) -> pos.immutable()).orElse(null);
		if (table == null) return;
		// Hands back whatever was left in the table
		player.closeContainer();

		String folder = Dimensions.folder(player.level().dimension());
		Viewport window = PandoricalApi.screens().viewport(player);
		int levels = Math.clamp(TileStore.NATIVE_ZOOM - Main.floor(folder), 0, MOST_LEVELS);
		Map<String, String> marks = marks(player, folder);
		ComponentBuilder map = new ComponentBuilder(MAP, ComponentType.TILE_MAP)
			.bounds(0, 0, window.width(), window.height())
			.prop(ComponentType.PROP_TILE_MAP_FILL, "true")
			.prop(ComponentType.PROP_TILE_MAP_OF, folder)
			.prop(ComponentType.PROP_TILE_MAP_TITLE, title(player.level().dimension()))
			.prop(ComponentType.PROP_TILE_MAP_SIDE, Integer.toString(TileStore.SIZE))
			.prop(ComponentType.PROP_TILE_MAP_LEVELS, Integer.toString(levels))
			.prop(ComponentType.PROP_TILE_MAP_X, Integer.toString(player.getBlockX()))
			.prop(ComponentType.PROP_TILE_MAP_Z, Integer.toString(player.getBlockZ()))
			.prop(ComponentType.PROP_TILE_MAP_SELF, "true");
		marks.forEach(map::prop);
		var screen = new ScreenBuilder(SCREEN).size(window.width(), window.height()).title("World map").component(map).build();
		PandoricalApi.screens().open(player, screen);

		Viewer viewer = new Viewer(screen.screenId(), folder, player.level().dimension(), table, levels);
		viewer.marks.putAll(marks);
		VIEWERS.put(player.getUUID(), viewer);
	}

	private static void asked(ServerPlayer player, Map<String, String> data) {
		Viewer viewer = VIEWERS.get(player.getUUID());
		String want = data.get(ComponentType.TILE_MAP_WANT);
		if (viewer == null || want == null) return;
		for (String each : want.split(",")) {
			String[] parts = each.split("/");
			if (parts.length != 3 || viewer.waiting.size() >= MOST_WAITING) continue;
			try {
				int level = Integer.parseInt(parts[0]);
				if (level < 0 || level > viewer.levels) continue;
				viewer.waiting.add(new Tile(level, Integer.parseInt(parts[1]), Integer.parseInt(parts[2])));
			} catch (NumberFormatException unreadable) {
				continue;
			}
		}
	}

	private static void tick(MinecraftServer server) {
		if (VIEWERS.isEmpty()) return;
		int now = server.getTickCount();
		for (Map.Entry<UUID, Viewer> entry : List.copyOf(VIEWERS.entrySet())) {
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			Viewer viewer = entry.getValue();
			if (player == null || Main.drawing() == null || !viewer.screenId.equals(PandoricalApi.getOpenScreenId(entry.getKey()))) {
				VIEWERS.remove(entry.getKey());
				continue;
			}
			if (now % MARKS_TICKS == 0) {
				if (!atTable(player, viewer)) {
					VIEWERS.remove(entry.getKey());
					PandoricalApi.screens().close(player, viewer.screenId);
					continue;
				}
				sendMarks(player, viewer);
			}
			Iterator<Tile> next = viewer.waiting.iterator();
			for (int i = 0; i < SENT_PER_TICK && next.hasNext(); i++) {
				Tile tile = next.next();
				next.remove();
				send(server, player, viewer, tile, -1);
			}
			if (now % CHANGED_TICKS == 0) Map.copyOf(viewer.sent).forEach((tile, written) -> send(server, player, viewer, tile, written));
		}
	}

	/** Pushed away from the table, or it is gone, or they are: as any table's screen closes. */
	private static boolean atTable(ServerPlayer player, Viewer viewer) {
		return player.isAlive() && player.level().dimension() == viewer.dimension
			&& player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(viewer.table)) <= REACH * REACH
			&& player.level().getBlockState(viewer.table).is(Blocks.CARTOGRAPHY_TABLE);
	}

	/** Reads a tile away from the server thread and sends it, unless it is still as it was last sent. */
	private static void send(MinecraftServer server, ServerPlayer player, Viewer viewer, Tile tile, long had) {
		Path file = Main.output().root.resolve("tiles").resolve(viewer.folder)
			.resolve(Integer.toString(TileStore.NATIVE_ZOOM - tile.level())).resolve(tile.x() + "_" + tile.y() + ".png");
		Util.ioPool().execute(() -> {
			Read read = read(file, had);
			if (read == null) return;
			server.execute(() -> {
				if (VIEWERS.get(player.getUUID()) != viewer) return;
				viewer.sent.put(tile, read.written());
				if (had >= 0) resent++;
				PandoricalApi.screens().sendTile(player, viewer.screenId, MAP, tile.level(), tile.x(), tile.y(), read.png());
			});
		});
	}

	/** Null when it has not been written since {@code had}, or will not read. */
	private static Read read(Path file, long had) {
		try {
			// Before the bytes: written again between the two, it is sent once more rather than never
			long written = Files.getLastModifiedTime(file).toMillis();
			return written == had ? null : new Read(written, Files.readAllBytes(file));
		} catch (NoSuchFileException never) {
			return had == 0 ? null : new Read(0, new byte[0]);
		} catch (IOException e) {
			Output.LOGGER.warn("Could not read the map tile {}", file, e);
			return null;
		}
	}

	private static void sendMarks(ServerPlayer player, Viewer viewer) {
		Map<String, String> changed = new HashMap<>(marks(player, viewer.folder));
		changed.entrySet().removeIf(mark -> mark.getValue().equals(viewer.marks.get(mark.getKey())));
		if (changed.isEmpty()) return;
		viewer.marks.putAll(changed);
		PandoricalApi.screens().update(player, viewer.screenId, List.of(new ComponentUpdate(MAP, changed)));
	}

	private static Map<String, String> marks(ServerPlayer player, String folder) {
		Map<String, String> out = new LinkedHashMap<>();
		Layers layers = Main.layers();
		if (layers == null) return out;
		var online = player.level().getServer().getPlayerList();
		out.put(ComponentType.PROP_TILE_MAP_MARKS + "0_players", TableMarks.players(layers.playersShown(), folder,
			player.getGameProfile().name(), name -> online.getPlayerByName(name) == null ? null : online.getPlayerByName(name).getUUID()));
		TableMarks.of(layers.markersShown(), folder).forEach((name, marks) -> out.put(ComponentType.PROP_TILE_MAP_MARKS + name, marks));
		return out;
	}

	/** For the tests: how many tiles this player's open map is kept current with, and how many were sent again so far. */
	static int watched(ServerPlayer player) {
		Viewer viewer = VIEWERS.get(player.getUUID());
		return viewer == null ? 0 : viewer.sent.size();
	}

	static int resent() {
		return resent;
	}

	/** {@code minecraft:the_nether} as "The Nether". */
	static String title(ResourceKey<Level> dimension) {
		String path = dimension.identifier().getPath();
		StringBuilder out = new StringBuilder();
		for (String word : path.substring(path.lastIndexOf('/') + 1).split("_")) {
			if (word.isEmpty()) continue;
			if (!out.isEmpty()) out.append(' ');
			out.append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1));
		}
		return out.toString();
	}
}
