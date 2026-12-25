package flightblocks;

import ru.player.cruisemissiles.entity.Buk9M317MissileEntity;

final class MissileMotionCheck {
    static void run(){
        assert Buk9M317MissileEntity.class.isAssignableFrom(Missile.class);
        int routes=0;
        for(var w:Weapon.values()){
            if(w==Weapon.KH59M)assert w.itemId().equals(w.amwType());
            else assert w.itemId().getNamespace().equals("flightblocks")&&w.itemId().getPath().equals(w.id);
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
                assert w.amwType().getNamespace().equals("cruisemissiles");
                assert w.amwType().getPath().equals(w==Weapon.KH59M?"missile_kh59m":"missile_storm_shadow");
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
        System.out.println("Native item IDs, "+routes+" AMW route types, air contacts and range limits OK");
    }
}
