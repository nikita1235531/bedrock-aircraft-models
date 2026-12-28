package flightblocks;

import org.joml.Vector3d;

/** Flies every aircraft without a world and compares the result with the way a real one behaves. */
final class FlightModelCheck {
    private static double kmh(Dynamics d){return d.velocity.length()*72;}
    private static Dynamics level(int type,double kmh){
        var d=new Dynamics(type);
        d.fuel=.5;
        d.velocity.z=kmh/72;
        d.engine.restore(1);
        for(int t=0;t<60;t++){d.step(0,0,.7,false,0,false);d.velocity.mul(kmh/72/d.velocity.length());}
        return d;
    }
    /** Holds a bank and a pull like a pilot does. Returns the turn rate in degrees per second and keeps the height. */
    private static double[] turn(int type,double kmh,double throttle,int ticks,double stick){
        var d=level(type,kmh);
        double height=0,lost=kmh(d),peak=0,angle=0;
        for(int t=0;t<ticks;t++){
            double bank=Math.toDegrees(Math.acos(Math.clamp(1/Math.max(1.05,d.load),-1.,1.)))+Math.clamp(d.velocity.y*60+height*.4,-12.,12.);
            double want=Math.min(bank,86);
            Vector3d before=new Vector3d(d.velocity);
            d.step(Math.clamp((want-d.roll)*.04-d.rates.z*2.5,-1.,1.),stick,throttle,false,0,false);
            height+=d.velocity.y;
            peak=Math.max(peak,d.load);
            if(t>=ticks-20)angle+=Math.toDegrees(before.angle(d.velocity));
        }
        return new double[]{angle,kmh(d),peak,height,d.load};
    }
    static void run(){
        // More bank needs more load, slow flight needs more angle, stores make everything heavier.
        for(int type=0;type<FlightBlocks.IDS.length;type++){
            var p=FlightProfile.of(type);
            var fast=level(type,p.topKmh()*.9);var slow=level(type,p.stallKmh()*1.25);
            assert slow.attack>fast.attack+6&&slow.attack<p.stallDegrees():type+" "+slow.attack+" "+fast.attack;
            var clean=level(type,p.topKmh()*.6);var heavy=level(type,p.topKmh()*.6);heavy.stores=9;
            for(int t=0;t<200;t++){clean.step(0,0,1.1,false,0,false);heavy.step(0,0,1.1,false,0,false);}
            assert kmh(clean)>kmh(heavy)+3:type;
            // Too slow to fly: the aircraft sinks, and speed brings the wing back.
            var stalled=new Dynamics(type);stalled.velocity.z=p.stall()*.7;
            double down=0;
            for(int t=0;t<240;t++){stalled.step(0,0,.9,false,0,false);down+=Math.min(0,stalled.velocity.y);}
            assert down<-3&&kmh(stalled)>p.stallKmh()&&stalled.attack<p.stallDegrees():type+" "+down+" "+kmh(stalled);
            // Hands off in a steep bank the nose falls through.
            var steep=level(type,p.topKmh()*.7);
            for(int t=0;t<60&&steep.roll<80;t++)steep.step(1,0,.9,false,0,false);
            double height=0;for(int t=0;t<80;t++){steep.step(0,0,.9,false,0,false);height+=steep.velocity.y;}
            assert height<-4:type+" "+height;
        }
        String[] n=FlightBlocks.IDS;
        for(int type=0;type<n.length;type++){
            if(type==1||type==3)continue;
            var p=FlightProfile.of(type);
            // Take-off on full burner, stick half back.
            var d=new Dynamics(type);d.fuel=1;
            double run=0,alt=0;int t=0;boolean ground=true;
            for(;t<400&&ground;t++){d.step(0,run>0&&kmh(d)>p.stallKmh()*.95?-.6:0,1.1,false,1,true);run+=d.velocity.z;if(d.velocity.y>0)ground=false;else d.velocity.y=0;}
            int off=t;double lift=kmh(d);
            for(int i=0;i<100;i++){d.step(0,i<15?-.25:0,1.1,false,i<40?1:0,false);alt+=d.velocity.y;assert alt>-.01:n[type]+" sank after take-off "+alt+" "+i;}
            double climbed=alt;
            // Top speed, dry and with burner.
            double[] top=new double[2];
            for(int k=0;k<2;k++){var s=level(type,p.topKmh()*.8);double y=0;for(int i=0;i<2400;i++){s.step(0,0,k==0?1:1.1,false,0,false);y+=s.velocity.y;}top[k]=kmh(s);assert Math.abs(y)<60:n[type]+" drifts "+y;}
            // Time for a full roll.
            var r=level(type,p.topKmh()*.7);double rolled=0;int rt=0;for(;rolled<360&&rt<200;rt++){double was=r.roll;r.step(1,0,1,false,0,false);rolled+=Math.abs(Math.IEEEremainder(r.roll-was,360));}
            double[] hard=turn(type,p.topKmh()*.78,1.1,60,-1),hold=turn(type,p.topKmh()*.75,1.1,400,-.72);
            // Idle, level: the speed bleeds, then the nose goes down and the wing never bites again until it is let go.
            var s=level(type,p.stallKmh()*1.6);double low=999,sink=0;for(int i=0;i<500;i++){s.step(0,-.35,0,false,0,false);low=Math.min(low,kmh(s));sink+=s.velocity.y;}
            // Loop.
            var o=level(type,p.topKmh()*.9);double hi=0,oy=0,slow=999;int lt=0;double pitched=0;for(;lt<800&&pitched<360;lt++){double was=o.rates.x;o.step(0,-.8,1.1,false,0,false);pitched-=Math.toDegrees(o.rates.x);oy+=o.velocity.y;hi=Math.max(hi,oy);slow=Math.min(slow,kmh(o));}
            // Landing roll with brakes.
            var b=new Dynamics(type);b.velocity.z=p.stallKmh()*1.15/72;double stop=0;int bt=0;for(;bt<600&&b.velocity.z>.02;bt++){b.step(0,0,0,true,1,true);stop+=b.velocity.z;}
            assert run>45&&run<140&&lift>p.stallKmh():n[type]+" take-off run "+run;
            assert Math.abs(top[1]-p.topKmh())<5&&top[0]<p.topKmh()*.93&&top[0]>p.topKmh()*.78:n[type]+" top speed "+top[0]+" "+top[1];
            // A hard turn spends speed. The load the profile promises can be held, and it cannot be beaten for long.
            assert hard[2]>p.maxLoad()*.68&&hard[2]<=p.maxLoad()+.05&&hard[1]<p.topKmh()*.76:n[type]+" hard turn "+hard[2]+" "+hard[1];
            assert hold[4]>3&&hold[4]<hard[2]&&Math.abs(hold[3])<25:n[type]+" held turn "+hold[4]+" "+hold[3];
            assert sink<-20:n[type]+" floats without thrust "+sink;
            assert pitched>=360&&hi>120&&slow<p.topKmh()*.75:n[type]+" loop "+pitched+" "+hi;
            assert stop>25&&stop<110:n[type]+" landing run "+stop;
            System.out.printf(java.util.Locale.ROOT,"%-8s take-off %3.0f km/h %3.0f m %.1f s, +5 s %3.0f m | top %3.0f/%3.0f | roll %.1f s | hard %4.1f g %4.0f deg/s to %3.0f km/h | hold %.1f g %3.0f deg/s %3.0f km/h h%+4.0f | idle low %3.0f sink %4.0f | loop %.1f s, %3.0f m, min %3.0f | stop %3.0f m %.1f s%n",
                n[type],lift,run,off/20.,climbed,top[0],top[1],rt/20.,hard[2],hard[0],hard[1],hold[4],hold[0],hold[1],hold[3],low,sink,lt/20.,hi,slow,stop,bt/20.);
        }
    }
}
