package flightblocks;

/** Game tuning at 20 Hz. Areas and forces are in the solver's scaled units.
 * Variants with the same airframe share the same immutable profile.
 */
record FlightProfile(int topKmh, double wingLoading, double mass, double wing, double aspect, double stallDegrees,
                     double drag, double turnDrag, double rotationSpeed,
                     double dry, double boost, double spoolUp, double spoolDown, double fuelRate) {
    // km/h, empty kg / wing m², mass   area    AR  stall  drag    turn  Vr    dry   extra  up   down fuel
    private static final FlightProfile MIG = new FlightProfile(500, 11000/38., 1.00, .0160, 4.0, 20, .00110, .0028, 1.14, .084, .026, .21, .15, 1.04);
    private static final FlightProfile FENCER = new FlightProfile(400, 22300/55.2, 1.22, .0182, 4.5, 17, .00122, .0043, 1.26, .086, .027, .14, .10, 1.13);
    private static final FlightProfile[] PROFILES={
        MIG, MIG, FENCER, FENCER,
        new FlightProfile(460, 17700/62., 1.09, .0184, 4.1, 23, .00115, .0030, 1.13, .086, .031, .18, .13, 1.09), // Su-30
        new FlightProfile(480, 18400/67.84, 1.12, .0200, 4.3, 22, .00124, .0033, 1.04, .084, .030, .17, .12, 1.07), // Su-33
        new FlightProfile(430, 22500/62.04, 1.18, .0186, 4.0, 18, .00126, .0039, 1.23, .087, .028, .15, .11, 1.12), // Su-34
        new FlightProfile(435, 10300/45.7, .97, .0187, 3.2, 22, .00105, .0037, 1.08, .080, .027, .22, .16,  .96), // Rafale
        new FlightProfile(470, 8573/28., .94, .0149, 4.2, 19, .00100, .0020, 1.16, .076, .023, .20, .14,  .91), // F-16
        new FlightProfile(495, 19700/78.04, 1.05, .0179, 3.7, 24, .00102, .0024, 1.11, .094, .034, .19, .13, 1.15)  // F-22
    };
    double limit(){return topKmh/72.;}

    // Compress differences in unloaded wing loading into a modest change
    // of low-speed authority without upsetting the runway assist.
    double controlScale(double airspeed){
        return 1+Math.clamp((300-wingLoading)/800,-.14,.12)*Math.clamp((4-airspeed)/2,0.,1.);
    }

    static FlightProfile of(int variant){return PROFILES[variant];}

    // Shared by the solver, moving wing, pylons and collision surfaces.
    static double fencerSweep(double kmh){
        return Math.clamp((kmh-230)/(FENCER.topKmh-230),0.,1.);
    }

    double sweep(double speed){
        return this==FENCER ? fencerSweep(speed*72) : 0;
    }
}
