"""Upgrade a closed 1.21.1 save to a new directory. Requires nbtlib 2.x."""
from collections import Counter
from io import BytesIO
from pathlib import Path
import argparse
import gzip
import shutil
import zlib

import nbtlib as nbt

FLEET = """kvn kvn_training mavic_3t molniya_2 lancet shahed136 shahed136_black
buk_fire_station buk_m2e buk_radar kf51_panther d30 iskander_m iskander_k""".split()
STORES = """r27 r60 r73 r77 meteor mica_ir aim120c aim9 raven r27et r771
r27er aim9x aim120d mica_em""".split()
IDS = {"cruisemissiles:" + k: "flightblocks:" + k for k in FLEET}
IDS["cruisemissiles:machine_debris"] = "flightblocks:machine_debris"
IDS.update({"flightblocks:" + k + "_amw": "flightblocks:" + k for k in STORES})
IDS["cruisemissiles:missile_kh59m"] = "flightblocks:kh59m"
IDS["cruisemissiles:missile_storm_shadow"] = "flightblocks:storm_shadow"


def rewrite(obj, report):
    changed = False
    if isinstance(obj, nbt.Compound):
        key = obj.get("id")
        if isinstance(key, nbt.String):
            if key in IDS:
                obj["id"] = nbt.String(IDS[key])
                report["converted " + str(key)] += 1
                changed = True
            elif key.startswith("cruisemissiles:"):
                report["unmapped " + str(key)] += 1
        for child in obj.values():
            changed |= rewrite(child, report)
    elif isinstance(obj, nbt.List) and obj.subtype in (nbt.Compound, nbt.List):
        for child in obj:
            changed |= rewrite(child, report)
    return changed


def region(path, report):
    # Append only changed sectors. Never move or recompress unrelated chunks.
    with path.open("r+b") as f:
        locations = f.read(4096)
        for i in range(0, 4096, 4):
            addr = int.from_bytes(locations[i:i+4], "big")
            if not addr:
                continue
            f.seek((addr >> 8) * 4096)
            size = int.from_bytes(f.read(4), "big")
            kind = f.read(1)[0]
            if kind not in (1, 2, 3):
                report["unsupported compression or external sector " + str(path.name)] += 1
                continue
            if not 1 < size <= (addr & 255) * 4096 - 4:
                raise ValueError(f"Bad chunk length in {path} at {i}")
            raw = f.read(size-1)
            if kind != 3:
                raw = (gzip.decompress if kind == 1 else zlib.decompress)(raw)
            if b"cruisemissiles:" not in raw and b"_amw" not in raw:
                continue
            tree = nbt.File.parse(BytesIO(raw))
            if not rewrite(tree, report):
                continue
            buffer = BytesIO()
            tree.write(buffer)
            data = b"\x02" + zlib.compress(buffer.getvalue())
            chunk = len(data).to_bytes(4, "big") + data
            sectors = (len(chunk) + 4095) // 4096
            end = f.seek(0, 2)
            if sectors > 255 or end % 4096 or end // 4096 >= 1 << 24:
                raise ValueError(f"Unsupported region size {path}")
            f.write(chunk.ljust(sectors * 4096, b"\0"))
            f.seek(i)
            f.write(((end // 4096 << 8) | sectors).to_bytes(4, "big"))


def migrate(source, output):
    source, output = source.resolve(), output.resolve()
    if not (source / "level.dat").is_file() or source in output.parents or output.exists():
        raise ValueError("Select an existing world and a new sibling directory")
    if any(p.is_symlink() or getattr(p, "is_junction", lambda: False)() for p in source.rglob("*")):
        raise ValueError("World includes links")
    report = Counter()
    stage = output.with_name(output.name + ".partial")
    shutil.copytree(source, stage, ignore=shutil.ignore_patterns("session.lock"))
    for path in [stage / "level.dat", *(stage / "playerdata").glob("*.dat")]:
        tree = nbt.load(path)
        if rewrite(tree, report):
            tree.save()
    for path in stage.rglob("*.mca"):
        if path.parent.name in ("entities", "region"):
            region(path, report)
    stage.rename(output)
    return report


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("output", type=Path)
    for line, count in migrate(**vars(parser.parse_args())).items():
        print(line, count)
