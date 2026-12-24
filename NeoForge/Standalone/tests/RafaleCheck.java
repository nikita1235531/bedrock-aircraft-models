package flightblocks;

import java.util.Arrays;
import java.util.List;
import net.minecraft.nbt.CompoundTag;

final class RafaleCheck {
    static void run(){
        String[] old={"r27","r60","r73","r77","storm_shadow"};
        for(int i=0;i<old.length;i++){
            Weapon w=Weapon.values()[i];
            assert old[i].equals(w.id)&&w.echo()==-1-i;
        }
        assert Arrays.equals(Weapon.layout(7),new Weapon[]{Weapon.SCALP,Weapon.METEOR,Weapon.MICA});
        assert Weapon.shortcut(7,82)==1&&Weapon.shortcut(7,84)==2;
        assert LandingGear.fold(0)==0&&LandingGear.fold(1)==1;
        assert LandingGear.door(0)==1&&LandingGear.door(1)==0;
        for(int tick=0;tick<=100;tick++){
            float t=tick/100f;
            assert LandingGear.door(t)==1||LandingGear.fold(t)>.999f;
        }
        double[][] mounts={{2.16,1.552,1.2},{3.5,1.864,2.051},{4.78,1.936,2.862}};
        for(int slot=0;slot<3;slot++){
            var left=Weapon.mount(7,slot,0,0);
            var right=Weapon.mount(7,slot,1,0);
            assert left.x==-right.x&&left.y==right.y&&left.z==right.z;
            assert right.x==mounts[slot][0]&&right.y==mounts[slot][1]&&right.z==mounts[slot][2];
            assert Weapon.capacity(7,slot)==2;
            assert Weapon.restoredMask(7,slot,1,new int[0])==1;
        }
        var previous=new CompoundTag();
        previous.putIntArray("ammo",new int[]{3,1,0});
        for(int v=0;v<8;v++)for(int i=0;i<Weapon.layout(v).length;i++){
            var counts=previous.getIntArray("ammo");
            int count=i<counts.length?counts[i]:0;
            int mask=Weapon.restoredMask(v,i,count,previous.getIntArray("racks"));
            assert Integer.bitCount(mask)==Math.min(count,Weapon.capacity(v,i));
        }
        previous.putIntArray("racks",new int[]{2,1,0});
        assert Weapon.restoredMask(7,0,1,previous.getIntArray("racks"))==2;
        long clipped=WingDamage.impact(0,2,40);
        assert Weapon.available(7,2,clipped)==2&&Weapon.available(7,0,clipped)==3;
        assert WingDamage.visible("move_fb_ail_l",clipped,false);
        assert !WingDamage.visible("move_fb_ailbreak_l",clipped,false);
        assert WingDamage.visible("move_fb_ailbreakcap_l",clipped,false);
        assert WingDamage.visible("move_fb_ailbreak_r",clipped,false);
        assert AirframeDamage.section(7,0,4,5)==3;
        for(String event:List.of("engine","start","flyby")){
            assert RafaleCheck.class.getResource("/assets/flightblocks/sounds/rafale_c_"+event+".ogg")!=null;
        }
        System.out.println("Rafale layout, legacy rack migration, tip damage and sound files OK");
    }
}
