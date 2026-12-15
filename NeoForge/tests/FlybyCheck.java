package flightblocks;

public class FlybyCheck {
    public static void main(String[] args) {
        var mix=new FlybyMix();
        for(int i=0;i<60;i++){
            mix.update(8,.8,0,true);
            mix.update(10,6,6,false);
            mix.update(140,6,0,true);
        }
        assert mix.volume==0;
        mix=new FlybyMix();
        float peak=0, approach=0;
        int starts=0;
        for(int i=-60;i<=60;i++){
            double x=i*4, distance=Math.hypot(x,14);
            float old=mix.volume;
            mix.update(distance,4,-4*x/distance,true);
            if(old<.004 && mix.volume>=.004)starts++;
            assert Float.isFinite(mix.volume) && mix.volume>=0 && mix.volume<1.15;
            if(i==-6){assert mix.pitch>1.15;approach=mix.volume;}
            if(i==6){assert mix.pitch<.85 && mix.volume>approach;}
            peak=Math.max(peak,mix.volume);
            if(args.length>0)System.out.println(i+" "+mix.pitch+" "+mix.volume);
        }
        assert starts==1 && peak>.6 && mix.volume<.004;
        for(int i=0;i<30;i++)mix.update(0,6,0,true);
        assert mix.pitch>.99 && mix.pitch<1.01 && mix.volume>.8;
        for(int i=0;i<30;i++)mix.update(0,6,0,false);
        assert mix.volume<.004;
    }
}
