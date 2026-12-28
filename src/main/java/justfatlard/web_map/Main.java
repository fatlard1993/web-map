package justfatlard.web_map;

import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.HoverEvent;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import net.minecraft.commands.CommandPermissionLevels;
/** Wiring: the server's events to {@link Drawing} and {@link Layers}, and the page's files into place. */
public class Main implements ModInitializer {
	public static final String MOD_ID = "web-map-justfatlard";

	private static final int FLUSH_TICKS = 100;
	/** An explosion smaller than this is a wind charge's or a firework's, not one to put on the map. */
	public static final float SMALLEST_EXPLOSION = 1.5F;
	/** The page and the files it loads, copied out of the jar at every start so an update reaches it. */
	private static final List<String> PAGE = List.of(
		"index.html", "map.js", "map.css", "leaflet/leaflet.js", "leaflet/leaflet.css", "leaflet/LICENSE",
		"leaflet/images/layers.png", "leaflet/images/layers-2x.png");

	private static Output output;
	private static Drawing drawing;
	private static Layers layers;
	private static Backfill backfill;
	private static WebMapConfig config;
	/** The page's own server, in a world of one's own; null on a dedicated server, which has its own. */
	private static LocalPage page;
	/** Set when a world's page is first made, so whoever joins first hears where it is. */
	private static boolean newPage;
	private static int ticks;
	private static long seed;
	/** The page's extents as last written, which say how far out each dimension is drawn. */
	private static volatile String extents = "{}";

	@Override
	public void onInitialize() {
		if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("pandorical")) {
			justfatlard.pandorical.api.PandoricalApi.commandHelp().describe("/webmap", "Gives the link to this world's web map");
			try {
				TableMap.register();
			} catch (LinkageError older) {
				Output.LOGGER.warn("Pandorical is older than 15.63.0, so cartography tables do not open the map");
			}
		}
		ServerLifecycleEvents.SERVER_STARTING.register(Main::start);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			if (!newPage || page == null) return;
			newPage = false;
			handler.player.sendSystemMessage(Component.literal("This world has a web map: ").append(link())
				.append(". /webmap gives the link again."));
		});
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			if (layers == null) return;
			layers.started(server);
			if (config.backfill) {
				List<ServerLevel> drawn = new java.util.ArrayList<>();
				for (ServerLevel level : server.getAllLevels()) if (drawing.draws(level)) drawn.add(level);
				backfill = new Backfill(server, drawing, drawn);
				backfill.start();
			}
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> stop());
		ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> {
			if (drawing != null) drawing.loaded(level, chunk);
		});
		ServerChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> {
			if (drawing != null) drawing.unloaded(level, chunk);
		});
		ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
			if (layers != null) layers.entityUnloaded(entity);
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (layers != null && entity instanceof ServerPlayer player) layers.died(player, source);
			// The dragon never dies this way: its fight says so instead, through bossDied
			if (entity.getType() != EntityTypes.ENDER_DRAGON) bossDied(entity);
		});
		ServerTickEvents.END_SERVER_TICK.register(Main::tick);
		CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> {
			// On a dedicated server the address is the owner's to give out; at home it is this machine's.
			// Brigadier merges the two registrations under the first one's requirement, so each
			// subcommand below carries its own as well.
			if (environment.includeIntegrated && !environment.includeDedicated) {
				dispatcher.register(Commands.literal("webmap").executes(context -> {
					if (page == null) {
						context.getSource().sendFailure(Component.literal("The map is not running"));
						return 0;
					}
					context.getSource().sendSuccess(() -> Component.literal("This world's web map: ").append(link()), false);
					return 1;
				}));
			}
			dispatcher.register(Commands.literal("webmap")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
			.then(Commands.literal("hide").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
				.then(Commands.argument("name", StringArgument.string())
					.then(Commands.argument("radius", IntegerArgument.integer(1, 4096))
						.executes(context -> hide(context.getSource(), StringArgument.getString(context, "name"), IntegerArgument.getInteger(context, "radius"))))))
			.then(Commands.literal("unhide").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
				.then(Commands.argument("name", StringArgument.string())
					.suggests(SuggestionProviders.serverOnly((server, context, builder) -> SuggestionContext.suggest(
						config == null ? List.of() : config.hiddenAreas.stream().map(area -> area.name).toList(), builder)))
					.executes(context -> unhide(context.getSource(), StringArgument.getString(context, "name")))))
			.then(Commands.literal("hidden").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS)).executes(context -> listHidden(context.getSource()))));
		});
	}

	private static Component link() {
		String address = page.address();
		return Component.literal(address).withStyle(style -> style.withUnderlined(true)
			.withClickEvent(new ClickEvent.OpenUrl(URI.create(address)))
			.withHoverEvent(new HoverEvent.ShowText(Component.literal("Open it in your browser"))));
	}

	/** Hides an area around where the command was run, in its dimension, from the map. */
	private static int hide(CommandSourceStack source, String name, int radius) {
		if (drawing == null || config.unreadable) {
			source.sendFailure(Component.literal(drawing == null ? "The map is not running"
				: "The map's config file could not be read, so nothing is changed until it is fixed"));
			return 0;
		}
		BlockPos at = BlockPos.containing(source.getPosition());
		config.hiddenAreas.removeIf(area -> area.name.equals(name));
		config.hiddenAreas.add(new HiddenAreas.Area(name, source.getLevel().dimension().identifier().toString(), at.getX(), at.getZ(), radius));
		config.save();
		drawing.hide(new HiddenAreas(config.hiddenAreas, seed));
		source.sendSuccess(() -> Component.literal("Hid '" + name + "' from the map: about " + radius + " blocks around here,"
			+ " in a shape that looks like map nobody has explored. Markers in it are gone at the next update."), true);
		return 1;
	}

	private static int unhide(CommandSourceStack source, String name) {
		if (drawing != null && config.unreadable) {
			source.sendFailure(Component.literal("The map's config file could not be read, so nothing is changed until it is fixed"));
			return 0;
		}
		if (drawing == null || !config.hiddenAreas.removeIf(area -> area.name.equals(name))) {
			source.sendFailure(Component.literal("No hidden area named '" + name + "'"));
			return 0;
		}
		config.save();
		drawing.hide(new HiddenAreas(config.hiddenAreas, seed));
		source.sendSuccess(() -> Component.literal("'" + name + "' is no longer hidden; it is drawn again as its chunks load or change"), true);
		return 1;
	}

	private static int listHidden(CommandSourceStack source) {
		if (config == null || config.hiddenAreas.isEmpty()) {
			source.sendSuccess(() -> Component.literal("No areas are hidden from the map"), false);
			return 0;
		}
		for (HiddenAreas.Area area : config.hiddenAreas) {
			source.sendSuccess(() -> Component.literal(area.name + ": " + area.radius + " blocks around " + area.x + ", " + area.z + " in " + area.dimension), false);
		}
		return config.hiddenAreas.size();
	}

	/** Something in a chunk changed; called from the chunk itself, on the server thread. */
	public static void changed(ServerLevel level, ChunkPos pos) {
		if (drawing != null) drawing.changed(level, pos);
	}

	/**
	 * An explosion is going off: on the map for a while if it is big enough to matter, a creeper's or
	 * TNT's, not a wind charge's or a firework's pop.
	 */
	public static void exploded(ServerLevel level, Entity direct, double x, double y, double z, float radius) {
		if (radius < SMALLEST_EXPLOSION || layers == null || !config.events || !level.getServer().isSameThread()) return;
		try {
			mark(level, RecentEvents.EXPLOSION, explosionName(direct), BlockPos.containing(x, y, z));
		} catch (RuntimeException e) {
			Output.LOGGER.warn("Could not mark an explosion on the map", e);
		}
	}

	/** A raid's first horn has sounded, at the village it is raiding. */
	public static void raidStarted(ServerLevel level, BlockPos center) {
		if (layers == null || !config.events || !level.getServer().isSameThread()) return;
		try {
			mark(level, RecentEvents.RAID, "Raid started", center);
		} catch (RuntimeException e) {
			Output.LOGGER.warn("Could not mark a raid on the map", e);
		}
	}

	/** Something new is in the world; a boss is marked. Called for every entity added, so it asks the type first. */
	public static void spawned(Entity entity) {
		if (!isBoss(entity) || layers == null || !config.events || !(entity.level() instanceof ServerLevel level)) return;
		try {
			mark(level, RecentEvents.BOSS, entity.getType().getDescription().getString() + " spawned", entity.blockPosition());
		} catch (RuntimeException e) {
			Output.LOGGER.warn("Could not mark a boss on the map", e);
		}
	}

	/** A boss has fallen. */
	public static void bossDied(Entity entity) {
		if (!isBoss(entity) || layers == null || !config.events || !(entity.level() instanceof ServerLevel level)) return;
		try {
			mark(level, RecentEvents.BOSS, entity.getType().getDescription().getString() + " defeated", entity.blockPosition());
		} catch (RuntimeException e) {
			Output.LOGGER.warn("Could not mark a boss on the map", e);
		}
	}

	/**
	 * On the map, unless it happened deep underground while players there are left off: an event says
	 * someone is near it, so one down there would show where they hide, or trace a miner's tunnels.
	 */
	private static void mark(ServerLevel level, String kind, String text, BlockPos at) {
		if (config.hideUnderground && buried(level, at)) return;
		layers.happened(level, kind, text, at);
	}

	private static boolean isBoss(Entity entity) {
		EntityType<?> type = entity.getType();
		return type == EntityTypes.WITHER || type == EntityTypes.ENDER_DRAGON || type == EntityTypes.WARDEN;
	}

	private static String explosionName(Entity direct) {
		if (direct == null) return "Explosion";
		if (direct.getType() == EntityTypes.TNT || direct.getType() == EntityTypes.TNT_MINECART) return "TNT explosion";
		return direct.getType().getDescription().getString() + " explosion";
	}

	/** Deeper than a house under the surface, as a player counts as underground; never under a roof over everything. */
	private static boolean buried(ServerLevel level, BlockPos at) {
		if (level.dimensionType().hasCeiling()) return false;
		// What happened here has its chunk loaded; were it not, it is left off rather than loaded to find out
		if (!level.hasChunkAt(at.getX(), at.getZ())) return true;
		return at.getY() < level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()) - Layers.UNDERGROUND_DEPTH;
	}

	/** For the tests: the running map's layers and the folder it writes, or null while none is running. */
	static Layers layers() {
		return layers;
	}

	static Output output() {
		return output;
	}

	/** Null while no map is running. */
	static Drawing drawing() {
		return drawing;
	}

	/** The furthest zoom out drawn of a dimension, by its folder. */
	static int floor(String folder) {
		var drawn = com.google.gson.JsonParser.parseString(extents).getAsJsonObject().getAsJsonObject(folder);
		return drawn == null ? 0 : drawn.get("floor").getAsInt();
	}

	static boolean hidesUnderground() {
		return config != null && config.hideUnderground;
	}

	private static void start(MinecraftServer server) {
		config = WebMapConfig.load();
		extents = "{}";
		// A game has many worlds, so each keeps its page in its own folder, gone when the world is
		Path root = server.isDedicatedServer() ? FabricLoader.getInstance().getGameDir().resolve("web-map")
			: server.getWorldPath(LevelResource.ROOT).resolve("web-map-page");
		newPage = !server.isDedicatedServer() && !Files.exists(root.resolve("index.html"));
		output = new Output(root);
		Output writing = output;
		drawing = new Drawing(output, config.drawnDimensions(), config.caveDimensions(),
			server.getWorldPath(LevelResource.ROOT).resolve("web-map"),
			reach -> {
				extents = reach;
				writing.writeLater("version.json", "{\"tiles\":" + System.currentTimeMillis() + ",\"extents\":" + reach + "}");
			});
		layers = new Layers(output, config, server, drawing.marks(), drawing::hidden);
		seed = server.getWorldGenSettings().options().seed();
		drawing.hide(new HiddenAreas(config.hiddenAreas, seed));
		ticks = 0;
		for (String file : PAGE) {
			try {
				output.copyResource("web-map/" + file, file);
			} catch (Exception e) {
				Output.LOGGER.warn("Could not put {} in place", file, e);
			}
		}
		if (!server.isDedicatedServer()) {
			try {
				page = new LocalPage(root);
			} catch (Exception e) {
				Output.LOGGER.warn("Could not serve the page; it is still drawn into {}", root, e);
			}
		}
		Output.LOGGER.info("Drawing {} into {}{}; parts of the world not loaded since the map was installed stay blank until they are",
			config.dimensions, output.root, page == null ? "" : ", served at " + page.address());
	}

	private static void tick(MinecraftServer server) {
		if (drawing == null) return;
		ticks++;
		drawing.tick();
		layers.tick(server, ticks);
		if (ticks % FLUSH_TICKS == 0) drawing.flush();
	}

	/** Where this world's page is served, or null when nothing here serves it. */
	static String pageAddress() {
		return page == null ? null : page.address();
	}

	/** Never throws: an exception from a stop handler cuts off every handler after it. */
	private static void stop() {
		Output closing = output;
		Drawing finishing = drawing;
		Layers ending = layers;
		if (backfill != null) backfill.stop();
		backfill = null;
		if (page != null) page.stop();
		page = null;
		newPage = false;
		output = null;
		drawing = null;
		layers = null;
		if (closing == null) return;
		try {
			ending.stop();
			finishing.flush();
			finishing.forget();
		} catch (Exception e) {
			Output.LOGGER.warn("Could not finish the map", e);
		}
		closing.close(10);
	}
}
