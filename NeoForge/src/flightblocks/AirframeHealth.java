package flightblocks;

/** Extra airframe faults. The four bytes store damage, so old saves start intact. */
final class AirframeHealth {
    static final int LEFT=0, RIGHT=1, TAIL=2, BUS=3;

    static int section(double x,double z) {
        if(z < -5) return TAIL;
        if(Math.abs(x)>1.65) return x<0 ? LEFT : RIGHT;
        return z>2 ? BUS : -1;
    }

    static int health(int state,int part) {
        return 100-Math.min(100,(state >>> (8*part)) & 255);
    }

    static int hit(int state,int part,int points) {
        if(part<0 || part>3)return state;
        int offset=part*8;
        int loss=Math.clamp(100-health(state,part)+points,0,100);
        return (state & ~(255<<offset)) | (loss<<offset);
    }

    static int repair(int state,int points){
        for(int i=0;i<4;i++)state=hit(state,i,-points);
        return state;
    }

    static float authority(int state,float input){
        int weak=Math.min(health(state,LEFT),health(state,RIGHT));
        return input*(.5f+.005f*weak);
    }
}
