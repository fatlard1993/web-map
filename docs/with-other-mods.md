# With other mods

Web Map needs none of these. Each one installed on the server adds to the page, as a layer of its own that a viewer can turn off in the box at the top right, or as a button beside the ruler. [Layers](layers.md) says what each layer leaves off.

## Layers from other mods

![The map page over a lake and its shores: the ship Wren out on the water, a magenta line joining two portals named Long Walk across the land, a dashed red box round the area marked Orchard, a white box round an area glued for Player0, and the spawn, a player and map signs beside them](../screenshots/web-map-layers.png)

- **[Village Quests](https://github.com/fatlard1993/village-quests)**: a Villages layer, each village by its name and size.
- **[Player Portals](https://github.com/fatlard1993/player-portals)**: a Portal links layer, each tied pair of portals in its own colour, a hub's spokes as dotted lines, and where the far end is when it is in another world. Clicking a portal shows its other end.
- **[Big Boats](https://github.com/fatlard1993/big-boats)**: a Ships layer, each ship by name where she is while somebody is near her, and where she was last seen while nobody is.
- **[Redstone Photography](https://github.com/fatlard1993/redstone-photography)**: a Photos layer, a pin where each photo was taken that opens the photo. A camera block's photos share one pin.
- **[TP Me Plz](https://github.com/fatlard1993/tp-me-plz)**: a Shared places layer, each place a player has shared with everyone, by name and who shared it. Private places are never on the page.
- **[Area Rewind](https://github.com/fatlard1993/area-rewind)**: a Marked areas layer, each area marked with `/area mark`, dashed, and solid while a reset or restore of it waits. A button under the ruler lets you draw an area, in whole chunks, and gives the `/area mark` command for it.
- **[Kragle](https://github.com/fatlard1993/kragle)**: a Glued areas layer, each glued area in white with who it is glued for. A white button lets you draw an area, block by block, and gives the `/kragle` and `/unkragle` commands for it.
- **[Offline Skins](https://github.com/fatlard1993/offline-skins)**: players on the page are shown by their faces, from the skin each picked there or their own.

## With Pandorical

- **The map at a cartography table.** For players with Pandorical 15.63 or later, a cartography table's screen has a World map button. It opens the map of the dimension they are in, filling the window, on where they are standing. Drag it, or use the movement keys, and zoom with the scroll wheel or the plus and minus keys; Space goes back to where you are. It shows spawn, homes, villages, shared places, ships, portals, beacons, map signs, other mods' marks and players, from the same lists and pictures the page is given: players as late as on the page, nothing in a hidden area, and nothing from a layer switched off in the config. Photos, deaths, events, marked and glued areas and caves are on the page alone. Anyone who can use a table can see it, whatever login the page is behind. It closes when you leave the table.
- **[Pandorical](https://github.com/fatlard1993/pandorical)**: a player who turns off "Show me on maps" on its page of their settings is left off the Players and Homes layers.
- **Marks shared both ways.** The homes, villages, map signs and beacons on the page go out through Pandorical to every other map that reads its map markers, [Map++](https://github.com/fatlard1993/map-plus-plus)'s minimap among them, as shown here: a layer switched off, a hidden player's home and anything in a hidden area stay off those too. The other way, anything another mod marks for everyone through Pandorical that has no layer here shows in a Marked by other mods layer, in its colour, so a mod added later is on the page with no update to this one.
