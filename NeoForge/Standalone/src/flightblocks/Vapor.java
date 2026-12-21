package flightblocks;

/** Local effect with hysteresis. Joining a world at speed is not a crossing. */
final class Vapor {
    private boolean armed;
    private int cooldown;
    boolean cross(double speed,boolean air){
        if(cooldown>0)cooldown--;
        if(!air){armed=false;return false;}
        if(speed<3.2)armed=true;
        if(!armed||speed<SonicPass.BARRIER)return false;
        armed=false;
        if(cooldown>0)return false;
        cooldown=50;
        return true;
    }
    static boolean vortex(double speed,float g,boolean humid){
        return speed>1.55&&Math.abs(g)>(humid?1.65:2.8);
    }
}
