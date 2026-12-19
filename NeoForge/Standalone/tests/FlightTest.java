package flightblocks;

public final class FlightTest {
    public static void main(String[] args) {
        for(int type=0;type<7;type++){
            Dynamics d=new Dynamics(type);
            boolean ground=true;
            double alt=0,cruise=0;
            for(int t=0;t<500;t++){
                d.step(0,t<28?-.35:0,1.1,false,ground?1:0,ground);
                alt=Math.max(0,alt+d.velocity.y);
                ground=alt==0;
                if(t==180)cruise=alt;
                if(t>=30)assert !ground : "failed takeoff "+type;
                check(d);
            }
            System.out.printf(java.util.Locale.ROOT,"%d alt %.2f drift %.2f speed %.1f ",type,alt,alt-cruise,d.velocity.length()*72);
            assert Math.abs(alt-cruise)<1 && d.velocity.length()*72>449;
            double maxBank=0;
            for(int i=0;i<100;i++){
                d.step(1,-.12,1.1,false,0,false);
                maxBank=Math.max(maxBank,Math.abs(d.roll));
                check(d);
            }
            System.out.println("roll "+Math.round(maxBank));
            assert maxBank>165;
            for(int i=0;i<2000;i++){
                d.step(Math.sin(i*.08),Math.cos(i*.05),i%300<180?1.1:.25,i%300>240,0,false);
                check(d);
            }
            d=new Dynamics(type);
            d.velocity.z=4;
            for(int i=0;i<60;i++)d.step(0,0,0,true,1,true);
            assert Math.abs(d.velocity.z)<.01;
        }
    }
    static void check(Dynamics d){
        assert d.pose.isFinite() && d.rates.isFinite() && d.velocity.isFinite();
        assert d.velocity.length()<=6.2500001;
        assert Math.abs(d.pose.lengthSquared()-1)<1e-6;
    }
}