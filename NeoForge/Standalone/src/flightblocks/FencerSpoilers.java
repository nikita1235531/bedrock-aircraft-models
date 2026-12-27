package flightblocks;

import java.util.ArrayList;
import java.util.List;

/** The original spoiler bones have no faces. Lift the aft strip of each of
 * the two upper skin bays for display, only while the spoilers are deployed.
 * The wing, including its sweep transform and UV projection, stays intact.
 */
final class FencerSpoilers {
    private FencerSpoilers(){}

    static List<TrailingEdge.Piece> panels(float[] wing){
        var result=new ArrayList<TrailingEdge.Piece>(2);
        for(int i=0;i<wing.length;i+=36){
            // Identify the wide upper face just ahead of the flap, not its cap.
            if(wing[i+6]<.9f||wing[i+11]-wing[i+2]<.8f||
                    Math.abs(wing[i])<3||Math.abs(wing[i+18])-Math.abs(wing[i])<1)continue;
            float[] panel=new float[36];
            inset(panel,0,wing,i,i+9,.69f);
            inset(panel,9,wing,i,i+9,.98f);
            inset(panel,18,wing,i+27,i+18,.98f);
            inset(panel,27,wing,i+27,i+18,.69f);
            var hinge=TrailingEdge.axis(panel,0,36,9);
            if(hinge!=null)result.add(new TrailingEdge.Piece("spoiler",panel,hinge));
        }
        return result;
    }

    private static void inset(float[] dest,int start,float[] src,int a,int b,float t){
        for(int k=0;k<8;k++)dest[start+k]=src[a+k]+t*(src[b+k]-src[a+k]);
        dest[start+1]+=.003f;
        dest[start+8]=src[a+8];
    }

    static float angle(float speed,float brake,float roll,int side,long damage){
        float sweep=(float)FlightProfile.fencerSweep(speed);
        float input=(side==0?-roll:roll)*WingDamage.control(damage,side);
        if(WingDamage.jammed(damage,side))return 0;
        float lift=Airbrake.spoiler(speed,brake,Math.max(0,input));
        return (float)Math.toRadians(-43)*TrailingEdge.ease(lift)*(1-TrailingEdge.ease(sweep/.7f));
    }
}
