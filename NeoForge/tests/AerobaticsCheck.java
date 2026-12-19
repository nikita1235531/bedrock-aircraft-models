package flightblocks;

import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.world.phys.Vec3;

public class AerobaticsCheck {
    public static void main(String[] args) {
        for(Aerobatics type:Aerobatics.values()){
            for(int sign:new int[]{-1,1}){
                ManualFlight a=new ManualFlight();
                Vec3 velocity=new Vec3(0,0,3);
                double travel=0;
                for(int i=0;i<200;i++){
                    float before=a.roll;
                    a.step(a.yaw,a.pitch,a.roll,0,0,sign,0,3,.06,type);
                    travel+=Math.IEEEremainder(a.roll-before,360);
                    velocity=a.follow(velocity,1);
                }
                assert travel*sign>720 && Math.abs(velocity.z-3)<.001;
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
                    velocity=a.follow(velocity,1);
                    assert Math.abs(velocity.length()-3)<.001;
                }
                assert returned : type;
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
        assert java.util.Set.of(SpeedProfile.maximum(true,false,false,false),
                SpeedProfile.maximum(false,true,false,false),SpeedProfile.maximum(false,false,true,false),
                SpeedProfile.maximum(false,false,false,true),SpeedProfile.maximum(false,false,false,false)).size()==5;
        System.out.println("Manual loops, rolls, velocity packets, locks and speed limits OK");
    }
}
