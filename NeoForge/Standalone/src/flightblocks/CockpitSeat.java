package flightblocks;

/** Aircraft-local cushion height and lower backrest position from the cockpit meshes. */
record CockpitSeat(float x, float cushion, float back, float scale) {
    private static final CockpitSeat MIG = new CockpitSeat(0, 2.3826f, -3.912f, .51f);
    private static final CockpitSeat FENCER = new CockpitSeat(-.332f, 2.8673f, -5.368f, .60f);
    private static final CockpitSeat FLANKER = new CockpitSeat(0, 2.9811f, -4.660f, .56f);
    private static final CockpitSeat FLANKER_REAR = new CockpitSeat(0, 3.1897f, -3.122f, .55f);
    private static final CockpitSeat NAVAL = new CockpitSeat(0, 2.794f, -4.705f, .65f);
    private static final CockpitSeat FULLBACK = new CockpitSeat(-.307f, 2.6466f, -4.392f, .66f);
    private static final CockpitSeat RAFALE = new CockpitSeat(0, 3.0688f, -4.253f, .49f);
    private static final CockpitSeat VIPER = new CockpitSeat(0, 2.203f, -2.625f, .56f);
    private static final CockpitSeat RAPTOR = new CockpitSeat(0, 2.1855f, -5.683f, .58f);

    private CockpitSeat opposite() { return new CockpitSeat(-x, cushion, back, scale); }
    private static final CockpitSeat FENCER_RIGHT = FENCER.opposite();
    private static final CockpitSeat FULLBACK_RIGHT = FULLBACK.opposite();

    static CockpitSeat of(int variant, boolean second) {
        return switch (variant) {
            case 0, 1 -> MIG;
            case 2, 3 -> second ? FENCER_RIGHT : FENCER;
            case 4 -> second ? FLANKER_REAR : FLANKER;
            case 5 -> NAVAL;
            case 6 -> second ? FULLBACK_RIGHT : FULLBACK;
            case 7 -> RAFALE;
            case 8 -> VIPER;
            case 9 -> RAPTOR;
            default -> throw new IllegalArgumentException("Unknown aircraft " + variant);
        };
    }

    // PlayerModel origin is the neck. The horizontal thighs rest 14 pixels below it.
    float neckY() { return cushion + scale * 14f / 16f; }
    float torsoZ() { return back - scale * 2.35f / 16f; }
    static final float HEAD_Z_PIXELS = -2.5f;
}
