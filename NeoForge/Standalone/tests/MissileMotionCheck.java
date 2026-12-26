package flightblocks;

import net.minecraft.world.phys.Vec3;

final class MissileMotionCheck {
    static void run(){
        var start=new Vec3(20,215,-30);
        int routes=0;
        for(var w:Weapon.values()){
            assert w.itemId().getNamespace().equals("flightblocks")&&w.itemId().getPath().equals(w.id);
            assert Weapon.fromEcho(w.echo())==w;
            if(w==Weapon.KAB500)continue;
            int ignition=MissileVisual.ignition(w);
            int burn=MissileVisual.burn(w);
            assert MissileVisual.power(w,ignition)==0;
            assert MissileVisual.power(w,ignition+3)==1;
            assert MissileVisual.power(w,ignition+burn)==0;
            assert MissileVisual.smoke(burn+4,burn)>0&&MissileVisual.smoke(burn+24,burn)==0;
            assert MissileVisual.release(w,0)==0&&MissileVisual.release(w,12)==0;
            if(!w.ground())assert MissileVisual.release(w,AirRole.RELEASE)<0;
            if(w.foldingCruise()){
                assert MissileVisual.swing(w,0)==0;
                for(int age=1;age<=ignition;age++)
                    assert MissileVisual.swing(w,age)>=MissileVisual.swing(w,age-1);
                assert Math.abs(MissileVisual.swing(w,ignition)-Math.toRadians(56))<.001;
            }
            if(w.cruise()){
                Vec3 drift=MissileMotion.drift(new Vec3(0,0,-1),new Vec3(0,0,-3));
                int last=MissileMotion.drop(w);
                Vec3 release=MissileMotion.release(w,start,drift,last);
                assert MissileMotion.release(w,start,drift,0).equals(start);
                if(w!=Weapon.KH59M){
                    assert last==120;
                    assert release.distanceTo(start.add(0,-60,-372))<1e-5;
                    assert MissileMotion.release(w,start,drift,60).distanceTo(start.add(0,-30,-186))<1e-5;
                }
                Vec3 origin=start.add(drift.scale(last));
                var pin=start.add(20,-110,-800);
                assert MissileMotion.map(w,origin,pin,last).distanceTo(release)<1e-5;
                assert MissileMotion.map(w,origin,pin,MissileMotion.duration(w,origin,pin)).distanceTo(pin)<1e-5;
                for(var offset:new Vec3[]{new Vec3(0,-95,0),new Vec3(-20,75,56),
                        new Vec3(0,-220,FlightScale.MARK),new Vec3(-3000,-93,-4000)}){
                    Vec3 end=start.add(offset);
                    int n=MissileMotion.duration(w,start,end);
                    assert n<=MissileMotion.MAP_TICKS;
                    Vec3 p=start;
                    for(int i=1;i<=n;i++){
                        Vec3 next=MissileMotion.map(w,start,end,i);
                        if(i<=MissileMotion.drop(w))assert next.x==start.x&&next.z==start.z;
                        assert next.distanceTo(p)<12;
                        p=next;
                    }
                    assert end.distanceTo(p)<1e-6;
                    assert end.distanceTo(MissileMotion.map(w,start,end,n+1))<1e-6;
                    routes++;
                }
            }else{
                var role=w.role();
                assert role.range==w.airRange();
                assert role.independent(1050)==(w.mode==Weapon.Mode.SARH&&w!=Weapon.R27&&w!=Weapon.R27ER);
                if(role.handoff>0)assert !role.independent(role.handoff-1)&&role.independent(role.handoff);
                double reach=0;
                for(int tick=1;tick<=MissileMotion.AIR_TICKS;tick++)reach+=role.pace(tick);
                assert reach>=role.range;
                Vec3 p=start,look=new Vec3(0,0,1),goal=p.add(500,80,900);
                for(int age=1;age<=200&&p.distanceTo(goal)>.01;age++){
                    Vec3 next=MissileMotion.chase(w.role(),p,look,goal,age,w.airRange());
                    assert next.distanceTo(p)<=role.speed+.00001;
                    if(age<=AirRole.RELEASE)assert next.x==start.x&&next.y==start.y;
                    look=next.subtract(p).normalize();
                    p=next;
                }
                assert p.distanceTo(goal)<.01;
                assert MissileMotion.chase(w.role(),start,look,goal,50,.5).distanceTo(start)<.501;
            }
        }
        assert routes==32;
        var all=java.util.EnumSet.noneOf(Weapon.class);
        for(int v=0;v<10;v++)for(int i=0;i<Weapon.layout(v).length;i++){
            var alt=Weapon.alternate(v,i);
            var slots=Weapon.layout(v).clone();
            Weapon.restoreFit(slots,v,1<<i);
            assert slots[i]==alt;
            Weapon.restoreFit(slots,v,0);
            assert java.util.Arrays.equals(slots,Weapon.layout(v));
            all.add(alt);all.add(Weapon.layout(v)[i]);
            assert FlightScale.label(alt.mapCode()).equals(alt.id);
        }
        assert all.size()==Weapon.values().length-2&&!all.contains(Weapon.KAB500)&&!all.contains(Weapon.RAVEN);
        System.out.println("Native item IDs, "+routes+" map routes, air contacts and range limits OK");
    }
}
