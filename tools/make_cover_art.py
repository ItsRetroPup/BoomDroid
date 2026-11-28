"""Draws the bundled Freedoom box art (app/src/main/assets/art/freedoom1.webp, freedoom2.webp).

Freedoom has no official box art, so these are BoomDroid's own originals: a dark gradient in the
game's colour, a few soft diagonal light bands, and the name set in Inter. Run from the repo root:
    python3 tools/make_cover_art.py
Needs Pillow and the Inter font (the app already bundles Inter under res/font).
"""
from PIL import Image, ImageDraw, ImageFont, ImageFilter

W, H = 600, 900   # 2:3, SteamGridDB's usual "600x900" size
FONT = "app/src/main/res/font/inter_extrabold.ttf"

COVERS = {
    "freedoom1": dict(top=(0x2A, 0x5E, 0x8C), bottom=(0x08, 0x10, 0x1C), phase="PHASE 1", tag="Knee-deep and free"),
    "freedoom2": dict(top=(0x3A, 0x4E, 0x9A), bottom=(0x0A, 0x0D, 0x20), phase="PHASE 2", tag="Hell on Earth, for free"),
}


def gradient(top, bottom):
    img = Image.new("RGB", (W, H))
    px = img.load()
    for y in range(H):
        t = (y / (H - 1)) ** 0.8
        row = tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(3))
        for x in range(W):
            px[x, y] = row
    return img


def bands(img):
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    for i, alpha in enumerate((26, 16, 10)):
        x = -200 + i * 230
        d.polygon([(x, H), (x + 120, H), (x + 700, 0), (x + 580, 0)], fill=(255, 255, 255, alpha))
    layer = layer.filter(ImageFilter.GaussianBlur(10))
    return Image.alpha_composite(img.convert("RGBA"), layer)


def text(img, name, spec):
    d = ImageDraw.Draw(img)
    big = ImageFont.truetype(FONT, 88)
    mid = ImageFont.truetype(FONT, 34)
    small = ImageFont.truetype(FONT.replace("extrabold", "medium"), 26)
    # "FREE" over "DOOM" so the long word fits a portrait cover.
    d.text((46, 560), "FREE", font=big, fill=(255, 255, 255, 255))
    d.text((46, 650), "DOOM", font=big, fill=(255, 255, 255, 255))
    d.text((50, 770), spec["phase"], font=mid, fill=(255, 255, 255, 215))
    d.text((50, 820), spec["tag"], font=small, fill=(255, 255, 255, 150))


for name, spec in COVERS.items():
    img = bands(gradient(spec["top"], spec["bottom"]))
    text(img, name, spec)
    img.convert("RGB").save(f"app/src/main/assets/art/{name}.webp", quality=88)
    print("wrote", name)
