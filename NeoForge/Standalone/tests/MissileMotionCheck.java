package flightblocks;

final class MissileMotionCheck {
    /** A round out of a cell in the ground rises clear of its vehicle before the motor starts. */
    private static void catapult(){
        var up=new net.minecraft.world.phys.Vec3(0,1,.1).normalize();
        var zero=net.minecraft.world.phys.Vec3.ZERO;
        var round=new MissileFlight(MissileProfile.of(Weapon.M9338),zero,up,zero,400);
        double height=0;
        while(!round.released()){
            round.air(new net.minecraft.world.phys.Vec3(0,60,200),zero);
            assert round.pos.y>height+.25:"sinks at "+round.age+" "+height+" to "+round.pos+" ignition "+MissileProfile.of(Weapon.M9338).ignition();
            height=round.pos.y;
        }
        assert height>7&&height<16:height;
    }
    static void run(){
        catapult();
        assert Missile.class.getSuperclass()==net.minecraft.world.entity.Entity.class;
        int routes=0;
        for(var w:Weapon.values()){
            assert w.itemId().getNamespace().equals("flightblocks")&&w.itemId().getPath().equals(w.id);
            assert Weapon.fromEcho(w.echo())==w;
            if(w==Weapon.KAB500)continue;
            int ignition=MissileVisual.ignition(w);
            assert MissileVisual.release(w,0)==0&&MissileVisual.release(w,12)==0;
            if(!w.ground())assert w.station()?MissileVisual.release(w,3)==0:MissileVisual.release(w,3)<0;
            if(w.foldingCruise()){
                assert MissileVisual.swing(w,0)==0;
                for(int age=1;age<=ignition;age++)
                    assert MissileVisual.swing(w,age)>=MissileVisual.swing(w,age-1);
                assert Math.abs(MissileVisual.swing(w,ignition)-Math.toRadians(56))<.001;
            }
            if(w.cruise()){
                assert MissileProfile.of(w).mode()!=MissileProfile.Mode.AIR;
                routes++;
            }else{
                var role=w.role();
                assert role.range==w.airRange();
                assert role.independent(1050)==(w.mode==Weapon.Mode.SARH&&w!=Weapon.R27&&w!=Weapon.R27ER&&!w.station());
                if(role.handoff>0)assert !role.independent(role.handoff-1)&&role.independent(role.handoff);
            }
        }
        assert routes==8;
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
        assert all.size()==Weapon.values().length-5&&!all.contains(Weapon.KAB500)&&!all.contains(Weapon.RAVEN);
        System.out.println("Native item IDs, "+routes+" ground routes, air contacts and range limits OK");
    }
}
