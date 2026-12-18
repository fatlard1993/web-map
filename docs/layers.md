# Layers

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
