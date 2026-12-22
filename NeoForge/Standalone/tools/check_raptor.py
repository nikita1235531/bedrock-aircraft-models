"""Check the closed skin and the three moving bay pairs in the compiled F-22."""
import numpy as np
from check_rafale import check, mesh, rotate


def validate():
    parts = mesh("f22")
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
    print("F-22: nacelles, inlet liners and three bay pairs at 41 angles OK")


if __name__ == "__main__":
    validate()
