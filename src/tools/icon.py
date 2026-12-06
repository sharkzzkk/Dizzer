"""Build Dizzer artwork by resizing the supplied logo without redrawing it.

Run from src/: python3 tools/icon.py
Requires Pillow. The source JPEG is the logo exactly as supplied; generated
resources retain its white background, black artwork, margins and proportions.
"""
import os
from PIL import Image, ImageDraw

SOURCE = "app/icon-src/dizzer.jpg"
RES = "app/src/main/res"
DENSITIES = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}
ADAPTIVE_DP = 108
ADAPTIVE_MARK_DP = 60
LEGACY_DP = 48


def save(image, path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    image.save(path, optimize=True)


def resize_logo(source, size):
    """Resize the whole square image; do not crop, recolour, or remove pixels."""
    return source.resize((size, size), Image.Resampling.LANCZOS)


def centre(image, size, background=(255, 255, 255, 255)):
    canvas = Image.new("RGBA", (size, size), background)
    canvas.alpha_composite(image.convert("RGBA"),
                           ((size - image.width) // 2, (size - image.height) // 2))
    return canvas


def main():
    source = Image.open(SOURCE).convert("RGB")

    for density, factor in DENSITIES.items():
        canvas_size = round(ADAPTIVE_DP * factor)
        mipmap = f"{RES}/mipmap-{density}"
        foreground_size = round(ADAPTIVE_MARK_DP * factor)
        foreground = centre(resize_logo(source, foreground_size), canvas_size,
                            background=(255, 255, 255, 0))
        save(foreground, f"{mipmap}/ic_launcher_foreground.png")
        save(Image.new("RGBA", (canvas_size, canvas_size), (255, 255, 255, 255)),
             f"{mipmap}/ic_launcher_background.png")

        legacy_size = round(LEGACY_DP * factor)
        legacy = resize_logo(source, legacy_size).convert("RGBA")
        save(legacy, f"{mipmap}/ic_launcher.png")
        circle = Image.new("L", (legacy_size * 4, legacy_size * 4), 0)
        ImageDraw.Draw(circle).ellipse((0, 0, legacy_size * 4 - 1,
                                        legacy_size * 4 - 1), fill=255)
        round_icon = legacy.copy()
        round_icon.putalpha(circle.resize((legacy_size, legacy_size),
                                           Image.Resampling.LANCZOS))
        save(round_icon, f"{mipmap}/ic_launcher_round.png")

        notification_size = round(24 * factor)
        notification = resize_logo(source, notification_size).convert("RGBA")
        save(notification, f"{RES}/drawable-{density}/ic_notification.png")

    monochrome_size = 240
    save(resize_logo(source, monochrome_size).convert("RGBA"),
         f"{RES}/drawable-nodpi/ic_launcher_monochrome.png")
    save(resize_logo(source, 256).convert("RGBA"),
         f"{RES}/drawable-nodpi/ic_app_mark.png")

    store_icon = resize_logo(source, 512)
    save(store_icon, "../docs/dizzer.png")
    save(store_icon, "fastlane/metadata/android/en-US/images/icon.png")

    colors_xml = [
        '<?xml version="1.0" encoding="utf-8"?>',
        "<resources>",
        '    <color name="ic_launcher_background">#FFFFFF</color>',
        "</resources>",
    ]
    with open(f"{RES}/values/colors.xml", "w", encoding="utf-8") as output:
        for line in colors_xml:
            output.write(line)
            output.write(chr(10))
    print("Generated Dizzer icons by resizing the supplied logo without redrawing it.")


if __name__ == "__main__":
    main()
