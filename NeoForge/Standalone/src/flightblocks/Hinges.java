package flightblocks;

/** Hinge lines of the rebuilt airframes: metres aft and down per metre of span, full travel in radians. */
record Hinges(float slat,float flap,float aileron,float drop,float slatTravel,float flapTravel,float rudder) {
    private static final Hinges STRAIGHT=new Hinges(0,0,0,0,0,.28f,0);
    private static final Hinges MIG=new Hinges(.95f,.326f,.167f,.077f,.35f,.44f,.256f);
    private static final Hinges FENCER=new Hinges(.2506f,.0908f,0,.0787f,.47f,.59f,.722f);
    private static final Hinges RAFALE=new Hinges(0,0,0,.098f,0,.28f,.555f);

    static Hinges of(int variant){
        return switch(variant){
            case 0,1 -> MIG;
            case 2,3 -> FENCER;
            case FlightBlocks.RAFALE -> RAFALE;
            default -> STRAIGHT;
        };
    }
    /** Airframes baked by tools/aircraft need no clearance offset for their stabilators. */
    static boolean rebuilt(int variant){return of(variant)!=STRAIGHT;}
}
