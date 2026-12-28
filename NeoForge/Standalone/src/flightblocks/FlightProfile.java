package flightblocks;

/** Real proportions of each aircraft, squeezed into the speeds of a block world.
 * Speeds are in km/h, thrust and load in units of weight, rates in degrees per second.
 * stall: lowest speed in level flight, clean, half fuel. sustained: load held at three quarters of top speed on full burner.
 * tail: nose angle on the runway that keeps the tail off the ground, in degrees.
 * vector: extra angle of attack that thrust vectoring allows, in stall angles.
 */
record FlightProfile(int topKmh,double stallKmh,double stallDegrees,double dry,double boost,double maxLoad,double sustained,
                     double rollRate,double response,double vector,boolean limiter,double tail,
                     double spoolUp,double spoolDown,double fuelRate){
    //                                                      top stall  AoA  dry  +AB  max  sust roll resp vect limiter tail  up  down  fuel
    private static final FlightProfile MIG=new FlightProfile(500,112,25,.68,.41,9.0,6.8,165,1.04,0,false,10.4,.125,.090,1.04);
    private static final FlightProfile FENCER=new FlightProfile(400,128,18,.54,.31,6.5,3.9, 90, .76,0,false,7.4,.100,.085,1.13);
    private static final FlightProfile[] PROFILES={
        MIG,MIG,FENCER,FENCER,
        new FlightProfile(460,108,26,.64,.37,9.0,6.6,160, .95,1.0,true,6.7,.115,.090,1.09), // Su-30
        new FlightProfile(480,102,25,.61,.34,8.5,6.1,145, .90, 0,true,6.7,.110,.085,1.07),  // Su-33
        new FlightProfile(430,119,23,.56,.29,7.0,4.6,115, .82, 0,true,9.6,.105,.085,1.12),  // Su-34
        new FlightProfile(435,100,27,.68,.38,9.0,6.9,190,1.06, 0,true,12.5,.130,.095, .96),  // Rafale
        new FlightProfile(470,114,24,.66,.44,9.0,7.0,200,1.08, 0,true,10.0,.125,.095, .91),  // F-16
        new FlightProfile(495,106,28,.84,.40,9.0,7.4,180,1.04, .8,true,11.6,.120,.090,1.15)  // F-22
    };
    double limit(){return topKmh/72.;}
    double stall(){return stallKmh/72.;}

    static FlightProfile of(int variant){return PROFILES[variant];}

    /** Below this speed the wing has little lift left. Flaps come down with the gear. */
    int warning(float gear){return (int)Math.round(stallKmh*(gear>.5f?1.03:1.14));}

    // Shared by the solver, moving wing, pylons and collision surfaces.
    static double fencerSweep(double kmh){
        return Math.clamp((kmh-230)/(FENCER.topKmh-230),0.,1.);
    }

    double sweep(double speed){
        return this==FENCER?fencerSweep(speed*72):0;
    }
}
