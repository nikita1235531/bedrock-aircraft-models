package flightblocks;

final class MissileMotionCheck {
    static void run(){
        // Flight belongs to this mod. AMW supplies the Buk and the drones only.
        assert Missile.class.getSuperclass()==net.minecraft.world.entity.Entity.class;
        int routes=0;
        for(var w:Weapon.values()){
            if(w==Weapon.KH59M)assert w.itemId().toString().equals("cruisemissiles:missile_kh59m");
            else assert w.itemId().getNamespace().equals("flightblocks")&&w.itemId().getPath().equals(w.id);
            assert Weapon.fromEcho(w.echo())==w;
            if(w==Weapon.KAB500)continue;
            int ignition=MissileVisual.ignition(w);
            assert MissileVisual.release(w,0)==0&&MissileVisual.release(w,12)==0;
            if(!w.ground())assert MissileVisual.release(w,3)<0;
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
                assert role.independent(1050)==(w.mode==Weapon.Mode.SARH&&w!=Weapon.R27&&w!=Weapon.R27ER);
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
        assert all.size()==Weapon.values().length-2&&!all.contains(Weapon.KAB500)&&!all.contains(Weapon.RAVEN);
        System.out.println("Native item IDs, "+routes+" ground routes, air contacts and range limits OK");
    }
}
