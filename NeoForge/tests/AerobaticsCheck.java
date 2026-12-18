package flightblocks;

import net.minecraft.world.phys.Vec3;

public class AerobaticsCheck {
    private record Run(Vec3 position,Vec3 velocity,double pitch,double peak,int duration){}
    private static Run fly(Aerobatics type,Maneuver.Kind kind,double speed,double power,double bank){
        var controls = switch(type) {
            case MIG -> new Maneuver.Controls(1.12, 1.20, 1.10, 1.02, 1.075532, .65);
            case FLANKER -> new Maneuver.Controls(1.06, 1.04, 1.02, 1.09, .908027, .75);
            case FENCER -> new Maneuver.Controls(.88, .81, .86, .97, .799737, .94);
            case FULLBACK -> new Maneuver.Controls(.96, .91, .92, 1.03, .855, .84);
        };
        var m=new Maneuver(type,kind,0,0,bank,controls);
        var v=new Vec3(0,0,speed);
        var pos=Vec3.ZERO;
        double peak=0;
        var last=FlightForces.nose(0,0);
        while(!m.done){
            v=m.advance(v,power,1,1,.06);
            pos=pos.add(v);
            if(kind==Maneuver.Kind.REVERSAL){
                assert Math.abs(m.gameRoll()) < 65 && Math.abs(m.gamePitch()) < 25;
                if(m.done){
                    assert Math.abs(m.gameRoll())<1 : type+" "+speed+" "+power+" "+m.gameRoll();
                    assert Math.abs(Math.abs(m.gameYaw())-132)<1 : type+" "+speed+" "+power+" "+m.gameYaw();
                }
            }
            assert Double.isFinite(v.length()) && m.ticks<=110;
            var nose=FlightForces.nose(m.gameYaw(),-m.gamePitch());
            assert nose.distanceTo(FlightForces.nose(m.yaw,m.elevation))<1e-8;
            assert nose.dot(last)>.95;
            last=nose;
            peak=Math.max(peak,m.elevation);
        }
        return new Run(pos,v,m.elevation,peak,m.ticks);
    }
    public static void main(String[] args) {
        float[] roll=new float[Aerobatics.values().length],pitch=new float[Aerobatics.values().length],drag=new float[Aerobatics.values().length];
        for(var type:Aerobatics.values()){
            var handling=new FlightHandling();
            for(int i=0;i<24;i++)handling.update(1,1,2,70,0,type);
            roll[type.ordinal()]=handling.x;
            pitch[type.ordinal()]=handling.y;
            drag[type.ordinal()]=1-handling.retention;
            for(var kind:Maneuver.Kind.values()){
                assert !kind.accepts(0,0,0);
                assert !kind.accepts(2,34,0);
                assert !kind.accepts(2,0,45);
                assert kind.accepts(2,0,0);
                Run normal=fly(type,kind,2.2,1,0);
                Run slow=fly(type,kind,1.1,1,0);
                Run boost=fly(type,kind,2.2,3,0);
                assert slow.position.y<normal.position.y;
                assert boost.velocity.distanceTo(normal.velocity)>.05;
                assert normal.velocity.length()<2.2;
                switch(kind){
                    case COBRA -> {assert normal.peak>90 && normal.peak<130 && Math.abs(normal.pitch)<1;}
                    case KULBIT -> {assert Math.abs(normal.pitch-360)<1;}
                    case REVERSAL -> {
                        assert Math.abs(normal.pitch)<1;
                        assert normal.position.x< -5 && normal.velocity.z<0;
                        Run right=fly(type,kind,2.2,1,12),left=fly(type,kind,2.2,1,-12);
                        assert right.position.x<0 && Math.abs(right.position.x+left.position.x)<1e-7;
                        assert Math.abs(right.position.y-left.position.y)<1e-7;
                        assert Math.abs(right.position.z-left.position.z)<1e-7;
                    }
                }
                for(double speed:new double[]{kind.minimum,2,4.2})
                    for(double power:new double[]{.05,.5,1,3})fly(type,kind,speed,power,-24);
            }
            // With engine and gravity off, no attitude may create kinetic energy.
            for(int angle=-180;angle<=180;angle+=3){
                var v=new Vec3(.8,-.4,2);
                var result=FlightForces.step(type,v,20,angle,35,0,1,0);
                assert result.length()<v.length();
            }
            var drop=FlightForces.step(type,Vec3.ZERO,0,0,0,0,1,.06);
            assert Math.abs(drop.y+.06)<.0001;
            var right=FlightForces.step(type,new Vec3(0,0,2),0,3,25,1,1,.06);
            assert right.x<0;
        }
        assert Math.abs(FlightForces.liftCurve(Math.PI/2))<1e-8;
        assert roll[0]>roll[1] && roll[1]>roll[2];
        assert pitch[1]>pitch[0] && pitch[0]>pitch[2];
        assert drag[2]>drag[1] && drag[1]>drag[0];
        int su34=Aerobatics.FULLBACK.ordinal();
        assert roll[2]<roll[su34] && roll[su34]<roll[1];
        assert pitch[2]<pitch[su34] && pitch[su34]<pitch[1];
        assert drag[2]>drag[su34] && drag[su34]>drag[1];
        assert AircraftBlast.power(Float.NaN)==0 && AircraftBlast.power(-1)==0;
        assert AircraftBlast.power(16)==8 && AircraftBlast.power(20)==8;
        System.out.println("Handling, kinetic energy, stall, gravity and three manoeuvres OK");
    }
}
