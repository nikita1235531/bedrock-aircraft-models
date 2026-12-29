package flightblocks;

/** Aircraft-local cushion height and lower backrest position from the cockpit meshes. */
record CockpitSeat(float x, float cushion, float back, float scale) {
    private static final CockpitSeat MIG = new CockpitSeat(0, 2.1775f, -3.867f, .64f);
    private static final CockpitSeat FENCER = new CockpitSeat(-.40f, 2.7062f, -5.765f, .64f);
    private static final CockpitSeat FLANKER = new CockpitSeat(0, 2.8875f, -4.677f, .64f);
    private static final CockpitSeat FLANKER_REAR = new CockpitSeat(0, 3.0250f, -3.267f, .64f);
    private static final CockpitSeat NAVAL = new CockpitSeat(0, 2.8750f, -4.607f, .63f);
    private static final CockpitSeat FULLBACK = new CockpitSeat(-.3875f, 2.6750f, -4.547f, .60f);
    private static final CockpitSeat RAFALE = new CockpitSeat(0, 2.1375f, -3.577f, .64f);
    private static final CockpitSeat VIPER = new CockpitSeat(0, 1.9375f, -3.547f, .64f);
    private static final CockpitSeat RAPTOR = new CockpitSeat(0, 2.2188f, -5.477f, .64f);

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
