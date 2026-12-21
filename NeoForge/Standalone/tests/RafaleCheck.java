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
        for(int slot=0;slot<3;slot++){
            assert Weapon.capacity(7,slot)==2;
            assert Weapon.restoredMask(7,slot,1,new int[0])==1;
        }
        var previous=new CompoundTag();
        previous.putIntArray("ammo",new int[]{3,1,0});
        for(int v=0;v<8;v++)for(int i=0;i<Weapon.layout(v).length;i++){
            int count=previous.getIntArray("ammo")[i];
            int mask=Weapon.restoredMask(v,i,count,previous.getIntArray("racks"));
            assert Integer.bitCount(mask)==Math.min(count,Weapon.capacity(v,i));
        }
        previous.putIntArray("racks",new int[]{2,1,0});
        assert Weapon.restoredMask(7,0,1,previous.getIntArray("racks"))==2;
        long clipped=WingDamage.impact(0,2,40);
        assert Weapon.available(7,2,clipped)==2&&Weapon.available(7,0,clipped)==3;
        assert AirframeDamage.section(7,0,4,5)==3;
        for(String event:List.of("engine","start","flyby")){
            assert RafaleCheck.class.getResource("/assets/flightblocks/sounds/rafale_c_"+event+".ogg")!=null;
        }
        System.out.println("Rafale layout, legacy rack migration, tip damage and sound files OK");
    }
}
