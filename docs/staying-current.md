# How it stays current

- A chunk is drawn when it loads and again whenever something in it changes, a few chunks each tick so no single tick carries the load. A chunk that changes without looking any different, a furnace burning say, is not drawn again.
- A page left open fetches new tiles when the server has drawn something.
- When nothing is loading or changing, nothing is drawn. Player positions and the other layers are still written every few seconds while the server runs.

The world as it was before the map was installed is drawn once (and once more when an update adds to what each chunk holds), from the saved region files, without loading any of it into the game. It runs at low priority alongside everything else, even while an empty server is paused, picks up where it stopped after a restart, and is not repeated once finished. A large world takes a while: roughly an hour for a million chunks. A chunk drawn live meanwhile is newer than its save, and keeps the live drawing.

The Nether is drawn as a slice a little under its roof, so it shows the floor and its caves rather than the roof. The End is drawn from above, the void left empty.
