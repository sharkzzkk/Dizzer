"""Build all Dizzer artwork from the supplied anime logo.

Run from src/: python3 tools/icon.py
Requires Pillow. The source is the exact JPEG as supplied — used byte for
byte, never redrawn or thresholded. Launcher/store icons are that image
resized (with black padding to a square, nothing cropped); the binary
white-mask pipeline is kept only for the notification and themed
(monochrome) icons, which Android tints itself — thresholding the launcher
art instead is what destroyed the mid-tones and made the logo
unrecognisable.
"""
import os
import shutil
from PIL import Image, ImageDraw

SOURCE = "app/icon-src/dizzer.jpg"
RES = "app/src/main/res"
DENSITIES = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}
ADAPTIVE_DP = 108
# The supplied artwork is a full-bleed picture, not a mark: the adaptive
# foreground carries it nearly edge to edge instead of shrinking a glyph
# into the middle.
ADAPTIVE_FULL_DP = 100
LEGACY_DP = 48
BLACK = (0, 0, 0, 255)

def save(image, path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    image.save(path, optimize=True)

def fit_height(image, height):
    width = max(1, round(image.width * height / image.height))
    return image.resize((width, height), Image.Resampling.LANCZOS)

def centre(image, size, background=(0, 0, 0, 0)):
    canvas = Image.new("RGBA", (size, size), background)
    canvas.alpha_composite(image, ((size - image.width) // 2,
                                   (size - image.height) // 2))
    return canvas

def pad_square(image):
    """Centre the artwork on a black square, changing nothing else."""
    size = max(image.width, image.height)
    canvas = Image.new("RGBA", (size, size), BLACK)
    canvas.alpha_composite(image.convert("RGBA"),
                           ((size - image.width) // 2,
                            (size - image.height) // 2))
    return canvas

def main():
    source = Image.open(SOURCE).convert("RGB").convert("L")
    # The artwork as supplied: grayscale tones on black, padded to a square
    # with black so nothing is cropped. This is what the launcher, store and
    # in-app icons show.
    colour = pad_square(source)

    # The same art as a white-on-transparent mask, for the two places Android
    # tints the glyph itself (notifications and themed icons). A small
    # threshold removes compression noise; everything at or above it is kept
    # at full white so disconnected details survive.
    mask = source.point(lambda value: 0 if value < 28 else 255)
    bounds = mask.getbbox()
    if not bounds:
        raise RuntimeError("Dizzer source logo is empty")
    mask = mask.crop(bounds)
    artwork = Image.new("RGBA", mask.size, (255, 255, 255, 0))
    artwork.putalpha(mask)

    for density, factor in DENSITIES.items():
        canvas_size = round(ADAPTIVE_DP * factor)
        mipmap = f"{RES}/mipmap-{density}"
        foreground = centre(
            colour.resize((round(ADAPTIVE_FULL_DP * factor),) * 2,
                          Image.Resampling.LANCZOS),
            canvas_size)
        save(foreground, f"{mipmap}/ic_launcher_foreground.png")
        save(Image.new("RGBA", (canvas_size, canvas_size), BLACK),
             f"{mipmap}/ic_launcher_background.png")

        legacy_size = round(LEGACY_DP * factor)
        legacy = colour.resize((legacy_size, legacy_size),
                               Image.Resampling.LANCZOS)
        save(legacy, f"{mipmap}/ic_launcher.png")
        circle = Image.new("L", (legacy_size * 4, legacy_size * 4), 0)
        ImageDraw.Draw(circle).ellipse((0, 0, legacy_size * 4 - 1,
                                        legacy_size * 4 - 1), fill=255)
        round_icon = legacy.copy()
        round_icon.putalpha(circle.resize((legacy_size, legacy_size),
                                           Image.Resampling.LANCZOS))
        save(round_icon, f"{mipmap}/ic_launcher_round.png")

        notification_size = round(24 * factor)
        notification = centre(fit_height(artwork, round(20 * factor)),
                              notification_size)
        save(notification, f"{RES}/drawable-{density}/ic_notification.png")

    monochrome = centre(fit_height(artwork, 240), 432)
    save(monochrome, f"{RES}/drawable-nodpi/ic_launcher_monochrome.png")
    save(centre(colour.resize((224, 224), Image.Resampling.LANCZOS), 256),
         f"{RES}/drawable-nodpi/ic_app_mark.png")

    store_icon = colour.resize((512, 512), Image.Resampling.LANCZOS)
    save(store_icon, "fastlane/metadata/android/en-US/images/icon.png")
    # The site logo is the supplied file itself, byte for byte. Browsers
    # sniff the JPEG content regardless of the .png name.
    shutil.copyfile(SOURCE, "../docs/dizzer.png")

    colors_xml = [
        '<?xml version="1.0" encoding="utf-8"?>',
        "<resources>",
        '    <color name="ic_launcher_background">#000000</color>',
        "</resources>",
        "",
    ]
    with open(f"{RES}/values/colors.xml", "w", encoding="utf-8") as output:
        for line in colors_xml:
            output.write(line)
            output.write(chr(10))
    print("Generated Dizzer launcher, notification and store icons.")

if __name__ == "__main__":
    main()
