package flightblocks;

/** Run with -ea. The same manoeuvre at 20, 60 and 120 frames per second. */
public final class AileronCheck {
    public static void main(String[] args){
        for(int frames:new int[]{1,3,6}){
            FlightMotion motion=new FlightMotion();
            for(int i=0;i<=60*frames;i++){
                double t=(double)i/frames;
                float roll=(float)(t<12?3*t:t<36?36-3*(t-12):-36);
                motion.animate(t,false,false,2,t>36?3:0,t>12?1:0);
                float last=motion.aileron;
                motion.bank(t,roll);
                assert Math.abs(motion.aileron-last)<=.181/frames;
                if(t==12)assert motion.aileron>.95;
                if(t==36)assert motion.aileron<-.95;
            }
            assert motion.aileron==0;
            motion.bank(80,179);
            motion.bank(81,-179);
            assert motion.aileron>0;
        }
    }
}
