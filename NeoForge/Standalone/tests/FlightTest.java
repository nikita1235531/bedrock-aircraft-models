package flightblocks;

import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

public final class FlightTest {
    static void envelopeAndPayload(){
        for(Weapon w:Weapon.values())assert w.weight()>0;
        for(int variant=0;variant<FlightBlocks.IDS.length;variant++){
            var d=new Dynamics(variant);
            Weapon[] weapons=Weapon.layout(variant);
            int[] racks=new int[weapons.length];
            java.util.Arrays.fill(racks,3);
            d.payload(weapons,racks);
            assert Math.abs(d.storeMoment)<1e-6;
            double total=d.stores;
            racks[0]=1;
            d.payload(weapons,racks);
            assert Math.abs(total-d.stores-weapons[0].weight())<1e-6;
            double moment=d.storeMoment;
            racks[0]=2;
            d.payload(weapons,racks);
            assert moment<0&&Math.abs(moment+d.storeMoment)<1e-6;
            java.util.Arrays.fill(racks,0);
            d.payload(weapons,racks);
            assert d.stores==0&&d.storeMoment==0;
            d.velocity.set(.55,-1.35,1.1);
            double peak=0;
            for(int t=0;t<220;t++){
                d.step(t<45?.75:0,t<65?-1:0,t<65?0:1,false,0,false);
                peak=Math.max(peak,Math.abs(d.envelope.spin));
                check(d);
            }
            // A computer in the loop catches a departure early. Any aircraft recovers once the stick goes forward.
            assert (peak<.7||!d.profile.limiter())&&d.envelope.spin==0:variant+" "+peak;
            var near=new Dynamics(variant);
            var far=new Dynamics(variant);
            near.clearance=.25;
            near.velocity.z=far.velocity.z=3;
            near.velocity.z=far.velocity.z=near.profile.stall()*1.3;
            for(int t=0;t<40;t++){
                near.step(0,0,.8,false,0,false);
                far.step(0,0,.8,false,0,false);
            }
            // Close to the ground the same lift costs less drag.
            assert near.velocity.length()>far.velocity.length();
            far.velocity.set(0,0,far.profile.limit());
            far.step(0,0,1.1,false,0,false);
            for(int t=0;t<80;t++){
                far.step(0,0,1.1,false,0,false);
                assert Math.abs(far.roll)<.00001:variant+" roll "+far.roll+" yaw "+far.yaw+" pitch "+far.pitch;
            }
            far.step(0,0,0,false,1,true);
            assert far.envelope.cushion==0;
        }
    }
    static void powerAndAerodynamics(){
        var profiles=new java.util.HashSet<FlightProfile>();
        for(int variant=0;variant<FlightBlocks.IDS.length;variant++){
            var d=new Dynamics(variant);
            profiles.add(d.profile);
            var engine=d.engine;
            engine.tick(1.1);
            assert engine.output()>0&&engine.output()<.3;
            for(int t=0;t<90;t++)engine.tick(1);
            assert engine.output()==1;
            double dry=engine.thrust(),burn=engine.consumption();
            for(int t=0;t<10;t++)engine.tick(1.1);
            assert engine.thrust()>dry&&engine.consumption()>2*burn;
            var saved=new Turbofan(d.profile);
            saved.restore(engine.output());
            assert Math.abs(saved.thrust()-engine.thrust())<1e-6;
            engine.tick(0);
            assert engine.output()>0&&engine.output()<1;
            for(int t=0;t<120;t++)engine.tick(0);
            assert engine.consumption()==0&&engine.thrust()==0;

            d.velocity.z=5;
            double height=0;
            for(int t=0;t<500;t++){
                d.step(0,0,0,false,0,false);
                height+=d.velocity.y;
            }
            assert height<-5&&height>-400&&d.velocity.length()>.8*d.profile.stall() : "glide "+variant+" "+height+" "+d.velocity;
            var sea=new Dynamics(variant);
            var high=new Dynamics(variant);
            high.altitude(2500);
            for(int t=0;t<20;t++){
                sea.step(0,0,1,false,1,true);
                high.step(0,0,1,false,1,true);
            }
            assert high.velocity.z<sea.velocity.z;
            var straight=new Dynamics(variant);
            var pull=new Dynamics(variant);
            straight.velocity.z=pull.velocity.z=5;
            for(int t=0;t<24;t++){
                straight.step(0,0,.7,false,0,false);
                pull.step(0,-.7,.7,false,0,false);
            }
            assert pull.velocity.length()<straight.velocity.length();
            assert pull.pitch<-10;
            assert d.profile.sweep(2)==0;
            assert d.profile.sweep(d.profile.limit())==((variant==2||variant==3)?1:0);
            double edge=Math.toRadians(d.profile.stallDegrees());
            assert Dynamics.lift(1)>Dynamics.lift(1.6)&&Dynamics.lift(1)>Dynamics.lift(.8)&&edge>.2;
        }
        assert profiles.size()==8;
        assert profiles.stream().map(FlightProfile::topKmh).distinct().count()==8;
        assert profiles.stream().mapToInt(FlightProfile::topKmh).max().orElseThrow()==500;
        assert profiles.stream().allMatch(p->p.topKmh()>=400);
        assert FlightProfile.of(0)==FlightProfile.of(1);
        assert FlightProfile.of(2)==FlightProfile.of(3);
    }
    public static void main(String[] args) {
        packetGap();
        powerAndAerodynamics();
        envelopeAndPayload();
        FlightModelCheck.run();
        var empty=new Dynamics(6);
        var heavy=new Dynamics(6);
        heavy.fuel=1;
        heavy.stores=10;
        for(int i=0;i<20;i++){
            empty.step(0,0,1,false,1,true);
            heavy.step(0,0,1,false,1,true);
        }
        assert heavy.velocity.z>0&&heavy.velocity.z<empty.velocity.z;
        var surfaces=new FlightPlayback();
        for(int key:new int[]{-1,1,0}){
            for(int i=0;i<24;i++){
                float prior=surfaces.aileronAngle(1,1);
                surfaces.update(new Quaternionf().rotateZ(i*.1f),new Vector3f(1,1,0),350);
                surfaces.aileronStep(key);
                assert Math.abs(surfaces.aileronAngle(1,0)-prior)<1e-6;
                assert Math.abs(surfaces.aileronAngle(1,1)-prior)<.06001f;
                assert surfaces.aileronAngle(1,.5f)==-surfaces.aileronAngle(-1,.5f);
            }
            assert Math.abs(surfaces.aileronAngle(1,1)-key*.30f)<.001f;
        }
        var cleanJet=new Dynamics(7);
        var loadedJet=new Dynamics(7);
        loadedJet.stores=8;
        for(int t=0;t<45;t++){
            cleanJet.step(0,0,1,false,0,true);
            loadedJet.step(0,0,1,false,0,true);
        }
        assert loadedJet.velocity.length()<cleanJet.velocity.length();
        for(int type=0;type<FlightBlocks.IDS.length;type++){
            reversal(type);
            double sum=0;
            for(int side=0;side<2;side++){
                var engines=new EngineDamage();
                engines.hit(side,80,false);
                assert engines.imbalance(0)==0&&engines.powerLimit()==.55f;
                var fault=new Dynamics(type);
                fault.velocity.z=4;
                for(int i=0;i<80;i++){
                    fault.damage(engines.imbalance(.55f),1);
                    fault.step(0,0,.55,false,0,false);
                    check(fault);
                }
                assert (side==0?-1:1)*fault.yaw>1:fault.yaw;
                sum+=fault.yaw;
                engines.hit(1-side,80,false);
                assert engines.imbalance(.55f)==0;
            }
            assert Math.abs(sum)<.001;

            // The stick sets a roll rate. Let go, and the bank stays.
            for(int side:new int[]{-1,1}){
                var turn=new Dynamics(type);
                turn.velocity.z=turn.profile.limit()*.8;
                for(int tick=0;tick<30;tick++)turn.step(tick<7?side*.8:0,0,.9,false,0,false);
                double held=turn.roll;
                assert side*held>12&&side*held<75:type+" "+held;
                for(int tick=0;tick<100;tick++){
                    turn.step(0,0,.9,false,0,false);
                    check(turn);
                }
                assert Math.abs(turn.roll-held)<6&&side*turn.yaw>3:type+" bank "+held+" to "+turn.roll+" yaw "+turn.yaw;
            }
            Dynamics d=new Dynamics(type);
            d.velocity.z=d.profile.limit()*.8;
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
            for(int i=0;i<240;i++)d.step(0,0,0,true,1,true);
            assert Math.abs(d.velocity.z)<.01;
        }
    }
    static void reversal(int type){
        var flight=new Dynamics(type);
        var display=new FlightPlayback();
        flight.velocity.z=flight.profile.limit();
        double maxStep=0;
        float last=0;
        for(int tick=0;tick<160;tick++){
            float input=tick<5?0:tick<10?1:tick<15?-1:0;
            float prior=flight.aileron();
            double rate=flight.rates.z;
            flight.step(input,0,1.1,false,0,false);
            assert Math.abs(flight.aileron()-prior)<.15501;
            assert Math.abs(flight.rates.z-rate)<.02201;
            display.update(new Quaternionf(flight.pose),new Vector3f(flight.aileron(),flight.elevator(),0),450);
            assert Math.abs(display.bank(0)-last)<1e-6;
            for(int frame=1;frame<=6;frame++){
                float value=display.bank(frame/6f);
                maxStep=Math.max(maxStep,Math.abs(value-last));
                assert Math.abs(value)<=1;
                last=value;
            }
        }
        assert maxStep<.026 && maxStep>.005;
        assert Math.abs(flight.roll)<45&&Math.abs(flight.rates.z)<.001 : "bank does not settle "+flight.roll;
        assert Math.abs(last)<.01;
    }
    static void packetGap(){
        var display=new FlightPlayback();
        double step=500./72;
        var motion=new Vector3f(0,0,(float)step);
        var p=new Vector3d();
        for(int tick=0;tick<45;tick++){
            if(tick!=22 && tick!=23)display.receive(0,0,(tick+1)*step);
            double previous=p.z;
            p=display.position(p.x,p.y,p.z,motion);
            display.update(new Quaternionf().rotateY((float)Math.toRadians(179+tick*.2)),new Vector3f(),500);
            if(tick>16)assert Math.abs(p.z-previous-step)<.03;
            assert display.rotation(0).difference(display.rotation(1)).angle()<.005;
        }
        // Two position updates arrive together, then one tick has no packet.
        for(int tick=45;tick<55;tick++){
            double previous=p.z;
            if(tick!=46)display.receive(0,0,(tick+(tick==45?2:1))*step);
            p=display.position(p.x,p.y,p.z,motion);
            assert Math.abs(p.z-previous-step)<.14;
        }
        // A slow frame delivers five movement updates before the next five client ticks.
        for(int tick=55;tick<60;tick++)display.receive(0,0,(tick+1)*step);
        for(int tick=55;tick<60;tick++){
            double previous=p.z;
            p=display.position(p.x,p.y,p.z,motion);
            assert Math.abs(p.z-previous-step)<.14;
        }
        // The network may skip intermediate servo samples during a reversal.
        for(int tick=0;tick<36;tick++){
            float value=tick<12?1:tick<24?-1:0;
            display.update(new Quaternionf(),new Vector3f(value,-value,0),500);
            assert Math.abs(display.bank(1)-display.bank(0))<=.14501;
            assert Math.abs(display.elevator(1)-display.elevator(0))<=.14501;
            assert Math.abs(display.bank(.5f)-(display.bank(0)+display.bank(1))*.5f)<1e-6;
        }
        // A small correction after a long pause must not snap a parked plane.
        var parked=new FlightPlayback();
        var zero=new Vector3f();
        parked.update(new Quaternionf(),zero,0);
        for(int tick=0;tick<8;tick++)parked.position(0,0,0,zero);
        parked.receive(2,0,0);
        double correction=parked.position(0,0,0,zero).x;
        assert correction>0 && correction<=.32;
        display.receive(50,5,0);
        assert display.position(p.x,p.y,p.z,motion).distance(50,5,0)<.001;
    }
    static void check(Dynamics d){
        assert d.pose.isFinite() && d.rates.isFinite() && d.velocity.isFinite();
        assert d.velocity.length()<=d.profile.limit()*1.06+1e-7;
        assert Math.abs(d.pose.lengthSquared()-1)<1e-6;
    }
}