package flightblocks;

/** Run with -ea. Exercise command reversals at 20, 60 and 120 fps. */
public final class AileronCheck {
    public static void main(String[] args){
        for(int frames:new int[]{1,3,6}){
            FlightMotion motion=new FlightMotion();
            for(int i=0;i<=52*frames;i++){
                double t=(double)i/frames;
                // Yaw and pitch continue even when the roll command is released.
                motion.animate(t,false,false,2,t>24?3:0,t>12?1:0);
                float last=motion.aileron;
                motion.updateAilerons(t,t<=12,t>12 && t<=30,0);
                assert Math.abs(motion.aileron-last)<=.201/frames;
                if(t==12)assert motion.aileron<-.98;
                if(t==30)assert motion.aileron>.98;
                if(t>30)assert motion.aileron>=0 && motion.aileron<=last;
            }
            assert motion.aileron==0;
            motion.updateAilerons(53,false,false,-2);
            assert motion.aileron<0;
            motion.updateAilerons(60,false,false,0);
            assert motion.aileron==0;
        }
    }
}
