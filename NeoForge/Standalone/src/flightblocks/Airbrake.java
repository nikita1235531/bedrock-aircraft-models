package flightblocks;

/** Positive local X deflects the trailing edge down. */
final class Airbrake {
    static boolean dorsal(int variant){return variant==4||variant==5;}

    static float degrees(int variant,String part,float travel){
        float t=Math.clamp(travel,0f,1f);
        boolean lower=part.startsWith("move_fb_brake_lower");
        int limit=switch(variant){
            case 0,1 -> lower?60:-56;
            case 2,3 -> lower?62:0;
            case 4,5 -> lower?0:-45;
            case FlightBlocks.F16C -> lower?60:-60;
            default -> 0;
        };
        return limit*t*t*(3-2*t);
    }

    static float step(float position,float command){
        return position+Math.clamp(command-position,-.10f,.08f);
    }
}
