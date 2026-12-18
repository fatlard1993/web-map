# Settings, hiding an area, and what it writes

### Settings

`config/web-map-justfatlard.json`, read when the server starts, so a change takes a restart:

- `dimensions`: the dimensions drawn, by id; default the overworld, the Nether and the End. Anything not listed is never written: no tiles, players, homes, ships, photos or portal ends in it. Tiles already drawn for a dimension you take off the list stay in `web-map/tiles/` until you delete its folder.
- `players`, `homes`, `villages`, `spawn`, `portals`, `ships`, `photos`: each layer on or off, all on by default. A layer switched off is never written, so no viewer can see it.
- `caves`: the dimensions whose caves are drawn too, by id; default the overworld.
- `signs`, `beacons`, `places`, `deaths`, `events`, `border`, `daylight`, `areas`, `glued`, `others`: these layers on or off, all on by default. With `areas` off, the area selection button is gone too, and with `glued` off, the glue button.
- `hideSneaking`, `hideUnderground`: leave players off the map while they sneak, or while they are more than 8 blocks under the surface (never in the Nether, whose roof would hide everyone); both on by default. `hideUnderground` leaves recent events that deep off too.
- `playerDelaySeconds`: how late players' positions are shown, so the map cannot be used to chase anyone; 30 by default, 0 for none.
- `hiddenAreas`: areas never drawn and with no markers, kept by the commands below.
- `backfill`: draw the saved world as [described](staying-current.md); on by default. Which regions are done is kept in the world folder, in `web-map/drawn-regions.json`; delete it to draw the saved world again.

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
