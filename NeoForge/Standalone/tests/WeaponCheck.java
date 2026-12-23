package flightblocks;

import java.util.LinkedHashSet;
import net.minecraft.world.phys.Vec3;

final class WeaponCheck {
    static void run(){
        // All combinations of empty/loaded stations, including both AIM-9 bays.
        for(int variant=0;variant<10;variant++){
            var slots=Weapon.layout(variant);
            for(int mask=0;mask<1<<slots.length;mask++){
                var ammo=new int[slots.length];
                var expected=new LinkedHashSet<Weapon>();
                for(int i=0;i<ammo.length;i++){
                    if((mask&(1<<i))!=0)ammo[i]=Integer.bitCount(Weapon.available(variant,i,0));
                    if(ammo[i]>0)expected.add(slots[i]);
                }
                int current=-1;
                for(var type:expected){
                    current=WeaponSelector.next(slots,ammo,current);
                    assert current>=0&&ammo[current]>0&&slots[current]==type;
                }
                int wrap=WeaponSelector.next(slots,ammo,current);
                assert expected.isEmpty()?wrap==-1:slots[wrap]==expected.getFirst();
            }
        }
        var r=Weapon.RAPTOR;
        assert WeaponSelector.total(r,new int[]{2,1,2},1)==3;
        assert WeaponSelector.loaded(r,new int[]{2,0,1},Weapon.AIM9)==2;
        assert WeaponSelector.next(r,new int[]{2,0,1},0)==2;
        assert WeaponSelector.next(r,new int[]{0,1,1},2)==2;
        assert WeaponSelector.next(r,new int[]{2,1,1},1)==0;
        var trigger=new GunTrigger();
        var barrel=new GunBallistics();
        int shots=0;
        double cold=barrel.spread();
        for(int tick=0;tick<20;tick++){
            assert trigger.poll(true,true,tick==0,true)==Avionics.GUN;
            if(barrel.fire())shots++;
            assert !barrel.fire();
            barrel.tick();
        }
        assert shots==10&&barrel.spread()>cold;
        assert trigger.poll(true,true,false,false)==0;
        assert trigger.poll(true,true,true,false)==Avionics.GUN;
        assert trigger.poll(true,false,true,true)==Avionics.FIRE;
        assert trigger.poll(true,false,false,true)==0;
        assert trigger.poll(true,true,false,true)==0;
        assert trigger.poll(true,true,true,true)==Avionics.GUN;
        assert trigger.poll(false,true,false,true)==0;
        assert trigger.poll(true,true,false,true)==0;
        for(int i=0;i<100;i++)barrel.tick();
        assert barrel.heat==0&&barrel.spread()==cold;
        var forward=new Vec3(0,0,1);
        var velocity=GunBallistics.velocity(forward,new Vec3(2,0,0));
        assert velocity.x==2&&velocity.z==GunBallistics.SPEED;
        assert GunBallistics.step(velocity).y<0;
        assert GunBallistics.step(velocity).z<velocity.z;
        var sight=GunBallistics.sight(forward,Vec3.ZERO);
        assert sight.y<0&&sight.z>63.9&&sight.z<=64;
        double left=GunBallistics.RANGE;
        int ticks=0;
        while(left>.001){
            var segment=GunBallistics.segment(velocity,left);
            assert segment.length()<=left+.0001;
            left-=segment.length();
            velocity=GunBallistics.step(velocity);
            ticks++;
            assert ticks<10;
        }
        assert ticks==7;
    }
}
