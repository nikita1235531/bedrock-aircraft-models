package flightblocks;

/** Local mesh and light coordinates, relative to each F-22 exhaust lip. */
final class RaptorExhaust {
    private static final float[] WIDTH={0,.285f,.435f,.51f};
    private static final float[] LEVEL={0,.07f,.155f,.22f};
    private static final int[] GREEN={203,144,74,32}, BLUE={115,55,17,5};
    private static final float[] ALPHA={1,.84f,.43f,0};

    static float travel(float dz){
        // Fixed mounting collar, then a straight hinge sweep on both plates.
        return Math.clamp((dz+.508f)/.48f,0f,1f);
    }

    static float opening(float heat,float flame){
        return .81f+.05f*EngineLights.ease(heat)+.14f*EngineLights.ease(flame);
    }

    static void glow(float heat,float flame,float rear,float time,Afterburner.Vertex out){
        float power=Math.min(1,.50f*heat+.68f*flame)*EngineLights.ease(rear*1.6f);
        if(power<=.01f)return;
        // A broad recessed band, fading at the sidewalls and at both moving lips.
        float aperture=opening(heat,flame);
        float flicker=1-.035f*flame*(1+(float)Math.sin(time*1.53f));
        for(int i=-3;i<3;i++){
            for(int j=-3;j<3;j++){
                for(int k=0;k<4;k++){
                    int u=i+(k==1||k==2?1:0),v=j+(k>=2?1:0);
                    int a=Math.abs(u),b=Math.abs(v);
                    float intensity=power*ALPHA[b]*(a==3?0:a==2?.59f:a==1?.91f:1)*flicker;
                    out.emit(Math.signum(u)*WIDTH[a],Math.signum(v)*LEVEL[b]*aperture,-.625f,
                        255,Math.round(GREEN[b]*(.49f+.51f*flame)),Math.round(BLUE[b]*flame),
                        Math.round(250*intensity));
                }
            }
        }
    }

    static Afterburner.Vertex plume(Afterburner.Vertex out){
        // Begin inside the lining so the flame meets the glow at glancing angles.
        return (x,y,z,r,g,b,a)->{
            float flat=flatten(z);
            out.emit(x*(1+.37f*flat),y*(1-.47f*flat),z-.36f*flat,r,g,b,a);
        };
    }

    // Blend the initially wide, shallow plume into the normal wake.
    static float flatten(float z){
        return 1-EngineLights.ease(z*.72f);
    }
}
