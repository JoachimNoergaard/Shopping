#!/usr/bin/env python3
"""Stage a static theme release without changing the app's bundled catalogue."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import struct
import shutil

ROOT = Path(__file__).resolve().parents[1]
SERVER = ROOT / "server/themes"
SHEETS = {
    "Standard": {},
    "Spring": {
        "spring_tree_flight": (2172, 724),
        **{f"bird_{color}_wings_{pose}": (330, 300)
           for color in ("blue", "yellow", "pink") for pose in ("up", "mid", "down")},
    },
    "Summer": {"beach_lounger": (2172, 724), "butterfly_flight": (1536, 1024)},
    "Autumn": {"autumn_tree": (2172, 724), "autumn_leaves": (1536, 1024)},
    "Christmas": {"christmas_tree": (2172, 724), **{f"santa_sleigh_frame_{i}": (900, 300) for i in range(1, 4)}},
    "Winter": {"snowball_storyboard": (2172, 724), **{f"snowman_wave_{i}": (300, 300) for i in range(1, 4)}},
}


def sheet_sizes(theme):
    scene = theme.get("scene", "Custom")
    if scene != "Custom":
        return SHEETS[scene]
    sizes = {}
    for slot, grid in theme.get("sprites", {}).items():
        if slot not in ("ground", "bottom", "flight"):
            raise ValueError(f"Unknown custom sprite {slot}")
        w, h = grid["width"], grid["height"]
        cols, rows = grid.get("columns", 1), grid.get("rows", 1)
        frames = grid.get("frames", cols * rows)
        if not (all(type(v) is int for v in (w, h, cols, rows, frames))
                and 1 <= w <= 4096 and 1 <= h <= 4096
                and 1 <= cols <= 64 and 1 <= rows <= 64
                and w % cols == h % rows == 0 and 1 <= frames <= min(256, rows * cols)
                and 0 <= grid.get("splitEntry", 0) <= .5
                and isinstance(grid.get("repeatX", False), bool) and 0 <= grid.get("lift", .25) <= 1
                and 0 <= grid.get("opacity", 1) <= 1 and 0 <= grid.get("cycles", 1) <= 60):
            raise ValueError(f"Invalid grid for {slot}")
        sizes[slot] = (w, h)
    if sum(w * h for w, h in sizes.values()) > 6_000_000:
        raise ValueError("Custom artwork exceeds six million pixels")
    return sizes


def upgrade_palette(data):
    """Preserve the deployed hashes and colours while adding scene settings."""
    template = json.loads((SERVER / "catalog/manifest.json").read_text(encoding="utf-8"))
    defaults = {item["scene"]: item for item in template["themes"]}
    for theme in data["themes"]:
        if theme["scene"] == "Standard":
            continue
        base = defaults[theme["scene"]]
        theme["style"] = base["style"]
        for mode in ("light", "dark"):
            theme[mode] = {**base[mode], **theme.get(mode, {})}
    data["schema"] = 3


def stage(catalog, sprites, output, revision, manifest_only=False):
    data = json.loads(catalog.read_text(encoding="utf-8"))
    if revision <= data["revision"]:
        raise ValueError("Choose a revision higher than the source catalogue")
    data["revision"] = revision
    if data["schema"] == 2:
        upgrade_palette(data)
    if data["schema"] != 3:
        raise ValueError("Use a schema 3 catalogue with server scene settings")
    folders = set()
    consumed = set()
    for theme in data["themes"]:
        name = theme["id"]
        if not re.fullmatch(r"[A-Za-z][A-Za-z0-9_-]{0,47}", name):
            raise ValueError(f"Invalid theme ID {name}")
        if name.lower() in folders:
            raise ValueError(f"Duplicate theme directory for {name}")
        folders.add(name.lower())
        sizes = sheet_sizes(theme)
        if manifest_only:
            hashes = theme.get("assets", {})
            if set(hashes) != set(sizes) or not all(
                re.fullmatch(r"[a-f0-9]{64}", digest) for digest in hashes.values()
            ):
                raise ValueError(f"Incomplete asset hashes for {name}")
            continue
        theme["assets"] = {}
        for slot, expected in sizes.items():
            path = sprites / name.lower() / (slot + ".png")
            if not path.is_file():
                raise ValueError(f"Missing sprite {path}")
            if path.stat().st_size > 8 * 1024 * 1024:
                raise ValueError(f"{path} exceeds 8 MiB")
            raw = path.read_bytes()
            if raw[:8] != b"\x89PNG\r\n\x1a\n" or struct.unpack(">II", raw[16:24]) != expected:
                raise ValueError(f"{path} must be a PNG measuring {expected}")
            digest = hashlib.sha256(raw).hexdigest()
            theme["assets"][slot] = digest
            consumed.add(path)
    unknown = set() if manifest_only else set(sprites.rglob("*.png")) - consumed
    if unknown:
        raise ValueError(f"Unknown theme or sprite slot: {unknown}")
    manifest = json.dumps(data, ensure_ascii=False, indent=2) + "\n"
    if len(manifest.encode()) > 128 * 1024:
        raise ValueError("Catalogue exceeds 128 KiB")
    output.mkdir(parents=True, exist_ok=False)
    (output / "catalog").mkdir()
    for path in consumed:
        destination = output / "assets" / path.relative_to(sprites)
        destination.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(path, destination)
    (output / "catalog/manifest.json").write_text(manifest, encoding="utf-8")
    print(f"Staged revision {revision} with {len(consumed)} images in {output}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--catalog", type=Path, default=SERVER / "catalog/manifest.json")
    parser.add_argument("--sprites", type=Path, default=SERVER / "assets")
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--revision", type=int, required=True)
    parser.add_argument("--manifest-only", action="store_true",
                        help="Keep existing PNG hashes and stage only the catalogue")
    args = parser.parse_args()
    if not args.manifest_only and not args.sprites.is_dir():
        parser.error("--sprites must point to a directory")
    stage(args.catalog, args.sprites, args.output, args.revision, args.manifest_only)
