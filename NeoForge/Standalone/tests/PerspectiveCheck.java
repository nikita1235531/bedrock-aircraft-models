package flightblocks;

import static flightblocks.MissilePerspective.*;
import static flightblocks.MissilePerspective.Action.*;
import static net.minecraft.client.CameraType.*;
import java.util.List;

final class PerspectiveCheck {
    private static Avionics.Echo echo(int id,int kind,boolean own){
        return new Avionics.Echo(id,kind,0,0,0,0,!own,own);
    }

    private static void orbit(int variant){
        var camera=new Pursuit();
        float rear=variant==FlightBlocks.F16C?17:variant<2?23:26;
        if(Pursuit.enabled)rear-=3;
        float front=variant==FlightBlocks.F16C?13:variant<2?17:20;
        var start=camera.frame(variant,0);
        assert start.yaw()==0&&start.distance()==rear&&start.pitchScale()==1;
        var last=start;
        for(int tick=1;tick<=Pursuit.TURN_TICKS;tick++){
            camera.turn(true);
            assert camera.frame(variant,0).equals(last);
            for(int sub=1;sub<=8;sub++){
                var frame=camera.frame(variant,sub/8f);
                assert frame.yaw()>last.yaw()&&frame.yaw()-last.yaw()<2.5;
                assert frame.distance()>=front&&frame.distance()<=last.distance();
                assert frame.trim()<=last.trim()&&frame.pitchScale()<=last.pitchScale();
                last=frame;
            }
            if(tick==Pursuit.TURN_TICKS/2)assert last.yaw()==90&&Math.abs(last.pitchScale())<1e-5;
        }
        assert last.yaw()==180&&last.pitchScale()==-1&&last.distance()==front&&last.trim()==0;
        camera.turn(true);
        assert camera.frame(variant,.5f).equals(last);
        for(int tick=0;tick<Pursuit.TURN_TICKS;tick++)camera.turn(false);
        assert camera.frame(variant,1).equals(start);
        for(int tick=0;tick<5;tick++)camera.turn(true);
        var midway=camera.frame(variant,1);
        camera.turn(false);
        assert camera.frame(variant,0).equals(midway)&&camera.frame(variant,1).yaw()<midway.yaw();
        camera.reset();
        assert camera.frame(variant,.5f).equals(start);
    }

    static void run(){
        var center=new net.minecraft.world.phys.Vec3(-4,220,16);
        for(float angle:new float[]{-90,-20,0,45,90}){
            for(int i=0;i<30;i++){
                var frame=RoundCamera.frame(center,-179,angle,i);
                var forward=net.minecraft.world.phys.Vec3.directionFromRotation(frame.pitch(),frame.yaw()).normalize();
                assert Math.abs(frame.position().distanceTo(center)-10)<1e-4;
                assert frame.position().add(forward.scale(10)).distanceTo(center)<1e-5;
                assert frame.pitch()>=-54&&frame.pitch()<=68;
                if(i==0)assert frame.position().y>center.y;
            }
        }
        assert Pursuit.allowedView(THIRD_PERSON_FRONT.cycle(),true)==FIRST_PERSON;
        assert Pursuit.allowedView(THIRD_PERSON_BACK.cycle(),true)==THIRD_PERSON_FRONT;
        for(var type:net.minecraft.client.CameraType.values()){
            assert Pursuit.allowedView(type,false)==type;
            assert Pursuit.allowedView(type,true)==type;
        }
        boolean enabled=Pursuit.enabled;
        for(boolean chase:new boolean[]{false,true}){
            Pursuit.enabled=chase;
            for(int i=0;i<FlightBlocks.IDS.length;i++)orbit(i);
        }
        Pursuit.enabled=enabled;
        assert FIRST_PERSON.cycle()==THIRD_PERSON_BACK;
        assert THIRD_PERSON_BACK.cycle()==THIRD_PERSON_FRONT;
        assert THIRD_PERSON_FRONT.cycle()==FIRST_PERSON;
        for(var type:net.minecraft.client.CameraType.values()){
            assert action(type,false,false,-1)==VANILLA;
            assert action(type,true,false,42)==RETURN;
        }
        assert action(FIRST_PERSON,false,false,42)==VANILLA;
        assert action(THIRD_PERSON_BACK,false,false,42)==WATCH;
        assert action(THIRD_PERSON_BACK,true,true,-1)==ADVANCE;
        assert action(THIRD_PERSON_FRONT,false,false,42)==VANILLA;
        assert candidate(42,true,List.of())==42;
        assert candidate(-1,false,List.of())==-1;
        assert candidate(42,false,List.of(echo(42,-3,false),echo(22,0,true),echo(37,-6,true)))==-1;
        for(var store:Weapon.values()){
            int kind=store.echo();
            var contacts=List.of(echo(12,kind,true),echo(17,-2,true),echo(29,kind,false));
            assert candidate(12,false,contacts)==12;
            assert candidate(99,false,contacts)==17;
        }
        System.out.println("F5 exterior orbit, reversal, reset, missile cycle and manual return OK");
    }
}
