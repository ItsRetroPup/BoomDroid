"""
Makes the app's logo files from Alex's artwork in branding/:

    python3 tools/make_logo_assets.py      (needs Pillow: pip install pillow)

  branding/boomdroid-logo.png -> drawable-nodpi/boomdroid_wordmark.webp  (home page header)
  branding/bd-logo.png        -> drawable-nodpi/ic_launcher_foreground.png (app icon)
                                 drawable-nodpi/ic_launcher_monochrome.png (Android 13+ themed icon)

Why a script: the artwork is big (2 MB each), and Android wants specific sizes. Running this
again after changing the artwork remakes every file the same way, instead of by hand.
"""
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "app/src/main/res/drawable-nodpi"


def wordmark():
    logo = Image.open(ROOT / "branding/boomdroid-logo.png").convert("RGBA")
    # Trim the see-through edges, so the picture is only the letters.
    logo = logo.crop(logo.getchannel("A").point(lambda a: 255 if a > 8 else 0).getbbox())
    # 1200 px wide is sharp on a 1080p handheld at the size the header draws it, and small.
    logo = logo.resize((1200, round(logo.height * 1200 / logo.width)), Image.LANCZOS)
    logo.save(OUT / "boomdroid_wordmark.webp", "WEBP", quality=90, method=6)


def icon():
    # An adaptive icon is 108 dp square, but launchers cut it to a shape (circle, squircle...),
    # and only the middle 66 dp is sure to show. At 4x that's a 432 px canvas with a 264 px
    # safe area, so the letters get about 250 px in the middle.
    art = Image.open(ROOT / "branding/bd-logo.png").convert("RGB")
    brightness = art.convert("L")
    box = brightness.point(lambda v: 255 if v > 24 else 0).getbbox()   # trim the black edges
    art, brightness = art.crop(box), brightness.crop(box)
    scale = 250 / max(art.size)
    size = (round(art.width * scale), round(art.height * scale))
    art = art.resize(size, Image.LANCZOS)
    at = ((432 - size[0]) // 2, (432 - size[1]) // 2)

    # The colour icon: the letters on black (the icon's background layer is black too).
    fg = Image.new("RGB", (432, 432), (0, 0, 0))
    fg.paste(art, at)
    fg.save(OUT / "ic_launcher_foreground.png", optimize=True)

    # The themed icon: Android tints it to match the wallpaper, so it's just a shape. White
    # where the letters are bright, see-through where the background is black.
    shape = brightness.resize(size, Image.LANCZOS).point(lambda v: 0 if v < 20 else min(255, (v - 20) * 4))
    white = Image.new("RGBA", size, (255, 255, 255, 255))
    white.putalpha(shape)
    mono = Image.new("RGBA", (432, 432), (0, 0, 0, 0))
    mono.paste(white, at)
    mono.save(OUT / "ic_launcher_monochrome.png", optimize=True)


if __name__ == "__main__":
    wordmark()
    icon()
