"""Shared helpers for the texture scripts in tools/textures. Everything is deterministic and original."""
import os, random
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'aetherworks', 'textures')

def rgb(h): return ((h >> 16) & 255, (h >> 8) & 255, h & 255)
def mix(a, b, t): return tuple(round(x * (1 - t) + y * t) for x, y in zip(a, b))
def shade(c, f):
    """f<1 darkens towards a cool shadow, f>1 lightens towards a warm highlight."""
    return mix(c, (18, 14, 34), 1 - f) if f <= 1 else mix(c, (255, 252, 235), min(1, f - 1))

def ramp(color):
    """Five steps, darkest first. Use as the palette for pixel maps ('0'..'4')."""
    c = rgb(color) if isinstance(color, int) else color
    return [shade(c, 0.35), shade(c, 0.6), shade(c, 0.82), c, shade(c, 1.45)]

def new(w=16, h=16): return Image.new('RGBA', (w, h), (0, 0, 0, 0))

def draw(rows, palette, size=16):
    """Pixel map: one string per row, one character per pixel. '.' or ' ' is transparent; palette maps characters to RGB(A)."""
    img = new(size, size)
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch not in '. ':
                c = palette[ch]
                img.putpixel((x, y), tuple(c) if len(c) == 4 else tuple(c) + (255,))
    return img

def ramp_palette(color): return {str(i): c for i, c in enumerate(ramp(color))}

def noise(base, seed, spread=0.08, w=16, h=16):
    """Opaque block fill with gentle per-pixel variation."""
    r = random.Random(seed); img = new(w, h); c = rgb(base) if isinstance(base, int) else base
    for y in range(h):
        for x in range(w): img.putpixel((x, y), shade(c, 1 + r.uniform(-spread, spread)) + (255,))
    return img

def bevel(img, light=1.3, dark=0.65):
    """Raised one-pixel border, lit from the top left."""
    w, h = img.size
    for i in range(w):
        for (x, y, f) in ((i, 0, light), (i, h - 1, dark)):
            p = img.getpixel((x, y)); img.putpixel((x, y), shade(p[:3], f) + (p[3],))
    for j in range(1, h - 1):
        for (x, y, f) in ((0, j, light), (w - 1, j, dark)):
            p = img.getpixel((x, y)); img.putpixel((x, y), shade(p[:3], f) + (p[3],))
    return img

def paste(base, top):
    out = base.copy(); out.alpha_composite(top); return out

def save(img, path):
    """path is relative to textures/, without extension, e.g. 'block/crusher_front'."""
    full = os.path.join(ROOT, *path.split('/')) + '.png'
    os.makedirs(os.path.dirname(full), exist_ok=True); img.save(full)

def save_animation(frames, path, frametime=4):
    w, h = frames[0].size; sheet = new(w, h * len(frames))
    for i, f in enumerate(frames): sheet.paste(f, (0, i * h))
    save(sheet, path)
    with open(os.path.join(ROOT, *path.split('/')) + '.png.mcmeta', 'w', newline='\n') as fh:
        fh.write('{"animation": {"frametime": %d, "interpolate": true}}\n' % frametime)
