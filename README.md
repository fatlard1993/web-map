# Web Map

<a href="https://fatlard1993.github.io/ender-index/mod/github/fatlard1993/web-map"><img src="https://fatlard1993.github.io/ender-index/badge.svg" alt="Get it on ender index"></a>

The world as a map in a web page: top-down, one pixel a block, coloured and shaded the way an in-game map is. Every block that has a map colour shows in its own, including blocks other mods add, so there is no resource pack to keep in step.

![The map page in a browser: a stretch of world from above, a lake, a village with its paths, an autumn forest and a snowy mountain, with the spawn, a player and three map signs marked, and the zoom, search and layer buttons over it](screenshots/web-map.png)

## Layers

The page can show, over the map:

- **Players**, where everyone online was 30 seconds ago, updated every five seconds and gliding between, shown by their face when Offline Skins is installed; spectators, invisible players, anyone sneaking and anyone more than 8 blocks underground are left off
- **Homes**, the bed or respawn anchor of everyone who has played, online or not, by name; with Pandorical installed, a player who turns off "Show me on maps" on its page of their settings is left off both of these
- **Villages**, by name and size, when Village Quests is installed
- **Spawn**
- **Portal links**, when Player Portals is installed: each tied pair in its own colour, a hub's spokes as dotted lines, and where the far end is when it is in another world; clicking a portal shows its other end, switching dimension if need be
- **Ships**, when Big Boats is installed: where each ship is while somebody is near it, and where it was last seen while nobody is; a ship broken up is let go, and one unseen for 30 days is forgotten
- **Photos**, when Redstone Photography is installed: a pin where each photo was taken, which opens the photo, and tapping it fills the window; photos taken from the same block, as a camera block's are, share one pin and step through newest first; photos taken before this was installed have no recorded place and are not pinned
- **Signs**: a sign whose first line is `[map]` is a marker, named by its other lines
- **Shared places**, when TP Me Plz is installed: each place a player has shared with everyone, by name and who shared it
- **Beacons**, every beacon with its name and effects, and the box its effects reach while it is lit
- **Marked areas**, when Area Rewind is installed: each area marked with `/area mark`, dashed, and solid once a reset or restore of it is waiting to be applied; an area reaching into a hidden area is left off
- **Glued areas**, when Kragle is installed: each area glued with `/kragle`, in white, with who it is glued for; an area reaching into a hidden area is left off
- **Marked by other mods**: any place another mod marks for every map through Pandorical that has no layer of its own here, in its colour and named with what kind of mark it is, so a mod added later shows without an update to this one. Only marks meant for everyone are shown; one kept for some players never is
- **Deaths**, each player's last three, for 30 days, with the death message and height
- **Recent events**, for ten minutes each, fading as they age and labelled with how many minutes ago: explosions (a creeper's or TNT's, not a wind charge's or a firework's pop), a raid starting, and a wither, ender dragon or warden spawning or being defeated. Several of one kind close together are one mark with a count, so a run of TNT is not a trail of marks. They are shown as late as players are, and anything more than 8 blocks underground (an explosion, a boss, a raid's centre) is left off while underground players are, so the marks never say where someone is at that moment, where they hide, or trace a miner's tunnels
- **World border**
- **Day and night**: the overworld darkens at night, with the time of day beside the coordinates
- **Sky builds**, on until a viewer turns it off, which shows the ground under anything built in the sky, cloud kingdoms and floating bases, in its place: anything with 16 blocks or more of open air under it and ground below, except leaves and roofs of natural rock or ice (icicles and ice crystals included, crafted ice bricks not), which are canopies and caves
- **Caves**, off until a viewer turns it on: the overworld's caves instead of its surface, the floor of the first opening under each spot, darker the deeper it is
- **Grid**, region and chunk lines with region numbers, off until a viewer turns it on

With Pandorical, the homes, villages, map signs and beacons this map shows also go to every other map that reads Pandorical's map markers, [Map++](https://github.com/fatlard1993/map-plus-plus)'s minimap among them, exactly as shown here: a layer switched off, a dimension not drawn, a home whose owner turned off "Show me on maps" and anything in a hidden area stay off those too. A hidden area also keeps every other mod's marks off every map, and if the settings file cannot be read, no map shows any marks until it is fixed.

Each viewer shows or hides layers in the box at the top right (tap it on a phone), and the page remembers their choice in their browser.

Clicking the map says where that spot is, its biome, what it is made of and how high it is, with buttons to copy its coordinates, a `/tp` command that lands in the dimension shown, or a link to it, and the matching spot in the Nether or overworld. The address bar always holds the dimension and view, so a link sent to someone opens on the same spot. The search box finds players, homes, villages, portals, ships, signs, beacons, shared places, marked and glued areas, other mods' marks, deaths and recent events by name in any dimension, or goes to typed coordinates; the ruler measures a distance along points clicked in turn, with how long it takes to walk and sprint. With Area Rewind installed, the button under the ruler selects an area: click two corners, and it snaps out to whole chunks and gives a `/area mark` command to copy and run in game, in the dimension shown. The page only hands over the command; marking, and queuing a reset or restore, happen in game. With Kragle installed, the white button under that one selects an area block by block and gives the `/kragle` command to glue it for the players typed in, or for whoever runs it, and the `/unkragle` command to take the glue off; it covers whole columns unless a lowest and highest height are filled in.

Labels that would overlap gather into one list at the first of them, the rest keeping their dots; clicking a name in it does what clicking that label would, and clicking elsewhere in it zooms in until they spread apart. The map zooms out as far as it takes to see everything drawn, and the button under the zoom buttons shows all of it at once.

An op can hide an area from the map, a secret base say, with `/webmap hide <name> <radius>` where they stand; it looks like map nobody has explored.

## How it stays current

- A chunk is drawn when it loads and again whenever something in it changes, a few chunks each tick so no single tick carries the load. A chunk that changes without looking any different, a furnace burning say, is not drawn again.
- A page left open fetches new tiles when the server has drawn something.
- When nothing is loading or changing, nothing is drawn. Player positions and the other layers are still written every few seconds while the server runs.

The world as it was before the map was installed is drawn once (and once more when an update adds to what each chunk holds), from the saved region files, without loading any of it into the game. It runs at low priority alongside everything else, even while an empty server is paused, picks up where it stopped after a restart, and is not repeated once finished. A large world takes a while: roughly an hour for a million chunks. A chunk drawn live meanwhile is newer than its save, and keeps the live drawing.

The Nether is drawn as a slice a little under its roof, so it shows the floor and its caves rather than the roof. The End is drawn from above, the void left empty.

## In a world of your own

The map draws a singleplayer world too. `/webmap` gives its link, to a page served from your own computer while the world is open and reachable from nowhere else; the first time a world opens with the map, you are told once. Each world keeps its own map, in `web-map-page` in its folder, so deleting the world deletes its map.

## For server owners

### Installing

On a server it runs there, beside [Fabric API](https://modrinth.com/mod/fabric-api), and nothing needs to be installed by players.

### Settings

`config/web-map-justfatlard.json`, read when the server starts, so a change takes a restart:

- `dimensions`: the dimensions drawn, by id; default the overworld, the Nether and the End. Anything not listed is never written: no tiles, players, homes, ships, photos or portal ends in it. Tiles already drawn for a dimension you take off the list stay in `web-map/tiles/` until you delete its folder.
- `players`, `homes`, `villages`, `spawn`, `portals`, `ships`, `photos`: each layer on or off, all on by default. A layer switched off is never written, so no viewer can see it.
- `caves`: the dimensions whose caves are drawn too, by id; default the overworld.
- `signs`, `beacons`, `places`, `deaths`, `events`, `border`, `daylight`, `areas`, `glued`, `others`: these layers on or off, all on by default. With `areas` off, the area selection button is gone too, and with `glued` off, the glue button.
- `hideSneaking`, `hideUnderground`: leave players off the map while they sneak, or while they are more than 8 blocks under the surface (never in the Nether, whose roof would hide everyone); both on by default. `hideUnderground` leaves recent events that deep off too.
- `playerDelaySeconds`: how late players' positions are shown, so the map cannot be used to chase anyone; 30 by default, 0 for none.
- `hiddenAreas`: areas never drawn and with no markers, kept by the commands below.
- `backfill`: draw the saved world as described above; on by default. Which regions are done is kept in the world folder, in `web-map/drawn-regions.json`; delete it to draw the saved world again.

### Hiding an area

An op can hide an area, a secret base say, with `/webmap hide <name> <radius>` where they stand. Nothing in it is drawn, what was drawn there is blanked, and no marker in it is listed. It is hidden in a shape made to look like map nobody has explored yet, ragged and lumpy and not centred on the spot, rather than as a box or a blur that would say something is there. `/webmap hidden` lists the hidden areas and `/webmap unhide <name>` shows one again, drawn as its chunks load or change.

If the file cannot be read, nothing is drawn and no layer is offered until it is fixed, rather than every layer being switched back on.

### What it writes

Everything the page needs goes in `web-map/` in the server's folder, and nothing else does:

- `index.html`, `map.js`, `map.css` and `leaflet/`, the page and the map library it runs on, put back at every start
- `tiles/`, the map, in 512-pixel squares, from a pixel a block out to as far as it takes for everything drawn to fit in four; the caves and the ground under sky builds are beside each dimension's, as `<dimension>.caves` and `<dimension>.under`
- `info/`, what is in each column, for the page to say what a clicked spot is, and `info/palette.json`, the names its numbers stand for
- `heads/`, players' faces
- `meta.json`, what the server offers; `players.json` and `markers.json`, the layers; `events.json`, the recent events; `world.json`, the time of day and world borders; `version.json`, when tiles last changed and how far each dimension's reach
- `photos/`, copies of the pinned photos

Where ships were last seen and players died, the map signs and beacons, the info palette, and which saved regions are drawn are kept in the world folder, in `web-map/`, not in the served folder.

### Serving it

The folder is plain files; serve it with any web server. The map shows where everyone builds and sleeps, so if it can be reached from outside:

- Put it behind a password, over HTTPS only: a password sent over plain HTTP is readable on the way.
- Serve exactly the `web-map/` folder. The server's folder above it holds `server.properties`, with the RCON password, and `ops.json`.
- Leave directory listing off.

With Caddy, for example:

```
map.example.com {
	root * /path/to/server/web-map
	basic_auth {
		family <hash from `caddy hash-password`>
	}
	header /tiles/* Cache-Control "no-cache"
	file_server
}
```

### Mods that do the same job

BlueMap, squaremap, Dynmap and Pl3xMap each draw the world as a web map too, so with one installed the server draws it twice. Each is listed as a conflict in this mod's manifest, so the loader says so at startup.

### Development

Building and trying it are in [DEVELOPMENT.md](DEVELOPMENT.md).
