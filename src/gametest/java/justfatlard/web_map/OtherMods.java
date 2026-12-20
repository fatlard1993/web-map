package justfatlard.web_map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import justfatlard.player_portals.PortalAnchor;
import justfatlard.player_portals.PortalColors;
import justfatlard.player_portals.PortalRegistry;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * The showcase's second picture: other mods' layers on the map. A ship christened on open water
 * (Big Boats), a pair of portals tied in one colour (Player Portals), an area marked for rewinding
 * (Area Rewind) and one glued (Kragle), each staged as a player would make it, or as the mod's own
 * showcase does, inside the square the first picture shows.
 *
 * <p>Its own class so that nothing naming Player Portals' types is loaded unless every mod it stages
 * is in the game, which it is only when WEB_MAP_SHOWCASE put the sibling jars there.
 */
final class OtherMods {
	private OtherMods() {}

	private static final List<String> NEEDED = List.of("big-boats-justfatlard", "player-portals-justfatlard",
		"area-rewind-justfatlard", "kragle");
	/** Magenta off the dye palette, as a struck pair can come out: far from the map's greens and blues, so the link reads as a mark. */
	private static final int PORTAL_COLOUR = 0xFFC74EBD;

	/** Stages each layer's subject and waits until the page lists them all; false, said, when a mod is missing. */
	static boolean stage(ClientGameTestContext context, TestSingleplayerContext world, int cx, int cz) {
		for (String id : NEEDED) {
			if (!FabricLoader.getInstance().isModLoaded(id)) {
				System.out.println("[web-map test] " + id + " is not in the game, so there is no layers picture");
				return false;
			}
		}
		TestServerContext server = world.getServer();
		String player = server.computeOnServer(s -> world.getConnection().getServerPlayer().getName().getString());

		// A ship on open water, as Big Boats' showcase builds hers: the nearest stretch to a spot out in
		// the lake north of spawn on this seed, clear of the shore and its labels.
		BlockPos water = server.computeOnServer(s -> openWater(s.overworld(), cx - 10, cz - 150));
		if (water == null) throw new AssertionError("no open water within the drawn square to sail a ship on");
		ship(server, water.getX(), water.getY(), water.getZ());

		// Portals tied across the square, north-west to south-east of the middle.
		server.runOnServer(s -> {
			ServerLevel level = s.overworld();
			BlockPos a = dryGround(level, cx - 150, cz - 110);
			BlockPos b = dryGround(level, cx + 170, cz + 60);
			if (a == null || b == null) throw new AssertionError("no dry ground for the portals: " + a + " " + b);
			portal(level, a);
			portal(level, b);
			PortalAnchor first = PortalAnchor.of(level, a), second = PortalAnchor.of(level, b);
			PortalRegistry.get(s).tie(first, second, PORTAL_COLOUR, "Long Walk");
			PortalColors.broadcast(s, first, PORTAL_COLOUR);
			PortalColors.broadcast(s, second, PORTAL_COLOUR);
		});

		// A marked area, in whole chunks, and a glued one, block by block, for the player.
		int ax = ((cx + 96) >> 4) << 4, az = ((cz - 160) >> 4) << 4;
		server.runCommand("execute in minecraft:overworld run area mark Orchard %d 0 %d %d 0 %d"
			.formatted(ax, az, ax + 63, az + 47));
		server.runCommand("execute in minecraft:overworld run kragle columns %d %d %d %d %s"
			.formatted(cx - 200, cz + 70, cx - 150, cz + 120, player));

		// Every layer is written with the markers, twice a minute.
		Path markers = world.getWorldSave().getSaveDirectory().resolve("web-map-page").resolve("markers.json");
		for (int waited = 0; ; waited += 20) {
			if (listed(markers, "ships") && listed(markers, "portals") && listed(markers, "areas") && listed(markers, "glued")) break;
			if (waited > 20 * 120) throw new AssertionError("the page did not list the ship, the portals and both areas in two minutes");
			context.waitTicks(20);
		}
		return true;
	}

	/** Whether {@code markers.json} has something under {@code layer}. */
	private static boolean listed(Path markers, String layer) {
		try {
			if (!Files.isRegularFile(markers)) return false;
			JsonObject json = JsonParser.parseString(Files.readString(markers)).getAsJsonObject();
			JsonElement list = json.get(layer);
			return list != null && list.isJsonArray() && !list.getAsJsonArray().isEmpty();
		} catch (Exception notYet) {
			return false;
		}
	}

	/** The top of a stretch of water fifteen by eleven, closest to the middle, or null. */
	private static BlockPos openWater(ServerLevel level, int cx, int cz) {
		for (int ring = 0; ring <= 200; ring += 4) {
			for (int dx = -ring; dx <= ring; dx += 4) {
				for (int dz = -ring; dz <= ring; dz += 4) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
					BlockPos at = waterAt(level, cx + dx, cz + dz);
					if (at != null) return at;
				}
			}
		}
		return null;
	}

	private static BlockPos waterAt(ServerLevel level, int x, int z) {
		int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
		for (int ox = -7; ox <= 7; ox++) {
			for (int oz = -5; oz <= 5; oz++) {
				int h = level.getHeight(Heightmap.Types.WORLD_SURFACE, x + ox, z + oz) - 1;
				if (h != top || !level.getBlockState(new BlockPos(x + ox, h, z + oz)).is(Blocks.WATER)) return null;
				if (!level.getBlockState(new BlockPos(x + ox, h - 1, z + oz)).is(Blocks.WATER)) return null;
			}
		}
		return new BlockPos(x, top + 1, z);
	}

	/** The block over the ground nearest a column, where the ground is dry and solid, or null. */
	private static BlockPos dryGround(ServerLevel level, int x, int z) {
		for (int ring = 0; ring <= 40; ring += 2) {
			for (int dx = -ring; dx <= ring; dx += 2) {
				for (int dz = -ring; dz <= ring; dz += 2) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
					int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + dx, z + dz);
					BlockState ground = level.getBlockState(new BlockPos(x + dx, h - 1, z + dz));
					if (ground.getFluidState().isEmpty() && ground.isSolid()) return new BlockPos(x + dx, h, z + dz);
				}
			}
		}
		return null;
	}

	/** A 2 wide, 3 tall portal in an obsidian frame running east and west, its lower west corner at {@code corner}. */
	private static void portal(ServerLevel level, BlockPos corner) {
		for (BlockPos pos : BlockPos.betweenClosed(corner.offset(-2, 0, -2), corner.offset(3, 6, 2))) {
			level.setBlock(pos, Blocks.AIR.defaultBlockState(), 18);
		}
		for (int a = -1; a <= 2; a++) {
			for (int up = -1; up <= 3; up++) {
				boolean frame = a == -1 || a == 2 || up == -1 || up == 3;
				level.setBlock(corner.east(a).above(up), frame ? Blocks.OBSIDIAN.defaultBlockState()
					: Blocks.NETHER_PORTAL.defaultBlockState().setValue(NetherPortalBlock.AXIS, Direction.Axis.X), 18);
			}
		}
	}

	/** Big Boats' showcase hull, deck at {@code y} over the water, christened by a bottle as a player does. */
	private static void ship(TestServerContext server, int x, int y, int z) {
		fill(server, x - 2, y, z - 4, x + 2, y, z + 3, "minecraft:oak_planks");
		fill(server, x - 1, y, z + 4, x + 1, y, z + 4, "minecraft:oak_planks");
		fill(server, x - 2, y + 1, z - 4, x - 2, y + 1, z + 3, "minecraft:spruce_planks");
		fill(server, x + 2, y + 1, z - 4, x + 2, y + 1, z + 3, "minecraft:spruce_planks");
		fill(server, x - 1, y + 1, z + 4, x + 1, y + 1, z + 4, "minecraft:spruce_planks");
		fill(server, x - 2, y + 1, z - 4, x + 2, y + 1, z - 4, "minecraft:spruce_planks");
		fill(server, x - 2, y + 2, z - 4, x + 2, y + 2, z - 4, "minecraft:spruce_planks");
		fill(server, x, y + 1, z, x, y + 6, z, "minecraft:oak_log");
		fill(server, x - 1, y + 4, z, x + 1, y + 4, z, "minecraft:oak_fence");
		fill(server, x - 1, y + 5, z, x + 1, y + 6, z, "minecraft:white_wool");
		server.runCommand("setblock %d %d %d big-boats-justfatlard:helm".formatted(x, y + 3, z - 4));
		server.runCommand(("summon big-boats-justfatlard:christening_bottle %d %d %d {Motion:[0.0,-0.4,0.0],"
			+ "Item:{id:\"big-boats-justfatlard:christening_bottle\",count:1,components:{\"minecraft:custom_name\":\"Wren\"}}}")
			.formatted(x, y + 10, z));
	}

	private static void fill(TestServerContext server, int x1, int y1, int z1, int x2, int y2, int z2, String block) {
		server.runCommand("fill %d %d %d %d %d %d %s".formatted(x1, y1, z1, x2, y2, z2, block));
	}
}
