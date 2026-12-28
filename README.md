# Web Map

<a href="https://fatlard1993.github.io/ender-index/mod/github/fatlard1993/web-map"><img src="https://fatlard1993.github.io/ender-index/badge.svg" alt="Get it on ender index"></a>

The world as a map in a web page: top-down, one pixel a block, coloured and shaded the way an in-game map is. Every block that has a map colour shows in its own, including blocks other mods add, so there is no resource pack to keep in step.

![The map page in a browser: a stretch of world from above, a lake, a village with its paths, an autumn forest and a snowy mountain, with the spawn, a player and three map signs marked, and the zoom, search and layer buttons over it](screenshots/web-map.png)

## What it does

- **It keeps current.** A chunk is drawn when it loads and again whenever something in it changes, and the world as it was before the map was installed is drawn once, from the saved region files.
- **Layers over the map**: players, homes, spawn, map signs, beacons, deaths, recent events, the world border, day and night, sky builds, caves and a grid, and more when other mods are installed: villages, portal links, ships, photos, shared places, marked and glued areas. Each viewer shows or hides layers in the box at the top right.
- **A sign whose first line is `[map]` is a marker**, named by its other lines.
- **Clicking the map says where that spot is**, its biome, what it is made of and how high it is, with buttons to copy its coordinates or a `/tp` command. The search box finds what the layers show by name, in any dimension.
- **It opens in the game too**, from a World map button on the cartography table, for players with [Pandorical](https://github.com/fatlard1993/pandorical). [With other mods](docs/with-other-mods.md) says what it shows.
- **Players are shown 30 seconds late**, and anyone sneaking or more than 8 blocks underground is left off.

## In a world of your own

The map draws a singleplayer world too. `/webmap` gives its link, to a page served from your own computer while the world is open and reachable from nowhere else; the first time a world opens with the map, you are told once. Each world keeps its own map, in `web-map-page` in its folder, so deleting the world deletes its map.

## Learn more

- [Layers](docs/layers.md): every layer, what it shows and what it leaves off, and the marks it shares with other maps through Pandorical.
- [Using the page](docs/using-the-map.md): clicking a spot, links, search, the ruler, selecting an area for Area Rewind or Kragle, and labels that overlap.
- [How it stays current](docs/staying-current.md): when a chunk is drawn, drawing the saved world, and how the Nether and the End are drawn.
- [Settings, hiding an area, and what it writes](docs/server.md): every setting in the config file, hiding an area from the map, and the files the map writes.
- [With other mods](docs/with-other-mods.md): the layers and buttons each of Village Quests, Player Portals, Big Boats, Redstone Photography, TP Me Plz, Area Rewind, Kragle and Offline Skins adds, and the marks shared with other maps through Pandorical.

## For server owners

### Installing

On a server it runs there, beside [Fabric API](https://modrinth.com/mod/fabric-api), and nothing needs to be installed by players.

### Settings

`config/web-map-justfatlard.json`, read when the server starts, so a change takes a restart. Every setting, hiding an area with `/webmap hide`, and every file the map writes are in [Settings, hiding an area, and what it writes](docs/server.md).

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
