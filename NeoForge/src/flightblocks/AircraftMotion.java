package flightblocks;

final class AircraftMotion {
    private AircraftMotion() {}

    static boolean saturated(double x,double y,double z){
        return Math.abs(x)>=3.9 || Math.abs(y)>=3.9 || Math.abs(z)>=3.9;
    }
}
