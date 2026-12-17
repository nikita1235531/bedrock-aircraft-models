"""Bake the initial StormMotion.tailScale(0) pose on both Su-24M pylons."""
import json
from pathlib import Path
import numpy as np

models = Path(__file__).resolve().parents[1] / "resources/assets/flightblocks/models/bedrock"
aircraft = models / "vehicle/su_24m.geo.json"
plane = json.loads(aircraft.read_text())
projectile = json.loads((models / "projectile/storm_shadow.geo.json").read_text())
scale = np.array([.55, .55, 1])

for rack in plane["minecraft:geometry"][0]["bones"]:
    if not rack["name"].startswith("move_fb_store_"):
        continue
    mesh = rack["poly_mesh"]
    i = j = 0
    for part in projectile["minecraft:geometry"][0]["bones"]:
        src = part["poly_mesh"]
        size, count = len(src["positions"]), len(src["normals"])
        offset = np.asarray(rack["pivot"])
        actual = np.asarray(mesh["positions"][i:i+size]) - offset
        if part["name"].startswith("move_tail_"):
            pivot = np.asarray(part["pivot"])
            posed = (np.asarray(src["positions"]) - pivot) * scale + pivot
            assert np.allclose(actual, src["positions"]) or np.allclose(actual, posed)
            mesh["positions"][i:i+size] = (posed + offset).round(7).tolist()
            normals = np.asarray(src["normals"]) / scale
            mesh["normals"][j:j+count] = (normals / np.linalg.norm(normals, axis=1)[:,None]).round(7).tolist()
        else:
            assert np.allclose(actual, src["positions"])
        i += size
        j += count
    assert (i, j) == (len(mesh["positions"]), len(mesh["normals"]))

aircraft.write_text(json.dumps(plane, separators=(",", ":"), ensure_ascii=False))
