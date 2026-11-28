"""Read the actual captured framebuffer and locate the quest panel's gold title and marker."""
import argparse
import csv
from pathlib import Path

from PIL import Image


def check(directory, images):
    messages = []
    with (directory / "rects.tsv").open(encoding="utf-8") as source:
        for row in csv.reader(source, delimiter="\t"):
            name = row[0]
            image = Image.open(images / (name + ".png")).convert("RGB")
            width, height, x, y, w, h, _, _ = map(int, row[1:])
            if not name.startswith("hud-"):
                continue
            scale_x = image.width / width
            scale_y = image.height / height
            bounds = tuple(
                round(value * scale)
                for value, scale in zip((x, y, x + w, y + h), (scale_x, scale_y, scale_x, scale_y))
            )
            panel = image.crop(bounds)
            pixels = sum(
                r >= 248 and 201 <= g <= 218 and 83 <= b <= 100
                for r, g, b in panel.getdata()
            )
            if pixels < 25:
                raise AssertionError(f"{name} has only {pixels} gold title pixels in {bounds}")
            messages.append(f"PASS {name} {pixels} gold pixels inside {bounds}")
    if len(messages) != 5:
        raise AssertionError(f"Missing HUD captures: {len(messages)}")
    (directory / "pixels.txt").write_text("\n".join(messages) + "\n", encoding="utf-8")
    print("\n".join(messages))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path)
    parser.add_argument("screenshots", type=Path)
    args = parser.parse_args()
    check(args.directory, args.screenshots)
