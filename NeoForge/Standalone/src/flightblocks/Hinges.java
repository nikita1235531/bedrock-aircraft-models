package flightblocks;

/** Hinge lines of the rebuilt airframes: metres aft and down per metre of span, full travel in radians. */
record Hinges(float slat,float flap,float aileron,float drop,float slatTravel,float flapTravel,float rudder,boolean droop) {
    private static final Hinges STRAIGHT=new Hinges(0,0,0,0,0,.28f,0,false);
    private static final Hinges MIG=new Hinges(.95f,.326f,.167f,.077f,.35f,.44f,.256f,false);
    private static final Hinges FENCER=new Hinges(.2506f,.0908f,0,.0787f,.47f,.59f,.722f,false);
    /** The ailerons of this family droop with the flaps. */
    private static final Hinges FLANKER=new Hinges(.82f,.346f,.346f,.0246f,.40f,.44f,.345f,true);
    private static final Hinges FALCON=new Hinges(.682f,.165f,.165f,0,.42f,.35f,.704f,true);
    private static final Hinges RAFALE=new Hinges(0,0,0,.098f,0,.28f,.555f,false);

    static Hinges of(int variant){
        return switch(variant){
            case 0,1 -> MIG;
            case 2,3 -> FENCER;
            case 4,5,6 -> FLANKER;
            case FlightBlocks.F16C -> FALCON;
            case FlightBlocks.RAFALE -> RAFALE;
            default -> STRAIGHT;
        };
    }
    /** Airframes baked by tools/aircraft need no clearance offset for their stabilators. */
    /** Aileron droop for a flap travel between zero and one. */
    float droop(float travel){return droop?flapTravel*travel:0;}
    static boolean rebuilt(int variant){return of(variant)!=STRAIGHT;}
}
