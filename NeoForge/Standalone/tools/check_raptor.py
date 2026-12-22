"""Check the closed skin and the three moving bay pairs in the compiled F-22."""
import numpy as np
from check_rafale import check, mesh, rotate


def check_nozzles(parts):
    left, a = parts["move_fb_jet_l"]
    right, b = parts["move_fb_jet_r"]
    assert np.allclose(left * (-1, 1, 1), right)
    assert np.allclose(a - left, b - right, atol=1e-6)
    assert b[:, :, 0].min() > 0
    assert np.isclose(b[:, :, 2].max(), right[2])
    # Each edge after the fixed collar must have a matching neighbour,
    # including the recessed back face. Never leave a view through the hull.
    from collections import Counter
    edges = Counter()
    for triangle in b:
        if np.array_equal(triangle[1], triangle[2]):  # padded triangles in the quad stream
            continue
        for i in range(3):
            edges[tuple(sorted((tuple(triangle[i]), tuple(triangle[i-1]))))] += 1
    assert all(n == 2 or (n == 1 and max(a[2], b[2]) < 6.2) for (a,b), n in edges.items())
    # The collar is buried in the nacelle up to the end of the fixed cowl.
    fixed = {name: parts[name][1] for name in
             ("aft_fairing_c", "duct_r", "move_fb_tail_r", "airframe", "rim_r")}
    for opening in np.linspace(.81, 1, 13):
        moved = b.copy()
        travel = np.clip((b[:, :, 2] - right[2] + 1) / .8, 0, 1)
        moved[:, :, 1] += (b[:, :, 1] - right[1]) * (opening - 1) * travel
        check(f"nozzle {opening:.3f}", moved[moved[:, :, 2].min(1) > 6.44], fixed)


def validate():
    parts = mesh("f22")
    check_nozzles(parts)
    body = parts["airframe"][1]
    for side in ("l", "r"):
        lining = parts["intake_shadow_" + side][1]
        check("inlet " + side, lining, {"airframe": body, "lip": parts["duct_" + side][1]})

    # Both crowns must sit below the centre recess, at matching heights.
    points = body.reshape(-1, 3)
    section = points[np.isclose(points[:, 2], 4.76)]
    def height(x):
        return section[np.isclose(section[:, 0], x), 1].min()
    assert abs(height(-.90) - height(.90)) < 1e-5
    assert height(0) - height(.90) > .4

    panels = {k: v for k, v in parts.items() if k.startswith("move_bay_")}
    assert len(panels) == 6
    fixed = {k: tri for k, (_, tri) in parts.items() if k not in panels and len(tri)
             and "scar" not in k and tri[:, :, 1].min() < 1.85}
    for slot, (store, centre) in enumerate((("aim120c", 0), ("aim9", -.91), ("raven", .91))):
        # Same local offsets and scale as the three hangar loadouts.
        model = np.concatenate([t for _, t in mesh(store).values()]) * .78
        cargo = {store + str(side): model + (centre + side*.22, 2.035, -.15)
                 for side in (-1, 1)}
        prefix = f"move_bay_{slot}_"
        # JetRenderer opens only the selected pair. Sweep through intermediate
        # angles as well as both end stops, keeping the other four leaves shut.
        for angle in np.linspace(0, 89, 41):
            obstacles = fixed | cargo | {k: tri for k, (_, tri) in panels.items() if not k.startswith(prefix)}
            for side, sign in (("l", -1), ("r", 1)):
                name = prefix + side
                pivot, tri = panels[name]
                posed = rotate(tri, pivot, 2, np.radians(sign * angle))
                check(f"{name} {angle:.2f}", posed, obstacles)
                obstacles[name] = posed
    print("F-22: exhausts, nacelles, inlet liners and three bay pairs at 41 angles OK")


if __name__ == "__main__":
    validate()
