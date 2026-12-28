package flightblocks;

/** Air brakes and drag chutes, indexed by FlightBlocks.IDS. */
record Handling(double drag){
    private static final Handling[] TABLE={
        new Handling(.0042), // MiG-29
        new Handling(.0042),
        new Handling(.0039),     // Su-24
        new Handling(.0039),
        new Handling(.0046),   // Su-30
        new Handling(.0048),     // Su-33
        new Handling(.0041),      // Su-34
        new Handling(.005),  // Rafale
        new Handling(.0055), // F-16
        new Handling(.0045)  // F-22
    };
    static boolean chute(int v,boolean ground,boolean brake,double power,double speed){
        return (v==2||v==3||v==6)&&ground&&brake&&power<.22&&speed>1.05;
    }
    static Handling of(int variant){return TABLE[variant];}
}
