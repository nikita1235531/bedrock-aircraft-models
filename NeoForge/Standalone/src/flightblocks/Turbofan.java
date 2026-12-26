package flightblocks;

/** Combined output of the remaining engines. Damage caps the commanded power upstream. */
final class Turbofan {
    private final FlightProfile profile;
    private double core, burner;

    Turbofan(FlightProfile profile){this.profile=profile;}

    void restore(double output){
        core=Math.clamp(output,0.,1.);
        burner=Math.clamp((output-1)*10,0.,1.);
    }

    void tick(double command){
        double target=Math.clamp(command,0.,1.);
        core+=(target-core)*(target>core?profile.spoolUp():profile.spoolDown());
        if(Math.abs(core-target)<.0005)core=target;
        double boost=core>.94?Math.clamp((command-1)*10,0.,1.):0;
        burner+=Math.clamp(boost-burner,-.35,.20);
        if(command<=1)burner=0;
    }

    double output(){return core+.1*burner;}
    double thrust(){return profile.dry()*core+profile.boost()*burner;}
    float consumption(){
        return (float)(profile.fuelRate()*(.003*core*(.65+.35*core)+.0063*burner));
    }
}
