#!/usr/bin/env python3
"""Procedural texture generator for missile_program.

Every texture this mod ships is computed here rather than drawn, which makes originality
structural instead of asserted: the art is a program, the program is in the repository, and
re-running it reproduces every file byte for byte.

Deliberately parameterised by size. Cosmos' generator hardcoded 16x16 and silently truncated two
64x64 entity sheets to their top-left corner; every block texture is 16x16, so nothing complained
for months (CLAUDE.md rule 9). This one takes width and height everywhere and asserts the buffer
it writes matches the size it was asked for.

Usage:  python3 tools/gen-textures.py [--check]
        --check regenerates into a temp dir and diffs, without touching the tree.
"""

import argparse
import os
import shutil
import struct
import sys
import tempfile
import zlib

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
ASSETS = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'missile_program', 'textures')


# ---------------------------------------------------------------- PNG writing

def write_png(path, width, height, pixels):
    """Write RGBA8 pixels (a flat list of (r,g,b,a)) as a PNG.

    Asserts the pixel count matches width*height so a generator that produced the wrong shape
    fails here rather than shipping a truncated sheet.
    """
    if len(pixels) != width * height:
        raise ValueError(
            f'{path}: got {len(pixels)} pixels for a {width}x{height} image '
            f'({width * height} expected) - the generator and the declared size disagree')

    raw = bytearray()
    for y in range(height):
        raw.append(0)  # filter type 0 (None) for this scanline
        for x in range(width):
            r, g, b, a = pixels[y * width + x]
            raw += bytes((r & 255, g & 255, b & 255, a & 255))

    def chunk(tag, data):
        return (struct.pack('>I', len(data)) + tag + data
                + struct.pack('>I', zlib.crc32(tag + data) & 0xFFFFFFFF))

    png = b'\x89PNG\r\n\x1a\n'
    png += chunk(b'IHDR', struct.pack('>IIBBBBB', width, height, 8, 6, 0, 0, 0))
    png += chunk(b'IDAT', zlib.compress(bytes(raw), 9))
    png += chunk(b'IEND', b'')

    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'wb') as handle:
        handle.write(png)


# ------------------------------------------------------------------- utility

class Rng:
    """SplitMix64. Deterministic and seeded per texture, so output is reproducible."""

    def __init__(self, seed):
        self.state = seed & 0xFFFFFFFFFFFFFFFF

    def next(self):
        self.state = (self.state + 0x9E3779B97F4A7C15) & 0xFFFFFFFFFFFFFFFF
        z = self.state
        z = ((z ^ (z >> 30)) * 0xBF58476D1CE4E5B9) & 0xFFFFFFFFFFFFFFFF
        z = ((z ^ (z >> 27)) * 0x94D049BB133111EB) & 0xFFFFFFFFFFFFFFFF
        return z ^ (z >> 31)

    def float(self):
        return (self.next() >> 11) / float(1 << 53)

    def below(self, n):
        return self.next() % n


def clamp8(v):
    return max(0, min(255, int(v)))


def shade(base, amount):
    r, g, b, a = base
    return (clamp8(r + amount), clamp8(g + amount), clamp8(b + amount), a)


# ------------------------------------------------------------------- recipes

def noisy_fill(width, height, base, spread, seed):
    """A stone-like matrix: the base colour jittered per pixel."""
    rng = Rng(seed)
    out = []
    for _ in range(width * height):
        out.append(shade(base, rng.below(spread * 2 + 1) - spread))
    return out


def scatter_flecks(pixels, width, height, colour, glow, count, seed):
    """Speckle glowing flecks over a matrix.

    Each fleck is a bright core with a darker rim, which is what makes an ore read as embedded in
    the rock rather than painted on top of it.
    """
    rng = Rng(seed)
    for _ in range(count):
        cx = rng.below(width)
        cy = rng.below(height)
        pixels[cy * width + cx] = colour
        # A dim halo on two neighbours: enough to suggest depth, cheap enough to stay crisp.
        for dx, dy in ((1, 0), (0, 1)):
            nx, ny = cx + dx, cy + dy
            if nx < width and ny < height and rng.float() < 0.55:
                pixels[ny * width + nx] = shade(colour, -glow)
    return pixels


def metal_block(width, height, base, seed, rivets=True):
    """A plated metal block: panel shading, a border, and rivets in the corners."""
    rng = Rng(seed)
    out = []
    for y in range(height):
        for x in range(width):
            edge = min(x, y, width - 1 - x, height - 1 - y)
            tone = 18 if edge == 0 else (8 if edge == 1 else 0)
            out.append(shade(base, tone - rng.below(9)))
    if rivets:
        for rx, ry in ((2, 2), (width - 3, 2), (2, height - 3), (width - 3, height - 3)):
            out[ry * width + rx] = shade(base, 46)
    return out


def ingot(width, height, base, seed):
    """A flat item ingot: a lozenge with a lit top-left bevel."""
    rng = Rng(seed)
    out = [(0, 0, 0, 0)] * (width * height)
    top, bottom = 5, height - 5
    for y in range(top, bottom):
        inset = 4 if y in (top, bottom - 1) else 3
        for x in range(inset, width - inset):
            lit = 26 if (y == top or x == inset) else (-22 if y == bottom - 1 else 0)
            out[y * width + x] = shade(base, lit - rng.below(7))
    return out


def raw_lump(width, height, base, seed):
    """A raw chunk: an irregular blob rather than a shaped bar."""
    rng = Rng(seed)
    out = [(0, 0, 0, 0)] * (width * height)
    cx, cy = width / 2.0, height / 2.0
    for y in range(height):
        for x in range(width):
            dx, dy = (x + 0.5 - cx) / (width / 2.0), (y + 0.5 - cy) / (height / 2.0)
            d = dx * dx + dy * dy
            if d < 0.55 + rng.float() * 0.18:
                lit = 22 if (dx + dy) < -0.35 else (-20 if (dx + dy) > 0.5 else 0)
                out[y * width + x] = shade(base, lit - rng.below(11))
    return out


def cylinder_item(width, height, base, tip, seed):
    """A casing: a vertical tube with a shaded barrel and a coloured tip."""
    rng = Rng(seed)
    out = [(0, 0, 0, 0)] * (width * height)
    left, right = 5, width - 5
    for y in range(2, height - 2):
        for x in range(left, right):
            across = (x - left) / float(right - left - 1) if right - left > 1 else 0.5
            lit = int(30 - 60 * across)
            colour = tip if y < 5 else base
            out[y * width + x] = shade(colour, lit - rng.below(7))
    return out


def circuit_item(width, height, board, trace, seed):
    """A guidance computer: a board with traces and a couple of bright contacts."""
    rng = Rng(seed)
    out = [(0, 0, 0, 0)] * (width * height)
    for y in range(3, height - 3):
        for x in range(3, width - 3):
            out[y * width + x] = shade(board, -rng.below(9))
    for y in range(4, height - 4, 3):
        for x in range(4, width - 4):
            out[y * width + x] = shade(trace, -rng.below(5))
    for x, y in ((5, 5), (width - 6, height - 6)):
        out[y * width + x] = shade(trace, 60)
    return out



def warhead_item(width, height, body, accent, stripes, seed, bands=1):
    """A warhead: a nose cone over a body, with an accent band and optional hazard stripes.

    Conventional tiers get a plain body; heavy tiers get the stripes, which is the visual tell
    Part 3 asks for — you should be able to tell a heavy warhead from a conventional one in a
    hotbar without reading the tooltip.
    """
    rng = Rng(seed)
    out = [(0, 0, 0, 0)] * (width * height)
    cx = width / 2.0

    for y in range(2, height - 2):
        # The nose tapers over the top third; the body is straight below it.
        t = (y - 2) / float(height - 5)
        half = 1.0 + 4.0 * min(t / 0.38, 1.0)
        for x in range(width):
            if abs(x + 0.5 - cx) > half:
                continue
            across = (x + 0.5 - cx) / max(half, 0.001)
            lit = int(26 - 34 * (across + 1.0) / 2.0)

            colour = body
            if stripes and 0.45 < t < 0.72 and ((x + y) % 4) < 2:
                colour = accent
            elif 0.74 < t < 0.84:
                colour = accent
            elif bands > 1 and 0.60 < t < 0.68:
                colour = accent

            out[y * width + x] = shade(colour, lit - rng.below(7))

    # Fins at the base.
    for y in range(height - 5, height - 2):
        for x in (3, width - 4):
            if out[y * width + x][3] == 0:
                out[y * width + x] = shade(body, -30)
    return out


def concrete(width, height, base, seed):
    """Reinforced concrete: aggregate speckle with a faint rebar grid showing through."""
    rng = Rng(seed)
    out = []
    for y in range(height):
        for x in range(width):
            tone = -rng.below(17)
            # The rebar grid, just visible.
            if x % 8 == 3 or y % 8 == 3:
                tone += 12
            out.append(shade(base, tone))
    return out


def pad_top(width, height, base, accent, seed):
    """A launcher deck: hazard border around a central blast opening."""
    rng = Rng(seed)
    out = []
    for y in range(height):
        for x in range(width):
            edge = min(x, y, width - 1 - x, height - 1 - y)
            cx, cy = x - width / 2.0 + 0.5, y - height / 2.0 + 0.5
            radius = (cx * cx + cy * cy) ** 0.5

            if radius < 3.2:
                colour = (18, 18, 22, 255)           # the opening
                tone = -rng.below(6)
            elif edge < 2:
                # Hazard chevrons on the rim.
                colour = accent if ((x + y) % 6) < 3 else shade(base, -26)
                tone = -rng.below(9)
            else:
                colour = base
                tone = -rng.below(13)
            out.append(shade(colour, tone))
    return out


def missile_sheet(width, height, body, accent, seed):
    """The missile entity's own 64x64 sheet, laid out to match MissileModel's texOffs.

    THIS is the function the size assertion in write_png exists for. Every other texture in this
    mod is 16x16, and cosmos' generator hardcoded 16x16 for exactly that reason — which silently
    truncated its two 64x64 entity sheets to their top-left corner and went unnoticed for months
    (CLAUDE.md rule 9). Nothing here assumes a size.
    """
    rng = Rng(seed)
    out = [(0, 0, 0, 0)] * (width * height)

    def rect(x0, y0, w, h, colour, jitter=9, stripe=False):
        for y in range(y0, min(y0 + h, height)):
            for x in range(x0, min(x0 + w, width)):
                c = accent if (stripe and ((x + y) % 6) < 2) else colour
                out[y * width + x] = shade(c, -rng.below(jitter))

    # Body: texOffs(0,0), a 4x20x4 box -> 24 wide by 28 tall of unwrapped faces.
    rect(0, 0, 24, 28, body, 11, stripe=True)
    # Nose shoulder: texOffs(16,0) is inside the body block above, so the nose tip and shoulder
    # are laid further right where nothing else claims the pixels.
    rect(16, 0, 12, 10, accent, 7)
    # Nose tip: texOffs(28,0).
    rect(28, 0, 8, 6, accent, 5)
    # Fins: texOffs(0,26).
    rect(0, 26, 12, 12, shade(body, -22), 7)

    # A band near the base so the model reads as having a top and a bottom in flight.
    rect(0, 22, 24, 3, shade(accent, -30), 5)
    return out

# ------------------------------------------------------------------ the sheet

STONE = (128, 128, 128, 255)
DEEPSLATE = (77, 77, 82, 255)
URANIUM_GLOW = (126, 232, 88, 255)
URANIUM_METAL = (86, 122, 70, 255)
RAW_URANIUM = (104, 126, 84, 255)
PLUTONIUM_GLOW = (176, 96, 226, 255)
DEPLETED = (74, 76, 70, 255)
STEEL = (122, 126, 130, 255)
OLIVE = (94, 102, 68, 255)
BOARD = (46, 74, 58, 255)
TRACE = (196, 168, 74, 255)

# Warhead bodies and tier accents. Conventional is olive-drab and dull; the heavy tiers get a
# hazard-striped body with a brighter accent per rung, so the ladder is legible at a glance.
WH_CONV_BODY = (96, 100, 74, 255)
WH_CONV_ACCENT = (150, 148, 128, 255)
WH_HEAVY_BODY = (78, 80, 84, 255)
WH_MINI_ACCENT = (206, 190, 70, 255)
WH_TACTICAL_ACCENT = (222, 132, 48, 255)
WH_MD_ACCENT = (226, 66, 58, 255)

CONCRETE = (138, 136, 130, 255)
PAD_DECK = (108, 112, 116, 255)
SILO_DECK = (86, 90, 96, 255)
HAZARD = (214, 174, 54, 255)


def build(target):
    def block(name, width, height, pixels):
        write_png(os.path.join(target, 'block', name + '.png'), width, height, pixels)

    def item(name, width, height, pixels):
        write_png(os.path.join(target, 'item', name + '.png'), width, height, pixels)

    # Ores: a stone matrix with glowing flecks embedded in it.
    block('uranium_ore', 16, 16, scatter_flecks(
        noisy_fill(16, 16, STONE, 10, 0x51A7E), 16, 16,
        URANIUM_GLOW, 42, 14, 0xBEEF01))
    block('deepslate_uranium_ore', 16, 16, scatter_flecks(
        noisy_fill(16, 16, DEEPSLATE, 8, 0x51A7F), 16, 16,
        URANIUM_GLOW, 42, 14, 0xBEEF02))

    block('raw_uranium_block', 16, 16, scatter_flecks(
        noisy_fill(16, 16, RAW_URANIUM, 14, 0x51A80), 16, 16,
        URANIUM_GLOW, 30, 22, 0xBEEF03))
    block('uranium_block', 16, 16, metal_block(16, 16, URANIUM_METAL, 0x51A81))

    # The centrifuge reads as machinery: a plated body, a darker top with a rotor mark.
    block('centrifuge_side', 16, 16, metal_block(16, 16, STEEL, 0x51A82))
    top = metal_block(16, 16, shade(STEEL, -16), 0x51A83)
    for y in range(6, 10):
        for x in range(6, 10):
            top[y * 16 + x] = shade(URANIUM_GLOW, -40)
    block('centrifuge_top', 16, 16, top)

    # Items.
    item('raw_uranium', 16, 16, raw_lump(16, 16, RAW_URANIUM, 0x51A84))
    item('uranium_ingot', 16, 16, ingot(16, 16, URANIUM_METAL, 0x51A85))
    item('plutonium_ingot', 16, 16, ingot(16, 16, (72, 48, 96, 255), 0x51A86))
    item('depleted_uranium', 16, 16, ingot(16, 16, DEPLETED, 0x51A87))
    item('missile_casing', 16, 16, cylinder_item(16, 16, STEEL, OLIVE, 0x51A88))
    item('guidance_computer', 16, 16, circuit_item(16, 16, BOARD, TRACE, 0x51A89))

    # The warhead ladder. Same silhouette throughout so they read as one family; the body colour
    # and the stripes carry the tier.
    item('hornet_warhead', 16, 16,
         warhead_item(16, 16, WH_CONV_BODY, WH_CONV_ACCENT, False, 0x51A8A))
    # Two bands and a heavier body: the same family as the Hornet, visibly the bigger one.
    item('breaker_warhead', 16, 16,
         warhead_item(16, 16, shade(WH_CONV_BODY, -14), WH_CONV_ACCENT, False, 0x51A8B, bands=2))
    item('mini_warhead', 16, 16,
         warhead_item(16, 16, WH_HEAVY_BODY, WH_MINI_ACCENT, True, 0x51A8C))
    item('tactical_warhead', 16, 16,
         warhead_item(16, 16, WH_HEAVY_BODY, WH_TACTICAL_ACCENT, True, 0x51A8D))
    item('mass_destruction_warhead', 16, 16,
         warhead_item(16, 16, WH_HEAVY_BODY, WH_MD_ACCENT, True, 0x51A8E))

    # Launch infrastructure.
    block('reinforced_concrete', 16, 16, concrete(16, 16, CONCRETE, 0x51A90))
    block('launch_pad_top', 16, 16, pad_top(16, 16, PAD_DECK, HAZARD, 0x51A91))
    block('launch_pad_side', 16, 16, metal_block(16, 16, PAD_DECK, 0x51A92))
    block('missile_silo_top', 16, 16, pad_top(16, 16, SILO_DECK, HAZARD, 0x51A93))
    block('missile_silo_side', 16, 16, metal_block(16, 16, SILO_DECK, 0x51A94))

    # The airframe with nothing in the nose: same silhouette as a warhead, bare casing.
    item('missile_body', 16, 16,
         warhead_item(16, 16, STEEL, shade(STEEL, -34), False, 0x51A95))

    # The rail launcher item: a cart body with a missile lying on it.
    rail = metal_block(16, 16, shade(STEEL, -24), 0x51A97)
    for y in range(3, 6):
        for x in range(2, 14):
            rail[y * 16 + x] = shade(WH_HEAVY_BODY, 12 - (x % 3) * 5)
    for x in (12, 13):
        rail[4 * 16 + x] = HAZARD
    for y in range(12, 15):
        for x in (3, 12):
            rail[y * 16 + x] = (44, 44, 48, 255)
    item('rail_launcher', 16, 16, rail)

    # The entity sheet. 64x64, not 16x16 — see missile_sheet's docstring.
    write_png(os.path.join(target, 'entity', 'missile.png'), 64, 64,
              missile_sheet(64, 64, WH_HEAVY_BODY, HAZARD, 0x51A96))

    # A flat white sheet for the Minuteman mesh. Its colour is entirely vertex colour, but the
    # entity render types all sample a texture, so one that contributes nothing is bound.
    write_png(os.path.join(target, 'entity', 'white.png'), 16, 16, [(255, 255, 255, 255)] * 256)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--check', action='store_true',
                        help='regenerate into a temp dir and diff; do not touch the tree')
    args = parser.parse_args()

    if not args.check:
        build(ASSETS)
        count = sum(len(files) for _, _, files in os.walk(ASSETS))
        print(f'wrote {count} textures into {os.path.relpath(ASSETS, ROOT)}')
        return 0

    tmp = tempfile.mkdtemp(prefix='missile-textures-')
    try:
        build(tmp)
        drift = []
        for base, _, files in os.walk(tmp):
            for name in files:
                fresh = os.path.join(base, name)
                live = os.path.join(ASSETS, os.path.relpath(fresh, tmp))
                if not os.path.exists(live):
                    drift.append(f'missing: {os.path.relpath(live, ROOT)}')
                elif open(fresh, 'rb').read() != open(live, 'rb').read():
                    drift.append(f'differs: {os.path.relpath(live, ROOT)}')
        if drift:
            print('texture drift - the tree does not match the generator:')
            for line in drift:
                print('  ' + line)
            return 1
        print('textures match the generator')
        return 0
    finally:
        shutil.rmtree(tmp, ignore_errors=True)


if __name__ == '__main__':
    sys.exit(main())
