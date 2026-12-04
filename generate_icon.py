#!/usr/bin/env python3
"""Generate Web Map's mod menu icon: the world as a map in a browser window.

A dark browser window, and in it land drawn the way Web Map draws it: top down, one pixel a block,
in the game's own map colours shaded by height against the block to the north. A coast, a river,
woods and a hill, with the map's player marker on it. Not a paper map in a frame: that is Map Plus
Plus.

Pure stdlib PNG reader and writer (zlib + struct) so it runs without Pillow, the same script
generated art approach as the rest of the suite. Deterministic: re-running produces identical
bytes. The marker is read straight out of the vanilla Minecraft jar and scaled nearest neighbour,
never smoothed.

Usage: python3 generate_icon.py [path/to/minecraft.jar]
"""


import glob
import os
import struct
import sys
import zipfile
import zlib

HERE = os.path.dirname(os.path.abspath(__file__))

CLEAR = (0, 0, 0, 0)
_JAR = None


def minecraft_version():
    """The version this mod targets, so the icon is cut from the same jar the
    mod is built against rather than whatever happens to be cached."""
    path = os.path.join(HERE, "gradle.properties")
    if not os.path.exists(path):
        return None
    for line in open(path):
        key, sep, value = line.partition("=")
        if sep and key.strip() == "minecraft_version":
            return value.strip()
    return None


def find_jar():
    """Loom caches the remapped Minecraft jars after a build; that is where the
    vanilla art comes from. Override with an argument or $MINECRAFT_JAR."""
    global _JAR
    if _JAR:
        return _JAR
    if len(sys.argv) > 1:
        _JAR = sys.argv[1]
        return _JAR
    if os.environ.get("MINECRAFT_JAR"):
        _JAR = os.environ["MINECRAFT_JAR"]
        return _JAR
    cache = os.path.expanduser("~/.gradle/caches/fabric-loom")
    names = ("minecraft-merged.jar", "minecraft-client.jar")
    found = []
    version = minecraft_version()
    if version:
        for name in names:
            found += glob.glob(os.path.join(cache, version, name))
    if not found:
        for name in names:
            found += glob.glob(os.path.join(cache, "*", name))
    if not found:
        sys.exit("no cached Minecraft jar found: build the mod once, "
                 "or pass a jar path as the first argument")
    _JAR = max(found, key=os.path.getmtime)
    return _JAR


def vanilla(name):
    """Read assets/minecraft/textures/<name> out of the vanilla jar."""
    with zipfile.ZipFile(find_jar()) as jar:
        return decode_png(jar.read("assets/minecraft/textures/" + name))


def decode_png(data):
    """Minimal PNG reader: no interlacing, every colour type and bit depth
    vanilla actually ships. Returns rows of RGBA tuples."""
    pos = 8
    idat = b""
    width = height = depth = ctype = None
    palette = trns = None
    while pos < len(data):
        (length,) = struct.unpack(">I", data[pos:pos + 4])
        tag = data[pos + 4:pos + 8]
        body = data[pos + 8:pos + 8 + length]
        pos += 12 + length
        if tag == b"IHDR":
            width, height, depth, ctype, _, _, interlace = struct.unpack(">IIBBBBB", body)
            assert interlace == 0, "interlaced PNG not supported"
        elif tag == b"PLTE":
            palette = body
        elif tag == b"tRNS":
            trns = body
        elif tag == b"IDAT":
            idat += body
        elif tag == b"IEND":
            break

    channels = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}[ctype]
    stride = (width * channels * depth + 7) // 8
    step = max(1, (channels * depth) // 8)
    raw = zlib.decompress(idat)
    out = bytearray(stride * height)
    prev = bytearray(stride)
    p = 0
    for y in range(height):
        filt = raw[p]
        p += 1
        line = bytearray(raw[p:p + stride])
        p += stride
        if filt == 1:
            for i in range(step, stride):
                line[i] = (line[i] + line[i - step]) & 0xFF
        elif filt == 2:
            for i in range(stride):
                line[i] = (line[i] + prev[i]) & 0xFF
        elif filt == 3:
            for i in range(stride):
                a = line[i - step] if i >= step else 0
                line[i] = (line[i] + ((a + prev[i]) >> 1)) & 0xFF
        elif filt == 4:
            for i in range(stride):
                a = line[i - step] if i >= step else 0
                b = prev[i]
                c = prev[i - step] if i >= step else 0
                pa, pb, pc = abs(b - c), abs(a - c), abs(a + b - 2 * c)
                pr = a if (pa <= pb and pa <= pc) else (b if pb <= pc else c)
                line[i] = (line[i] + pr) & 0xFF
        out[y * stride:(y + 1) * stride] = line
        prev = line

    pixels = []
    if depth < 8:
        per = 8 // depth
        mask = (1 << depth) - 1
        for y in range(height):
            base = y * stride
            row = []
            for x in range(width):
                i = x * channels
                value = (out[base + i // per] >> (8 - depth * (i % per + 1))) & mask
                if ctype == 3:
                    r, g, b = palette[value * 3:value * 3 + 3]
                    a = trns[value] if trns and value < len(trns) else 255
                    row.append((r, g, b, a))
                else:
                    v = value * 255 // mask
                    row.append((v, v, v, 255))
            pixels.append(row)
        return pixels

    for y in range(height):
        base = y * stride
        row = []
        for x in range(width):
            i = base + x * channels
            if ctype == 6:
                row.append(tuple(out[i:i + 4]))
            elif ctype == 2:
                row.append((out[i], out[i + 1], out[i + 2], 255))
            elif ctype == 4:
                row.append((out[i], out[i], out[i], out[i + 1]))
            elif ctype == 0:
                row.append((out[i], out[i], out[i], 255))
            else:
                r, g, b = palette[out[i] * 3:out[i] * 3 + 3]
                a = trns[out[i]] if trns and out[i] < len(trns) else 255
                row.append((r, g, b, a))
        pixels.append(row)
    return pixels


def write_png(path, pixels):
    """pixels: rows of RGBA tuples."""
    height = len(pixels)
    width = len(pixels[0])
    raw = b"".join(b"\x00" + b"".join(bytes(px) for px in row) for row in pixels)

    def chunk(tag, body):
        c = tag + body
        return struct.pack(">I", len(body)) + c + struct.pack(">I", zlib.crc32(c))

    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    png = (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr)
           + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(png)
    print("wrote %s (%dx%d)" % (path, width, height))


def scale(pixels, n):
    """Nearest neighbour only: these are pixel textures, never smooth them."""
    return [[px for px in row for _ in range(n)] for row in pixels for _ in range(n)]

def shade(px, factor):
    return (min(255, int(px[0] * factor)), min(255, int(px[1] * factor)),
            min(255, int(px[2] * factor)), px[3])



def here(path):
    """A texture this mod ships, read from the repo rather than the jar."""
    with open(os.path.join(HERE, path), "rb") as f:
        return decode_png(f.read())


def paste(canvas, sprite, left, top):
    """Lay sprite over canvas, skipping its clear pixels and anything off the edge."""
    for y, row in enumerate(sprite):
        for x, px in enumerate(row):
            if px[3] > 0 and 0 <= top + y < len(canvas) and 0 <= left + x < len(canvas[0]):
                canvas[top + y][left + x] = px


def tint(pixels, colour):
    """Biome tint, the way the game applies it: multiply the grey texture by the colour."""
    return [[(px[0] * colour[0] // 255, px[1] * colour[1] // 255, px[2] * colour[2] // 255, px[3])
             for px in row] for row in pixels]


def fill(colour, width, height):
    return [[colour] * width for _ in range(height)]


OUT = os.path.join(HERE, "src/main/resources/assets/web-map-justfatlard/icon.png")

# MapColor base colours, as the game defines them.
GRASS = (0x7F, 0xB2, 0x38)
SAND = (0xF7, 0xE9, 0xA3)
WATER = (0x40, 0x40, 0xFF)
PLANT = (0x00, 0x7C, 0x00)
STONE = (0x70, 0x70, 0x70)
SNOW = (0xFF, 0xFF, 0xFF)
# The map's brightness steps: lower than the block to the north, level with it, higher.
LOW, NORMAL, HIGH = 180, 220, 255

# Browser chrome.
FRAME = (0x1E, 0x1F, 0x22, 255)
BAR = (0x3C, 0x40, 0x43, 255)
DOTS = ((0xFF, 0x5F, 0x57, 255), (0xFE, 0xBC, 0x2E, 255), (0x28, 0xC8, 0x40, 255))

SIZE = 64          # drawn at half size, doubled at the end
MAP_LEFT, MAP_TOP = 3, 11
MAP_W, MAP_H = SIZE - 6, SIZE - 14


def hash01(x, y, seed):
    """A fixed pseudo random number in [0, 1) for a lattice point: no random module, same every run."""
    n = (x * 374761393 + y * 668265263 + seed * 2147483647) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65536.0


def noise(x, y, cell, seed):
    """Smoothed value noise over a lattice cell wide."""
    gx, gy = x / cell, y / cell
    x0, y0 = int(gx), int(gy)
    fx, fy = gx - x0, gy - y0
    fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
    a, b = hash01(x0, y0, seed), hash01(x0 + 1, y0, seed)
    c, d = hash01(x0, y0 + 1, seed), hash01(x0 + 1, y0 + 1, seed)
    return (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy


def height(x, y):
    """Land rising from a sea in the south west to a hill in the north east, cut by a river."""
    h = 56 + (x - y) * 0.5 + noise(x, y, 14, 1) * 14 + noise(x, y, 5, 2) * 4
    river = abs(y - 22 - 6 * noise(x, 0, 12, 3) - x * 0.15)
    if river < 2.2:
        h = min(h, 60)
    return h


def block(x, y):
    """What the map shows at a block: its colour and the height that shades it."""
    h = height(x, y)
    if h < 62:
        return WATER, 62
    if h < 63.2:
        return SAND, int(h)
    if h > 86:
        return (SNOW if h > 92 else STONE), int(h)
    if noise(x, y, 7, 4) > 0.55:
        # Trees stand above the ground they grow on, which is what gives woods their texture.
        return PLANT, int(h) + 4 + int(hash01(x, y, 5) * 3)
    return GRASS, int(h)


def draw_map():
    cells = [[block(x, y) for x in range(MAP_W)] for y in range(-1, MAP_H)]
    out = []
    for y in range(MAP_H):
        row = []
        for x in range(MAP_W):
            colour, h = cells[y + 1][x]
            north = cells[y][x][1]
            if colour == WATER:
                # Water is shaded by depth in the game; a fixed checker of its two shades stands in.
                step = NORMAL if (x + y) % 2 else LOW
                if height(x, y) > 59:
                    step = HIGH if (x + y) % 2 else NORMAL
            else:
                step = HIGH if h > north else LOW if h < north else NORMAL
            row.append(tuple(c * step // 255 for c in colour) + (255,))
        out.append(row)
    return out


def build_icon():
    canvas = fill(FRAME, SIZE, SIZE)
    for x, y in ((0, 0), (SIZE - 1, 0), (0, SIZE - 1), (SIZE - 1, SIZE - 1)):
        canvas[y][x] = CLEAR
    for i, colour in enumerate(DOTS):
        for dy in range(2):
            for dx in range(2):
                canvas[4 + dy][3 + i * 4 + dx] = colour
    for y in range(3, 7):
        for x in range(16, SIZE - 3):
            canvas[y][x] = BAR
    paste(canvas, draw_map(), MAP_LEFT, MAP_TOP)
    icon = scale(canvas, 2)
    # The player marker, at three times its size on the map's doubled pixels.
    paste(icon, scale(vanilla("map/decorations/player.png"), 3), 2 * MAP_LEFT + 66, 2 * MAP_TOP + 30)
    return icon


if __name__ == "__main__":
    icon = build_icon()
    assert len(icon) == 128 and len(icon[0]) == 128, "mod menu icons are 128x128"
    write_png(OUT, icon)
