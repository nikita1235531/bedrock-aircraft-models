package flightblocks;

/** Runs the ground drive without a world: pull away, top speed, braking, turning circles and slopes. */
final class GroundDriveCheck {
    static void run(){
        for(String id:new String[]{"pantsir_s1","tor_m2","iskander_m","buk_m2e","kf51_panther","d30"}){
            var p=GroundDrive.of(id);
            var d=new GroundDrive(p);
            int half=0;
            for(int t=0;t<900;t++){
                d.step(1,0,false,1,0,9);
                if(half==0&&d.speed>p.top()/2)half=t;
            }
            assert Math.abs(d.speed-p.top())<.04*p.top():id+" "+d.speed;
            assert half>(id.equals("d30")?8:16):id+" pulls away like a car, "+half;
            int stop=0;
            while(d.speed>0&&stop<400){d.step(0,0,true,1,0,9);stop++;}
            assert stop>=4&&stop<60&&d.speed==0:id+" "+stop;
            // Full lock at a crawl, then at speed. A faster vehicle needs a wider circle.
            double slow=circle(id,.12),fast=circle(id,.9);
            assert fast>slow*1.6:id+" "+slow+" "+fast;
            if(p.tracked()){
                double turned=0;
                for(int t=0;t<60;t++)turned+=d.step(0,1,false,1,0,9);
                assert turned>1:id+" pivot "+turned;
            }else{
                double turned=0;
                for(int t=0;t<60;t++)turned+=Math.abs(d.step(0,1,false,1,0,9));
                assert turned<1e-6:id+" turned without rolling";
                assert slow>5&&slow<14:id+" circle "+slow;
            }
            var hill=new GroundDrive(p);
            for(int t=0;t<900;t++)hill.step(1,0,false,1,Math.toRadians(20),9);
            assert hill.speed<p.top()*.99&&hill.speed>0:id+" climbs at "+hill.speed;
            var sand=new GroundDrive(p);
            for(int t=0;t<900;t++)sand.step(1,0,false,.58,0,9);
            assert Math.abs(sand.speed-p.top()*.58)<.05:id;
            var back=new GroundDrive(p);
            for(int t=0;t<400;t++)back.step(-1,1,false,1,0,9);
            assert back.speed<0&&back.speed>=-p.reverse()-1e-6:id;
            System.out.printf(java.util.Locale.ROOT,"%s half speed %.1f s, stop %.1f s, circle %.0f to %.0f blocks%n",id,half/20.,stop/20.,2*slow,2*fast);
        }
        for(var id:new String[]{"buk_m2e","pantsir_s1","tor_m2","buk_radar"})assert AirDefense.spec(id)!=null;
        assert AirDefense.spec("d30")==null;
        // A round fired at the lead point passes within a block of a crossing jet.
        var from=net.minecraft.world.phys.Vec3.ZERO;
        var at=new net.minecraft.world.phys.Vec3(80,40,-20);
        var motion=new net.minecraft.world.phys.Vec3(-1,.2,5);
        var velocity=Autocannon.lead(from,at,motion).normalize().scale(GunBallistics.SPEED);
        var shell=from;
        double best=99;
        for(int t=1;t<12;t++){
            var next=shell.add(velocity);
            for(int i=0;i<=20;i++)best=Math.min(best,shell.lerp(next,i/20.).distanceTo(at.add(motion.scale(t-1+i/20.))));
            shell=next;velocity=GunBallistics.step(velocity);
        }
        assert best<1.2:best;
    }
    private static double circle(String id,double share){
        var p=GroundDrive.of(id);
        var d=new GroundDrive(p);
        double turned=0;
        for(int t=0;t<400;t++){
            double gas=d.speed<p.top()*share?1:0;
            turned=d.step(gas,1,false,1,0,9);
        }
        return Math.abs(d.speed/turned);
    }
}
