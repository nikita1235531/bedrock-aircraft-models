"""Sample the actual Flight Blocks mesh poses. Run from Standalone with NumPy."""
import gzip
import struct
from pathlib import Path

import numpy as np


def mesh(name, materials=None, parents=None):
    parts = {}
    with gzip.open(Path("resources/assets/flightblocks/aircraft") / (name + ".mesh")) as f:
        def unpack(fmt):
            return struct.unpack(fmt, f.read(struct.calcsize(fmt)))

        def string():
            return f.read(unpack(">H")[0]).decode()

        for _ in range(unpack(">i")[0]):
            key, parent = string(), string()
            if parents is not None:
                parents[key] = parent
            *pivot, material, count = unpack(">fffii")
            if materials is not None:
                materials[key] = material
            q = np.frombuffer(f.read(count * 36), ">f4").reshape(-1, 4, 9)
            # Same quad diagonal as the game renderer.
            tri = q[:, (0, 1, 2, 0, 2, 3), :3].reshape(-1, 3, 3).astype(float)
            parts[key] = (np.array(pivot), tri)
    return parts


def rotate(tri, origin, axis, angle):
    c, s = np.cos(angle), np.sin(angle)
    matrix = np.eye(3)
    plane = [(axis+1) % 3, (axis+2) % 3]
    matrix[np.ix_(plane, plane)] = [[c, -s], [s, c]]
    return (tri - origin) @ matrix.T + origin


def pierces(a, b):
    """Test directed edges against triangle interiors. Shared seams are allowed."""
    def dot(u, v):
        return (u * v).sum(-1)

    ray = np.roll(a, -1, axis=1) - a
    x = b[:, :1]
    u, v = b[:, 1:2] - x, b[:, 2:3] - x
    h = np.cross(ray, v)
    det = dot(u, h)
    valid = abs(det) > 1e-10
    d = np.where(valid, det, 1)
    q = np.cross(a - x, u)
    r, t, z = dot(a - x, h) / d, dot(ray, q) / d, dot(v, q) / d
    eps = 1e-4
    return np.any(valid & (r > eps) & (t > eps) & (r + t < 1-eps) & (z > eps) & (z < 1-eps))


def check(label, a, obstacles):
    lo, hi = a.min(1), a.max(1)
    for name, b in obstacles.items():
        if not len(b) or (hi.max(0) < b.min((0, 1))).any() or (b.max((0, 1)) < lo.min(0)).any():
            continue
        low, high = b.min(1), b.max(1)
        mask = np.ones((len(a), len(b)), bool)
        for k in range(3):
            mask &= (lo[:, k, None] <= high[None, :, k]) & (hi[:, k, None] >= low[None, :, k])
        i, j = mask.nonzero()
        if pierces(a[i], b[j]) or pierces(b[j], a[i]):
            raise AssertionError(f"{label} crosses {name}")


def main():
    parts = mesh("rafale_c")
    body = {k: v for k, (_, v) in parts.items() if not any(w in k for w in ("scar", "breakcap", "door_", "gear_", "wheel_"))}
    stores = {}
    # Paired with Weapon.mount in RafaleCheck. Folded tail scale from StoreRenderer.
    for model, x, y, z in [("scalp_eg", 2.16, 1.54, .92), ("meteor", 3.5, 1.82, 1.76), ("mica_ir", 5.562, 2.41, 2.95)]:
        missile = mesh(model)
        for key, (_, tri) in missile.items():
            if key.startswith("move_tail_"):
                tri[:, :, :2] *= .55
        for sign in (-1, 1):
            key = model + str(sign)
            stores[key] = np.concatenate([v for _, v in missile.values()]) + [sign*x, y, z]
            check(key, stores[key], body)

    moving = ("move_fb_canopy", "glass")
    canopy = np.concatenate([body[k] for k in moving])
    for angle in np.linspace(0, 76, 21):
        check(f"canopy {angle}", rotate(canopy, parts[moving[0]][0], 2, np.radians(angle)),
              {k: v for k, v in body.items() if k not in moving})

    for suffix in ("_l", "_r"):
        for stem, axis, start, end in [("canard", 0, -.31, .31), ("ail", 0, -.48, .48), ("flap", 0, 0, .28), ("rudder", 1, -.23, .23)]:
            key = "move_fb_" + stem + suffix
            if key not in body and stem == "rudder":
                continue  # Single vertical stabilizer
            origin, tri = parts[key]
            group = [key]
            if stem == "ail":
                group.append("move_fb_ailbreak" + suffix)
            tri = np.concatenate([body[k] for k in group])
            obstacles = {k: v for k, v in body.items() if k not in group and k != "canard_pivot"+suffix}
            for angle in np.linspace(start, end, 41 if stem == "canard" else 9):
                check(f"{key} {angle}", rotate(tri, origin, axis, angle), obstacles | stores)

    # Use the same joint transforms as the game, including the axle and covers.
    from check_gear import group, posed, read, read_tracks
    assembly = read("rafale_c")
    tracks = read_tracks("build/gear-tracks.txt")
    for tick in range(81):
        frame = tracks["rafale_c",tick]
        for name in assembly:
            if group(assembly,name):
                tri = posed(assembly,name,frame)
                if tri is not None and len(tri):
                    check(f"{name} {tick}",tri,stores)
    print("Rafale: six stores, canopy, controls and gear pose checks passed")

    # Check the swept lips and liner through the back wall. The wing root
    # and shared housing behind the mouth join the fuselage further aft.
    openings = []
    for side in ("l", "r"):
        duct = body["duct_" + side]
        mouth = duct[duct[:, :, 2].max(1) < -2.31]
        assert len(mouth), "missing inlet"
        check("inlet " + side, mouth, {"liner": mouth, "airframe": body["airframe"],
                                      "wing": body["move_fb_flex_" + side]})
        # Each rim must be a continuous surface. A shared mesh seam occurs
        # twice, except for the one open loop that joins the aft housing.
        tris = mouth[np.linalg.norm(np.cross(mouth[:, 1] - mouth[:, 0],
                                              mouth[:, 2] - mouth[:, 0]), axis=1) > 1e-8]
        vertices, ids = np.unique(tris.reshape(-1, 3), axis=0, return_inverse=True)
        ids = ids.reshape(-1, 3)
        edges = np.stack((ids, np.roll(ids, -1, axis=1)), axis=2).reshape(-1, 2)
        seams, counts = np.unique(np.sort(edges, axis=1), axis=0, return_counts=True)
        boundary = vertices[seams[counts == 1]]
        assert (counts <= 2).all() and len(boundary) == 8, "non-manifold intake"
        assert np.allclose(boundary[:, :, 2], vertices[:, 2].max()), "unsealed lip"
        assert np.ptp(vertices[:, 2]) > .8, "shallow intake"
        points = mouth.reshape(-1, 3).copy()
        points[:, 0] = abs(points[:, 0])
        openings.append(np.unique(points, axis=0))
    np.testing.assert_allclose(*openings, atol=1e-5)
    print("Rafale: mirrored inlets, continuous lips and liner clearances passed")


if __name__ == "__main__":
    main()
