"""Turns the icon source into every icon resource the app ships.

Run it after changing the artwork:

    python3 tools/icon.py

Source: app/icon-src/icona.png, the chrome music note on a black field.
Needs Pillow, numpy and scipy.

What it writes:

  * mipmap-*/ic_launcher_foreground.png  the note alone, on transparency, sized
    so it sits inside the 66 dp the launcher guarantees of an adaptive icon's
    108 dp canvas
  * mipmap-*/ic_launcher_background.png  the plate: flat black, the colour of
    the artwork's own field
  * mipmap-*/ic_launcher.png, _round.png  the whole icon, for launchers older
    than adaptive icons
  * drawable-nodpi/ic_launcher_monochrome.png  the themed-icon layer: a flat
    white silhouette
  * drawable-nodpi/ic_app_mark.png  the same silhouette, tinted in the app
  * drawable-*dpi/ic_notification.png  the silhouette for the media notification
  * values/colors.xml  the adaptive background colour
  * docs/sonar.png, fastlane icon  the 512 px store icon
"""

import os

import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from scipy import ndimage

SOURCE = "app/icon-src/icona.png"
RES = "app/src/main/res"

DENSITIES = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}

FOREGROUND_DP = 108
MARK_DP = 58      # the note's height inside the adaptive canvas
LEGACY_DP = 48
LEGACY_MARK = 0.70  # the note's height as a share of a legacy icon
PLATE = (0, 0, 0, 255)


def note_mask(img):
    """The note's silhouette as an L image: soft edge, no pinholes."""
    lum = np.array(img.convert("RGB")).max(axis=2)
    mask = lum > 14
    mask = ndimage.binary_closing(mask, structure=np.ones((3, 3)), iterations=2)
    mask = ndimage.binary_fill_holes(mask)
    labels, count = ndimage.label(mask)
    if count > 1:
        sizes = ndimage.sum(mask, labels, range(1, count + 1))
        mask = labels == (1 + int(np.argmax(sizes)))
    out = Image.fromarray((mask * 255).astype("uint8"), "L")
    return out.filter(ImageFilter.GaussianBlur(0.8))


def cropped(img, mask):
    box = mask.point(lambda v: 255 if v > 40 else 0).getbbox()
    return img.crop(box), mask.crop(box)


def artwork_rgba(img, mask):
    art = img.convert("RGBA")
    art.putalpha(mask)
    return art


def silhouette(mask):
    white = Image.new("RGBA", mask.size, (255, 255, 255, 255))
    white.putalpha(mask)
    return white


def fit(art, height_px):
    scale = height_px / art.height
    return art.resize((max(1, round(art.width * scale)), height_px), Image.LANCZOS)


def centred(art, canvas_px, fill=(0, 0, 0, 0)):
    canvas = Image.new("RGBA", (canvas_px, canvas_px), fill)
    canvas.alpha_composite(
        art, ((canvas_px - art.width) // 2, (canvas_px - art.height) // 2)
    )
    return canvas


def save(img, path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)


def main():
    src = Image.open(SOURCE).convert("RGB")
    mask = note_mask(src)
    crop, crop_mask = cropped(src, mask)
    art = artwork_rgba(crop, crop_mask)
    flat = silhouette(crop_mask)

    for density, k in DENSITIES.items():
        canvas_px = round(FOREGROUND_DP * k)
        mipmap = f"{RES}/mipmap-{density}"

        save(centred(fit(art, round(MARK_DP * k)), canvas_px), f"{mipmap}/ic_launcher_foreground.png")
        save(Image.new("RGBA", (canvas_px, canvas_px), PLATE), f"{mipmap}/ic_launcher_background.png")

        legacy_px = round(LEGACY_DP * k)
        legacy = Image.new("RGBA", (legacy_px, legacy_px), PLATE)
        legacy.alpha_composite(centred(fit(art, round(legacy_px * LEGACY_MARK)), legacy_px))
        save(legacy, f"{mipmap}/ic_launcher.png")

        circle = Image.new("L", (legacy_px * 4, legacy_px * 4), 0)
        ImageDraw.Draw(circle).ellipse((0, 0, legacy_px * 4 - 1, legacy_px * 4 - 1), fill=255)
        circle = circle.resize((legacy_px, legacy_px), Image.LANCZOS)
        round_icon = legacy.copy()
        round_icon.putalpha(circle)
        save(round_icon, f"{mipmap}/ic_launcher_round.png")

        # 24 dp notification glyph with a 2 dp margin, drawn from the silhouette.
        note_px = round(24 * k)
        save(centred(fit(flat, round(20 * k)), note_px), f"{RES}/drawable-{density}/ic_notification.png")

    save(centred(fit(flat, round(FOREGROUND_DP * 4 * MARK_DP / FOREGROUND_DP)), FOREGROUND_DP * 4),
         f"{RES}/drawable-nodpi/ic_launcher_monochrome.png")
    save(centred(fit(flat, 224), 256), f"{RES}/drawable-nodpi/ic_app_mark.png")

    store = Image.new("RGBA", (512, 512), PLATE)
    store.alpha_composite(centred(fit(art, round(512 * LEGACY_MARK)), 512))
    save(store, "../docs/sonar.png")
    save(store, "fastlane/metadata/android/en-US/images/icon.png")

    with open(f"{RES}/values/colors.xml", "w") as out:
        out.write(
            '<?xml version="1.0" encoding="utf-8"?>\n'
            "<resources>\n"
            "    <!-- The icon plate's own colour, written by tools/icon.py, so the\n"
            "         adaptive icon's background and its artwork meet invisibly. -->\n"
            '    <color name="ic_launcher_background">#000000</color>\n'
            "</resources>\n"
        )
    print("done")


main()
