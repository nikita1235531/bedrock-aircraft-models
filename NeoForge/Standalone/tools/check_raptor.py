"""Check the closed skin and the three moving bay pairs in the compiled F-22."""
from collections import Counter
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


def check_opening(parts):
    # The outer skin must leave the entire space under the instrument panel,
    # side consoles and seat clear, even below the visible cockpit floor.
    shell = {k: parts[k][1] for k in ("airframe", "canopy_fairing")}
    for name, tri in shell.items():
        low, high = tri.min(1), tri.max(1)
        inside = ((high > [-.47, 2.85, -5.91]) & (low < [.47, 4, -4.65])).all(1)
        assert not inside.any(), f"{name} blocks the cockpit opening"

    # Every edge on the new panels must be shared, including the two seams
    # joining them to the original hull and the liner under the moving hood.
    shell["canopy_sill"] = parts["canopy_sill"][1]
    edges = Counter()
    for tri in shell.values():
        for a,b,c in tri:
            if np.array_equal(b,c):
                continue
            for u,v in ((a,b), (b,c), (c,a)):
                edges[tuple(sorted((tuple(u),tuple(v))))] += 1
    for (a,b), count in edges.items():
        if -7.31 < a[2] < -2.85 and a[1] > 2.48:
            assert count == 2, (a,b,count)
    return shell


def check_cockpit(parts):
    cabin = mesh("cab_f22")
    hinge, rim = parts["move_fb_canopy"]
    pivot, glass = parts["glass"]
    assert np.array_equal(hinge, pivot) and hinge[0] == 0
    shell = check_opening(parts)
    for name, tri, width in [("glass", glass, 1.432),
                             ("seat", cabin["fine_legacy_seat"][1], .511)]:
        left, right = tri[:,:,0].min(), tri[:,:,0].max()
        assert abs(left + right) < 1e-5 and abs(right - left - width) < .002, name
    # Both tips should converge to a point, without a flat end face.
    points = glass.reshape(-1, 3)
    stations = np.unique(points[:,2])
    assert len(stations) >= 30
    for z in (stations[0], stations[-1]):
        assert np.ptp(points[points[:,2] == z, 0]) < 1e-5

    # Perspective from Jet.eye: check all edges of the seven active screens
    # against the curved brow, including the two outboard corners.
    screens = cabin["move_fb_dials"][1]
    assert len(screens) == 14
    # Three large displays, two upper instruments, lower status and keypad strip.
    centres = screens.reshape(7,6,3).mean(1)
    assert centres[1,0] < centres[0,0] < centres[2,0]
    assert centres[3,1] > centres[0,1] > centres[5,1]
    assert centres[4,1] > centres[2,1] and centres[6,1] > centres[0,1]
    for display in screens[:6].reshape(3,6,3):
        assert np.ptp(display[:,1]) > .085, "F-22 display flattened"
    # Check combinations of pitch and roll, and the complete throttle stroke.
    for kind in ("stick", "power"):
        name = "move_fb_"+kind+"_raptor_controls"
        origin, control = cabin[name]
        limits = (-.24,.24) if kind=="stick" else (-.572,0)
        fixed = {k:v[1] for k,v in cabin.items() if k!=name and len(v[1])}
        for pitch in np.linspace(*limits,5):
            for roll in ([-.24,0,.24] if kind=="stick" else [0]):
                posed = rotate(rotate(control,origin,2,roll),origin,0,pitch)
                check(name, posed, fixed)
    eye = np.array([0, 3.55, -5.22])
    check("HUD aperture", np.array([[eye, [-.04,3.55,-6], [.04,3.55,-6]]]), {"rim":cabin["fine_avionics"][1]})
    rays = np.array([[eye, a, b] for tri in screens for a,b in zip(tri, np.roll(tri, 1, axis=0))])
    check("F-22 display sightlines", rays, shell | {"brow": cabin["fine_avionics"][1]})

    obstacles = {name: tri for name,(_,tri) in cabin.items() if len(tri)}
    obstacles.update(shell)
    obstacles["ready"] = parts["move_fb_ready"][1]
    roof = max(tri[:,:,1].max() for tri in obstacles.values())
    hood = np.concatenate([glass, rim])
    for angle in np.linspace(0, 45, 19):
        moved = rotate(hood, hinge, 0, np.radians(angle))
        near = moved[moved[:,:,1].min(1) <= roof]
        if len(near):
            check(f"F-22 canopy at {angle} degrees", near, obstacles)
    print("F-22: clear opening, sealed seams, rounded hood, 7 display sightlines and 19 opening angles OK")


def validate():
    parts = mesh("f22")
    check_cockpit(parts)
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
    for slot, (store, centre) in enumerate((("aim120c", 0), ("aim9", -.91), ("aim9", .91))):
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
