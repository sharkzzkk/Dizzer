"""Build all Dizzer artwork from the exact logo supplied for the app.

Run from src/: python3 tools/icon.py
Requires Pillow. The source contains the five interlocking white ribbons on black.
"""
import os
from PIL import Image, ImageDraw

SOURCE = "app/icon-src/dizzer.png"
RES = "app/src/main/res"
DENSITIES = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}
ADAPTIVE_DP = 108
ADAPTIVE_MARK_DP = 60
LEGACY_DP = 48
LEGACY_MARK = 0.76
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

def main():
    source = Image.open(SOURCE).convert("RGB").convert("L")
    # Retain every white segment, including disconnected sections of the mark.
    # The supplied artwork is black/white; a small threshold removes compression
    # noise without joining, dropping, or redrawing any of the five ribbons.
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
        foreground = centre(fit_height(artwork, round(ADAPTIVE_MARK_DP * factor)),
                            canvas_size)
        save(foreground, f"{mipmap}/ic_launcher_foreground.png")
        save(Image.new("RGBA", (canvas_size, canvas_size), BLACK),
             f"{mipmap}/ic_launcher_background.png")

        legacy_size = round(LEGACY_DP * factor)
        legacy = centre(fit_height(artwork, round(legacy_size * LEGACY_MARK)),
                        legacy_size, BLACK)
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
    save(centre(fit_height(artwork, 224), 256),
         f"{RES}/drawable-nodpi/ic_app_mark.png")

    store_icon = centre(fit_height(artwork, round(512 * LEGACY_MARK)),
                        512, BLACK)
    save(store_icon, "../docs/dizzer.png")
    save(store_icon, "fastlane/metadata/android/en-US/images/icon.png")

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
