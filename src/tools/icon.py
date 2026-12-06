"""Build Dizzer artwork by adapting the supplied logo to Android icon shapes.

Run from src/: python3 tools/icon.py
Requires Pillow. The source JPEG remains the unchanged logo. Launcher artwork
uses its black mark with the white page removed only from the transparent
foreground layer, so Android's circular/squircle mask does not show a square tile.
"""
import os
from PIL import Image, ImageDraw

SOURCE = "app/icon-src/dizzer.jpg"
RES = "app/src/main/res"
DENSITIES = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}
ADAPTIVE_DP = 108
SAFE_MARK_DP = 66
LEGACY_DP = 48


def save(image, path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    image.save(path, optimize=True)


def fit_height(image, height):
    width = max(1, round(image.width * height / image.height))
    return image.resize((width, height), Image.Resampling.LANCZOS)


def centre(image, size, background=(0, 0, 0, 0)):
    canvas = Image.new("RGBA", (size, size), background)
    canvas.alpha_composite(image.convert("RGBA"),
                           ((size - image.width) // 2, (size - image.height) // 2))
    return canvas


def extract_mark(source):
    """Make white page transparent and crop whitespace for icon-safe sizing."""
    gray = source.convert("L")
    alpha = gray.point(lambda value: 0 if 255 - value < 12 else 255 - value)
    bounds = alpha.getbbox()
    if not bounds:
        raise RuntimeError("Dizzer source logo contains no visible mark")
    alpha = alpha.crop(bounds)
    mark = Image.new("RGBA", alpha.size, (0, 0, 0, 0))
    mark.putalpha(alpha)
    return mark


def white_silhouette(mark):
    image = Image.new("RGBA", mark.size, (255, 255, 255, 0))
    image.putalpha(mark.getchannel("A"))
    return image


def main():
    source = Image.open(SOURCE).convert("RGB")
    mark = extract_mark(source)

    for density, factor in DENSITIES.items():
        canvas_size = round(ADAPTIVE_DP * factor)
        mipmap = f"{RES}/mipmap-{density}"
        foreground_size = round(SAFE_MARK_DP * factor)
        foreground = centre(fit_height(mark, foreground_size), canvas_size)
        save(foreground, f"{mipmap}/ic_launcher_foreground.png")
        save(Image.new("RGBA", (canvas_size, canvas_size), (255, 255, 255, 255)),
             f"{mipmap}/ic_launcher_background.png")

        legacy_size = round(LEGACY_DP * factor)
        legacy = source.resize((legacy_size, legacy_size), Image.Resampling.LANCZOS).convert("RGBA")
        save(legacy, f"{mipmap}/ic_launcher.png")
        circle = Image.new("L", (legacy_size * 4, legacy_size * 4), 0)
        ImageDraw.Draw(circle).ellipse((0, 0, legacy_size * 4 - 1,
                                        legacy_size * 4 - 1), fill=255)
        round_icon = legacy.copy()
        round_icon.putalpha(circle.resize((legacy_size, legacy_size),
                                           Image.Resampling.LANCZOS))
        save(round_icon, f"{mipmap}/ic_launcher_round.png")

        notification_size = round(24 * factor)
        notification = centre(fit_height(white_silhouette(mark), round(20 * factor)),
                              notification_size)
        save(notification, f"{RES}/drawable-{density}/ic_notification.png")

    mono_canvas = round(ADAPTIVE_DP * 4)
    monochrome = centre(white_silhouette(fit_height(mark, round(SAFE_MARK_DP * 4))),
                        mono_canvas)
    save(monochrome, f"{RES}/drawable-nodpi/ic_launcher_monochrome.png")
    save(centre(fit_height(mark, 224), 256),
         f"{RES}/drawable-nodpi/ic_app_mark.png")

    # Keep repository, README and store images on the full original white canvas.
    store_icon = source.resize((512, 512), Image.Resampling.LANCZOS)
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
    print("Generated mask-safe Dizzer icons from the unchanged supplied logo.")


if __name__ == "__main__":
    main()
