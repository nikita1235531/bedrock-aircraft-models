package flightblocks;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Bind existing, closed wing sections at load time. Shared by the client and
 * the block-contact mesh. No new vertices or network state are required.
 */
final class TrailingEdge {
    private TrailingEdge(){}

    record Piece(String key, float[] vertices, Hinge hinge) {}
    record Hinge(float x,float y,float z,float ax,float ay,float az,float span) {
        // Positive rotation about +X lowers the trailing edge. The lateral
        // coordinate is negated by the Bedrock importer (left is negative).
        float radians(int variant,float roll,float pitch,float flaps,float fold,long damage,double speed){
            int side=x<0?0:1;
            float lateral=Math.clamp(roll,-1f,1f)*(side==0?1:-1);
            float travel=flapTravel(variant,flaps,speed);
            float control=WingDamage.control(damage,side);
            float degrees=switch(variant){
                // On the MiG the inboard panels are flaps, not roll surfaces.
                case 0,1 -> span<3.06f ? 25*travel : differential(lateral,25,15);
                // Both sections are flaps. Fencer roll spoilers are separate.
                case 2,3 -> 34*travel;
                case 4 -> Math.clamp(20*travel+20*lateral,-20f,35f);
                case 5 -> (span<5.34f ? 28*travel : 9*travel+differential(lateral,22,15))
                        *(1-ease(fold*10));
                case 6 -> Math.clamp(18*travel+18*lateral,-18f,32f);
                case FlightBlocks.RAFALE -> Math.clamp(13*pitch+
                        (span<2.81f ? 12*travel+8*lateral : 18*lateral),-28f,28f);
                case FlightBlocks.F16C -> span<3.82f ? Math.clamp(20*travel+20*lateral,-20f,25f) : 0;
                case FlightBlocks.F22 -> span<4.02f ? Math.clamp(18*travel+10*lateral,-12f,25f)
                        : differential(lateral,23,17);
                default -> 0;
            };
            return (float)Math.toRadians(degrees*control);
        }
    }

    private static float differential(float input,float up,float down){
        return input*(input<0?up:down);
    }

    static float flapTravel(int variant,float flaps,double speed){
        float travel=ease(flaps);
        return variant==2||variant==3 ? travel*(1-ease((float)FlightProfile.fencerSweep(speed))) : travel;
    }

    static float ease(float x){
        float t=Math.clamp(x,0f,1f);
        return t*t*(3-2*t);
    }

    static boolean surface(String name){
        return name.startsWith("move_fb_ail_")||name.startsWith("move_fb_ailbreak_")
                ||name.startsWith("move_fb_flap_");
    }

    /** The front vertex at each end of a band is fixed by its hinge. */
    static Hinge axis(float[] data,int start,int end,int stride){
        int a=start,b=start;
        for(int i=start+stride;i<end;i+=stride){
            if(data[i]<data[a]||data[i]==data[a]&&data[i+2]<data[a+2])a=i;
            if(data[i]>data[b]||data[i]==data[b]&&data[i+2]<data[b+2])b=i;
        }
        float dx=data[b]-data[a],dy=data[b+1]-data[a+1],dz=data[b+2]-data[a+2];
        if(dx<.001f)return null;
        float length=(float)Math.sqrt(dx*dx+dy*dy+dz*dz);
        return new Hinge(data[a],data[a+1],data[a+2],dx/length,dy/length,dz/length,
                Math.abs((data[a]+data[b])*.5f));
    }

    static List<Piece> bind(String name,float[] data,int stride){
        Piece original=new Piece(name,data,null);
        if(!surface(name)||data.length==0)return List.of(original);
        // Each closed section starts with a quad spanning two x stations,
        // followed by the remaining skin and the end caps. Do not assume a
        // fixed polygon count. Preserve an unrecognised pack as a rigid bone.
        var pieces=new ArrayList<Piece>();
        // Keep the original key as a stationary attachment for break-off
        // children. Otherwise their hinges would be applied twice.
        pieces.add(new Piece(name,new float[0],null));
        for(int start=0;start<data.length;){
            float left=Float.POSITIVE_INFINITY,right=Float.NEGATIVE_INFINITY;
            for(int i=start;i<start+4*stride;i+=stride){
                left=Math.min(left,data[i]);
                right=Math.max(right,data[i]);
            }
            if(right-left<.001f||left*right<0)return List.of(original);
            int end=start;
            while(end<data.length){
                boolean fits=true;
                for(int i=end;i<end+4*stride;i+=stride){
                    if(data[i]!=left&&data[i]!=right){fits=false;break;}
                }
                if(!fits)break;
                end+=4*stride;
            }
            if(end==start)return List.of(original);
            Hinge hinge=axis(data,start,end,stride);
            if(hinge==null)return List.of(original);
            pieces.add(new Piece(name+"#"+pieces.size(),Arrays.copyOfRange(data,start,end),hinge));
            start=end;
        }
        return pieces;
    }
}
