package flightblocks;

final class HazeWave {
    private HazeWave() {}
    static float envelope(float along, float across) {
        float edge=1-across*across;
        return 4*along*(1-along)*edge*edge;
    }
    static float wave(float along,float across,float time) {
        return (float)(.65*Math.sin(22*along+5*across-.64*time)
                     + .35*Math.sin(33*along-9*across-.93*time));
    }

    static float jetStrength(float power,float flame,float ignition) {
        float throttle=Math.clamp(power,0f,1f);
        return Math.clamp(.18f*ignition+.55f*throttle+.27f*flame,0f,1f);
    }

    static float fade(float u,float v) {
        float rise=Math.min(1,u*7);
        float edge=1-v*v;
        return smooth(rise)*(1-smooth(u))*edge*edge;
    }

    // Two drifting layers of continuous value noise avoid repeating bands.
    static float ripple(float u,float v,float time,int seed) {
        float x=u*(1.3f-.3f*u);
        return .56f*noise(10*x-.31f*time,2*v+.032f*time,seed)
             + .44f*noise(27*x-.63f*time,4*v-.083f*time,seed+131);
    }

    private static float smooth(float t) { return t*t*(3-2*t); }

    private static float noise(float x,float y,int seed) {
        int i=(int)Math.floor(x), j=(int)Math.floor(y);
        float a=smooth(x-i), b=smooth(y-j);
        float lo=(1-a)*sample(i,j,seed)+a*sample(i+1,j,seed);
        float hi=(1-a)*sample(i,j+1,seed)+a*sample(i+1,j+1,seed);
        return (1-b)*lo+b*hi;
    }

    private static float sample(int x,int y,int seed) {
        int h=x*0x1f123bb5 ^ y*0x5f356495 ^ seed*0x9e3779b9;
        h=(h^(h>>>16))*0x7feb352d;
        h=(h^(h>>>15))*0x846ca68b;
        return (h^(h>>>16))*0x1.0p-31f;
    }
}
