package flightblocks;

/** Straight-line distance in Minecraft blocks. The last block still has video. */
final class ReceiverRange {
    static final int LIMIT=165;
    static boolean accepts(double squared){
        return squared>=0 && squared<=LIMIT*LIMIT;
    }
    static float noise(double squared){
        double d=Math.sqrt(squared);
        if(d<=80)return (float)(.29+.18*d/80);
        if(d<=130)return (float)(.47+.43*(d-80)/50);
        return (float)(.90+.015*Math.min(1,(d-130)/35));
    }
}
