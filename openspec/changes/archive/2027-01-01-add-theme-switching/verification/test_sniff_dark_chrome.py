"""Visual regression check for the Sniff screen's app-owned chrome at night.

The device must be motorola edge 40 neo (1080x2400) and the app in night mode.
The WebView page itself is intentionally left white by this test; only the
address row, primary action, and capture panel are app-owned theme surfaces.
"""

from collections import Counter
from pathlib import Path
import sys

from PIL import Image


CHECKS = (
    ("address input background", (70, 280, 700, 360), (30, 39, 53)),
    ("open button background", (770, 285, 880, 360), (98, 168, 255)),
    ("capture panel background", (0, 2200, 1080, 2390), (23, 31, 43)),
    ("webview remains site-controlled white", (0, 450, 1080, 2100), (255, 255, 255)),
)


def dominant(image, box):
    return Counter(image.crop(box).get_flattened_data()).most_common(1)[0][0]


def main():
    if len(sys.argv) != 2:
        print("usage: test_sniff_dark_chrome.py SCREENSHOT")
        return 2

    image_path = Path(sys.argv[1])
    image = Image.open(image_path).convert("RGB")
    if image.size != (1080, 2400):
        print(f"unexpected image size: {image.size}, expected 1080x2400")
        return 2

    failures = []
    print(f"image: {image_path} ({image.size[0]}x{image.size[1]})")
    for name, box, expected in CHECKS:
        actual = dominant(image, box)
        print(f"{name}: dominant={actual}, expected={expected}")
        if actual != expected:
            failures.append(f"{name} was {actual}, expected {expected}")

    if failures:
        print("FAIL")
        for failure in failures:
            print(" - " + failure)
        return 1

    print("PASS: app-owned Sniff chrome uses the night palette; web content is unchanged")
    return 0


if __name__ == "__main__":
    sys.exit(main())
