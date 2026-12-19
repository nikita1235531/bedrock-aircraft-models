package flightblocks;

import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.world.phys.Vec3;

public class AerobaticsCheck {
    public static void main(String[] args) {
        for(Aerobatics type:Aerobatics.values()){
            ManualFlight jet=new ManualFlight();
            jet.step(0,0,0,0,0,0,0,3,.06,type);
            Vec3 start=new Vec3(0,0,3);
            Vec3 coast=jet.advance(start,0,false,.06,.5,1,type);
            Vec3 brake=jet.advance(start,0,true,.06,.5,1,type);
            assert brake.z<coast.z && coast.z>2.9 && coast.y==0;
            jet.step(0,-70,0,0,0,0,0,3,.06,type);
            Vec3 raised=jet.advance(start,0,false,.06,.5,1,type);
            assert raised.z>2.5 && raised.y<.5;
            Vec3 climb=Vec3.directionFromRotation(-70,0).scale(3);
            double peak=0,height=0;
            for(int t=0;t<100;t++){
                climb=jet.advance(climb,0,true,.06,.5,1,type);
                height+=climb.y;
                peak=Math.max(peak,height);
            }
            assert peak>20 && height<peak && climb.y<0;
            jet.step(0,70,0,0,0,0,0,3,.06,type);
            Vec3 dive=jet.advance(Vec3.directionFromRotation(70,0).scale(3),1.1f,false,.06,.5,1,type);
            assert dive.length()>3;
            for(int sign:new int[]{-1,1}){
                ManualFlight a=new ManualFlight();
                Vec3 velocity=new Vec3(0,0,3);
                double travel=0;
                for(int i=0;i<200;i++){
                    float before=a.roll;
                    a.step(a.yaw,a.pitch,a.roll,0,0,sign,0,3,.06,type);
                    travel+=Math.IEEEremainder(a.roll-before,360);
                    velocity=a.advance(velocity,1,false,.06,.5,1,type);
                }
                assert travel*sign>720 && velocity.z>3;
                a.reset();
                a.yaw=a.pitch=a.roll=0;
                boolean inverted=false,returned=false;
                for(int i=0;i<220;i++){
                    Vec3 prev=Vec3.directionFromRotation(a.pitch,a.yaw);
                    a.step(a.yaw,a.pitch,a.roll,0,sign*5,0,0,3,.06,type);
                    Vec3 next=Vec3.directionFromRotation(a.pitch,a.yaw);
                    assert next.dot(prev)>.99 : type+" "+i;
                    if(next.z<-.98 && Math.abs(a.roll)>170)inverted=true;
                    if(inverted && next.z>.98)returned=true;
                    velocity=a.advance(velocity,1,false,.06,.5,1,type);
                    assert Double.isFinite(velocity.length());
                }
                assert returned : type;
            }
        }
        for(int fps:new int[]{30,60,144}){
            ChaseView.Lag lag=new ChaseView.Lag();
            lag.sample(0,new net.minecraft.world.phys.Vec2(179,0));
            for(int i=1;i<=fps;i++){
                var view=lag.sample(i/(double)fps,new net.minecraft.world.phys.Vec2(-179,-60));
                assert view.x>=179 && view.x<=181;
                if(i==fps)assert Math.abs(view.y+59.1)<.1;
            }
        }
        var packet=new ClientboundSetEntityMotionPacket(12,new Vec3(13.5,.4,-6));
        assert AircraftMotion.saturated(packet.getXa(),packet.getYa(),packet.getZa());
        assert packet.getXa()==3.9 && packet.getZa()==-3.9;
        assert !AircraftMotion.saturated(.5,0,-3.89);
        assert new Scope.Dot(1,0,0,0,50).selectable();
        assert !new Scope.Dot(1,0,0,0).selectable();
        assert !new Scope.Dot(1,-1,0,0,50).selectable();
        assert AirTargets.requiresLock("r77") && !AirTargets.requiresLock("Storm");
        assert SpeedProfile.MAX_KMH==450;
        System.out.println("Manual loops, rolls, velocity packets, locks and speed limits OK");
    }
}
