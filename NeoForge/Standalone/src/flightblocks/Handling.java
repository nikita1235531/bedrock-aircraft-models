package flightblocks;

/** Per-model arcade controls, indexed by FlightBlocks.IDS. */
record Handling(double turn,double response,double roll,double pitch,double drag){
    private static final Handling[] TABLE={
        new Handling(1.12,1.04,1.10,1.02,.0042), // MiG-29
        new Handling(1.12,1.04,1.10,1.02,.0042),
        new Handling(.74,.76,.79,.82,.0039),     // Su-24
        new Handling(.74,.76,.79,.82,.0039),
        new Handling(1.04,.93,.97,1.08,.0046),   // Su-30
        new Handling(.98,.89,.93,.98,.0048),     // Su-33
        new Handling(.85,.81,.85,.9,.0041),      // Su-34
        new Handling(1.19,1.04,1.09,1.08,.005),  // Rafale
        new Handling(1.10,1.08,1.16,1.01,.0055), // F-16
        new Handling(1.16,1.01,1.04,1.12,.0045)  // F-22
    };
    static boolean chute(int v,boolean ground,boolean brake,double power,double speed){
        return (v==2||v==3||v==6)&&ground&&brake&&power<.22&&speed>1.05;
    }
    static Handling of(int variant){return TABLE[variant];}
    static double pitchBoost(int v,double speed,double power){
        return switch(v){
            case 4 -> 1+.18*Math.clamp(power,0.,1.)*Math.clamp(1-speed/5,0.,1.);
            case 2,3 -> 1-.13*Math.clamp((speed*72-230)/190,0.,1.);
            case 7 -> 1+.08*Math.clamp(1-speed/4,0.,1.);
            default -> 1;
        };
    }
}
