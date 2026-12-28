# Cockpits

`tools/aircraft/cabins.py` lists the aircraft, `tools/aircraft/cabkit.py` builds the parts.

The style follows the cockpit models supplied by the project owner: 16 pixels per block, a faceted shield, one wide
screen above the horizon and two side screens, frames of small cubes, a pedestal with a sloping screen, plain sills and
padded seats. Proportions were measured on those models, all geometry and pixels are generated here. The room follows
the glass line and the skin of each airframe.

Screens are drawn by `BlockScreens`, 32 by 5 large pixels in rows 448 to 487 of the panel texture:
columns 0 to 11 the wide screen, 12 to 16 left, 17 to 21 horizon, 22 to 26 right, 27 to 31 pedestal.
