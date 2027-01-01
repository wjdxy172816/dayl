"""Checks that system status-bar content contrasts with its rendered backdrop.

Run on the motorola edge 40 neo (1080x2400):
    python test_status_bar_contrast.py SCREENSHOT light|night

The argument describes the expected bar appearance, not the app theme. For
example, an image preview uses a black backdrop in both themes, so the test is
run with "night" even when the surrounding app theme is light.
"""

from collections import Counter
from pathlib import Path
import sys

from PIL import Image


def luminance(pixel):
    channels = []
    for value in pixel:
        c = value / 255
        channels.append(c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4)
    r, g, b = channels
    return 0.2126 * r + 0.7152 * g + 0.0722 * b


def main():
    if len(sys.argv) != 3 or sys.argv[2] not in {"light", "night"}:
        print("usage: test_status_bar_contrast.py SCREENSHOT light|night")
        return 2

    image_path = Path(sys.argv[1])
    expected = sys.argv[2]
    image = Image.open(image_path).convert("RGB")
    if image.size != (1080, 2400):
        print(f"unexpected image size: {image.size}, expected 1080x2400")
        return 2

    status_bar = image.crop((0, 0, 1080, 110))
    counts = Counter(status_bar.get_flattened_data())
    background, background_count = counts.most_common(1)[0]
    background_lum = luminance(background)
    pixels = list(status_bar.get_flattened_data())
    if expected == "light":
        background_ok = background_lum >= 0.8
        contrasting = sum(1 for pixel in pixels if luminance(pixel) <= 0.25)
        expected_desc = "light background with dark glyphs"
    else:
        background_ok = background_lum <= 0.1
        contrasting = sum(1 for pixel in pixels if luminance(pixel) >= 0.5)
        expected_desc = "dark background with light glyphs"

    print(f"image: {image_path}")
    print(f"status background: {background} ({background_count}/{len(pixels)} pixels)")
    print(f"contrasting status glyph pixels: {contrasting}")
    print(f"expected: {expected_desc}")

    failures = []
    if not background_ok:
        failures.append(f"status background luminance was {background_lum:.2f}")
    if contrasting < 200:
        failures.append(f"only {contrasting} contrasting glyph pixels")

    if failures:
        print("FAIL")
        for failure in failures:
            print(" - " + failure)
        return 1

    print("PASS: system status-bar glyphs contrast with the current app theme")
    return 0


if __name__ == "__main__":
    sys.exit(main())
