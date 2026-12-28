package flightblocks;

import net.minecraft.world.phys.Vec3;

final class FleetArcCheck {
    static void run(){
        // Older smoke broadens continuously and disappears even after despawn.
        assert RoundTrail.fade(0)==1&&RoundTrail.fade(500)>0&&RoundTrail.fade(599)>0&&RoundTrail.fade(600)==0;
        for(int i=1;i<=600;i++){
            assert RoundTrail.fade(i)<=RoundTrail.fade(i-1);
            assert RoundTrail.radius(i,32)>RoundTrail.radius(i-1,32);
        }
        assert RoundTrail.radius(30,1)>RoundTrail.radius(30,32);
        assert RoundTrail.ember(0,15,0)==0&&RoundTrail.ember(0,12,0)==0;
        assert RoundTrail.ember(0,4,0)==1&&RoundTrail.ember(0,0,0)==1;
        assert RoundTrail.ember(0,8,0)==.5;
        assert RoundTrail.ember(0,15,Tracer.nightFactor(.5f))==1;
        assert RoundTrail.ember(0,15,.5)==.5;
        for(int i=1;i<=5;i++)assert RoundTrail.ember(i,4,1)<RoundTrail.ember(i-1,4,1);
        assert RoundTrail.ember(5,0,1)==0&&RoundTrail.ember(600,0,1)==0;
        assert FleetAudio.RANGE==300;
        double last=2;
        for(int i=0;i<=300;i++){
            double gain=FleetAudio.trim(i)*(1-i/300d);
            assert gain<last&&gain>=0;
            if(i==160)assert gain>.2&&gain<.3;
            if(i==280)assert gain>.01&&gain<.03;
            if(i==299)assert gain>0&&gain<.002;
            last=gain;
        }
        assert FleetAudio.trim(300)==0&&FleetAudio.trim(301)==0;
        Vec3 start=new Vec3(7,172,-11);
        for(Vec3 offset:new Vec3[]{new Vec3(64,-2,0),new Vec3(0,-130,0),new Vec3(0,100,0),new Vec3(0,0,128)}){
            Vec3 p=start;
            Vec3 goal=start.add(offset);
            for(int i=1;i<=FleetArc.TICKS;i++){
                Vec3 next=FleetArc.point(start,goal,(double)i/FleetArc.TICKS);
                if(next.distanceTo(p)>3.9||next.y>start.y+200)throw new AssertionError(next);
                if(i==FleetArc.TICKS/2&&(next.y!=start.y+200||Math.abs(next.x-start.x-offset.x/2)>1e-6))
                    throw new AssertionError(next);
                if(i<=FleetArc.TICKS/2?next.y<p.y:next.y>p.y)throw new AssertionError(next);
                p=next;
            }
            if(p.distanceToSqr(goal)>1e-8)throw new AssertionError(p);
        }
    }
}
