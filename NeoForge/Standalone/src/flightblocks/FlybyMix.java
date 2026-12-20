package flightblocks;

/** One continuous envelope per aircraft, including the receding roar. */
final class FlybyMix {
    float volume, pitch=1;
    private static double unit(double v){return Math.max(0,Math.min(1,v));}

    void update(double distance,double speed,double closing,boolean audible){
        double fast=unit((speed-.85)/2.45);
        double range=unit((128-distance)/44);
        double near=1/(1+Math.pow(distance/34,2));
        double approach=Math.tanh(closing/3.6);
        double gain=audible?fast*range*near*(.92-.22*approach):0;
        volume+=(float)((gain-volume)*(gain>volume?.48:.23));
        pitch+=(float)((1+.31*approach-pitch)*.52);
    }
}
