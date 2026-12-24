package flightblocks;
import net.minecraft.world.phys.Vec3;

final class PylonCheck {
    static void run(){
        int count=0;
        for(int v=0;v<10;v++){
            var slots=Weapon.layout(v);
            for(int i=0;i<slots.length;i++)for(int n=0;n<Weapon.capacity(v,i);n++){
                var center=Weapon.mount(v,i,n,0);
                for(int speed:new int[]{0,230,320,420,550}){
                    var point=Weapon.mount(v,i,n,speed);
                    if(v==2||v==3){
                        var moved=center.add(Weapon.sweepOffset(center.x,speed));
                        assert point.distanceToSqr(moved)<1e-10;
                    }else assert point.equals(center);
                    for(var store:new Weapon[]{slots[i],Weapon.alternate(v,i)}){
                        var actual=store.storePosition(v,i,n,speed);
                        assert actual.x==point.x&&actual.z==point.z&&actual.y<=point.y;
                    }
                }
                var eye=center.add(0,-1.3,0);
                var ray=new Vec3(0,1,0);
                double score=Pylon.score(eye,ray,center,4);
                assert Double.isFinite(score);
                for(int k=0;k<slots.length;k++)for(int m=0;m<Weapon.capacity(v,k);m++)
                    if(i!=k||n!=m)assert score<Pylon.score(eye,ray,Weapon.mount(v,k,m,0),4);
                assert !Double.isFinite(Pylon.score(eye,ray,center,1));
                assert !Double.isFinite(Pylon.score(eye,ray.reverse(),center,4));
                var alt=Weapon.alternate(v,i);
                assert Pylon.check(v,i,n,0,0,slots[i],alt)==null;
                assert Pylon.check(v,i,n,0,1<<n,slots[i],slots[i])!=null;
                assert Pylon.check(v,i,n,0,0,slots[i],Weapon.RAVEN)!=null;
                if(alt!=slots[i])assert Pylon.check(v,i,n,0,1<<(n^1),slots[i],alt)!=null;
                if(v!=FlightBlocks.F22)assert Pylon.check(v,i,n,WingDamage.hit(0,(n%2)*3,100),0,slots[i],slots[i])!=null;
                count++;
            }
        }
        for(int variant:new int[]{0,1}){
            // Two adjacent R-27 fin envelopes need 0.75 blocks of clearance.
            assert Weapon.mount(variant,0,1,0).x-Weapon.mount(variant,0,3,0).x>.75;
        }
        assert Weapon.mount(6,3,1,0).x-.105>2.49; // Su-34 main gear hatch
        System.out.println(count+" pylon targets, compatibility and reach OK");
    }
}
