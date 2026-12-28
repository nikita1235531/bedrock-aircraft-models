package flightblocks;

/** Hinge lines of the airframes: metres aft and down per metre of span, full travel and fin cant in radians. */
record Hinges(float slat,float flap,float aileron,float drop,float slatTravel,float flapTravel,float rudder,float cant,boolean droop) {
    private static final Hinges MIG=new Hinges(.95f,.326f,.167f,.077f,.35f,.44f,.256f,0,false);
    private static final Hinges FENCER=new Hinges(.2506f,.0908f,0,.0787f,.47f,.59f,.722f,0,false);
    /** The ailerons of this family droop with the flaps. */
    private static final Hinges FLANKER=new Hinges(.82f,.346f,.346f,.0246f,.40f,.44f,.345f,0,true);
    private static final Hinges FALCON=new Hinges(.682f,.165f,.165f,0,.42f,.35f,.704f,0,true);
    private static final Hinges RAPTOR=new Hinges(.869f,-.166f,-.166f,.042f,.42f,.35f,-.4183f,.488f,true);
    private static final Hinges RAFALE=new Hinges(0,0,0,.098f,0,.28f,.555f,0,false);

    static Hinges of(int variant){
        return switch(variant){
            case 0,1 -> MIG;
            case 2,3 -> FENCER;
            case 4,5,6 -> FLANKER;
            case FlightBlocks.F16C -> FALCON;
            case FlightBlocks.RAFALE -> RAFALE;
            case FlightBlocks.F22 -> RAPTOR;
            default -> throw new IllegalArgumentException("Unknown airframe "+variant);
        };
    }
    /** Aileron droop for a flap travel between zero and one. */
    float droop(float travel){return droop?flapTravel*travel:0;}
}
