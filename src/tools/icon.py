"""Build Dizzer's launcher and store artwork from the supplied player image.

Run from src/: python3 tools/icon.py
Requires Pillow.
"""
import os
from PIL import Image, ImageDraw, ImageOps

SOURCE = "app/icon-src/dizzer.jpg"
RES = "app/src/main/res"
DENSITIES = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}
ADAPTIVE_DP = 108
SAFE_AREA = 0.72
LEGACY_DP = 48
BLACK = (0, 0, 0, 255)


def save(image, path, **options):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    image.save(path, optimize=True, **options)


def square(image, size):
    return ImageOps.fit(
        image,
        (size, size),
        method=Image.Resampling.LANCZOS,
        centering=(0.5, 0.5),
    )


def centre(image, size, background=(0, 0, 0, 0)):
    canvas = Image.new("RGBA", (size, size), background)
    canvas.alpha_composite(image, ((size - image.width) // 2,
                                   (size - image.height) // 2))
    return canvas


def white_mask(image, threshold=88):
    mask = square(image.convert("L"), image.width).point(
        lambda value: 255 if value >= threshold else 0
    )
    artwork = Image.new("RGBA", mask.size, (255, 255, 255, 0))
    artwork.putalpha(mask)
    return artwork


def main():
    source = Image.open(SOURCE).convert("RGB")
    artwork = square(source, 512)

    for density, factor in DENSITIES.items():
        canvas_size = round(ADAPTIVE_DP * factor)
        safe_size = round(canvas_size * SAFE_AREA)
        mipmap = f"{RES}/mipmap-{density}"

        foreground = centre(square(artwork, safe_size).convert("RGBA"), canvas_size)
        save(foreground, f"{mipmap}/ic_launcher_foreground.png")
        save(Image.new("RGBA", (canvas_size, canvas_size), BLACK),
             f"{mipmap}/ic_launcher_background.png")

        legacy_size = round(LEGACY_DP * factor)
        legacy = square(artwork, legacy_size).convert("RGBA")
        save(legacy, f"{mipmap}/ic_launcher.png")

        circle = Image.new("L", (legacy_size * 4, legacy_size * 4), 0)
        ImageDraw.Draw(circle).ellipse(
            (0, 0, legacy_size * 4 - 1, legacy_size * 4 - 1),
            fill=255,
        )
        round_icon = legacy.copy()
        round_icon.putalpha(circle.resize(
            (legacy_size, legacy_size), Image.Resampling.LANCZOS
        ))
        save(round_icon, f"{mipmap}/ic_launcher_round.png")

        notification_size = round(24 * factor)
        notification_art = square(white_mask(artwork), round(20 * factor))
        save(centre(notification_art, notification_size),
             f"{RES}/drawable-{density}/ic_notification.png")

    adaptive_foreground = centre(square(artwork, round(512 * SAFE_AREA)), 512)
    save(adaptive_foreground,
         f"{RES}/drawable-nodpi/dizzer_launcher_foreground.webp",
         format="WEBP", quality=88, method=6)

    monochrome = centre(square(white_mask(artwork), 380), 512)
    save(monochrome,
         f"{RES}/drawable-nodpi/dizzer_launcher_monochrome.webp",
         format="WEBP", lossless=True, method=6)

    # A single any-density fallback for launchers below API 26.
    anydpi_icon = square(artwork, 512)
    save(anydpi_icon, f"{RES}/mipmap-anydpi/ic_launcher.jpg",
         format="JPEG", quality=92)
    save(anydpi_icon, f"{RES}/mipmap-anydpi/ic_launcher_round.jpg",
         format="JPEG", quality=92)

    save(anydpi_icon.convert("RGBA"), "../docs/dizzer.png")
    save(square(artwork, 512).convert("RGBA"),
         "fastlane/metadata/android/en-US/images/icon.png")

    colors_xml = [
        '<?xml version="1.0" encoding="utf-8"?>',
        "<resources>",
        '    <color name="ic_launcher_background">#000000</color>',
        "</resources>",
        "",
    ]
    with open(f"{RES}/values/colors.xml", "w", encoding="utf-8") as output:
        output.write("\n".join(colors_xml))
    print("Generated Dizzer launcher, notification and store icons.")


if __name__ == "__main__":
    main()
