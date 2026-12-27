# Web Map - Development Guide

For what the mod is and how it works, see [README.md](README.md).

## Installation

Install on the server alongside Fabric API (see `fabric.mod.json`); clients need nothing. Version targets live in `gradle.properties` (Minecraft, loader, Fabric API) and `fabric.mod.json` (Java).

## Building

The village, portal, ship, photo, shared place, area and glue layers, players' faces and the "Show me on maps" setting compile against their mods' jars, so `village-quests`, `player-portals`, `big-boats`, `redstone-photography`, `tp-me-plz`, `area-rewind`, `kragle`, `offline-skins` and `pandorical` must be checked out and built beside this one (`mc-build <mod>`). The build says which is missing if one is.

```
./gradlew build
```

## Testing

`./gradlew test` includes `DrawingTest`, which opens the page in a headless Chromium and draws areas on it with real mouse and touch input; it is skipped where there is no Chromium (`WEB_MAP_BROWSER` names one), and `WEB_MAP_PAGE` runs it against another copy of the page. `./gradlew build` compiles the gametests; `./gradlew verify` runs them, on a headless test server: the top block of a column is the one drawn, a change reaches its tile and its info picture, the tiles reach down far enough to show everything drawn, map signs are found live and saved, the cave view shows a cave's floor but not a house's, a hidden area is never drawn, positions are shown the delay late, deaths are kept, an explosion is a mark in `events.json` for ten minutes, and a boss deep underground is left off it while underground players are. `./gradlew runClientGameTest` opens a singleplayer world: the page is written into that world's folder and served on this machine only, nothing beside it can be asked for, a player without cheats gets the link but can't list or unhide hidden areas, and the page stops being served when the world closes.

## Trying it

`./gradlew runServer` starts a server in `run/`. With nobody connected almost no chunks load, so load some from the console, for example `forceload add -100 -100 100 100`; a `fill` high above them shows a change reaching the map within seconds. To try the integrated layers, put the built jars of the mods above in `run/mods/`.

Open the map through a local web server, since the page fetches its tiles, which a browser refuses from a `file:` address:

```
cd run/web-map && python3 -m http.server 8000
```

## Pictures

`WEB_MAP_SHOWCASE=1 xvfb-run -a -s "-screen 0 2048x1152x24" ./gradlew runClientGameTest` runs the showcase (see `Showcase`), which draws a seeded square of world and has a headless Chromium picture the page. With the variable set, the build also puts the sibling jars above in the test game, so the showcase stages a ship, a pair of linked portals, a marked area and a glued one (`OtherMods`) and pictures the page again.

- `screenshots/web-map.png`: the page on the drawn square at zoom 5, no crop.
- `screenshots/web-map-layers.png`: the same view with the Ships, Portal links, Marked areas and Glued areas layers on it, no crop; `mc-shots` kept it a PNG. Used in [With other mods](docs/with-other-mods.md).

A run rewrites both; put back whichever one you did not mean to retake.
