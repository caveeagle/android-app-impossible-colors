#!/usr/bin/env python3
"""Fill the "mix" colour of every pair in app/src/main/assets/config.json.

The mix is "paint, strong": both colours are converted to the RYB paint model
(Gossett & Chen 2004, "Paint Inspired Color Compositing"), their pigment amounts
are added (capped at 1) and the result is converted back to RGB.
Pure screen colours like (0,0,255) are outside the paint gamut, so RGB -> RYB is
a numerical best fit.

Usage: python3 tools/paint_mix.py [--force]   (--force also recomputes existing mixes)
"""
import json
import os
import sys

CONFIG = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "assets", "config.json")

# RYB cube corners -> RGB.
CORNERS = [
    ((0, 0, 0), (1, 1, 1)), ((1, 0, 0), (1, 0, 0)), ((0, 1, 0), (1, 1, 0)), ((0, 0, 1), (0.163, 0.373, 0.6)),
    ((1, 1, 0), (1, 0.5, 0)), ((1, 0, 1), (0.5, 0, 0.5)), ((0, 1, 1), (0, 0.66, 0.2)), ((1, 1, 1), (0.2, 0.094, 0.0)),
]


def ryb_to_rgb(r, y, b):
    out = [0.0, 0.0, 0.0]
    for (cr, cy, cb), rgb in CORNERS:
        weight = (r if cr else 1 - r) * (y if cy else 1 - y) * (b if cb else 1 - b)
        for k in range(3):
            out[k] += weight * rgb[k]
    return out


def rgb_to_ryb(target):
    """Coarse grid search, then a shrinking coordinate search."""
    def error(p):
        return sum((a - b) ** 2 for a, b in zip(ryb_to_rgb(*p), target))

    n = 20
    best = min(((i / n, j / n, k / n) for i in range(n + 1) for j in range(n + 1) for k in range(n + 1)), key=error)
    step = 1 / n
    while step > 1e-4:
        candidates = [tuple(min(1, max(0, best[d] + (delta if d == axis else 0))) for d in range(3))
                      for axis in range(3) for delta in (-step, step)]
        nearest = min(candidates + [best], key=error)
        if nearest == best:
            step /= 2
        best = nearest
    return best


def paint_mix(rgb_a, rgb_b):
    ryb_a = rgb_to_ryb([v / 255 for v in rgb_a])
    ryb_b = rgb_to_ryb([v / 255 for v in rgb_b])
    mixed = [min(1, a + b) for a, b in zip(ryb_a, ryb_b)]
    return [round(max(0, min(1, v)) * 255) for v in ryb_to_rgb(*mixed)]


def fail(details):
    sys.exit(f"Invalid data in config.json: {details}")


def validate(pairs):
    """Same checks and messages as ColorPairs.load() in the app."""
    if not isinstance(pairs, list):
        fail("the file is not a valid JSON list [...]")
    if not pairs:
        fail("the list of pairs is empty")
    seen = {}
    for index, item in enumerate(pairs):
        position = f"pair #{index + 1}"
        if not isinstance(item, dict):
            fail(f"{position} is not an object {{...}}")
        pid = item.get("id")
        if not isinstance(pid, str) or not pid.strip():
            fail(f'{position}: "id" must be a non-empty text')
        name = f"{position} ('{pid}')"
        title = item.get("title")
        if not isinstance(title, str) or not title.strip():
            fail(f'{name}: "title" must be a non-empty text')
        for key in ("top", "bottom", "mix"):
            if key not in item:
                if key != "mix":
                    fail(f'{name}: "{key}" is missing')
                continue
            channels = item[key]
            if not isinstance(channels, list):
                fail(f'{name}: "{key}" must be a list of 3 numbers [R, G, B]')
            if len(channels) != 3:
                fail(f'{name}: "{key}" must have exactly 3 numbers [R, G, B], found {len(channels)}')
            for i, channel in enumerate(channels):
                # bool is a subclass of int in Python, so exclude it explicitly.
                if isinstance(channel, bool) or not isinstance(channel, int) or not 0 <= channel <= 255:
                    fail(f"{name}: {key}[{i}] = {json.dumps(channel)}, expected a whole number 0..255")
        seen[pid] = seen.get(pid, 0) + 1
    for pid, count in seen.items():
        if count > 1:
            fail(f"pair id '{pid}' is used {count} times, ids must be unique")


def main():
    force = "--force" in sys.argv
    with open(CONFIG, encoding="utf-8") as f:
        try:
            pairs = json.load(f)
        except json.JSONDecodeError as e:
            fail(f"the file is not a valid JSON list [...] ({e})")
    validate(pairs)
    for pair in pairs:
        if force or "mix" not in pair:
            pair["mix"] = paint_mix(pair["top"], pair["bottom"])
        print(f'{pair["id"]}: {pair["top"]} + {pair["bottom"]} -> {pair["mix"]}')
    lines = [json.dumps(p, separators=(",", ":")) for p in pairs]
    with open(CONFIG, "w", encoding="utf-8") as f:
        f.write("[\n  " + ",\n  ".join(lines) + "\n]\n")


if __name__ == "__main__":
    main()
